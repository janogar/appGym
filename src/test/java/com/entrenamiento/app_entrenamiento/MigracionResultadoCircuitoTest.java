package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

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
 * V33 (T129, decisión 154): resultado_circuito (uno por ejercicio inicio de
 * circuito, UNIQUE, cascada al borrar el ejercicio) y resultado_circuito_vuelta
 * (tiempos por vuelta en orden, cascada al borrar resultado_circuito).
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionResultadoCircuitoTest {

    private static final String ESQUEMA = "t129_resultado_circuito";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    private int jugador;
    private int ejercicioDia;

    @BeforeEach
    void migrar() {
        borrarEsquema();
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(ESQUEMA)
                .target("32")
                .load()
                .migrate();
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        int ejercicio = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Sentadilla', 'P')");
        int plan = insertar("INSERT INTO %s.plan_asignado (jugador_id, nombre, fecha_inicio, activo, asignado_en) "
                + "VALUES (" + jugador + ", 'P', '2026-12-07', true, now())");
        int semana = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) VALUES (" + plan + ", 1)");
        int dia = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semana + ", 1, '2026-12-07', '2026-12-07')");
        ejercicioDia = insertar("INSERT INTO %s.plan_asignado_ejercicio "
                + "(dia_id, ejercicio_id, orden, circuito, vueltas) "
                + "VALUES (" + dia + ", " + ejercicio + ", 1, true, 5)");

        Flyway.configure()
                .dataSource(dataSource)
                .schemas(ESQUEMA)
                .target("33")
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

    private int insertarResultado(int ejercicioDiaId, int vueltas, int duracion) {
        return insertar("INSERT INTO %s.resultado_circuito "
                + "(ejercicio_dia_id, jugador_id, fecha, registrado_en, vueltas_completadas, duracion_segundos) "
                + "VALUES (" + ejercicioDiaId + ", " + jugador + ", '2026-12-07', now(), "
                + vueltas + ", " + duracion + ")");
    }

    @Test
    void aceptaUnSoloResultadoPorCircuitoYTiemposPorVueltaEnOrden() {
        int resultadoId = insertarResultado(ejercicioDia, 3, 600);
        assertThatCode(() -> {
            jdbc.update("INSERT INTO " + ESQUEMA + ".resultado_circuito_vuelta "
                    + "(resultado_circuito_id, orden, duracion_segundos) VALUES (?, 0, 190), (?, 1, 200), (?, 2, 210)",
                    resultadoId, resultadoId, resultadoId);
        }).doesNotThrowAnyException();

        List<Integer> tiempos = jdbc.queryForList("SELECT duracion_segundos FROM " + ESQUEMA
                + ".resultado_circuito_vuelta WHERE resultado_circuito_id = ? ORDER BY orden",
                Integer.class, resultadoId);
        assertThat(tiempos).containsExactly(190, 200, 210);

        assertThatThrownBy(() -> insertarResultado(ejercicioDia, 4, 700))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_resultado_circuito_ejercicio_dia");
    }

    @Test
    void rechazaFkInexistenteYValoresFueraDeCheck() {
        assertThatThrownBy(() -> insertarResultado(ejercicioDia + 1000, 3, 600))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_resultado_circuito_ejercicio_dia");

        assertThatThrownBy(() -> insertarResultado(ejercicioDia, 0, 600))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_resultado_circuito_vueltas");

        assertThatThrownBy(() -> insertarResultado(ejercicioDia, 3, -1))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_resultado_circuito_duracion");

        int resultadoId = insertarResultado(ejercicioDia, 1, 120);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO " + ESQUEMA + ".resultado_circuito_vuelta "
                + "(resultado_circuito_id, orden, duracion_segundos) VALUES (?, -1, 120)", resultadoId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_resultado_circuito_vuelta_orden");

        assertThatThrownBy(() -> jdbc.update("INSERT INTO " + ESQUEMA + ".resultado_circuito_vuelta "
                + "(resultado_circuito_id, orden, duracion_segundos) VALUES (?, 0, -5)", resultadoId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_resultado_circuito_vuelta_duracion");
    }

    @Test
    void quitarElEjercicioBorraElResultadoYLosTiemposEnCascada() {
        int resultadoId = insertarResultado(ejercicioDia, 2, 400);
        jdbc.update("INSERT INTO " + ESQUEMA + ".resultado_circuito_vuelta "
                + "(resultado_circuito_id, orden, duracion_segundos) VALUES (?, 0, 195), (?, 1, 205)",
                resultadoId, resultadoId);

        jdbc.update("DELETE FROM " + ESQUEMA + ".plan_asignado_ejercicio WHERE id = ?", ejercicioDia);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + ".resultado_circuito WHERE id = ?",
                Integer.class, resultadoId)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA
                + ".resultado_circuito_vuelta WHERE resultado_circuito_id = ?", Integer.class, resultadoId)).isZero();
    }
}
