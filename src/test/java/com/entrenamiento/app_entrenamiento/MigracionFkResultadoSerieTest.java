package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;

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

/** V2 se aplica sobre una base que ya tiene resultados huérfanos. */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionFkResultadoSerieTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t10_huerfanos";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void borrarEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
    }

    @Test
    void v2LimpiaResultadosHuerfanosYCreaLaFk() {
        flyway("1").migrate();
        jdbc.update("INSERT INTO " + ESQUEMA + ".resultado_serie (ejercicio_entrenamiento_id, dia,"
                + " numero_bloque, numero_serie, peso, repeticiones, repeticiones_parte2, segundos, rm)"
                + " VALUES (999, 1, 1, 1, 50, 5, 0, 0, 0)");

        flyway("latest").migrate();

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM " + ESQUEMA + ".resultado_serie"
                        + " WHERE ejercicio_entrenamiento_id IS NULL",
                Integer.class)).isEqualTo(1);
        // confdeltype 'n' = ON DELETE SET NULL
        assertThat(jdbc.queryForObject(
                "SELECT confdeltype FROM pg_constraint"
                        + " WHERE conname = 'fk_resultado_serie_ejercicio_entrenamiento'"
                        + " AND conrelid = '" + ESQUEMA + ".resultado_serie'::regclass",
                String.class)).isEqualTo("n");
    }

    private Flyway flyway(String target) {
        return Flyway.configure()
                .dataSource(dataSource)
                .schemas(ESQUEMA)
                .target(target)
                .load();
    }
}
