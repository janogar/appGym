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
 * V30 (T96, decisión 137): rm_base_id, rm_estimado_de_id y
 * rm_estimado_porcentaje en ejercicio, con sus CHECK e índices.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionRmBaseYEstimadoTest {

    private static final String ESQUEMA = "t96_rm_base_y_estimado";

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
    void v30AgregaColumnasRestriccionesEIndices() {
        borrarEsquema();
        migrarHasta("29");
        int arranque = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Arranque', 'P')");
        int sentadilla = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Sentadilla', 'P')");

        migrarHasta("30");

        for (String col : new String[] { "rm_base_id", "rm_estimado_de_id", "rm_estimado_porcentaje" }) {
            assertThat(jdbc.queryForObject("SELECT is_nullable FROM information_schema.columns "
                    + "WHERE table_schema = ? AND table_name = 'ejercicio' AND column_name = ?",
                    String.class, ESQUEMA, col)).isEqualTo("YES");
        }
        assertThat(jdbc.queryForObject("SELECT rm_base_id FROM " + ESQUEMA + ".ejercicio WHERE id = ?",
                Integer.class, arranque)).isNull();
        assertThat(jdbc.queryForObject("SELECT rm_estimado_de_id FROM " + ESQUEMA + ".ejercicio WHERE id = ?",
                Integer.class, arranque)).isNull();
        assertThat(jdbc.queryForObject("SELECT rm_estimado_porcentaje FROM " + ESQUEMA + ".ejercicio WHERE id = ?",
                Double.class, arranque)).isNull();

        assertThat(jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE schemaname = ? AND tablename = 'ejercicio'",
                String.class, ESQUEMA))
                .contains("idx_ejercicio_rm_base_id", "idx_ejercicio_rm_estimado_de_id");

        assertThatCode(() -> {
            insertar("INSERT INTO %s.ejercicio (nombre, tipo, rm_base_id) "
                    + "VALUES ('Tirón de arranque', 'P', " + arranque + ")");
            insertar("INSERT INTO %s.ejercicio (nombre, tipo, rm_estimado_de_id, rm_estimado_porcentaje) "
                    + "VALUES ('Sentadilla frontal', 'P', " + sentadilla + ", 80.0)");
            insertar("INSERT INTO %s.ejercicio (nombre, tipo, rm_estimado_de_id, rm_estimado_porcentaje) "
                    + "VALUES ('Variante límite', 'P', " + sentadilla + ", 200.0)");
        }).doesNotThrowAnyException();

        // Auto-referencias
        assertThatThrownBy(() -> jdbc.update("UPDATE " + ESQUEMA + ".ejercicio SET rm_base_id = id WHERE id = ?",
                arranque))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_ejercicio_rm_base_no_propio");

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE " + ESQUEMA + ".ejercicio SET rm_estimado_de_id = id, rm_estimado_porcentaje = 80 WHERE id = ?",
                arranque))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_ejercicio_rm_estimado_no_propio");

        // Par incompleto
        assertThatThrownBy(() -> insertar("INSERT INTO %s.ejercicio (nombre, tipo, rm_estimado_de_id) "
                + "VALUES ('Sin pct', 'P', " + sentadilla + ")"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_ejercicio_rm_estimado_par");

        assertThatThrownBy(() -> insertar("INSERT INTO %s.ejercicio (nombre, tipo, rm_estimado_porcentaje) "
                + "VALUES ('Sin ej', 'P', 80)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_ejercicio_rm_estimado_par");

        // Porcentaje fuera de (0, 200]
        for (String pct : new String[] { "0", "-5", "200.5" }) {
            assertThatThrownBy(() -> insertar("INSERT INTO %s.ejercicio (nombre, tipo, rm_estimado_de_id, "
                    + "rm_estimado_porcentaje) VALUES ('Rango " + pct + "', 'P', " + sentadilla + ", " + pct + ")"))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("ck_ejercicio_rm_estimado_porcentaje");
        }

        // FK a ejercicio inexistente
        assertThatThrownBy(() -> insertar("INSERT INTO %s.ejercicio (nombre, tipo, rm_base_id) "
                + "VALUES ('FK rota', 'P', 999999)"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
