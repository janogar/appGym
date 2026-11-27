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
 * V16 suma EDICION_RM y BORRADO_RM al CHECK de evento_auditoria (T34,
 * decisión 79): con V15 la base los rechaza; con V16 los acepta, conserva
 * los eventos de antes y sigue rechazando un tipo desconocido.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionAuditoriaRMTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t34_auditoria_rm";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    private int usuario;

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

    private void prepararHasta15() {
        borrarEsquema();
        migrarHasta("15");
        usuario = jdbc.queryForObject("INSERT INTO " + ESQUEMA + ".usuario (nombre, email, rol, activo) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true) RETURNING id", Integer.class);
    }

    private void evento(String tipo) {
        jdbc.update("INSERT INTO " + ESQUEMA + ".evento_auditoria (tipo, actor_id, afectado_id, fecha, detalle) "
                + "VALUES ('" + tipo + "', " + usuario + ", " + usuario + ", now(), 'Ejercicio 1, 100.0 kg')");
    }

    @Test
    void antesDeV16LosTiposNuevosSeRechazan() {
        prepararHasta15();

        for (String tipo : new String[] { "EDICION_RM", "BORRADO_RM" }) {
            assertThatThrownBy(() -> evento(tipo))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("ck_evento_auditoria_tipo");
        }
    }

    @Test
    void conV16AceptaLosTiposNuevosYConservaLosEventosDeAntes() {
        prepararHasta15();
        evento("ALTA_RM");

        migrarHasta("16");
        evento("EDICION_RM");
        evento("BORRADO_RM");
        evento("LOGIN_FALLIDO");

        assertThat(jdbc.queryForList("SELECT tipo FROM " + ESQUEMA + ".evento_auditoria ORDER BY id", String.class))
                .containsExactly("ALTA_RM", "EDICION_RM", "BORRADO_RM", "LOGIN_FALLIDO");
        assertThatThrownBy(() -> evento("OTRO"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_evento_auditoria_tipo");
    }
}
