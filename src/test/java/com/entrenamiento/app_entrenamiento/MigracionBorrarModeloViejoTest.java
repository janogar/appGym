package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;

/**
 * V15 sobre una base con datos del modelo viejo: borra sus diez tablas (V1 y
 * V2) y deja las del modelo nuevo, los RM y el catálogo de ejercicios (T33,
 * decisión 78).
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionBorrarModeloViejoTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t33_borrar_modelo_viejo";

    private static final List<String> TABLAS_VIEJAS = List.of(
            "resultado_serie", "semana_entrenamiento", "entrenamiento_ejercicios", "entrenamiento",
            "ejercicio_entrenamiento_bloques", "ejercicio_entrenamiento", "bloque_repeticiones",
            "bloque_repeticiones_parte2", "bloque_segundos", "bloque_carga");

    private static final List<String> TABLAS_QUE_SIGUEN = List.of(
            "usuario", "ejercicio", "registrorm",
            "plantilla", "plantilla_semana", "plantilla_dia", "plantilla_ejercicio", "plantilla_serie",
            "plan_asignado", "plan_asignado_semana", "plan_asignado_dia", "plan_asignado_ejercicio",
            "plan_asignado_serie", "resultado_serie_plan", "comentario_dia");

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    private int jugador;
    private int ejercicio;

    // Hasta V14, con un jugador que tiene un día viejo con un ejercicio, un
    // bloque, una semana, un resultado y un RM.
    @BeforeEach
    void migrarHastaV14() {
        borrarEsquema();
        migrar("14");
        jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) VALUES ('J', 'j@test', 'JUGADOR', true)");
        ejercicio = insertar("INSERT INTO %s.ejercicio (nombre) VALUES ('Sentadilla')");
        int bloque = insertar("INSERT INTO %s.bloque_carga (numero_bloque, porcentajerm, repeticiones_combinadas, "
                + "usa_segundos) VALUES (1, 0.7, false, false)");
        jdbc.update(("INSERT INTO %s.bloque_repeticiones (bloque_carga_id, repeticion) VALUES (" + bloque + ", 5)")
                .formatted(ESQUEMA));
        int ejercicioDia = insertar("INSERT INTO %s.ejercicio_entrenamiento (ejercicio_id) VALUES (" + ejercicio + ")");
        jdbc.update(("INSERT INTO %s.ejercicio_entrenamiento_bloques (ejercicio_entrenamiento_id, bloques_id) "
                + "VALUES (" + ejercicioDia + ", " + bloque + ")").formatted(ESQUEMA));
        int dia = insertar("INSERT INTO %s.entrenamiento (dia, nombre, jugador_id) VALUES (1, 'Día 1', " + jugador + ")");
        jdbc.update(("INSERT INTO %s.entrenamiento_ejercicios (entrenamiento_id, ejercicios_id, orden) "
                + "VALUES (" + dia + ", " + ejercicioDia + ", 0)").formatted(ESQUEMA));
        int semana = insertar("INSERT INTO %s.semana_entrenamiento (numero_semana, activa, jugador_id) "
                + "VALUES (1, true, " + jugador + ")");
        insertar("INSERT INTO %s.resultado_serie (ejercicio_id, ejercicio_entrenamiento_id, jugador_id, semana_id, "
                + "dia, numero_bloque, numero_serie, peso, repeticiones, repeticiones_parte2, segundos, rm) "
                + "VALUES (" + ejercicio + ", " + ejercicioDia + ", " + jugador + ", " + semana
                + ", 1, 1, 1, 70, 5, 0, 0, 100)");
        insertar("INSERT INTO %s.registrorm (ejercicio_id, jugador_id, peso, fecha) "
                + "VALUES (" + ejercicio + ", " + jugador + ", 100, '2026-11-27')");
    }

    @AfterEach
    void borrarEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
    }

    @Test
    void borraLasTablasDelModeloViejo() {
        migrar("15");

        assertThat(tablas()).doesNotContainAnyElementsOf(TABLAS_VIEJAS);
    }

    @Test
    void dejanLasTablasDelModeloNuevoLosRmYElCatalogo() {
        migrar("15");

        assertThat(tablas()).containsAll(TABLAS_QUE_SIGUEN);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + ".registrorm WHERE jugador_id = "
                + jugador + " AND ejercicio_id = " + ejercicio, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + ".ejercicio", Integer.class))
                .isEqualTo(1);
    }

    private void migrar(String version) {
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(ESQUEMA)
                .target(version)
                .load()
                .migrate();
    }

    private List<String> tablas() {
        return jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = ?",
                String.class, ESQUEMA);
    }

    private int insertar(String sql) {
        return jdbc.queryForObject(sql.formatted(ESQUEMA) + " RETURNING id", Integer.class);
    }
}
