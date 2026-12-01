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
 * V29 (T95, decisión 136): al_maximo en plantilla_serie y plan_asignado_serie,
 * con CHECK de tres modos mutuamente excluyentes.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionSeriesAlMaximoTest {

    private static final String ESQUEMA = "t95_series_al_maximo";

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
    void v29AgregaAlMaximoYReemplazaCheckDeVolumen() {
        borrarEsquema();
        migrarHasta("28");
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        int ejercicio = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Sentadilla', 'P')");

        int plantilla = insertar("INSERT INTO %s.plantilla (entrenador_id, nombre, creada_en) "
                + "VALUES (" + entrenador + ", 'P', now())");
        int semanaPlantilla = insertar("INSERT INTO %s.plantilla_semana (plantilla_id, numero) "
                + "VALUES (" + plantilla + ", 1)");
        int diaPlantilla = insertar("INSERT INTO %s.plantilla_dia (semana_id, numero) "
                + "VALUES (" + semanaPlantilla + ", 1)");
        int ejercicioPlantilla = insertar("INSERT INTO %s.plantilla_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + diaPlantilla + ", " + ejercicio + ", 1)");
        int seriePlantillaPrevia = insertar("INSERT INTO %s.plantilla_serie "
                + "(ejercicio_dia_id, orden, tipo_carga, repeticiones) "
                + "VALUES (" + ejercicioPlantilla + ", 1, 'SIN_CARGA', 8)");

        int plan = insertar("INSERT INTO %s.plan_asignado (jugador_id, nombre, fecha_inicio, activo, asignado_en) "
                + "VALUES (" + jugador + ", 'P', '2026-12-07', true, now())");
        int semanaPlan = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) "
                + "VALUES (" + plan + ", 1)");
        int diaPlan = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semanaPlan + ", 1, '2026-12-07', '2026-12-07')");
        int ejercicioPlan = insertar("INSERT INTO %s.plan_asignado_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + diaPlan + ", " + ejercicio + ", 1)");
        int seriePlanPrevia = insertar("INSERT INTO %s.plan_asignado_serie "
                + "(ejercicio_dia_id, orden, tipo_carga, segundos) "
                + "VALUES (" + ejercicioPlan + ", 1, 'SIN_CARGA', 30)");

        migrarHasta("29");

        for (String tabla : new String[] { "plantilla_serie", "plan_asignado_serie" }) {
            assertThat(jdbc.queryForObject("SELECT is_nullable FROM information_schema.columns "
                    + "WHERE table_schema = ? AND table_name = ? AND column_name = 'al_maximo'",
                    String.class, ESQUEMA, tabla)).isEqualTo("NO");
        }
        assertThat(jdbc.queryForObject("SELECT al_maximo FROM " + ESQUEMA + ".plantilla_serie WHERE id = ?",
                Boolean.class, seriePlantillaPrevia)).isFalse();
        assertThat(jdbc.queryForObject("SELECT al_maximo FROM " + ESQUEMA + ".plan_asignado_serie WHERE id = ?",
                Boolean.class, seriePlanPrevia)).isFalse();

        assertThatCode(() -> {
            insertar("INSERT INTO %s.plantilla_serie (ejercicio_dia_id, orden, tipo_carga, al_maximo, porcentaje_rm, "
                    + "ejercicio_base_id) VALUES (" + ejercicioPlantilla + ", 2, 'PORCENTAJE_RM', true, 75, "
                    + ejercicio + ")");
            insertar("INSERT INTO %s.plantilla_serie (ejercicio_dia_id, orden, tipo_carga, al_maximo, kilos) "
                    + "VALUES (" + ejercicioPlantilla + ", 3, 'KILOS_FIJOS', true, 40)");
            insertar("INSERT INTO %s.plantilla_serie (ejercicio_dia_id, orden, tipo_carga, al_maximo) "
                    + "VALUES (" + ejercicioPlantilla + ", 4, 'SIN_CARGA', true)");

            insertar("INSERT INTO %s.plan_asignado_serie (ejercicio_dia_id, orden, tipo_carga, al_maximo, porcentaje_rm, "
                    + "ejercicio_base_id) VALUES (" + ejercicioPlan + ", 2, 'PORCENTAJE_RM', true, 75, "
                    + ejercicio + ")");
            insertar("INSERT INTO %s.plan_asignado_serie (ejercicio_dia_id, orden, tipo_carga, al_maximo, kilos) "
                    + "VALUES (" + ejercicioPlan + ", 3, 'KILOS_FIJOS', true, 40)");
            insertar("INSERT INTO %s.plan_asignado_serie (ejercicio_dia_id, orden, tipo_carga, al_maximo) "
                    + "VALUES (" + ejercicioPlan + ", 4, 'SIN_CARGA', true)");
        }).doesNotThrowAnyException();

        // Rechaza al_maximo = true con repeticiones, segundos o parte2, y al_maximo = false sin volumen o con ambos.
        assertThatThrownBy(() -> insertar("INSERT INTO %s.plantilla_serie "
                + "(ejercicio_dia_id, orden, tipo_carga, al_maximo, repeticiones) "
                + "VALUES (" + ejercicioPlantilla + ", 5, 'SIN_CARGA', true, 8)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_plantilla_serie_volumen");
        assertThatThrownBy(() -> insertar("INSERT INTO %s.plantilla_serie "
                + "(ejercicio_dia_id, orden, tipo_carga, al_maximo, segundos) "
                + "VALUES (" + ejercicioPlantilla + ", 5, 'SIN_CARGA', true, 30)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_plantilla_serie_volumen");
        assertThatThrownBy(() -> insertar("INSERT INTO %s.plantilla_serie "
                + "(ejercicio_dia_id, orden, tipo_carga, al_maximo, repeticiones_parte2) "
                + "VALUES (" + ejercicioPlantilla + ", 5, 'SIN_CARGA', true, 3)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_plantilla_serie_parte2");
        assertThatThrownBy(() -> insertar("INSERT INTO %s.plantilla_serie "
                + "(ejercicio_dia_id, orden, tipo_carga, al_maximo) "
                + "VALUES (" + ejercicioPlantilla + ", 5, 'SIN_CARGA', false)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_plantilla_serie_volumen");

        assertThatThrownBy(() -> insertar("INSERT INTO %s.plan_asignado_serie "
                + "(ejercicio_dia_id, orden, tipo_carga, al_maximo, repeticiones) "
                + "VALUES (" + ejercicioPlan + ", 5, 'SIN_CARGA', true, 8)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_plan_asignado_serie_volumen");
        assertThatThrownBy(() -> insertar("INSERT INTO %s.plan_asignado_serie "
                + "(ejercicio_dia_id, orden, tipo_carga, al_maximo, segundos) "
                + "VALUES (" + ejercicioPlan + ", 5, 'SIN_CARGA', true, 30)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_plan_asignado_serie_volumen");
        assertThatThrownBy(() -> insertar("INSERT INTO %s.plan_asignado_serie "
                + "(ejercicio_dia_id, orden, tipo_carga, al_maximo, repeticiones_parte2) "
                + "VALUES (" + ejercicioPlan + ", 5, 'SIN_CARGA', true, 3)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_plan_asignado_serie_parte2");
        assertThatThrownBy(() -> insertar("INSERT INTO %s.plan_asignado_serie "
                + "(ejercicio_dia_id, orden, tipo_carga, al_maximo) "
                + "VALUES (" + ejercicioPlan + ", 5, 'SIN_CARGA', false)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_plan_asignado_serie_volumen");
    }
}
