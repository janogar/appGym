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
 * V13 sobre una base vacía: una serie del plan asignado acepta un solo
 * resultado (UNIQUE), la FK rechaza una serie inexistente y quitar la serie
 * deja el resultado con serie_id en NULL (decisión 75).
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionResultadosPlanTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t30_resultados_plan";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    private int jugador;
    private int ejercicio;
    private int serie;

    // Un jugador con un plan de una semana, un día, un ejercicio y una serie.
    @BeforeEach
    void migrar() {
        borrarEsquema();
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(ESQUEMA)
                .target("13")
                .load()
                .migrate();
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        ejercicio = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Sentadilla', 'P')");
        int plan = insertar("INSERT INTO %s.plan_asignado (jugador_id, nombre, fecha_inicio, activo, asignado_en) "
                + "VALUES (" + jugador + ", 'P', '2026-12-07', true, now())");
        int semana = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) VALUES (" + plan + ", 1)");
        int dia = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semana + ", 1, '2026-12-07', '2026-12-07')");
        int ejercicioDia = insertar("INSERT INTO %s.plan_asignado_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + dia + ", " + ejercicio + ", 1)");
        serie = insertar("INSERT INTO %s.plan_asignado_serie (ejercicio_dia_id, orden, tipo_carga, repeticiones) "
                + "VALUES (" + ejercicioDia + ", 1, 'SIN_CARGA', 5)");
    }

    @AfterEach
    void borrarEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
    }

    private int resultado(int serieId) {
        return insertar("INSERT INTO %s.resultado_serie_plan (serie_id, jugador_id, ejercicio_id, fecha, "
                + "registrado_en, peso, repeticiones) VALUES (" + serieId + ", " + jugador + ", " + ejercicio
                + ", '2026-12-07', now(), 80, 5)");
    }

    @Test
    void unaSerieAceptaUnSoloResultado() {
        resultado(serie);

        assertThatThrownBy(() -> resultado(serie))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_resultado_serie_plan_serie");
    }

    @Test
    void laFkRechazaUnaSerieInexistente() {
        assertThatThrownBy(() -> resultado(serie + 1000))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_resultado_serie_plan_serie");
    }

    @Test
    void rechazaValoresNegativos() {
        assertThatThrownBy(() -> insertar("INSERT INTO %s.resultado_serie_plan (serie_id, jugador_id, ejercicio_id, "
                + "fecha, registrado_en, peso, repeticiones) VALUES (" + serie + ", " + jugador + ", " + ejercicio
                + ", '2026-12-07', now(), -1, 5)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_resultado_serie_plan_valores");
    }

    @Test
    void quitarLaSerieConservaElResultadoSinSerie() {
        int id = resultado(serie);

        jdbc.update("DELETE FROM " + ESQUEMA + ".plan_asignado_serie WHERE id = " + serie);

        assertThat(jdbc.queryForObject("SELECT serie_id FROM " + ESQUEMA + ".resultado_serie_plan WHERE id = " + id,
                Integer.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT ejercicio_id FROM " + ESQUEMA + ".resultado_serie_plan WHERE id = "
                + id, Integer.class)).isEqualTo(ejercicio);
    }

    private int insertar(String sql) {
        return jdbc.queryForObject(sql.formatted(ESQUEMA) + " RETURNING id", Integer.class);
    }
}
