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
 * V20 (T38, decisión 83): suma DESACTIVACION_ENTRENADOR, REACTIVACION_ENTRENADOR
 * y REASIGNACION_JUGADOR al CHECK de evento_auditoria, sin perder los tipos de
 * antes ni sumar columnas.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionBajaEntrenadorTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t38_baja_entrenador";

    private static final String[] NUEVOS = { "DESACTIVACION_ENTRENADOR", "REACTIVACION_ENTRENADOR",
            "REASIGNACION_JUGADOR" };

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

    private int columnasDeUsuario() {
        return jdbc.queryForObject("SELECT count(*) FROM information_schema.columns "
                + "WHERE table_schema = '" + ESQUEMA + "' AND table_name = 'usuario'", Integer.class);
    }

    @Test
    void antesDeV20LosTiposNuevosSeRechazanYDespuesSeAceptan() {
        borrarEsquema();
        migrarHasta("19");
        int columnas = columnasDeUsuario();
        usuario = jdbc.queryForObject("INSERT INTO " + ESQUEMA + ".usuario (nombre, email, rol, activo) "
                + "VALUES ('A', 'a@test', 'ADMIN', true) RETURNING id", Integer.class);
        for (String nuevo : NUEVOS) {
            assertThatThrownBy(() -> evento(nuevo))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("ck_evento_auditoria_tipo");
        }
        evento("REACTIVACION_JUGADOR");

        migrarHasta("20");
        assertThat(columnasDeUsuario()).isEqualTo(columnas);
        for (String nuevo : NUEVOS) {
            evento(nuevo);
        }
        for (String anterior : new String[] { "LOGIN_FALLIDO", "BLOQUEO_AUTOMATICO", "BLOQUEO_MANUAL",
                "DESBLOQUEO", "RESET_PASSWORD", "ALTA_RM", "EDICION_RM", "BORRADO_RM", "BORRADO_EJERCICIO",
                "DESACTIVACION_EJERCICIO", "REACTIVACION_EJERCICIO", "UNIFICACION_EJERCICIO",
                "DESACTIVACION_JUGADOR" }) {
            evento(anterior);
        }

        assertThat(jdbc.queryForList("SELECT DISTINCT tipo FROM " + ESQUEMA + ".evento_auditoria", String.class))
                .hasSize(17);
        assertThatThrownBy(() -> evento("OTRO"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_evento_auditoria_tipo");
    }
}
