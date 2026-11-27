package com.entrenamiento.app_entrenamiento;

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

/** V8 sobre una base vacía: email obligatorio y único sin distinguir mayúsculas. */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionEmailUnicoTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t23_email";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void migrar() {
        borrarEsquema();
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(ESQUEMA)
                .load()
                .migrate();
    }

    @AfterEach
    void borrarEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
    }

    @Test
    void rechazaUnEmailRepetidoEnOtrasMayusculas() {
        insertar("Ana@Test.com");

        assertThatThrownBy(() -> insertar("ana@test.COM"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ux_usuario_email");
    }

    @Test
    void rechazaUnUsuarioSinEmail() {
        assertThatThrownBy(() -> insertar(null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("email");
    }

    private void insertar(String email) {
        jdbc.update("INSERT INTO " + ESQUEMA + ".usuario (nombre, email, activo) VALUES ('Ana', ?, true)", email);
    }
}
