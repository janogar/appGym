package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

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
 * V10 sobre una base vacía: los UNIQUE de número de semana y de orden de
 * ejercicio y serie se comprueban al confirmar, así que dos filas pueden
 * intercambiar su número en una sentencia; un duplicado sigue rechazado. El
 * del día queda inmediato.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionPlantillasOrdenDiferidoTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t26_orden_diferido";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    private int plantilla;
    private int semana;
    private int dia;
    private int ejercicioDia;

    // Una plantilla con dos semanas; en la primera, dos días; en el primer
    // día, dos ejercicios; en el primero, dos series.
    private void migrarHasta(String version) {
        borrarEsquema();
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(ESQUEMA)
                .target(version)
                .load()
                .migrate();
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int ejercicio = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Sentadilla', 'P')");
        plantilla = insertar("INSERT INTO %s.plantilla (entrenador_id, nombre, creada_en) "
                + "VALUES (" + entrenador + ", 'P', now())");
        semana = insertar("INSERT INTO %s.plantilla_semana (plantilla_id, numero) VALUES (" + plantilla + ", 1)");
        insertar("INSERT INTO %s.plantilla_semana (plantilla_id, numero) VALUES (" + plantilla + ", 2)");
        dia = insertar("INSERT INTO %s.plantilla_dia (semana_id, numero) VALUES (" + semana + ", 1)");
        insertar("INSERT INTO %s.plantilla_dia (semana_id, numero) VALUES (" + semana + ", 2)");
        ejercicioDia = insertar("INSERT INTO %s.plantilla_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + dia + ", " + ejercicio + ", 1)");
        insertar("INSERT INTO %s.plantilla_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + dia + ", " + ejercicio + ", 2)");
        for (int orden = 1; orden <= 2; orden++) {
            insertar("INSERT INTO %s.plantilla_serie (ejercicio_dia_id, orden, tipo_carga, segundos) "
                    + "VALUES (" + ejercicioDia + ", " + orden + ", 'SIN_CARGA', 30)");
        }
    }

    @AfterEach
    void borrarEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
    }

    @Test
    void conV9IntercambiarDosSemanasChoca() {
        migrarHasta("9");

        assertThatThrownBy(() -> actualizar("UPDATE %s.plantilla_semana SET numero = 3 - numero "
                + "WHERE plantilla_id = " + plantilla))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_plantilla_semana_numero");
    }

    @Test
    void conV10SemanasEjerciciosYSeriesIntercambianSuNumero() {
        migrarHasta("10");

        actualizar("UPDATE %s.plantilla_semana SET numero = 3 - numero WHERE plantilla_id = " + plantilla);
        actualizar("UPDATE %s.plantilla_ejercicio SET orden = 3 - orden WHERE dia_id = " + dia);
        actualizar("UPDATE %s.plantilla_serie SET orden = 3 - orden WHERE ejercicio_dia_id = " + ejercicioDia);

        assertThat(numeros("SELECT numero FROM %s.plantilla_semana WHERE id = " + semana)).containsExactly(2);
        assertThat(numeros("SELECT orden FROM %s.plantilla_ejercicio WHERE id = " + ejercicioDia))
                .containsExactly(2);
    }

    @Test
    void conV10UnDuplicadoSigueRechazadoAlConfirmar() {
        migrarHasta("10");

        assertThatThrownBy(() -> insertar("INSERT INTO %s.plantilla_semana (plantilla_id, numero) "
                + "VALUES (" + plantilla + ", 1)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_plantilla_semana_numero");
        assertThatThrownBy(() -> actualizar("UPDATE %s.plantilla_ejercicio SET orden = 1 WHERE dia_id = " + dia))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_plantilla_ejercicio_orden");
        assertThatThrownBy(() -> actualizar("UPDATE %s.plantilla_serie SET orden = 1 "
                + "WHERE ejercicio_dia_id = " + ejercicioDia))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_plantilla_serie_orden");
    }

    @Test
    void conV10ElDiaSigueInmediato() {
        migrarHasta("10");

        assertThatThrownBy(() -> actualizar("UPDATE %s.plantilla_dia SET numero = 3 - numero "
                + "WHERE semana_id = " + semana))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_plantilla_dia_numero");
    }

    private void actualizar(String sql) {
        jdbc.update(sql.formatted(ESQUEMA));
    }

    private List<Integer> numeros(String sql) {
        return jdbc.queryForList(sql.formatted(ESQUEMA), Integer.class);
    }

    private int insertar(String sql) {
        return jdbc.queryForObject(sql.formatted(ESQUEMA) + " RETURNING id", Integer.class);
    }
}
