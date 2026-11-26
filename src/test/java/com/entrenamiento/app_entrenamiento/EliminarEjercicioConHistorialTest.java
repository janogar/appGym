package com.entrenamiento.app_entrenamiento;

import org.springframework.context.annotation.Import;
import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.ResultadoSerie;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.service.EntrenamientoService;
import com.entrenamiento.app_entrenamiento.service.ResultadoSerieService;

/** H-05: ¿se puede seguir leyendo el historial tras quitar un ejercicio del plan? */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class EliminarEjercicioConHistorialTest {

    @Autowired EntrenamientoService entrenamientoService;
    @Autowired ResultadoSerieService resultadoSerieService;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;

    @Test
    void historialSigueLegibleTrasEliminarEjercicioDelPlan() {
        Usuario alumno = usuarios.save(new Usuario("h05", "h05@test", "x", Rol.JUGADOR, true));
        Ejercicio ej = new Ejercicio("H05-ejercicio", "P");
        entrenamientoService.guardarEjercicio(ej);

        entrenamientoService.crearEntrenamientosParaJugador(alumno);
        entrenamientoService.agregarEjercicioAlDia(alumno, 1, ej.getId());
        int eeId = entrenamientoService.obtenerEntrenamiento(alumno, 1)
                .getEjercicios().get(0).getId();

        entrenamientoService.guardarResultadoSerie(alumno, eeId, 1, 1, 1, 50, 5, 0, 0, null);
        assertThat(resultadoSerieService.obtenerTodas(alumno)).hasSize(1);

        entrenamientoService.eliminarEjercicioDelDia(alumno, 1, eeId);

        assertThat(entrenamientoService.obtenerEntrenamiento(alumno, 1).getEjercicios()).isEmpty();

        List<ResultadoSerie> historial = resultadoSerieService.obtenerTodas(alumno);
        assertThat(historial).hasSize(1);
        // La FK (ON DELETE SET NULL) deja el resultado sin referencia al ejercicio del día.
        assertThat(historial.get(0).getEjercicioEntrenamiento()).isNull();
        assertThat(historial.get(0).getEjercicio().getId()).isEqualTo(ej.getId());
        // El resultado conserva su snapshot aunque el ejercicio del plan ya no exista.
        assertThat(historial.get(0).getPeso()).isEqualTo(50.0);
        assertThat(historial.get(0).getRepeticiones()).isEqualTo(5);
    }

    @Test
    void resultadoConEjercicioDelDiaInexistenteSeRechaza() {
        // Insert directo: el servicio ya lo rechaza antes, así que esto prueba la FK de la base.
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO resultado_serie (ejercicio_entrenamiento_id, dia, numero_bloque,
                    numero_serie, peso, repeticiones, repeticiones_parte2, segundos, rm)
                VALUES (-1, 1, 1, 1, 50, 5, 0, 0, 0)
                """))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
