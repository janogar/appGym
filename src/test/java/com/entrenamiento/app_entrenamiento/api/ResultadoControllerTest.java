package com.entrenamiento.app_entrenamiento.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.support.ApiTest;

// POST de resultados de una serie: solo el propio jugador (decisión 41),
// errores según la decisión 40 y el RM sube si el peso lo supera.
class ResultadoControllerTest extends ApiTest {

    private Usuario entrenador;
    private Usuario jugador;
    private Ejercicio sentadilla;
    private int idDelDia;

    // Día 1 con un ejercicio configurado: un bloque de 2 series de 5 repeticiones al 80 %.
    @BeforeEach
    void preparar() throws Exception {
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        sentadilla = datos.ejercicio("P");
        Entrenamiento dia1 = datos.diaConEjercicios(jugador, 1, sentadilla);
        idDelDia = dia1.getEjercicios().get(0).getId();

        mvc.perform(put("/api/jugadores/" + jugador.getId() + "/dias/1/ejercicios/" + idDelDia + "/configuracion")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"bloques\": [{\"modo\": \"REPETICIONES\", \"porcentaje\": 80, "
                        + "\"series\": [{\"repeticiones\": 5}, {\"repeticiones\": 5}]}]}")
                .with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
    }

    private MockHttpServletRequestBuilder resultado(int jugadorId, int dia, String cuerpo) {
        return post("/api/jugadores/" + jugadorId + "/dias/" + dia + "/resultados")
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo);
    }

    private MockHttpServletRequestBuilder resultado(String cuerpo) {
        return resultado(jugador.getId(), 1, cuerpo);
    }

    private String serie(int bloque, int serie, String peso, String repeticiones) {
        return "{\"ejercicioDelDiaId\": " + idDelDia + ", \"bloque\": " + bloque + ", \"serie\": " + serie
                + ", \"peso\": " + peso + ", \"repeticiones\": " + repeticiones + "}";
    }

    // ---------- 201 ----------

    @Test
    void elJugadorRegistraLaSerieYQuedaCompletada() throws Exception {
        mvc.perform(resultado(serie(1, 2, "80", "5")).with(conCredenciales(jugador)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.ejercicioDelDiaId").value(idDelDia))
                .andExpect(jsonPath("$.ejercicioId").value(sentadilla.getId()))
                .andExpect(jsonPath("$.bloque").value(1))
                .andExpect(jsonPath("$.serie").value(2))
                .andExpect(jsonPath("$.peso").value(80.0))
                .andExpect(jsonPath("$.repeticiones").value(5))
                .andExpect(jsonPath("$.repeticionesParte2").value(0))
                .andExpect(jsonPath("$.segundos").value(0))
                .andExpect(jsonPath("$.fecha").isString())
                .andExpect(jsonPath("$.rmActualizado").value(true));

        mvc.perform(get("/api/jugadores/" + jugador.getId() + "/dias/1").with(conCredenciales(jugador)))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].series[0].completada").value(false))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].series[1].completada").value(true));
    }

    @Test
    void siElPesoSuperaElRMElRMSube() throws Exception {
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/rm")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ejercicioId\": " + sentadilla.getId() + ", \"peso\": 100}")
                .with(conCredenciales(jugador)))
                .andExpect(status().isCreated());

        mvc.perform(resultado(serie(1, 1, "90", "5")).with(conCredenciales(jugador)))
                .andExpect(jsonPath("$.rmActualizado").value(false));
        mvc.perform(resultado(serie(1, 2, "110", "3")).with(conCredenciales(jugador)))
                .andExpect(jsonPath("$.rmActualizado").value(true));

        mvc.perform(get("/api/jugadores/" + jugador.getId() + "/rm").with(conCredenciales(jugador)))
                .andExpect(jsonPath("$[0].vigente.peso").value(110.0))
                .andExpect(jsonPath("$[0].historial.length()").value(2));
    }

    // ---------- 400 ----------

    @Test
    void valoresNegativosDan400() throws Exception {
        mvc.perform(resultado(serie(1, 1, "-1", "5")).with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
        mvc.perform(resultado(serie(1, 1, "80", "-1")).with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
        mvc.perform(resultado("{\"ejercicioDelDiaId\": " + idDelDia
                + ", \"bloque\": 1, \"serie\": 1, \"peso\": 80, \"repeticiones\": 5, \"segundos\": -3}")
                .with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
        mvc.perform(resultado("{\"ejercicioDelDiaId\": " + idDelDia
                + ", \"bloque\": 1, \"serie\": 1, \"peso\": 80, \"repeticiones\": 5, \"alturaSaltoCm\": -1}")
                .with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void sinPesoOSinRepeticionesDa400() throws Exception {
        mvc.perform(resultado("{\"ejercicioDelDiaId\": " + idDelDia + ", \"bloque\": 1, \"serie\": 1, "
                + "\"repeticiones\": 5}").with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
        mvc.perform(resultado("{\"ejercicioDelDiaId\": " + idDelDia + ", \"bloque\": 1, \"serie\": 1, "
                + "\"peso\": 80}").with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void bloqueOSerieQueNoExistenDan400() throws Exception {
        mvc.perform(resultado(serie(2, 1, "80", "5")).with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
        mvc.perform(resultado(serie(1, 3, "80", "5")).with(conCredenciales(jugador)))
                .andExpect(status().isBadRequest());
    }

    // ---------- 403 ----------

    @Test
    void suEntrenadorRecibe403() throws Exception {
        mvc.perform(resultado(serie(1, 1, "80", "5")).with(conCredenciales(entrenador)))
                .andExpect(status().isForbidden());
    }

    @Test
    void otroJugadorRecibe403() throws Exception {
        Usuario otro = datos.jugadorDe(entrenador);

        mvc.perform(resultado(serie(1, 1, "80", "5")).with(conCredenciales(otro)))
                .andExpect(status().isForbidden());
    }

    // ---------- 404 ----------

    @Test
    void diaInexistenteDa404() throws Exception {
        mvc.perform(resultado(jugador.getId(), 5, serie(1, 1, "80", "5")).with(conCredenciales(jugador)))
                .andExpect(status().isNotFound());
    }

    @Test
    void ejercicioDelDiaDeOtroJugadorDa404() throws Exception {
        Usuario otro = datos.jugadorDe(entrenador);
        int ajeno = datos.diaConEjercicios(otro, 1, sentadilla).getEjercicios().get(0).getId();

        mvc.perform(resultado("{\"ejercicioDelDiaId\": " + ajeno
                + ", \"bloque\": 1, \"serie\": 1, \"peso\": 80, \"repeticiones\": 5}")
                .with(conCredenciales(jugador)))
                .andExpect(status().isNotFound());
    }

    @Test
    void jugadorInexistenteDa404() throws Exception {
        mvc.perform(resultado(Integer.MAX_VALUE, 1, serie(1, 1, "80", "5")).with(conCredenciales(jugador)))
                .andExpect(status().isNotFound());
    }

    // ---------- 409 ----------

    @Test
    void laMismaSerieDosVecesEnLaSemanaDa409() throws Exception {
        mvc.perform(resultado(serie(1, 1, "80", "5")).with(conCredenciales(jugador)))
                .andExpect(status().isCreated());

        mvc.perform(resultado(serie(1, 1, "85", "5")).with(conCredenciales(jugador)))
                .andExpect(status().isConflict());
    }
}
