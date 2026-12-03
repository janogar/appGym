package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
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
 * V32 (T128, decisión 153): plantilla_ejercicio y plan_asignado_ejercicio
 * suman circuito (NOT NULL DEFAULT false) y vueltas (nullable), con checks que
 * impiden circuito + combinado_con_anterior y vueltas fuera de >= 1 o sin circuito.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionCircuitosTest {

    private static final String ESQUEMA = "t128_circuitos";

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
    void v32SumaColumnasYRestriccionesEnPlantillaYPlanAsignado() {
        borrarEsquema();
        migrarHasta("31");
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        int ejercicio = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Sentadilla', 'P')");
        int plantilla = insertar("INSERT INTO %s.plantilla (entrenador_id, nombre, creada_en) "
                + "VALUES (" + entrenador + ", 'P', now())");
        int semana = insertar("INSERT INTO %s.plantilla_semana (plantilla_id, numero) VALUES (" + plantilla + ", 1)");
        int dia = insertar("INSERT INTO %s.plantilla_dia (semana_id, numero) VALUES (" + semana + ", 1)");
        int deLaPlantilla = insertar("INSERT INTO %s.plantilla_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + dia + ", " + ejercicio + ", 1)");
        int plan = insertar("INSERT INTO %s.plan_asignado (jugador_id, nombre, fecha_inicio, activo, asignado_en) "
                + "VALUES (" + jugador + ", 'P', '2026-12-07', true, now())");
        int semanaPlan = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) VALUES (" + plan + ", 1)");
        int diaPlan = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semanaPlan + ", 1, '2026-12-07', '2026-12-07')");
        int delPlan = insertar("INSERT INTO %s.plan_asignado_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + diaPlan + ", " + ejercicio + ", 1)");

        migrarHasta("32");

        for (String tabla : new String[] { "plantilla_ejercicio", "plan_asignado_ejercicio" }) {
            assertThat(jdbc.queryForObject("SELECT is_nullable FROM information_schema.columns "
                    + "WHERE table_schema = ? AND table_name = ? AND column_name = 'circuito'",
                    String.class, ESQUEMA, tabla)).isEqualTo("NO");
            assertThat(jdbc.queryForObject("SELECT is_nullable FROM information_schema.columns "
                    + "WHERE table_schema = ? AND table_name = ? AND column_name = 'vueltas'",
                    String.class, ESQUEMA, tabla)).isEqualTo("YES");
        }

        assertThat(jdbc.queryForObject(
                "SELECT circuito FROM " + ESQUEMA + ".plantilla_ejercicio WHERE id = ?",
                Boolean.class, deLaPlantilla)).isFalse();
        assertThat(jdbc.queryForObject(
                "SELECT vueltas FROM " + ESQUEMA + ".plantilla_ejercicio WHERE id = ?",
                Integer.class, deLaPlantilla)).isNull();
        assertThat(jdbc.queryForObject(
                "SELECT circuito FROM " + ESQUEMA + ".plan_asignado_ejercicio WHERE id = ?",
                Boolean.class, delPlan)).isFalse();
        assertThat(jdbc.queryForObject(
                "SELECT vueltas FROM " + ESQUEMA + ".plan_asignado_ejercicio WHERE id = ?",
                Integer.class, delPlan)).isNull();

        // Casos válidos: circuito con vueltas fijas, circuito libre y ejercicio combinado siguiente.
        assertThatCode(() -> {
            insertar("INSERT INTO %s.plantilla_ejercicio (dia_id, ejercicio_id, orden, circuito, vueltas) "
                    + "VALUES (" + dia + ", " + ejercicio + ", 2, true, 5)");
            insertar("INSERT INTO %s.plantilla_ejercicio (dia_id, ejercicio_id, orden, combinado_con_anterior) "
                    + "VALUES (" + dia + ", " + ejercicio + ", 3, true)");
            insertar("INSERT INTO %s.plantilla_ejercicio (dia_id, ejercicio_id, orden, circuito, vueltas) "
                    + "VALUES (" + dia + ", " + ejercicio + ", 4, true, null)");

            insertar("INSERT INTO %s.plan_asignado_ejercicio (dia_id, ejercicio_id, orden, circuito, vueltas) "
                    + "VALUES (" + diaPlan + ", " + ejercicio + ", 2, true, 4)");
            insertar("INSERT INTO %s.plan_asignado_ejercicio (dia_id, ejercicio_id, orden, combinado_con_anterior) "
                    + "VALUES (" + diaPlan + ", " + ejercicio + ", 3, true)");
            insertar("INSERT INTO %s.plan_asignado_ejercicio (dia_id, ejercicio_id, orden, circuito, vueltas) "
                    + "VALUES (" + diaPlan + ", " + ejercicio + ", 4, true, null)");
        }).doesNotThrowAnyException();

        // Restricciones en ambas tablas.
        verificarChecks("plantilla_ejercicio", dia, ejercicio);
        verificarChecks("plan_asignado_ejercicio", diaPlan, ejercicio);
    }

    private void verificarChecks(String tabla, int diaId, int ejercicioId) {
        assertThatThrownBy(() -> insertar("INSERT INTO %s." + tabla
                + " (dia_id, ejercicio_id, orden, combinado_con_anterior, circuito) "
                + "VALUES (" + diaId + ", " + ejercicioId + ", 10, true, true)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_" + tabla + "_circuito");

        assertThatThrownBy(() -> insertar("INSERT INTO %s." + tabla
                + " (dia_id, ejercicio_id, orden, circuito, vueltas) "
                + "VALUES (" + diaId + ", " + ejercicioId + ", 11, false, 3)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_" + tabla + "_vueltas");

        assertThatThrownBy(() -> insertar("INSERT INTO %s." + tabla
                + " (dia_id, ejercicio_id, orden, circuito, vueltas) "
                + "VALUES (" + diaId + ", " + ejercicioId + ", 12, true, 0)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_" + tabla + "_vueltas");

        assertThatThrownBy(() -> insertar("INSERT INTO %s." + tabla
                + " (dia_id, ejercicio_id, orden, circuito, vueltas) "
                + "VALUES (" + diaId + ", " + ejercicioId + ", 13, true, -1)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_" + tabla + "_vueltas");
    }
}
