package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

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
 * V17 (T35, decisión 80): suma a ejercicio creado_por_id (null en los que ya
 * existían; ON DELETE SET NULL) y activo (true por defecto), y los tipos de
 * auditoría de ejercicios al CHECK de evento_auditoria.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionEjercicioCreadorActivoTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t35_ejercicio";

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

    private void prepararHasta16() {
        borrarEsquema();
        migrarHasta("16");
        usuario = jdbc.queryForObject("INSERT INTO " + ESQUEMA + ".usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true) RETURNING id", Integer.class);
    }

    private void evento(String tipo) {
        jdbc.update("INSERT INTO " + ESQUEMA + ".evento_auditoria (tipo, actor_id, afectado_id, fecha, detalle) "
                + "VALUES ('" + tipo + "', " + usuario + ", " + usuario + ", now(), 'Ejercicio 1 (Remo)')");
    }

    @Test
    void losEjerciciosDeAntesQuedanActivosYSinCreador() {
        prepararHasta16();
        jdbc.update("INSERT INTO " + ESQUEMA + ".ejercicio (nombre, tipo) VALUES ('Remo', 'P')");

        migrarHasta("17");

        Map<String, Object> fila = jdbc.queryForMap("SELECT creado_por_id, activo FROM " + ESQUEMA + ".ejercicio");
        assertThat(fila.get("creado_por_id")).isNull();
        assertThat(fila.get("activo")).isEqualTo(true);
        // Uno nuevo sin activo también queda activo.
        jdbc.update("INSERT INTO " + ESQUEMA + ".ejercicio (nombre, tipo) VALUES ('Prensa', 'P')");
        assertThat(jdbc.queryForList("SELECT activo FROM " + ESQUEMA + ".ejercicio", Boolean.class))
                .containsOnly(true);
    }

    @Test
    void alBorrarAlCreadorElEjercicioQuedaSinCreador() {
        prepararHasta16();
        migrarHasta("17");
        jdbc.update("INSERT INTO " + ESQUEMA + ".ejercicio (nombre, tipo, creado_por_id) VALUES ('Remo', 'P', ?)",
                usuario);

        jdbc.update("DELETE FROM " + ESQUEMA + ".usuario WHERE id = ?", usuario);

        Map<String, Object> fila = jdbc.queryForMap("SELECT nombre, creado_por_id FROM " + ESQUEMA + ".ejercicio");
        assertThat(fila.get("nombre")).isEqualTo("Remo");
        assertThat(fila.get("creado_por_id")).isNull();
    }

    @Test
    void unCreadorInexistenteSeRechaza() {
        prepararHasta16();
        migrarHasta("17");

        assertThatThrownBy(() -> jdbc.update("INSERT INTO " + ESQUEMA
                + ".ejercicio (nombre, tipo, creado_por_id) VALUES ('Remo', 'P', ?)", usuario + 1000))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_ejercicio_creado_por");
    }

    @Test
    void antesDeV17LosTiposNuevosSeRechazanYDespuesSeAceptan() {
        prepararHasta16();
        String[] nuevos = { "BORRADO_EJERCICIO", "DESACTIVACION_EJERCICIO", "REACTIVACION_EJERCICIO" };
        for (String tipo : nuevos) {
            assertThatThrownBy(() -> evento(tipo))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("ck_evento_auditoria_tipo");
        }
        evento("BORRADO_RM");

        migrarHasta("17");
        for (String tipo : nuevos) {
            evento(tipo);
        }

        assertThat(jdbc.queryForList("SELECT tipo FROM " + ESQUEMA + ".evento_auditoria ORDER BY id", String.class))
                .containsExactly("BORRADO_RM", "BORRADO_EJERCICIO", "DESACTIVACION_EJERCICIO",
                        "REACTIVACION_EJERCICIO");
        assertThatThrownBy(() -> evento("OTRO"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_evento_auditoria_tipo");
    }
}
