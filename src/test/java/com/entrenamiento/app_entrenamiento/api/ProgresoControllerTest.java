package com.entrenamiento.app_entrenamiento.api;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.ResultadoSerie;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.ResultadoSerieRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;

import jakarta.persistence.EntityManager;

// Progreso del jugador: resumen del día, historial, estadísticas e historial
// por ejercicio. Lectura del jugador o su entrenador (decisión 41). Incluye
// los escenarios de controller/HistorialEjercicioSeguridadTest.
class ProgresoControllerTest extends ApiTest {

    @Autowired
    private ResultadoSerieRepository resultados;

    @Autowired
    private EntityManager entityManager;

    // Entrenador A con sus jugadores a1 y a2; entrenador B con su jugador b1.
    private Usuario entrenadorA;
    private Usuario entrenadorB;
    private Usuario a1;
    private Usuario a2;
    private Usuario b1;
    private Ejercicio x;

    @BeforeEach
    void preparar() {
        entrenadorA = datos.entrenador();
        entrenadorB = datos.entrenador();
        a1 = datos.jugadorDe(entrenadorA);
        a2 = datos.jugadorDe(entrenadorA);
        b1 = datos.jugadorDe(entrenadorB);
        x = datos.ejercicio("P");

        serie(a1, 80, 5);
        serie(a2, 90, 4);
        serie(b1, 120, 3);
    }

    // Resultado guardado directo, sin ejercicio del día (como en HistorialEjercicioSeguridadTest).
    private void serie(Usuario jugador, double peso, int repeticiones) {
        ResultadoSerie resultado = new ResultadoSerie(
                x, 1, LocalDate.of(2026, 1, 13), 1, 1, peso, repeticiones, 0, 0);
        resultado.setJugador(jugador);
        resultados.save(resultado);
    }

    private static String base(Usuario jugador) {
        return base(jugador.getId());
    }

    private static String base(int jugadorId) {
        return "/api/jugadores/" + jugadorId;
    }

    private String historialDeX(Usuario jugador) {
        return base(jugador) + "/ejercicios/" + x.getId() + "/historial";
    }

    // Las 4 rutas de lectura de un jugador.
    private List<String> rutas(int jugadorId) {
        return List.of(
                base(jugadorId) + "/dias/1/resumen",
                base(jugadorId) + "/resultados",
                base(jugadorId) + "/estadisticas",
                base(jugadorId) + "/ejercicios/" + x.getId() + "/historial");
    }

    // ---------- Acceso a los 4 endpoints ----------

    @Test
    void elJugadorYSuEntrenadorLeenLos4Endpoints() throws Exception {
        datos.diaConEjercicios(a1, 1, x);

        for (Usuario lector : List.of(a1, entrenadorA)) {
            for (String ruta : rutas(a1.getId())) {
                mvc.perform(get(ruta).with(conCredenciales(lector)))
                        .andExpect(status().isOk());
            }
        }
    }

    @Test
    void unEntrenadorAjenoYOtroJugadorReciben403() throws Exception {
        datos.diaConEjercicios(a1, 1, x);

        for (Usuario lector : List.of(entrenadorB, a2, b1)) {
            for (String ruta : rutas(a1.getId())) {
                mvc.perform(get(ruta).with(conCredenciales(lector)))
                        .andExpect(status().isForbidden());
            }
        }
    }

    @Test
    void unJugadorInexistenteDa404() throws Exception {
        for (String ruta : rutas(Integer.MAX_VALUE)) {
            mvc.perform(get(ruta).with(conCredenciales(entrenadorA)))
                    .andExpect(status().isNotFound());
        }
    }

    @Test
    void unEjercicioInexistenteDa404() throws Exception {
        mvc.perform(get(base(a1) + "/ejercicios/" + Integer.MAX_VALUE + "/historial").with(conCredenciales(a1)))
                .andExpect(status().isNotFound());
    }

    @Test
    void unDiaInexistenteDa404() throws Exception {
        mvc.perform(get(base(a1) + "/dias/9/resumen").with(conCredenciales(a1)))
                .andExpect(status().isNotFound());
    }

    @Test
    void sinCredencialesDa401() throws Exception {
        for (String ruta : rutas(a1.getId())) {
            mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        }
    }

    // ---------- Escenarios de HistorialEjercicioSeguridadTest ----------

