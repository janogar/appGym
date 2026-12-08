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
 * V38 (T149, decisión 160): crea sensacion_dia (una por día, cansancio y dolor
 * de 1 a 5, esfuerzo de 1 a 10, cascada al borrar el día) y sensacion_dia_zona
 * (zonas de una lista fija, cascada al borrar la sensación). V40 pasa el
 * esfuerzo a 1 a 5 y convierte los valores cargados.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionSensacionDiaTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t149_sensacion_dia";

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

    private int diaNuevo(int semana, int numero) {
        return insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semana + ", " + numero + ", '2026-12-07', '2026-12-07')");
    }

    private int contar(String tabla) {
        return jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + "." + tabla, Integer.class);
    }

    @Test
    void v38CreaSensacionDiaConChecksUniqueZonasYCascadas() {
        borrarEsquema();
        migrarHasta("37");
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        int plan = insertar("INSERT INTO %s.plan_asignado (jugador_id, nombre, fecha_inicio, activo, asignado_en) "
                + "VALUES (" + jugador + ", 'P', '2026-12-07', true, now())");
        int semana = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) VALUES (" + plan + ", 1)");
        int dia = diaNuevo(semana, 1);
        int otroDia = diaNuevo(semana, 2);

        migrarHasta("38");

        int sensacion = insertar("INSERT INTO %s.sensacion_dia (dia_id, cansancio, esfuerzo, dolor, creado_en) "
                + "VALUES (" + dia + ", 4, 8, 3, now())");
        assertThat(jdbc.queryForObject("SELECT esfuerzo FROM " + ESQUEMA + ".sensacion_dia WHERE id = ?",
                Integer.class, sensacion)).isEqualTo(8);
        assertThat(jdbc.queryForObject("SELECT editado_en FROM " + ESQUEMA + ".sensacion_dia WHERE id = ?",
                java.sql.Timestamp.class, sensacion)).isNull();
        assertThat(jdbc.queryForObject("SELECT leido_en FROM " + ESQUEMA + ".sensacion_dia WHERE id = ?",
                java.sql.Timestamp.class, sensacion)).isNull();

        assertThatThrownBy(() -> insertar("INSERT INTO %s.sensacion_dia (dia_id, cansancio, esfuerzo, dolor, creado_en) "
                + "VALUES (" + dia + ", 3, 3, 3, now())"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_sensacion_dia_dia");

        assertThatThrownBy(() -> insertar("INSERT INTO %s.sensacion_dia (dia_id, cansancio, esfuerzo, dolor, creado_en) "
                + "VALUES (" + (otroDia + 999) + ", 3, 3, 3, now())"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_sensacion_dia_dia");

        for (String columna : new String[] { "cansancio", "esfuerzo", "dolor" }) {
            int maximo = columna.equals("esfuerzo") ? 10 : 5;
            for (int invalido : new int[] { 0, maximo + 1 }) {
                String valores = switch (columna) {
                    case "cansancio" -> invalido + ", 3, 3";
                    case "esfuerzo" -> "3, " + invalido + ", 3";
                    default -> "3, 3, " + invalido;
                };
                assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO " + ESQUEMA + ".sensacion_dia (dia_id, cansancio, esfuerzo, dolor, creado_en) "
                                + "VALUES (?, " + valores + ", now())",
                        otroDia))
                        .isInstanceOf(DataIntegrityViolationException.class)
                        .hasMessageContaining("ck_sensacion_dia_" + columna);
            }
        }

        jdbc.update("INSERT INTO " + ESQUEMA + ".sensacion_dia_zona (sensacion_id, zona) VALUES (?, 'CODO')",
                sensacion);
        jdbc.update("INSERT INTO " + ESQUEMA + ".sensacion_dia_zona (sensacion_id, zona) VALUES (?, 'MUNECA')",
                sensacion);
        assertThat(contar("sensacion_dia_zona")).isEqualTo(2);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO " + ESQUEMA + ".sensacion_dia_zona (sensacion_id, zona) VALUES (?, 'CODO')", sensacion))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("pk_sensacion_dia_zona");
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO " + ESQUEMA + ".sensacion_dia_zona (sensacion_id, zona) VALUES (?, 'ALIEN')", sensacion))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_sensacion_dia_zona_zona");
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO " + ESQUEMA + ".sensacion_dia_zona (sensacion_id, zona) VALUES (?, 'CODO')",
                sensacion + 999))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_sensacion_dia_zona_sensacion");

        // Borrar la sensación borra sus zonas.
        int otraSensacion = insertar("INSERT INTO %s.sensacion_dia (dia_id, cansancio, esfuerzo, dolor, creado_en) "
                + "VALUES (" + otroDia + ", 2, 2, 2, now())");
        jdbc.update("INSERT INTO " + ESQUEMA + ".sensacion_dia_zona (sensacion_id, zona) VALUES (?, 'OTRA')",
                otraSensacion);
        jdbc.update("DELETE FROM " + ESQUEMA + ".sensacion_dia WHERE id = ?", otraSensacion);
        assertThat(contar("sensacion_dia_zona")).isEqualTo(2);

        // Borrar el día borra la sensación y sus zonas.
        jdbc.update("DELETE FROM " + ESQUEMA + ".plan_asignado_dia WHERE id = ?", dia);
        assertThat(contar("sensacion_dia")).isZero();
        assertThat(contar("sensacion_dia_zona")).isZero();
    }

    @Test
    void v40PasaElEsfuerzoDe1a5YConvierteLoCargado() {
        borrarEsquema();
        migrarHasta("39");
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        int plan = insertar("INSERT INTO %s.plan_asignado (jugador_id, nombre, fecha_inicio, activo, asignado_en) "
                + "VALUES (" + jugador + ", 'P', '2026-12-07', true, now())");
        int semana = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) VALUES (" + plan + ", 1)");
        int[] antes = { 1, 2, 3, 6, 7, 10 };
        int[] despues = { 1, 1, 2, 3, 4, 5 };
        int[] ids = new int[antes.length];
        for (int i = 0; i < antes.length; i++) {
            int dia = diaNuevo(semana, i + 1);
            ids[i] = insertar("INSERT INTO %s.sensacion_dia (dia_id, cansancio, esfuerzo, dolor, creado_en) "
                    + "VALUES (" + dia + ", 3, " + antes[i] + ", 3, now())");
        }

        migrarHasta("40");

        for (int i = 0; i < ids.length; i++) {
            assertThat(jdbc.queryForObject("SELECT esfuerzo FROM " + ESQUEMA + ".sensacion_dia WHERE id = ?",
                    Integer.class, ids[i])).isEqualTo(despues[i]);
        }
        int otroDia = diaNuevo(semana, 7);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO " + ESQUEMA + ".sensacion_dia (dia_id, cansancio, esfuerzo, dolor, creado_en) "
                        + "VALUES (?, 3, 6, 3, now())",
                otroDia))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_sensacion_dia_esfuerzo");
    }
}
