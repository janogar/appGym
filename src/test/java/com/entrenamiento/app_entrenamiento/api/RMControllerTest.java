package com.entrenamiento.app_entrenamiento.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.support.ApiTest;

// RM del jugador: lectura del jugador o su entrenador, carga del propio
// jugador (decisión 41), RM vigente según la decisión 28.
class RMControllerTest extends ApiTest {

    private Usuario entrenador;
    private Usuario jugador;
    private Ejercicio sentadilla;

    @BeforeEach
    void preparar() {
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        sentadilla = datos.ejercicio("P");
    }

    private String ruta(Usuario jugador) {
        return "/api/jugadores/" + jugador.getId() + "/rm";
    }

    private MockHttpServletRequestBuilder cargar(Usuario jugador, String cuerpo) {
        return post(ruta(jugador)).contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private String rm(String peso, LocalDate fecha) {
        return "{\"ejercicioId\": " + sentadilla.getId() + ", \"peso\": " + peso
                + (fecha == null ? "" : ", \"fecha\": \"" + fecha + "\"") + "}";
    }

    // ---------- POST ----------

    @Test
    void elJugadorCargaUnRM() throws Exception {
        LocalDate fecha = LocalDate.now().minusDays(3);

        mvc.perform(cargar(jugador, rm("120.5", fecha)).with(conCredenciales(jugador)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.ejercicioId").value(sentadilla.getId()))
                .andExpect(jsonPath("$.ejercicioNombre").value(sentadilla.getNombre()))
                .andExpect(jsonPath("$.peso").value(120.5))
                .andExpect(jsonPath("$.fecha").value(fecha.toString()));
    }

    @Test
    void sinFechaUsaLaDeHoy() throws Exception {
        mvc.perform(cargar(jugador, rm("100", null)).with(conCredenciales(jugador)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fecha").value(LocalDate.now().toString()));
    }

    @Test
    void pesoMenorOIgualACeroDa400() throws Exception {
        mvc.perform(cargar(jugador, rm("0", null)).with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
        mvc.perform(cargar(jugador, rm("-10", null)).with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
        mvc.perform(cargar(jugador, "{\"ejercicioId\": " + sentadilla.getId() + "}").with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fechaFuturaDa400() throws Exception {
        mvc.perform(cargar(jugador, rm("100", LocalDate.now().plusDays(1))).with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void elEntrenadorNoCargaRMs() throws Exception {
        mvc.perform(cargar(jugador, rm("100", null)).with(conCredenciales(entrenador)))
                .andExpect(status().isForbidden());
    }

    @Test
    void otroJugadorNoCargaRMs() throws Exception {
        Usuario otro = datos.jugadorDe(entrenador);

        mvc.perform(cargar(jugador, rm("100", null)).with(conCredenciales(otro)))
                .andExpect(status().isForbidden());
    }

    @Test
    void ejercicioInexistenteDa404() throws Exception {
        mvc.perform(cargar(jugador, "{\"ejercicioId\": " + Integer.MAX_VALUE + ", \"peso\": 100}")
                .with(conCredenciales(jugador)))
                .andExpect(status().isNotFound());
    }

    // ---------- GET ----------

    @Test
    void elJugadorYSuEntrenadorVenElVigenteYElHistorial() throws Exception {
        LocalDate hace10 = LocalDate.now().minusDays(10);
        mvc.perform(cargar(jugador, rm("100", hace10)).with(conCredenciales(jugador)))
                .andExpect(status().isCreated());
        mvc.perform(cargar(jugador, rm("90", LocalDate.now().minusDays(2))).with(conCredenciales(jugador)))
                .andExpect(status().isCreated());
        mvc.perform(cargar(jugador, rm("80", LocalDate.now().minusDays(30))).with(conCredenciales(jugador)))
                .andExpect(status().isCreated());

        for (Usuario lector : new Usuario[] { jugador, entrenador }) {
            mvc.perform(get(ruta(jugador)).with(conCredenciales(lector)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].ejercicioId").value(sentadilla.getId()))
                    .andExpect(jsonPath("$[0].ejercicioNombre").value(sentadilla.getNombre()))
                    .andExpect(jsonPath("$[0].vigente.peso").value(90.0))
                    .andExpect(jsonPath("$[0].historial.length()").value(3))
                    .andExpect(jsonPath("$[0].historial[0].peso").value(90.0))
                    .andExpect(jsonPath("$[0].historial[1].peso").value(100.0))
                    .andExpect(jsonPath("$[0].historial[2].peso").value(80.0));
        }
    }

    @Test
    void conLaMismaFechaElVigenteEsElUltimoCargado() throws Exception {
        LocalDate fecha = LocalDate.now().minusDays(1);
        mvc.perform(cargar(jugador, rm("100", fecha)).with(conCredenciales(jugador)));
        mvc.perform(cargar(jugador, rm("95", fecha)).with(conCredenciales(jugador)));

        mvc.perform(get(ruta(jugador)).with(conCredenciales(jugador)))
                .andExpect(jsonPath("$[0].vigente.peso").value(95.0));
    }

    @Test
    void sinRMsDevuelveListaVacia() throws Exception {
        mvc.perform(get(ruta(jugador)).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void entrenadorAjenoYOtroJugadorReciben403() throws Exception {
        Usuario otroEntrenador = datos.entrenador();
        Usuario otroJugador = datos.jugadorDe(entrenador);

        mvc.perform(get(ruta(jugador)).with(conCredenciales(otroEntrenador)))
                .andExpect(status().isForbidden());
        mvc.perform(get(ruta(jugador)).with(conCredenciales(otroJugador)))
                .andExpect(status().isForbidden());
    }

    @Test
    void jugadorInexistenteDa404() throws Exception {
        mvc.perform(get("/api/jugadores/" + Integer.MAX_VALUE + "/rm").with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());
    }
}