    @Test
    void elEntrenadorVeElHistorialDeSuJugador() throws Exception {
        mvc.perform(get(historialDeX(a1)).with(conCredenciales(entrenadorA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ejercicioId").value(x.getId()))
                .andExpect(jsonPath("$.ejercicioNombre").value(x.getNombre()))
                .andExpect(jsonPath("$.cantidadSeries").value(1))
                .andExpect(jsonPath("$.pesoMaximo").value(80.0))
                .andExpect(jsonPath("$.volumenTotal").value(400.0))
                .andExpect(jsonPath("$.resultados", hasSize(1)));
    }

    @Test
    void elEntrenadorNoMezclaASusJugadores() throws Exception {
        mvc.perform(get(historialDeX(a2)).with(conCredenciales(entrenadorA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidadSeries").value(1))
                .andExpect(jsonPath("$.pesoMaximo").value(90.0))
                .andExpect(jsonPath("$.volumenTotal").value(360.0));
    }

    @Test
    void elEntrenadorNoVeAlJugadorDeOtroEntrenador() throws Exception {
        mvc.perform(get(historialDeX(b1)).with(conCredenciales(entrenadorA)))
                .andExpect(status().isForbidden());
        mvc.perform(get(base(b1) + "/estadisticas").with(conCredenciales(entrenadorA)))
                .andExpect(status().isForbidden());
        mvc.perform(get(base(b1) + "/resultados").with(conCredenciales(entrenadorA)))
                .andExpect(status().isForbidden());
    }

    @Test
    void elJugadorVeLoSuyoYNoLoDeOtro() throws Exception {
        mvc.perform(get(historialDeX(a1)).with(conCredenciales(a1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidadSeries").value(1))
                .andExpect(jsonPath("$.pesoMaximo").value(80.0))
                .andExpect(jsonPath("$.volumenTotal").value(400.0));
        mvc.perform(get(historialDeX(b1)).with(conCredenciales(a1)))
                .andExpect(status().isForbidden());
    }

    // ---------- Contenido ----------

    @Test
    void lasEstadisticasResumenTodosLosResultados() throws Exception {
        serie(a1, 100, 2);

        mvc.perform(get(base(a1) + "/estadisticas").with(conCredenciales(entrenadorA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidadSeries").value(2))
                .andExpect(jsonPath("$.cantidadEjercicios").value(1))
                .andExpect(jsonPath("$.volumenTotal").value(600.0))
                .andExpect(jsonPath("$.pesoMaximo").value(100.0));
    }

    @Test
    void elResumenCuentaLaSerieRegistrada() throws Exception {
        Entrenamiento dia1 = datos.diaConEjercicios(a1, 1, x);
        int idDelDia = dia1.getEjercicios().get(0).getId();
        configurarDosSeries(a1, idDelDia);
        registrar(a1, idDelDia, 80, 5);

        mvc.perform(get(base(a1) + "/dias/1/resumen").with(conCredenciales(entrenadorA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dia").value(1))
                .andExpect(jsonPath("$.nombre").value(dia1.getNombre()))
                .andExpect(jsonPath("$.fecha").value(LocalDate.now().toString()))
                .andExpect(jsonPath("$.seriesTotales").value(2))
                .andExpect(jsonPath("$.seriesCompletadas").value(1))
                .andExpect(jsonPath("$.seriesPendientes").value(1))
                .andExpect(jsonPath("$.porcentajeCompletado").value(50.0))
                .andExpect(jsonPath("$.ejerciciosRealizados").value(1))
                .andExpect(jsonPath("$.volumenTotal").value(400.0))
                .andExpect(jsonPath("$.pesoMaximo").value(80.0));
    }

    @Test
    void unResultadoDeUnEjercicioQuitadoDelDiaSigueEnElHistorial() throws Exception {
        Entrenamiento dia1 = datos.diaConEjercicios(a1, 1, x);
        int idDelDia = dia1.getEjercicios().get(0).getId();
        configurarDosSeries(a1, idDelDia);
        registrar(a1, idDelDia, 70, 6);
        // El test corre en una sola transacción: se vacía la caché entre requests,
        // como pasaría con requests reales (cada uno en su transacción).
        entityManager.flush();
        entityManager.clear();

        mvc.perform(delete(base(a1) + "/dias/1/ejercicios/" + idDelDia).with(conCredenciales(entrenadorA)))
                .andExpect(status().isNoContent());
        // La FK (ON DELETE SET NULL) actúa en la base: se relee sin la caché.
        entityManager.flush();
        entityManager.clear();

        mvc.perform(get(base(a1) + "/resultados").with(conCredenciales(a1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].ejercicioDelDiaId").value(nullValue()))
                .andExpect(jsonPath("$[0].ejercicioId").value(x.getId()))
                .andExpect(jsonPath("$[0].ejercicioNombre").value(x.getNombre()))
                .andExpect(jsonPath("$[0].fecha").value(LocalDate.now().toString()))
                .andExpect(jsonPath("$[0].peso").value(70.0))
                .andExpect(jsonPath("$[0].repeticiones").value(6));
    }

    // ---------- helpers ----------

    private void configurarDosSeries(Usuario jugador, int idDelDia) throws Exception {
        mvc.perform(put(base(jugador) + "/dias/1/ejercicios/" + idDelDia + "/configuracion")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"bloques\": [{\"modo\": \"REPETICIONES\", \"porcentaje\": 80, "
                        + "\"series\": [{\"repeticiones\": 5}, {\"repeticiones\": 5}]}]}")
                .with(conCredenciales(jugador.getEntrenador())))
                .andExpect(status().isOk());
    }

    private void registrar(Usuario jugador, int idDelDia, double peso, int repeticiones) throws Exception {
        mvc.perform(post(base(jugador) + "/dias/1/resultados")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ejercicioDelDiaId\": " + idDelDia + ", \"bloque\": 1, \"serie\": 1, \"peso\": "
                        + peso + ", \"repeticiones\": " + repeticiones + "}")
                .with(conCredenciales(jugador)))
                .andExpect(status().isCreated());
    }
}
