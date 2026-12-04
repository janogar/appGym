package com.entrenamiento.app_entrenamiento;

import org.springframework.context.annotation.Import;
import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.entrenamiento.app_entrenamiento.init.DatosIniciales;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;

/**
 * Sin ADMIN_EMAIL ni ADMIN_PASSWORD, el arranque no crea usuarios: ni fijos ni ADMIN.
 * Los ejercicios iniciales se leen bien del CSV: sin comillas sobrantes y con su tipo (T68).
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class DatosInicialesTest {

    @Autowired UsuarioRepository usuarios;
    @Autowired EjercicioRepository ejercicios;
    @Autowired JdbcTemplate jdbc;

    @Test
    void arranqueSinVariablesNoCreaUsuariosFijosNiAdmin() {
        assertThat(usuarios.findByEmail("entrenador@local")).isEmpty();
        assertThat(usuarios.findByEmail("jugador@local")).isEmpty();
        assertThat(usuarios.existsByRol(Rol.ADMIN)).isFalse();
    }

    // Las comillas del nombre (segundos, "T", "W") quedan; las del CSV no.
    @Test
    void elCsvDa416EjerciciosSinComillasSobrantesYConTipoValido() throws IOException {
        List<Ejercicio> delCsv = delCsv();

        assertThat(delCsv).hasSize(416);
        assertThat(delCsv).extracting(Ejercicio::getNombre)
                .noneMatch(nombre -> nombre.startsWith("\"") || nombre.contains("\"\""))
                .doesNotContain(
                        "SENTADILLA X DEL",
                        "ARRANQUE DE FZA + SENTADILLA",
                        "CARGADA POT CAB BAJOS",
                        "SALIDA DE ENVION + TIRON",
                        "PRES TRAS NUCA TOMA DE ARRANQUE",
                        "ENVION:60%/3",
                        "SI SOBRA TIEMPO BICEPS CON POLEA");
        assertThat(delCsv).extracting(Ejercicio::getTipo).allMatch(List.of("WU", "P", "PLIO")::contains);
        assertThat(delCsv).filteredOn(e -> e.getNombre().equals("SILLON DE CUADRICEPS 10\"X4 POR PIERNA"))
                .singleElement().extracting(Ejercicio::getTipo).isEqualTo("P");
        assertThat(delCsv).filteredOn(e -> e.getRmBase() != null).hasSize(66);
        assertThat(delCsv).filteredOn(e -> e.getRmEstimadoDe() != null).hasSize(3);
    }

    @Test
    void laBaseTieneCadaEjercicioDelCsvConSuTipoRmBaseYEstimado() throws IOException {
        List<String> enLaBase = jdbc.queryForList(
                "SELECT nombre || '|' || tipo FROM ejercicio WHERE creado_por_id IS NULL", String.class);

        assertThat(enLaBase).containsAll(delCsv().stream().map(e -> e.getNombre() + "|" + e.getTipo()).toList());
        assertThat(enLaBase).noneMatch(fila -> fila.startsWith("\"") || fila.contains("\"\""));

        assertThat(rmBaseNombre("ARRANQUE C/PAUSA 2\" EN LA RODILLA")).isEqualTo("ARRANQUE");
        assertThat(rmBaseNombre("CARGADA + FZA C/IMPUSLO")).isEqualTo("FUERZA C/IMPULSO");
        assertThat(rmBaseNombre("BANCO PLANO CON COLCHON, BODOQUE, ROLO EN EL PECHO")).isEqualTo("BANCO PLANO");
        assertThat(rmBaseNombre("DESPEGUE SUMO")).isEqualTo("PESO MUERTO");
        assertThat(rmBaseNombre("SENTADILLA ZOMBIE")).isEqualTo("SENTADILLA X DELANTE");
        assertThat(rmBaseNombre("SENTADILLA DE ARRANQUE + FZA TRAS NUCA")).isNull();
        assertThat(rmBaseNombre("ARRANQUE 1 BRAZO C/MANCUERNA (ALTERNADO)")).isNull();
        assertThat(rmBaseNombre("TIRONES CAB ALTOS")).isNull();

        assertThat(rmEstimado("CARGADA")).isEqualTo("ENVION|100");
        assertThat(rmEstimado("2T")).isEqualTo("ENVION|100");
        assertThat(rmEstimado("SENTADILLA X DELANTE")).isEqualTo("SENTADILLA|85");
    }

    private String rmBaseNombre(String nombre) {
        return jdbc.queryForObject(
                "SELECT b.nombre FROM ejercicio e LEFT JOIN ejercicio b ON b.id = e.rm_base_id WHERE e.nombre = ?",
                String.class, nombre);
    }

    private String rmEstimado(String nombre) {
        return jdbc.queryForObject(
                "SELECT b.nombre || '|' || e.rm_estimado_porcentaje "
                        + "FROM ejercicio e JOIN ejercicio b ON b.id = e.rm_estimado_de_id WHERE e.nombre = ?",
                String.class, nombre);
    }

    @Test
    void elFiltroPorTipoEncuentraLosQueTenianComasEnElNombre() {
        List<Ejercicio> activos = ejercicios.findByActivoTrue();

        assertThat(activos).filteredOn(e -> e.getTipo().equals("P")).extracting(Ejercicio::getNombre)
                .contains("BANCO PLANO CON COLCHON, BODOQUE, ROLO EN EL PECHO");
        assertThat(activos).filteredOn(e -> e.getTipo().equals("WU")).extracting(Ejercicio::getNombre)
                .contains("ACT ESCAPULAR PARED, PARADO", "ROTACION EXTERNA \"W\" CON SOGA");
    }

    private static List<Ejercicio> delCsv() throws IOException {
        try (Reader csv = new InputStreamReader(
                DatosInicialesTest.class.getClassLoader().getResourceAsStream("ejercicios.csv"),
                StandardCharsets.UTF_8)) {
            return DatosIniciales.leer(csv);
        }
    }
}
