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
 * V24 sobre una base hasta V23: borra un duplicado inicial sin uso cuyo
 * ejercicio que queda existe y está activo; deja el duplicado usado, el creado
 * por alguien, el que no tiene con quién quedar o lo tiene desactivado, y los
 * que solo se parecen ("TIRON + ARRANQUE" no es "TIRON DE ARRANQUE").
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionBorrarEjerciciosDuplicadosTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "v24_ejercicios_duplicados";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    private int queda;
    private int conRm;

    @BeforeEach
    void cargarCatalogo() {
        borrarEsquema();
        migrar("23");
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");

        queda = ejercicio("ARRANQUE DE FUERZA", true, null);
        ejercicio("ARRANQUE FZA", true, null);
        ejercicio("ATRANQUE DE FZA", false, null);
        conRm = ejercicio("ARRANQUE DE FZA", true, null);
        insertar("INSERT INTO %s.registrorm (ejercicio_id, jugador_id, peso, fecha) "
                + "VALUES (" + conRm + ", " + jugador + ", 80, '2026-11-27')");
        // Su par es TIRON DE ENVION, pero lo creó un entrenador.
        ejercicio("TIRON DE ENVION", true, null);
        ejercicio("TIRON ENVION", true, entrenador);
        // Sin BANCO PLANO en la base no hay con quién quedar.
        ejercicio("BCO PLANO", true, null);
        // SALTOS LATERALES está desactivado.
        ejercicio("SALTOS LATERALES", false, null);
        ejercicio("SALTOS LAT", true, null);
        // Se parecen, pero no son pares de V24.
        ejercicio("TIRON + ARRANQUE", true, null);
        ejercicio("TIRON DE ARRANQUE", true, null);

        migrar("24");
    }

    @AfterEach
    void borrarEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
    }

    @Test
    void borraLosDuplicadosInicialesSinUsoAunqueEstenDesactivados() {
        assertThat(nombres()).doesNotContain("ARRANQUE FZA", "ATRANQUE DE FZA");
        assertThat(jdbc.queryForObject("SELECT nombre FROM " + ESQUEMA + ".ejercicio WHERE id = " + queda,
                String.class)).isEqualTo("ARRANQUE DE FUERZA");
    }

    @Test
    void dejaElDuplicadoUsadoConSuRm() {
        assertThat(nombres()).contains("ARRANQUE DE FZA");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + ".registrorm WHERE ejercicio_id = "
                + conRm, Integer.class)).isEqualTo(1);
    }

    @Test
    void dejaElCreadoPorAlguienYElQueNoTieneUnoActivoConQuienQuedar() {
        assertThat(nombres()).contains("TIRON ENVION", "BCO PLANO", "SALTOS LAT");
    }

    @Test
    void noTocaLosQueSoloSeParecen() {
        assertThat(nombres()).contains("TIRON + ARRANQUE", "TIRON DE ARRANQUE");
    }

    private List<String> nombres() {
        return jdbc.queryForList("SELECT nombre FROM " + ESQUEMA + ".ejercicio", String.class);
    }

    private int ejercicio(String nombre, boolean activo, Integer creadoPor) {
        return insertar("INSERT INTO %s.ejercicio (nombre, tipo, activo, creado_por_id) VALUES ('"
                + nombre + "', 'P', " + activo + ", " + creadoPor + ")");
    }

    private void migrar(String version) {
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(ESQUEMA)
                .target(version)
                .load()
                .migrate();
    }

    private int insertar(String sql) {
        return jdbc.queryForObject(sql.formatted(ESQUEMA) + " RETURNING id", Integer.class);
    }
}
