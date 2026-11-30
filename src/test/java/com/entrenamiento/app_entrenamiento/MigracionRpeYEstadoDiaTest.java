package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;

/**
 * V27 (T86, decisión 128): resultado_serie_plan suma rpe nullable de 1 a 10
 * y crea estado_dia (uno por día, sueño/fatiga/dolor de 1 a 5, cascada al
 * borrar el día).
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionRpeYEstadoDiaTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t86_rpe_estado_dia";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    private void migrarHasta(String version) {
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(ESQUEMA)
                .target(version)
                .load()
                .migrate();
    }

    @AfterEach
    void borrarEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
    }

    private int insertar(String sql) {
        return jdbc.queryForObject(sql.formatted(ESQUEMA) + " RETURNING id", Integer.class);
    }

    @Test
    void v27AgregaRpeYTablaEstadoDiaConChecksUniqueYCascada() {
        borrarEsquema();
        migrarHasta("26");
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        int ejercicio = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Sentadilla', 'P')");
        int plan = insertar("INSERT INTO %s.plan_asignado (jugador_id, nombre, fecha_inicio, activo, asignado_en) "
                + "VALUES (" + jugador + ", 'P', '2026-12-07', true, now())");
        int semana = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) VALUES (" + plan + ", 1)");
        int dia = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semana + ", 1, '2026-12-07', '2026-12-07')");
        int diaEstado = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semana + ", 2, '2026-12-08', '2026-12-08')");
        int ejercicioDia = insertar("INSERT INTO %s.plan_asignado_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + dia + ", " + ejercicio + ", 1)");
        int serie = insertar("INSERT INTO %s.plan_asignado_serie (ejercicio_dia_id, orden, tipo_carga, repeticiones) "
                + "VALUES (" + ejercicioDia + ", 1, 'SIN_CARGA', 5)");
        int resultadoPrevio = insertar("INSERT INTO %s.resultado_serie_plan "
                + "(serie_id, jugador_id, ejercicio_id, fecha, registrado_en, peso, repeticiones) "
                + "VALUES (" + serie + ", " + jugador + ", " + ejercicio + ", '2026-12-07', now(), 0, 5)");

        migrarHasta("27");

        assertThat(jdbc.queryForObject("SELECT is_nullable FROM information_schema.columns "
                + "WHERE table_schema = ? AND table_name = 'resultado_serie_plan' AND column_name = 'rpe'",
                String.class, ESQUEMA)).isEqualTo("YES");
        assertThat(jdbc.queryForObject("SELECT rpe FROM " + ESQUEMA + ".resultado_serie_plan WHERE id = ?",
                Integer.class, resultadoPrevio)).isNull();

        jdbc.update("UPDATE " + ESQUEMA + ".resultado_serie_plan SET rpe = 8 WHERE id = ?", resultadoPrevio);
        assertThat(jdbc.queryForObject("SELECT rpe FROM " + ESQUEMA + ".resultado_serie_plan WHERE id = ?",
                Integer.class, resultadoPrevio)).isEqualTo(8);

        for (int invalido : new int[] { 0, 11 }) {
            assertThatThrownBy(() -> jdbc.update(
                    "UPDATE " + ESQUEMA + ".resultado_serie_plan SET rpe = ? WHERE id = ?",
                    invalido, resultadoPrevio))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("ck_resultado_serie_plan_rpe");
        }

        int estadoId = insertar("INSERT INTO %s.estado_dia (dia_id, sueno, fatiga, dolor, creado_en) "
                + "VALUES (" + diaEstado + ", 4, 2, 1, now())");
        assertThat(jdbc.queryForObject("SELECT sueno FROM " + ESQUEMA + ".estado_dia WHERE id = ?",
                Integer.class, estadoId)).isEqualTo(4);

        assertThatThrownBy(() -> insertar("INSERT INTO %s.estado_dia (dia_id, sueno, fatiga, dolor, creado_en) "
                + "VALUES (" + diaEstado + ", 3, 3, 3, now())"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_estado_dia_dia");

        assertThatThrownBy(() -> insertar("INSERT INTO %s.estado_dia (dia_id, sueno, fatiga, dolor, creado_en) "
                + "VALUES (" + (diaEstado + 999) + ", 3, 3, 3, now())"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_estado_dia_dia");

        for (String columna : new String[] { "sueno", "fatiga", "dolor" }) {
            for (int invalido : new int[] { 0, 6 }) {
                String valores = switch (columna) {
                    case "sueno" -> invalido + ", 3, 3";
                    case "fatiga" -> "3, " + invalido + ", 3";
                    default -> "3, 3, " + invalido;
                };
                assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO " + ESQUEMA + ".estado_dia (dia_id, sueno, fatiga, dolor, creado_en) "
                                + "VALUES (?, " + valores + ", now())",
                        dia))
                        .isInstanceOf(DataIntegrityViolationException.class)
                        .hasMessageContaining("ck_estado_dia_" + columna);
            }
        }

        jdbc.update("DELETE FROM " + ESQUEMA + ".plan_asignado_dia WHERE id = ?", diaEstado);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + ".estado_dia", Integer.class))
                .isZero();
    }
}
