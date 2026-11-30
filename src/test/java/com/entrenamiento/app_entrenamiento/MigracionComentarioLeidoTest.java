package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;

/**
 * V25 (T83, decisión 125): comentario_dia suma leido_en (timestamptz, nullable).
 * Los comentarios previos y los nuevos quedan con leido_en en NULL (sin leer)
 * y se puede marcar y volver a NULL.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionComentarioLeidoTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t83_comentario_leido";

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
    void v25SumaLeidoEnNullableEnNullYPermiteMarcarYLimpiar() {
        borrarEsquema();
        migrarHasta("24");
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        int plan = insertar("INSERT INTO %s.plan_asignado (jugador_id, nombre, fecha_inicio, activo, asignado_en) "
                + "VALUES (" + jugador + ", 'P', '2026-12-07', true, now())");
        int semana = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) VALUES (" + plan + ", 1)");
        int dia1 = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semana + ", 1, '2026-12-07', '2026-12-07')");
        int dia2 = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semana + ", 2, '2026-12-08', '2026-12-08')");
        int previo = insertar("INSERT INTO %s.comentario_dia (dia_id, texto, creado_en) "
                + "VALUES (" + dia1 + ", 'Previo', now())");

        migrarHasta("25");

        assertThat(jdbc.queryForObject("SELECT is_nullable FROM information_schema.columns "
                + "WHERE table_schema = ? AND table_name = 'comentario_dia' AND column_name = 'leido_en'",
                String.class, ESQUEMA)).isEqualTo("YES");
        assertThat(jdbc.queryForObject("SELECT data_type FROM information_schema.columns "
                + "WHERE table_schema = ? AND table_name = 'comentario_dia' AND column_name = 'leido_en'",
                String.class, ESQUEMA)).isEqualTo("timestamp with time zone");

        assertThat(jdbc.queryForObject("SELECT leido_en FROM " + ESQUEMA + ".comentario_dia WHERE id = ?",
                Timestamp.class, previo)).isNull();

        int nuevo = insertar("INSERT INTO %s.comentario_dia (dia_id, texto, creado_en) "
                + "VALUES (" + dia2 + ", 'Nuevo', now())");
        assertThat(jdbc.queryForObject("SELECT leido_en FROM " + ESQUEMA + ".comentario_dia WHERE id = ?",
                Timestamp.class, nuevo)).isNull();

        Instant leido = Instant.parse("2026-12-08T10:15:00Z");
        jdbc.update("UPDATE " + ESQUEMA + ".comentario_dia SET leido_en = ? WHERE id = ?",
                Timestamp.from(leido), nuevo);
        assertThat(jdbc.queryForObject("SELECT leido_en FROM " + ESQUEMA + ".comentario_dia WHERE id = ?",
                Timestamp.class, nuevo).toInstant()).isEqualTo(leido);

        jdbc.update("UPDATE " + ESQUEMA + ".comentario_dia SET leido_en = NULL WHERE id = ?", nuevo);
        assertThat(jdbc.queryForObject("SELECT leido_en FROM " + ESQUEMA + ".comentario_dia WHERE id = ?",
                Timestamp.class, nuevo)).isNull();
    }
}
