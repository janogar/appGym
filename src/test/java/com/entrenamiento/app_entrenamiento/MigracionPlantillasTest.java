package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;

/** V9 sobre una base vacía: las restricciones de las tablas de plantillas. */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionPlantillasTest {

    // Esquema aparte para no tocar el que usa el resto de los tests.
    private static final String ESQUEMA = "t25_plantillas";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    private int ejercicioDia;
    private int ejercicio;
    private int semana;

    @BeforeEach
    void migrar() {
        borrarEsquema();
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(ESQUEMA)
                .load()
                .migrate();
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        ejercicio = insertar("INSERT INTO %s.ejercicio (nombre, tipo) VALUES ('Sentadilla', 'P')");
        int plantilla = insertar("INSERT INTO %s.plantilla (entrenador_id, nombre, creada_en) "
                + "VALUES (" + entrenador + ", 'P', now())");
        semana = insertar("INSERT INTO %s.plantilla_semana (plantilla_id, numero) VALUES (" + plantilla + ", 1)");
        int dia = insertar("INSERT INTO %s.plantilla_dia (semana_id, numero) VALUES (" + semana + ", 1)");
        ejercicioDia = insertar("INSERT INTO %s.plantilla_ejercicio (dia_id, ejercicio_id, orden) "
                + "VALUES (" + dia + ", " + ejercicio + ", 1)");
    }

    @AfterEach
    void borrarEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
    }

    @Test
    void aceptaUnaSerieDeCadaTipoDeCarga() {
        assertThatCode(() -> {
            serie(1, "'PORCENTAJE_RM'", "8", "NULL", "NULL", "75", "NULL", String.valueOf(ejercicio));
            serie(2, "'KILOS_FIJOS'", "5", "3", "NULL", "NULL", "40", "NULL");
            serie(3, "'SIN_CARGA'", "NULL", "NULL", "30", "NULL", "NULL", "NULL");
        }).doesNotThrowAnyException();
    }

    @Test
    void rechazaUnDiaFueraDe1a7() {
        assertThatThrownBy(() -> insertar("INSERT INTO %s.plantilla_dia (semana_id, numero) VALUES (" + semana + ", 8)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_plantilla_dia_numero");
        assertThatThrownBy(() -> insertar("INSERT INTO %s.plantilla_dia (semana_id, numero) VALUES (" + semana + ", 0)"))
                .hasMessageContaining("ck_plantilla_dia_numero");
    }

    @Test
    void rechazaUnDiaRepetidoEnLaSemana() {
        assertThatThrownBy(() -> insertar("INSERT INTO %s.plantilla_dia (semana_id, numero) VALUES (" + semana + ", 1)"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_plantilla_dia_numero");
    }

    @Test
    void rechazaUnaSerieEnPorcentajeSinPorcentajeOSinBase() {
        assertThatThrownBy(() -> serie(1, "'PORCENTAJE_RM'", "8", "NULL", "NULL", "NULL", "NULL",
                String.valueOf(ejercicio)))
                .hasMessageContaining("ck_plantilla_serie_carga");
        assertThatThrownBy(() -> serie(1, "'PORCENTAJE_RM'", "8", "NULL", "NULL", "75", "NULL", "NULL"))
                .hasMessageContaining("ck_plantilla_serie_carga");
    }

    @Test
    void rechazaKilosFijosSinKilosYSinCargaConKilos() {
        assertThatThrownBy(() -> serie(1, "'KILOS_FIJOS'", "8", "NULL", "NULL", "NULL", "NULL", "NULL"))
                .hasMessageContaining("ck_plantilla_serie_carga");
        assertThatThrownBy(() -> serie(1, "'SIN_CARGA'", "8", "NULL", "NULL", "NULL", "40", "NULL"))
                .hasMessageContaining("ck_plantilla_serie_carga");
    }

    // Lo rechazan ck_plantilla_serie_tipo_carga y ck_plantilla_serie_carga;
    // PostgreSQL no garantiza cuál se evalúa primero.
    @Test
    void rechazaUnTipoDeCargaDesconocido() {
        assertThatThrownBy(() -> serie(1, "'OTRO'", "8", "NULL", "NULL", "NULL", "NULL", "NULL"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("check constraint");
    }

    @Test
    void cadaSerieLlevaRepeticionesOSegundosUnoSolo() {
        assertThatThrownBy(() -> serie(1, "'SIN_CARGA'", "NULL", "NULL", "NULL", "NULL", "NULL", "NULL"))
                .hasMessageContaining("ck_plantilla_serie_volumen");
        assertThatThrownBy(() -> serie(1, "'SIN_CARGA'", "8", "NULL", "30", "NULL", "NULL", "NULL"))
                .hasMessageContaining("ck_plantilla_serie_volumen");
        assertThatThrownBy(() -> serie(1, "'SIN_CARGA'", "NULL", "3", "30", "NULL", "NULL", "NULL"))
                .hasMessageContaining("ck_plantilla_serie_parte2");
    }

    private void serie(int orden, String tipo, String repeticiones, String parte2, String segundos,
            String porcentaje, String kilos, String base) {
        jdbc.update(("INSERT INTO %s.plantilla_serie (ejercicio_dia_id, orden, tipo_carga, repeticiones, "
                + "repeticiones_parte2, segundos, porcentaje_rm, kilos, ejercicio_base_id) VALUES ("
                + ejercicioDia + ", " + orden + ", " + tipo + ", " + repeticiones + ", " + parte2 + ", "
                + segundos + ", " + porcentaje + ", " + kilos + ", " + base + ")").formatted(ESQUEMA));
    }

    private int insertar(String sql) {
        return jdbc.queryForObject(sql.formatted(ESQUEMA) + " RETURNING id", Integer.class);
    }
}
