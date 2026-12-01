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
 * V31 (T99, decisión 140): tabla vocabulario_entrenador con índice por entrenador
 * y por ejercicio, restricción única (entrenador_id, texto, ejercicio_id),
 * checks de texto no vacío y confirmaciones >= 1, y borrado en cascada al borrar
 * el ejercicio o la cuenta del entrenador.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionVocabularioEntrenadorTest {

    private static final String ESQUEMA = "t99_vocabulario_entrenador";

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
    void v31CreaTablaRestriccionesIndicesYCascadas() {
        borrarEsquema();
        migrarHasta("30");
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, password_hash, rol, activo) "
                + "VALUES ('Entrenador', 'ent@test', 'h', 'ENTRENADOR', true)");
        int otroEntrenador = insertar("INSERT INTO %s.usuario (nombre, email, password_hash, rol, activo) "
                + "VALUES ('Otro', 'otro@test', 'h', 'ENTRENADOR', true)");
        int sentadilla = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Sentadilla', 'P')");
        int arranque = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Arranque', 'P')");

        migrarHasta("31");

        assertThat(jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = ? AND table_name = 'vocabulario_entrenador'",
                String.class, ESQUEMA))
                .containsExactlyInAnyOrder(
                        "id", "entrenador_id", "texto", "ejercicio_id", "confirmaciones", "actualizado_en");

        assertThat(jdbc.queryForList(
                "SELECT indexname FROM pg_indexes WHERE schemaname = ? AND tablename = 'vocabulario_entrenador'",
                String.class, ESQUEMA))
                .contains("ix_vocabulario_entrenador_entrenador", "ix_vocabulario_entrenador_ejercicio",
                        "uq_vocabulario_entrenador_texto_ejercicio");

        // Mismo texto con distinto ejercicio y mismo par en otro entrenador pasan.
        assertThatCode(() -> {
            insertar("INSERT INTO %s.vocabulario_entrenador "
                    + "(entrenador_id, texto, ejercicio_id, confirmaciones, actualizado_en) "
                    + "VALUES (" + entrenador + ", 'sentadila', " + sentadilla + ", 1, now())");
            insertar("INSERT INTO %s.vocabulario_entrenador "
                    + "(entrenador_id, texto, ejercicio_id, confirmaciones, actualizado_en) "
                    + "VALUES (" + entrenador + ", 'sentadila', " + arranque + ", 1, now())");
            insertar("INSERT INTO %s.vocabulario_entrenador "
                    + "(entrenador_id, texto, ejercicio_id, confirmaciones, actualizado_en) "
                    + "VALUES (" + otroEntrenador + ", 'sentadila', " + sentadilla + ", 2, now())");
        }).doesNotThrowAnyException();

        // Par duplicado en el mismo entrenador.
        assertThatThrownBy(() -> insertar("INSERT INTO %s.vocabulario_entrenador "
                + "(entrenador_id, texto, ejercicio_id, confirmaciones, actualizado_en) "
                + "VALUES (" + entrenador + ", 'sentadila', " + sentadilla + ", 1, now())"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_vocabulario_entrenador_texto_ejercicio");

        // Texto vacío o solo espacios.
        assertThatThrownBy(() -> insertar("INSERT INTO %s.vocabulario_entrenador "
                + "(entrenador_id, texto, ejercicio_id, confirmaciones, actualizado_en) "
                + "VALUES (" + entrenador + ", '   ', " + sentadilla + ", 1, now())"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_vocabulario_entrenador_texto");

        // Confirmaciones menores que 1.
        assertThatThrownBy(() -> insertar("INSERT INTO %s.vocabulario_entrenador "
                + "(entrenador_id, texto, ejercicio_id, confirmaciones, actualizado_en) "
                + "VALUES (" + entrenador + ", 'arr', " + arranque + ", 0, now())"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_vocabulario_entrenador_confirmaciones");

        // Borrar el ejercicio borra sus entradas en cascada.
        jdbc.update("DELETE FROM " + ESQUEMA + ".ejercicio WHERE id = ?", arranque);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM " + ESQUEMA + ".vocabulario_entrenador WHERE ejercicio_id = ?",
                Integer.class, arranque)).isZero();

        // Borrar al entrenador borra sus entradas en cascada y deja las del otro.
        jdbc.update("DELETE FROM " + ESQUEMA + ".usuario WHERE id = ?", entrenador);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM " + ESQUEMA + ".vocabulario_entrenador WHERE entrenador_id = ?",
                Integer.class, entrenador)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM " + ESQUEMA + ".vocabulario_entrenador WHERE entrenador_id = ?",
                Integer.class, otroEntrenador)).isEqualTo(1);
    }
}
