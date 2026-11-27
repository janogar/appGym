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
 * V21 (T39, decisión 84): evento_auditoria.afectado_id pasa a aceptar null
 * (eventos de cuentas borradas) y BORRADO_CUENTA entra al CHECK, sin perder
 * los eventos ni los tipos de antes.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionBorradoProgramadoTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t39_borrado_programado";

    private static final String[] ANTERIORES = { "LOGIN_FALLIDO", "BLOQUEO_AUTOMATICO", "BLOQUEO_MANUAL",
            "DESBLOQUEO", "RESET_PASSWORD", "ALTA_RM", "EDICION_RM", "BORRADO_RM", "BORRADO_EJERCICIO",
            "DESACTIVACION_EJERCICIO", "REACTIVACION_EJERCICIO", "UNIFICACION_EJERCICIO", "DESACTIVACION_JUGADOR",
            "REACTIVACION_JUGADOR", "DESACTIVACION_ENTRENADOR", "REACTIVACION_ENTRENADOR", "REASIGNACION_JUGADOR" };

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

    private void evento(String tipo, String afectado) {
        jdbc.update("INSERT INTO " + ESQUEMA + ".evento_auditoria (tipo, actor_id, afectado_id, fecha, detalle) "
                + "VALUES ('" + tipo + "', null, " + afectado + ", now(), 'detalle')");
    }

    @Test
    void antesDeV21SinAfectadoOBorradoCuentaSeRechazaYDespuesSeAcepta() {
        borrarEsquema();
        migrarHasta("20");
        usuario = jdbc.queryForObject("INSERT INTO " + ESQUEMA + ".usuario (nombre, email, rol, activo) "
                + "VALUES ('A', 'a@test', 'ADMIN', true) RETURNING id", Integer.class);
        assertThatThrownBy(() -> evento("LOGIN_FALLIDO", "null"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("afectado_id");
        assertThatThrownBy(() -> evento("BORRADO_CUENTA", String.valueOf(usuario)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_evento_auditoria_tipo");
        for (String anterior : ANTERIORES) {
            evento(anterior, String.valueOf(usuario));
        }

        migrarHasta("21");
        assertThat(jdbc.queryForObject("SELECT is_nullable FROM information_schema.columns WHERE table_schema = '"
                + ESQUEMA + "' AND table_name = 'evento_auditoria' AND column_name = 'afectado_id'", String.class))
                .isEqualTo("YES");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + ".evento_auditoria WHERE afectado_id = "
                + usuario + " AND detalle = 'detalle'", Integer.class)).isEqualTo(17);
        evento("BORRADO_CUENTA", "null");
        evento("ALTA_RM", "null");

        assertThat(jdbc.queryForList("SELECT DISTINCT tipo FROM " + ESQUEMA + ".evento_auditoria", String.class))
                .hasSize(18);
        assertThatThrownBy(() -> evento("OTRO", "null"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_evento_auditoria_tipo");
    }
}
