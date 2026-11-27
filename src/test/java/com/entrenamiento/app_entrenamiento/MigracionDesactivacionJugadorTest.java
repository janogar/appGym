package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;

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
 * V19 (T37, decisión 82): suma usuario.fecha_desactivacion (null en los que ya
 * existían) y DESACTIVACION_JUGADOR y REACTIVACION_JUGADOR al CHECK de
 * evento_auditoria, sin perder los tipos de antes.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionDesactivacionJugadorTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t37_desactivacion";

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
                + "VALUES ('" + tipo + "', " + usuario + ", " + usuario + ", now(), null)");
    }

    @Test
    void v19SumaLaFechaDeDesactivacionNulaEnLosDeAntes() {
        borrarEsquema();
        migrarHasta("18");
        usuario = jdbc.queryForObject("INSERT INTO " + ESQUEMA + ".usuario (nombre, email, rol, activo) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true) RETURNING id", Integer.class);

        migrarHasta("19");
        assertThat(jdbc.queryForObject("SELECT fecha_desactivacion FROM " + ESQUEMA + ".usuario WHERE id = ?",
                Timestamp.class, usuario)).isNull();

        jdbc.update("UPDATE " + ESQUEMA + ".usuario SET activo = false, fecha_desactivacion = now() WHERE id = ?",
                usuario);
        assertThat(jdbc.queryForObject("SELECT fecha_desactivacion FROM " + ESQUEMA + ".usuario WHERE id = ?",
                Timestamp.class, usuario)).isNotNull();
        assertThat(jdbc.queryForObject("SELECT data_type FROM information_schema.columns "
                + "WHERE table_schema = ? AND table_name = 'usuario' AND column_name = 'fecha_desactivacion'",
                String.class, ESQUEMA)).isEqualTo("timestamp with time zone");
    }

    @Test
    void antesDeV19LosTiposDeJugadorSeRechazanYDespuesSeAceptan() {
        borrarEsquema();
        migrarHasta("18");
        usuario = jdbc.queryForObject("INSERT INTO " + ESQUEMA + ".usuario (nombre, email, rol, activo) "
                + "VALUES ('A', 'a@test', 'ADMIN', true) RETURNING id", Integer.class);
        for (String nuevo : new String[] { "DESACTIVACION_JUGADOR", "REACTIVACION_JUGADOR" }) {
            assertThatThrownBy(() -> evento(nuevo))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("ck_evento_auditoria_tipo");
        }
        evento("UNIFICACION_EJERCICIO");

        migrarHasta("19");
        evento("DESACTIVACION_JUGADOR");
        evento("REACTIVACION_JUGADOR");
        for (String anterior : new String[] { "LOGIN_FALLIDO", "BLOQUEO_AUTOMATICO", "BLOQUEO_MANUAL",
                "DESBLOQUEO", "RESET_PASSWORD", "ALTA_RM", "EDICION_RM", "BORRADO_RM", "BORRADO_EJERCICIO",
                "DESACTIVACION_EJERCICIO", "REACTIVACION_EJERCICIO" }) {
            evento(anterior);
        }

        assertThat(jdbc.queryForList("SELECT tipo FROM " + ESQUEMA + ".evento_auditoria ORDER BY id", String.class))
                .hasSize(14)
                .startsWith("UNIFICACION_EJERCICIO", "DESACTIVACION_JUGADOR", "REACTIVACION_JUGADOR");
        assertThatThrownBy(() -> evento("OTRO"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_evento_auditoria_tipo");
    }
}
