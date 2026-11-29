package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;

/**
 * V23 (T79, decisión 121): plantilla_ejercicio y plan_asignado_ejercicio suman
 * combinado_con_anterior. Los ejercicios que ya existían quedan en false (solos)
 * y los nuevos nacen en false si no se dice otra cosa.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionBloquesCombinadosTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t79_bloques";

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

    private Boolean combinado(String tabla, int id) {
        return jdbc.queryForObject("SELECT combinado_con_anterior FROM " + ESQUEMA + "." + tabla + " WHERE id = ?",
                Boolean.class, id);
    }

    @Test
    void v23SumaLaColumnaEnFalseALosEjerciciosQueYaExistian() {
        borrarEsquema();
        migrarHasta("22");
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        int ejercicio = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Sentadilla', 'P')");
        int plantilla = insertar("INSERT INTO %s.plantilla (entrenador_id, nombre, creada_en) "
                + "VALUES (" + entrenador + ", 'P', now())");
        int semana = insertar("INSERT INTO %s.plantilla_semana (plantilla_id, numero) VALUES (" + plantilla + ", 1)");
        int dia = insertar("INSERT INTO %s.plantilla_dia (semana_id, numero) VALUES (" + semana + ", 1)");
        int deLaPlantilla = insertar("INSERT INTO %s.plantilla_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + dia + ", " + ejercicio + ", 1)");
        int plan = insertar("INSERT INTO %s.plan_asignado (jugador_id, nombre, fecha_inicio, activo, asignado_en) "
                + "VALUES (" + jugador + ", 'P', '2026-12-07', true, now())");
        int semanaPlan = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) VALUES (" + plan + ", 1)");
        int diaPlan = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semanaPlan + ", 1, '2026-12-07', '2026-12-07')");
        int delPlan = insertar("INSERT INTO %s.plan_asignado_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + diaPlan + ", " + ejercicio + ", 1)");

        migrarHasta("23");

        assertThat(combinado("plantilla_ejercicio", deLaPlantilla)).isFalse();
        assertThat(combinado("plan_asignado_ejercicio", delPlan)).isFalse();

        // Uno nuevo nace en false y se puede unir al anterior.
        int segundo = insertar("INSERT INTO %s.plantilla_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + dia + ", " + ejercicio + ", 2)");
        assertThat(combinado("plantilla_ejercicio", segundo)).isFalse();
        jdbc.update("UPDATE " + ESQUEMA + ".plantilla_ejercicio SET combinado_con_anterior = true WHERE id = ?",
                segundo);
        assertThat(combinado("plantilla_ejercicio", segundo)).isTrue();

        for (String tabla : new String[] { "plantilla_ejercicio", "plan_asignado_ejercicio" }) {
            assertThat(jdbc.queryForObject("SELECT is_nullable FROM information_schema.columns "
                    + "WHERE table_schema = ? AND table_name = ? AND column_name = 'combinado_con_anterior'",
                    String.class, ESQUEMA, tabla)).isEqualTo("NO");
        }
    }
}
