package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;

/**
 * V22 sobre una base hasta V21 con ejercicios iniciales como los dejaba la
 * carga rota: quedan con su nombre, tipo y video correctos, el mismo id y las
 * referencias del plan y del RM intactas; una fila rota que alguien ya editó
 * no se toca (T68).
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionCorregirEjerciciosInicialesTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t68_ejercicios_iniciales";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    private int banco;
    private int rotacion;
    private int editado;
    private int enElPlan;
    private int rm;

    @BeforeEach
    void cargarDatosRotos() {
        borrarEsquema();
        migrar("21");
        // Coma dentro del nombre: el tipo y el video eran pedazos del nombre.
        banco = insertar("INSERT INTO %s.ejercicio (nombre, tipo, video, activo) "
                + "VALUES ('\"BANCO PLANO CON COLCHON', 'BODOQUE', 'ROLO EN EL PECHO\"', true)");
        // "" dentro del nombre: quedaban las comillas sobrantes.
        rotacion = insertar("INSERT INTO %s.ejercicio (nombre, tipo, activo) "
                + "VALUES ('\"ROTACION EXTERNA \"\"W\"\" CON SOGA\"', 'WU', true)");
        // Rota, pero alguien ya le corrigió el tipo a mano.
        editado = insertar("INSERT INTO %s.ejercicio (nombre, tipo, activo) "
                + "VALUES ('\"ACT ESCAPULAR PARED', 'WU', true)");

        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");
        int plan = insertar("INSERT INTO %s.plan_asignado (jugador_id, nombre, fecha_inicio, activo, asignado_en) "
                + "VALUES (" + jugador + ", 'P', '2026-12-07', true, now())");
        int semana = insertar("INSERT INTO %s.plan_asignado_semana (plan_id, numero) VALUES (" + plan + ", 1)");
        int dia = insertar("INSERT INTO %s.plan_asignado_dia (semana_id, numero, fecha_original, fecha_actual) "
                + "VALUES (" + semana + ", 1, '2026-12-07', '2026-12-07')");
        enElPlan = insertar("INSERT INTO %s.plan_asignado_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + dia + ", " + banco + ", 1)");
        rm = insertar("INSERT INTO %s.registrorm (ejercicio_id, jugador_id, peso, fecha) "
                + "VALUES (" + banco + ", " + jugador + ", 100, '2026-11-27')");

        migrar("22");
    }

    @AfterEach
    void borrarEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
    }

    @Test
    void corrigeNombreTipoYVideoConElMismoId() {
        assertThat(ejercicio(banco)).containsEntry("nombre", "BANCO PLANO CON COLCHON, BODOQUE, ROLO EN EL PECHO")
                .containsEntry("tipo", "P")
                .containsEntry("video", null);
        assertThat(ejercicio(rotacion)).containsEntry("nombre", "ROTACION EXTERNA \"W\" CON SOGA")
                .containsEntry("tipo", "WU");
    }

    @Test
    void elPlanYElRmSiguenApuntandoAlMismoEjercicio() {
        assertThat(jdbc.queryForObject("SELECT ejercicio_id FROM " + ESQUEMA
                + ".plan_asignado_ejercicio WHERE id = " + enElPlan, Integer.class)).isEqualTo(banco);
        assertThat(jdbc.queryForObject("SELECT ejercicio_id FROM " + ESQUEMA
                + ".registrorm WHERE id = " + rm, Integer.class)).isEqualTo(banco);
    }

    @Test
    void noTocaUnaFilaRotaQueAlguienYaEdito() {
        assertThat(ejercicio(editado)).containsEntry("nombre", "\"ACT ESCAPULAR PARED")
                .containsEntry("tipo", "WU");
    }

    private Map<String, Object> ejercicio(int id) {
        return jdbc.queryForMap("SELECT nombre, tipo, video FROM " + ESQUEMA + ".ejercicio WHERE id = " + id);
    }

    private void migrar(String version) {
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(ESQUEMA)
                .target(version)
                .load()
                .migrate();
    }

    private int insertar(String sql) {
        return jdbc.queryForObject(sql.formatted(ESQUEMA) + " RETURNING id", Integer.class);
    }
}
