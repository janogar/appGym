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
 * V35 (T139, decisión 158): clip_tecnica guarda ejercicio, fecha y texto de la
 * serie (con relleno desde la serie) y deja de borrarse con ella (SET NULL).
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionClipsV35Test {

    private static final String ESQUEMA = "t139_clips_v35";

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

    private int serie(int ejercicioDia, int orden, String columnas, String valores) {
        return insertar("INSERT INTO %s.plan_asignado_serie (ejercicio_dia_id, orden, " + columnas + ") "
                + "VALUES (" + ejercicioDia + ", " + orden + ", " + valores + ")");
    }

    private int clip(int serie, int jugador, String archivo) {
        return insertar("INSERT INTO %s.clip_tecnica "
                + "(serie_id, jugador_id, archivo, duracion_segundos, tamano_bytes, creado_en) "
                + "VALUES (" + serie + ", " + jugador + ", '" + archivo + "', 12, 1024, now())");
    }

    private Map<String, Object> fila(int clip) {
        return jdbc.queryForMap("SELECT serie_id, ejercicio_id, fecha, serie_texto FROM " + ESQUEMA
                + ".clip_tecnica WHERE id = ?", clip);
    }

    @Test
    void v35RellenaDesdeLaSerieYLosClipsSobrevivenAlPlan() {
        borrarEsquema();
        migrarHasta("34");
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        int ejercicio = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Sentadilla', 'P')");
        int plan = insertar("INSERT INTO %s.plan_asignado (jugador_id, nombre, fecha_inicio, activo, asignado_en) "
                + "VALUES (" + jugador + ", 'P', '2026-12-07', true, now())");
        int semana = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) VALUES (" + plan + ", 1)");
        int dia = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semana + ", 1, '2026-12-07', '2026-12-09')");
        int ejercicioDia = insertar("INSERT INTO %s.plan_asignado_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + dia + ", " + ejercicio + ", 1)");

        int porcentaje = serie(ejercicioDia, 1, "tipo_carga, repeticiones, porcentaje_rm, ejercicio_base_id",
                "'PORCENTAJE_RM', 5, 80, " + ejercicio);
        int kilos = serie(ejercicioDia, 2, "tipo_carga, repeticiones, repeticiones_parte2, kilos",
                "'KILOS_FIJOS', 5, 3, 82.5");
        int tiempo = serie(ejercicioDia, 3, "tipo_carga, segundos", "'SIN_CARGA', 90");
        int alMaximo = serie(ejercicioDia, 4, "tipo_carga, al_maximo, porcentaje_rm, ejercicio_base_id",
                "'PORCENTAJE_RM', true, 75, " + ejercicio);
        int una = serie(ejercicioDia, 5, "tipo_carga, repeticiones", "'SIN_CARGA', 1");

        int clipPorcentaje = clip(porcentaje, jugador, "u-1");
        int clipKilos = clip(kilos, jugador, "u-2");
        int clipTiempo = clip(tiempo, jugador, "u-3");
        int clipAlMaximo = clip(alMaximo, jugador, "u-4");
        int clipUna = clip(una, jugador, "u-5");

        migrarHasta("35");

        assertThat(fila(clipPorcentaje)).containsEntry("serie_texto", "5 reps · 80 %");
        assertThat(fila(clipKilos)).containsEntry("serie_texto", "5+3 reps · 82,5 kg");
        assertThat(fila(clipTiempo)).containsEntry("serie_texto", "1 min 30 s");
        assertThat(fila(clipAlMaximo)).containsEntry("serie_texto", "máx. reps · 75 %");
        assertThat(fila(clipUna)).containsEntry("serie_texto", "1 rep");
        for (int clip : new int[] {clipPorcentaje, clipKilos, clipTiempo, clipAlMaximo, clipUna}) {
            assertThat(fila(clip))
                    .containsEntry("ejercicio_id", ejercicio)
                    .containsEntry("fecha", java.sql.Date.valueOf("2026-12-09"));
        }

        // Borrar la serie deja el clip con serie_id NULL.
        jdbc.update("DELETE FROM " + ESQUEMA + ".plan_asignado_serie WHERE id = ?", porcentaje);
        assertThat(fila(clipPorcentaje)).containsEntry("serie_id", null);

        // Borrar el ejercicio del día (tras sus series) y el día: los clips siguen.
        jdbc.update("DELETE FROM " + ESQUEMA + ".plan_asignado_serie WHERE ejercicio_dia_id = ?", ejercicioDia);
        jdbc.update("DELETE FROM " + ESQUEMA + ".plan_asignado_ejercicio WHERE id = ?", ejercicioDia);
        jdbc.update("DELETE FROM " + ESQUEMA + ".plan_asignado_dia WHERE id = ?", dia);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + ".clip_tecnica", Integer.class))
                .isEqualTo(5);
        assertThat(fila(clipKilos)).containsEntry("serie_id", null).containsEntry("serie_texto", "5+3 reps · 82,5 kg");

        // El jugador sigue borrando en cascada.
        jdbc.update("DELETE FROM " + ESQUEMA + ".plan_asignado_semana WHERE id = ?", semana);
        jdbc.update("DELETE FROM " + ESQUEMA + ".plan_asignado WHERE id = ?", plan);
        jdbc.update("DELETE FROM " + ESQUEMA + ".usuario WHERE id = ?", jugador);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + ESQUEMA + ".clip_tecnica", Integer.class))
                .isZero();
    }

    @Test
    void uniqueDeSerieSigueRechazandoUnSegundoClip() {
        borrarEsquema();
        migrarHasta("34");
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        int ejercicio = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Sentadilla', 'P')");
        int plan = insertar("INSERT INTO %s.plan_asignado (jugador_id, nombre, fecha_inicio, activo, asignado_en) "
                + "VALUES (" + jugador + ", 'P', '2026-12-07', true, now())");
        int semana = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) VALUES (" + plan + ", 1)");
        int dia = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semana + ", 1, '2026-12-07', '2026-12-07')");
        int ejercicioDia = insertar("INSERT INTO %s.plan_asignado_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + dia + ", " + ejercicio + ", 1)");
        int serie = serie(ejercicioDia, 1, "tipo_carga, repeticiones", "'SIN_CARGA', 5");
        migrarHasta("35");

        insertar("INSERT INTO %s.clip_tecnica (serie_id, jugador_id, archivo, duracion_segundos, tamano_bytes, "
                + "creado_en, ejercicio_id, fecha, serie_texto) VALUES (" + serie + ", " + jugador
                + ", 'v-1', 12, 1024, now(), " + ejercicio + ", '2026-12-07', '5 reps')");
        assertThatThrownBy(() -> insertar("INSERT INTO %s.clip_tecnica (serie_id, jugador_id, archivo, "
                + "duracion_segundos, tamano_bytes, creado_en, ejercicio_id, fecha, serie_texto) VALUES ("
                + serie + ", " + jugador + ", 'v-2', 12, 1024, now(), " + ejercicio
                + ", '2026-12-07', '5 reps')"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
