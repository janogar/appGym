package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;

/**
 * V11 sobre una base vacía: el plan asignado acepta una serie de cada tipo de
 * carga y rechaza un día fuera de 1 a 7, campos de otro tipo de carga y dos
 * planes activos del mismo jugador. Borrar la plantilla de origen deja la
 * referencia en NULL sin tocar el plan.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionPlanesAsignadosTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t27_planes_asignados";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    private int jugador;
    private int ejercicio;
    private int plantilla;
    private int plan;
    private int semana;
    private int ejercicioDia;

    // Un jugador con un plan activo de una plantilla: una semana, el día 1 y
    // un ejercicio sin series.
    @BeforeEach
    void migrar() {
        borrarEsquema();
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(ESQUEMA)
                .target("11")
                .load()
                .migrate();
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        ejercicio = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Sentadilla', 'P')");
        plantilla = insertar("INSERT INTO %s.plantilla (entrenador_id, nombre, creada_en) "
                + "VALUES (" + entrenador + ", 'P', now())");
        plan = plan(true);
        semana = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) VALUES (" + plan + ", 1)");
        int dia = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semana + ", 1, '2026-12-07', '2026-12-07')");
        ejercicioDia = insertar("INSERT INTO %s.plan_asignado_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + dia + ", " + ejercicio + ", 1)");
    }

    @AfterEach
    void borrarEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
    }

    private int plan(boolean activo) {
        return insertar("INSERT INTO %s.plan_asignado (jugador_id, plantilla_id, nombre, fecha_inicio, activo, "
                + "asignado_en) VALUES (" + jugador + ", " + plantilla + ", 'P', '2026-12-07', " + activo
                + ", now())");
    }

    private int serie(int orden, String tipo, String columnas, String valores) {
        return insertar("INSERT INTO %s.plan_asignado_serie (ejercicio_dia_id, orden, tipo_carga, " + columnas
                + ") VALUES (" + ejercicioDia + ", " + orden + ", '" + tipo + "', " + valores + ")");
    }

    @Test
    void aceptaUnaSerieDeCadaTipoDeCarga() {
        serie(1, "PORCENTAJE_RM", "repeticiones, porcentaje_rm, ejercicio_base_id", "8, 75, " + ejercicio);
        serie(2, "KILOS_FIJOS", "repeticiones, repeticiones_parte2, kilos", "5, 3, 40");
        serie(3, "SIN_CARGA", "segundos", "30");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + ".plan_asignado_serie "
                + "WHERE ejercicio_dia_id = " + ejercicioDia, Integer.class)).isEqualTo(3);
    }

    @Test
    void rechazaUnDiaFueraDe1a7() {
        for (int numero : new int[] { 0, 8 }) {
            assertThatThrownBy(() -> insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, "
                    + "fecha_original, fecha_actual) VALUES (" + semana + ", " + numero
                    + ", '2026-12-07', '2026-12-07')"))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("ck_plan_asignado_dia_numero");
        }
    }

    @Test
    void rechazaCamposDeOtroTipoDeCarga() {
        assertThatThrownBy(() -> serie(1, "KILOS_FIJOS", "repeticiones, kilos, porcentaje_rm", "5, 40, 75"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_plan_asignado_serie_carga");
        assertThatThrownBy(() -> serie(1, "SIN_CARGA", "repeticiones, kilos", "5, 40"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_plan_asignado_serie_carga");
        assertThatThrownBy(() -> serie(1, "SIN_CARGA", "repeticiones, segundos", "5, 30"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_plan_asignado_serie_volumen");
    }

    @Test
    void rechazaDosPlanesActivosDelMismoJugador() {
        plan(false);

        assertThatThrownBy(() -> plan(true))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ux_plan_asignado_activo");
    }

    @Test
    void borrarLaPlantillaDejaLaReferenciaEnNullYConservaElPlan() {
        jdbc.update("DELETE FROM " + ESQUEMA + ".plantilla WHERE id = " + plantilla);

        assertThat(jdbc.queryForObject("SELECT plantilla_id FROM " + ESQUEMA + ".plan_asignado WHERE id = " + plan,
                Integer.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + ".plan_asignado_semana "
                + "WHERE plan_id = " + plan, Integer.class)).isEqualTo(1);
    }

    private int insertar(String sql) {
        return jdbc.queryForObject(sql.formatted(ESQUEMA) + " RETURNING id", Integer.class);
    }
}
