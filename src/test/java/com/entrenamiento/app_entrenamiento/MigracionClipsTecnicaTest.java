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
 * V28 (T89, decisión 123): tabla clip_tecnica con uno por serie, archivo único,
 * comentario y fecha emparejados, y cascada al borrar la serie o el jugador.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionClipsTecnicaTest {

    private static final String ESQUEMA = "t89_clips_tecnica";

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
    void v28CreaClipTecnicaConUniqueChecksYCascada() {
        borrarEsquema();
        migrarHasta("27");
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
        int ejercicioDia = insertar("INSERT INTO %s.plan_asignado_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + dia + ", " + ejercicio + ", 1)");
        int serie = insertar("INSERT INTO %s.plan_asignado_serie (ejercicio_dia_id, orden, tipo_carga, repeticiones) "
                + "VALUES (" + ejercicioDia + ", 1, 'SIN_CARGA', 5)");
        int serie2 = insertar("INSERT INTO %s.plan_asignado_serie (ejercicio_dia_id, orden, tipo_carga, repeticiones) "
                + "VALUES (" + ejercicioDia + ", 2, 'SIN_CARGA', 5)");

        migrarHasta("28");

        int clip = insertar("INSERT INTO %s.clip_tecnica "
                + "(serie_id, jugador_id, archivo, duracion_segundos, tamano_bytes, creado_en) "
                + "VALUES (" + serie + ", " + jugador + ", 'uuid-1', 12, 1024, now())");
        assertThat(clip).isPositive();

        // Dos clips en la misma serie -> falla por uq_clip_tecnica_serie.
        assertThatThrownBy(() -> insertar("INSERT INTO %s.clip_tecnica "
                + "(serie_id, jugador_id, archivo, duracion_segundos, tamano_bytes, creado_en) "
                + "VALUES (" + serie + ", " + jugador + ", 'uuid-2', 10, 500, now())"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Comentario sin fecha -> falla por ck_clip_tecnica_comentario.
        assertThatThrownBy(() -> insertar("INSERT INTO %s.clip_tecnica "
                + "(serie_id, jugador_id, archivo, duracion_segundos, tamano_bytes, creado_en, comentario) "
                + "VALUES (" + serie2 + ", " + jugador + ", 'uuid-3', 10, 500, now(), 'Bien')"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Borrar la serie borra el clip en cascada.
        jdbc.update("DELETE FROM " + ESQUEMA + ".plan_asignado_serie WHERE id = ?", serie);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + ".clip_tecnica", Integer.class))
                .isZero();
    }
}
