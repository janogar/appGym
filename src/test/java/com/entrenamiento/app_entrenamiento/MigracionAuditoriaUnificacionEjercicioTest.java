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
 * V18 (T36, decisión 81): suma UNIFICACION_EJERCICIO al CHECK de
 * evento_auditoria, sin perder los tipos de antes.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionAuditoriaUnificacionEjercicioTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t36_unificacion";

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

    private void evento(String tipo) {
        jdbc.update("INSERT INTO " + ESQUEMA + ".evento_auditoria (tipo, actor_id, afectado_id, fecha, detalle) "
                + "VALUES ('" + tipo + "', " + usuario + ", " + usuario + ", now(), "
                + "'Ejercicio 1 (Remo) unificado en 2 (Remo con barra)')");
    }

    @Test
    void antesDeV18LaUnificacionSeRechazaYDespuesSeAcepta() {
        borrarEsquema();
        migrarHasta("17");
        usuario = jdbc.queryForObject("INSERT INTO " + ESQUEMA + ".usuario (nombre, email, rol, activo) "
                + "VALUES ('A', 'a@test', 'ADMIN', true) RETURNING id", Integer.class);
        assertThatThrownBy(() -> evento("UNIFICACION_EJERCICIO"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_evento_auditoria_tipo");
        evento("REACTIVACION_EJERCICIO");

        migrarHasta("18");
        evento("UNIFICACION_EJERCICIO");
        for (String anterior : new String[] { "LOGIN_FALLIDO", "BLOQUEO_AUTOMATICO", "BLOQUEO_MANUAL",
                "DESBLOQUEO", "RESET_PASSWORD", "ALTA_RM", "EDICION_RM", "BORRADO_RM", "BORRADO_EJERCICIO",
                "DESACTIVACION_EJERCICIO" }) {
            evento(anterior);
        }

        assertThat(jdbc.queryForList("SELECT tipo FROM " + ESQUEMA + ".evento_auditoria ORDER BY id", String.class))
                .hasSize(12)
                .startsWith("REACTIVACION_EJERCICIO", "UNIFICACION_EJERCICIO");
        assertThatThrownBy(() -> evento("OTRO"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_evento_auditoria_tipo");
    }
}
