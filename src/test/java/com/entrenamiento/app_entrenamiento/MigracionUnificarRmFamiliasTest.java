package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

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
 * V34 (decisión 155): borra los 5 duplicados literales y 10 renglones basura
 * iniciales sin uso, asigna rm_base_id a las variantes (incluidas las que
 * quedan por estar en uso) y configura los 3 RM estimados por defecto, sin
 * pisar personalizaciones previas.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class MigracionUnificarRmFamiliasTest {

    private static final String ESQUEMA = "v34_unificar_rm_familias";

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    private int arranque;
    private int envion;
    private int cargada;
    private int dosTiempos;
    private int fuerzaImpulso;
    private int fuerzaEstricta;
    private int sentadilla;
    private int sentadillaDelante;
    private int pesoMuerto;
    private int bancoPlano;
    private int personalizado;

    @BeforeEach
    void preparar() {
        borrarEsquema();
        migrar("33");
        int entrenador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo) "
                + "VALUES ('E', 'e@test', 'ENTRENADOR', true)");
        int jugador = insertar("INSERT INTO %s.usuario (nombre, email, rol, activo, entrenador_id) "
                + "VALUES ('J', 'j@test', 'JUGADOR', true, " + entrenador + ")");

        arranque = ejercicio("ARRANQUE", true, null);
        envion = ejercicio("ENVION", true, null);
        cargada = ejercicio("CARGADA", true, null);
        dosTiempos = ejercicio("2T", true, null);
        fuerzaImpulso = ejercicio("FUERZA C/IMPULSO", true, null);
        fuerzaEstricta = ejercicio("FUERZA ESTRICTA", true, null);
        sentadilla = ejercicio("SENTADILLA", true, null);
        sentadillaDelante = ejercicio("SENTADILLA X DELANTE", true, null);
        pesoMuerto = ejercicio("PESO MUERTO", true, null);
        bancoPlano = ejercicio("BANCO PLANO", true, null);
        personalizado = ejercicio("EJERCICIO PROPIO", true, entrenador);

        // Variantes limpias de distintas familias.
        ejercicio("ARRANQUE COLGADO", true, null);
        ejercicio("CARGADA + FZA C/IMPUSLO", true, null);
        ejercicio("SENTADILLA ZOMBIE", true, null);
        ejercicio("DESPEGUE SUMO", true, null);
        ejercicio("BANCO PLANO CON COLCHON, BODOQUE, ROLO EN EL PECHO", true, null);

        // Variante con rm_base_id previo: no debe pisarse.
        insertar("INSERT INTO %s.ejercicio (nombre, tipo, activo, creado_por_id, rm_base_id) "
                + "VALUES ('FZA POS ESTOCADA', 'P', true, NULL, " + personalizado + ")");

        // Exclusiones y ambiguos: quedan sin rm_base_id.
        ejercicio("SENTADILLA DE ARRANQUE + FZA TRAS NUCA", true, null);
        ejercicio("ARRANQUE 1 BRAZO C/MANCUERNA (ALTERNADO)", true, null);
        ejercicio("TIRONES CAB ALTOS", true, null);

        // Duplicados y basura iniciales sin uso: se borran.
        ejercicio("ARRANQUE DE FUERZA + SENTADILLA DE ARRANQUE", true, null);
        ejercicio("SENTADILLA X DEL", true, null);
        ejercicio("ARRANQUE DE FZA + SENTADILLA", true, null);
        ejercicio("ENVION:60%/3", true, null);
        ejercicio("SI SOBRA TIEMPO BICEPS CON POLEA", true, null);

        // Duplicado creado por un entrenador: se conserva.
        ejercicio("PRES TRAS NUCA TOMA DE ARRANQUE", true, entrenador);

        // Duplicado con reemplazo desactivado: se conserva sin borrar.
        ejercicio("CARGADA CAB BAJOS POT", false, null);
        ejercicio("CARGADA POT CAB BAJOS", true, null);

        // Duplicado/basura en uso en registrorm, plantilla_ejercicio y vocabulario_entrenador:
        // se conservan y reciben rm_base_id.
        int tironBasura = ejercicio("TIRON DE ARR :100%/3", true, null);
        insertar("INSERT INTO %s.registrorm (ejercicio_id, jugador_id, peso, fecha) "
                + "VALUES (" + tironBasura + ", " + jugador + ", 90, '2026-12-01')");

        int salidaDup = ejercicio("SALIDA DE ENVION + TIRON", true, null);
        int plantilla = insertar("INSERT INTO %s.plantilla (entrenador_id, nombre, creada_en) "
                + "VALUES (" + entrenador + ", 'P1', now())");
        int semana = insertar("INSERT INTO %s.plantilla_semana (plantilla_id, numero) VALUES (" + plantilla + ", 1)");
        int dia = insertar("INSERT INTO %s.plantilla_dia (semana_id, numero) VALUES (" + semana + ", 1)");
        insertar("INSERT INTO %s.plantilla_ejercicio (dia_id, ejercicio_id, orden) VALUES (" + dia + ", " + salidaDup + ", 1)");

        int sentadillaBasura = ejercicio("SENTADILLA 4/3/3/2/2 (REGULA EL PESO SEGUN TE DUELA LA RODILLA)", true, null);
        insertar("INSERT INTO %s.vocabulario_entrenador (entrenador_id, texto, ejercicio_id, confirmaciones, actualizado_en) "
                + "VALUES (" + entrenador + ", 'sent', " + sentadillaBasura + ", 2, now())");

        // CARGADA ya tiene estimado previo: no se pisa. 2T y SENTADILLA X DELANTE sí se completan.
        jdbc.update("UPDATE " + ESQUEMA + ".ejercicio SET rm_estimado_de_id = ?, rm_estimado_porcentaje = 90.0 WHERE id = ?",
                personalizado, cargada);

        migrar("34");
    }

    @AfterEach
    void borrarEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
    }

    @Test
    void borraDuplicadosYBasuraInicialesSinUso() {
        assertThat(nombres()).doesNotContain(
                "SENTADILLA X DEL",
                "ARRANQUE DE FZA + SENTADILLA",
                "ENVION:60%/3",
                "SI SOBRA TIEMPO BICEPS CON POLEA");
    }

    @Test
    void conservaDuplicadosCreadosPorEntrenadorOConReemplazoDesactivado() {
        assertThat(nombres()).contains("PRES TRAS NUCA TOMA DE ARRANQUE", "CARGADA POT CAB BAJOS");
    }

    @Test
    void conservaDuplicadosYBasuraEnUsoYLesAsignaRmBase() {
        assertThat(nombres()).contains(
                "TIRON DE ARR :100%/3",
                "SALIDA DE ENVION + TIRON",
                "SENTADILLA 4/3/3/2/2 (REGULA EL PESO SEGUN TE DUELA LA RODILLA)");
        assertThat(rmBaseId("TIRON DE ARR :100%/3")).isEqualTo(arranque);
        assertThat(rmBaseId("SALIDA DE ENVION + TIRON")).isEqualTo(envion);
        assertThat(rmBaseId("SENTADILLA 4/3/3/2/2 (REGULA EL PESO SEGUN TE DUELA LA RODILLA)"))
                .isEqualTo(sentadilla);
    }

    @Test
    void asignaRmBaseEnVariantesSinPisarPersonalizacionesNiTocarExclusiones() {
        assertThat(rmBaseId("ARRANQUE COLGADO")).isEqualTo(arranque);
        assertThat(rmBaseId("CARGADA + FZA C/IMPUSLO")).isEqualTo(fuerzaImpulso);
        assertThat(rmBaseId("SENTADILLA ZOMBIE")).isEqualTo(sentadillaDelante);
        assertThat(rmBaseId("DESPEGUE SUMO")).isEqualTo(pesoMuerto);
        assertThat(rmBaseId("BANCO PLANO CON COLCHON, BODOQUE, ROLO EN EL PECHO")).isEqualTo(bancoPlano);

        // No pisa personalización previa.
        assertThat(rmBaseId("FZA POS ESTOCADA")).isEqualTo(personalizado);

        // Exclusiones y ambiguos siguen en null.
        assertThat(rmBaseId("SENTADILLA DE ARRANQUE + FZA TRAS NUCA")).isNull();
        assertThat(rmBaseId("ARRANQUE 1 BRAZO C/MANCUERNA (ALTERNADO)")).isNull();
        assertThat(rmBaseId("TIRONES CAB ALTOS")).isNull();
    }

    @Test
    void asignaRmEstimadosSinPisarConfiguracionPrevia() {
        assertThat(rmEstimadoDeId(dosTiempos)).isEqualTo(envion);
        assertThat(rmEstimadoPorcentaje(dosTiempos)).isEqualTo(100.0);

        assertThat(rmEstimadoDeId(sentadillaDelante)).isEqualTo(sentadilla);
        assertThat(rmEstimadoPorcentaje(sentadillaDelante)).isEqualTo(85.0);

        // CARGADA conservó su estimado previo.
        assertThat(rmEstimadoDeId(cargada)).isEqualTo(personalizado);
        assertThat(rmEstimadoPorcentaje(cargada)).isEqualTo(90.0);
    }

    private List<String> nombres() {
        return jdbc.queryForList("SELECT nombre FROM " + ESQUEMA + ".ejercicio", String.class);
    }

    private Integer rmBaseId(String nombre) {
        return jdbc.queryForObject("SELECT rm_base_id FROM " + ESQUEMA + ".ejercicio WHERE nombre = ?",
                Integer.class, nombre);
    }

    private Integer rmEstimadoDeId(int id) {
        return jdbc.queryForObject("SELECT rm_estimado_de_id FROM " + ESQUEMA + ".ejercicio WHERE id = ?",
                Integer.class, id);
    }

    private Double rmEstimadoPorcentaje(int id) {
        return jdbc.queryForObject("SELECT rm_estimado_porcentaje FROM " + ESQUEMA + ".ejercicio WHERE id = ?",
                Double.class, id);
    }

    private int ejercicio(String nombre, boolean activo, Integer creadoPor) {
        return jdbc.queryForObject(
                "INSERT INTO " + ESQUEMA + ".ejercicio (nombre, tipo, activo, creado_por_id) "
                        + "VALUES (?, 'P', ?, ?) RETURNING id",
                Integer.class, nombre, activo, creadoPor);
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
