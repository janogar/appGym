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
 * V26 (T85, decisión 127): usuario suma usa_peso_corporal, usa_rpe y usa_clips
 * (boolean NOT NULL DEFAULT false) y crea registro_peso_corporal con FK en
 * cascada hacia usuario y peso > 0.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionFuncionesYPesoCorporalTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t85_funciones_peso";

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
    void v26AgregaBanderasEnFalseYTablaDePesoCorporalConCascadaYCheck() {
        borrarEsquema();
        migrarHasta("25");
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int previo = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J1', 'j1@test', 'JUGADOR', true, " + entrenador + ")");

        migrarHasta("26");

        for (String columna : new String[] { "usa_peso_corporal", "usa_rpe", "usa_clips" }) {
            assertThat(jdbc.queryForObject("SELECT is_nullable FROM information_schema.columns "
                    + "WHERE table_schema = ? AND table_name = 'usuario' AND column_name = ?",
                    String.class, ESQUEMA, columna)).isEqualTo("NO");
            assertThat(jdbc.queryForObject("SELECT data_type FROM information_schema.columns "
                    + "WHERE table_schema = ? AND table_name = 'usuario' AND column_name = ?",
                    String.class, ESQUEMA, columna)).isEqualTo("boolean");
        }

        Map<String, Object> banderasPrevias = jdbc.queryForMap(
                "SELECT usa_peso_corporal, usa_rpe, usa_clips FROM " + ESQUEMA + ".usuario WHERE id = ?", previo);
        assertThat(banderasPrevias).containsEntry("usa_peso_corporal", false)
                .containsEntry("usa_rpe", false)
                .containsEntry("usa_clips", false);

        int nuevo = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J2', 'j2@test', 'JUGADOR', true, " + entrenador + ")");
        Map<String, Object> banderasNuevas = jdbc.queryForMap(
                "SELECT usa_peso_corporal, usa_rpe, usa_clips FROM " + ESQUEMA + ".usuario WHERE id = ?", nuevo);
        assertThat(banderasNuevas).containsEntry("usa_peso_corporal", false)
                .containsEntry("usa_rpe", false)
                .containsEntry("usa_clips", false);

        int pesoId = insertar("INSERT INTO %s.registro_peso_corporal (jugador_id, fecha, peso, creado_en) "
                + "VALUES (" + previo + ", '2026-11-30', 78.5, now())");
        assertThat(jdbc.queryForObject("SELECT peso FROM " + ESQUEMA + ".registro_peso_corporal WHERE id = ?",
                Double.class, pesoId)).isEqualTo(78.5);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO " + ESQUEMA + ".registro_peso_corporal (jugador_id, fecha, peso, creado_en) "
                        + "VALUES (?, '2026-11-30', 0, now())",
                previo)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO " + ESQUEMA + ".registro_peso_corporal (jugador_id, fecha, peso, creado_en) "
                        + "VALUES (?, '2026-11-30', -5, now())",
                previo)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO " + ESQUEMA + ".registro_peso_corporal (jugador_id, fecha, peso, creado_en) "
                        + "VALUES (999999, '2026-11-30', 70, now())"))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbc.update("DELETE FROM " + ESQUEMA + ".usuario WHERE id = ?", previo);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + ".registro_peso_corporal WHERE jugador_id = ?",
                Integer.class, previo)).isZero();
    }
}
