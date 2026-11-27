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
 * V14 sobre una base vacía: un día del plan asignado acepta un solo
 * comentario (UNIQUE), la FK rechaza un día inexistente, el texto no puede
 * estar en blanco y quitar el día borra su comentario (T32).
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionComentariosDiaTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t32_comentarios_dia";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    private int dia;

    // Un jugador con un plan de una semana y un día.
    @BeforeEach
    void migrar() {
        borrarEsquema();
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(ESQUEMA)
                .target("14")
                .load()
                .migrate();
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        int plan = insertar("INSERT INTO %s.plan_asignado (jugador_id, nombre, fecha_inicio, activo, asignado_en) "
                + "VALUES (" + jugador + ", 'P', '2026-12-07', true, now())");
        int semana = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) VALUES (" + plan + ", 1)");
        dia = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semana + ", 1, '2026-12-07', '2026-12-07')");
    }

    @AfterEach
    void borrarEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
    }

    private int comentario(int diaId, String texto) {
        return insertar("INSERT INTO %s.comentario_dia (dia_id, texto, creado_en) VALUES (" + diaId + ", '"
                + texto + "', now())");
    }

    @Test
    void unDiaAceptaUnSoloComentario() {
        comentario(dia, "Bien");

        assertThatThrownBy(() -> comentario(dia, "Otro"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_comentario_dia_dia");
    }

    @Test
    void laFkRechazaUnDiaInexistente() {
        assertThatThrownBy(() -> comentario(dia + 1000, "Bien"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_comentario_dia_dia");
    }

    @Test
    void rechazaUnTextoEnBlanco() {
        assertThatThrownBy(() -> comentario(dia, "   "))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_comentario_dia_texto");
    }

    @Test
    void quitarElDiaBorraSuComentario() {
        comentario(dia, "Bien");

        jdbc.update("DELETE FROM " + ESQUEMA + ".plan_asignado_dia WHERE id = " + dia);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + ".comentario_dia", Integer.class))
                .isZero();
    }

    private int insertar(String sql) {
        return jdbc.queryForObject(sql.formatted(ESQUEMA) + " RETURNING id", Integer.class);
    }
}
