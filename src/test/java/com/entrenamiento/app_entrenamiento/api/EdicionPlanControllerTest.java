package com.entrenamiento.app_entrenamiento.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

// Edición del plan: solo el entrenador del jugador (decisión 41), errores de la decisión 40.
class EdicionPlanControllerTest extends ApiTest {

    private Usuario entrenador;
    private Usuario jugador;
    private Ejercicio sentadilla;
    private Ejercicio press;
    private Ejercicio remo;
    private int idSentadilla;
    private int idPress;
    private int idRemo;

    // Día 1 del jugador con sentadilla, press y remo, en ese orden.
    @BeforeEach
    void preparar() {
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        sentadilla = datos.ejercicio("P");
        press = datos.ejercicio("P");
        remo = datos.ejercicio("P");
        Entrenamiento dia1 = datos.diaConEjercicios(jugador, 1, sentadilla, press, remo);
        idSentadilla = dia1.getEjercicios().get(0).getId();
        idPress = dia1.getEjercicios().get(1).getId();
        idRemo = dia1.getEjercicios().get(2).getId();
    }

    private String rutaDia(Usuario jugador, int dia) {
        return "/api/jugadores/" + jugador.getId() + "/dias/" + dia;
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String cuerpo) {
        return request.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private MockHttpServletRequestBuilder mover(int ejercicioDelDiaId, String direccion) {
        return json(post(rutaDia(jugador, 1) + "/ejercicios/" + ejercicioDelDiaId + "/mover"),
                "{\"direccion\": \"" + direccion + "\"}");
    }

    // ---------- PATCH /api/jugadores/{id}/dias/{dia} ----------

    @Test
    void elEntrenadorRenombraElDiaConTrim() throws Exception {
        mvc.perform(json(patch(rutaDia(jugador, 1)), "{\"nombre\": \"  Piernas  \"}")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dia").value(1))
                .andExpect(jsonPath("$.nombre").value("Piernas"));

        mvc.perform(get(rutaDia(jugador, 1)).with(conCredenciales(jugador)))
                .andExpect(jsonPath("$.nombre").value("Piernas"));
    }

    @Test
    void unNombreEnBlancoOAusenteDa400() throws Exception {
        mvc.perform(json(patch(rutaDia(jugador, 1)), "{\"nombre\": \"   \"}")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isBadRequest());
        mvc.perform(json(patch(rutaDia(jugador, 1)), "{}")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void renombrarUnDiaInexistenteDa404() throws Exception {
        mvc.perform(json(patch(rutaDia(jugador, 9)), "{\"nombre\": \"X\"}")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());
    }

    @Test
    void elJugadorQueEditaSuPlanRecibe403() throws Exception {
        mvc.perform(json(patch(rutaDia(jugador, 1)), "{\"nombre\": \"Mío\"}")
                        .with(conCredenciales(jugador)))
                .andExpect(status().isForbidden());
        mvc.perform(json(post(rutaDia(jugador, 1) + "/ejercicios"), "{\"ejercicioId\": " + remo.getId() + "}")
                        .with(conCredenciales(jugador)))
                .andExpect(status().isForbidden());
        mvc.perform(delete(rutaDia(jugador, 1) + "/ejercicios/" + idPress).with(conCredenciales(jugador)))
                .andExpect(status().isForbidden());
        mvc.perform(mover(idPress, "ARRIBA").with(conCredenciales(jugador)))
                .andExpect(status().isForbidden());
    }

    @Test
    void unEntrenadorAjenoRecibe403() throws Exception {
        Usuario ajeno = datos.entrenador();

        mvc.perform(json(patch(rutaDia(jugador, 1)), "{\"nombre\": \"X\"}").with(conCredenciales(ajeno)))
                .andExpect(status().isForbidden());
        mvc.perform(json(post(rutaDia(jugador, 1) + "/ejercicios"), "{\"ejercicioId\": " + remo.getId() + "}")
                        .with(conCredenciales(ajeno)))
                .andExpect(status().isForbidden());
        mvc.perform(delete(rutaDia(jugador, 1) + "/ejercicios/" + idPress).with(conCredenciales(ajeno)))
                .andExpect(status().isForbidden());
        mvc.perform(mover(idPress, "ARRIBA").with(conCredenciales(ajeno)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/semanas").with(conCredenciales(ajeno)))
                .andExpect(status().isForbidden());
    }

    // ---------- POST /api/jugadores/{id}/dias/{dia}/ejercicios ----------

    @Test
    void agregarPoneElEjercicioAlFinalY201() throws Exception {
        Ejercicio nuevo = datos.ejercicio("P");

        mvc.perform(json(post(rutaDia(jugador, 1) + "/ejercicios"), "{\"ejercicioId\": " + nuevo.getId() + "}")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ejercicios.length()").value(4))
                .andExpect(jsonPath("$.ejercicios[3].ejercicio.id").value(nuevo.getId()));
    }

    @Test
    void agregarUnEjercicioInexistenteDa404() throws Exception {
        mvc.perform(json(post(rutaDia(jugador, 1) + "/ejercicios"), "{\"ejercicioId\": 999999}")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());
    }

    @Test
    void agregarSinEjercicioIdDa400() throws Exception {
        mvc.perform(json(post(rutaDia(jugador, 1) + "/ejercicios"), "{}")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isBadRequest());
    }

    // ---------- DELETE /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId} ----------

    @Test
    void quitarDa204YElEjercicioDesaparece() throws Exception {
        mvc.perform(delete(rutaDia(jugador, 1) + "/ejercicios/" + idPress).with(conCredenciales(entrenador)))
                .andExpect(status().isNoContent());

        mvc.perform(get(rutaDia(jugador, 1)).with(conCredenciales(entrenador)))
                .andExpect(jsonPath("$.ejercicios.length()").value(2))
                .andExpect(jsonPath("$.ejercicios[0].id").value(idSentadilla))
                .andExpect(jsonPath("$.ejercicios[1].id").value(idRemo));
    }

    @Test
    void quitarUnEjercicioDelDiaDeOtroJugadorDa404() throws Exception {
        Usuario otro = datos.jugadorDe(entrenador);
        int idDelOtro = datos.diaConEjercicios(otro, 1, sentadilla).getEjercicios().get(0).getId();

        mvc.perform(delete(rutaDia(jugador, 1) + "/ejercicios/" + idDelOtro).with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());
        mvc.perform(mover(idDelOtro, "ARRIBA").with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());
    }

    // ---------- POST …/ejercicios/{ejercicioDelDiaId}/mover ----------

    @Test
    void moverArribaYAbajoIntercambia() throws Exception {
        mvc.perform(mover(idPress, "ARRIBA").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ejercicios[0].id").value(idPress))
                .andExpect(jsonPath("$.ejercicios[1].id").value(idSentadilla));

        mvc.perform(mover(idPress, "ABAJO").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ejercicios[0].id").value(idSentadilla))
                .andExpect(jsonPath("$.ejercicios[1].id").value(idPress));
    }

    @Test
    void elPrimeroNoSubeYElUltimoNoBaja() throws Exception {
        mvc.perform(mover(idSentadilla, "ARRIBA").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ejercicios[0].id").value(idSentadilla))
                .andExpect(jsonPath("$.ejercicios[2].id").value(idRemo));

        mvc.perform(mover(idRemo, "ABAJO").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ejercicios[0].id").value(idSentadilla))
                .andExpect(jsonPath("$.ejercicios[1].id").value(idPress))
                .andExpect(jsonPath("$.ejercicios[2].id").value(idRemo));
    }

    @Test
    void unaDireccionInvalidaOAusenteDa400() throws Exception {
        mvc.perform(mover(idPress, "COSTADO").with(conCredenciales(entrenador)))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post(rutaDia(jugador, 1) + "/ejercicios/" + idPress + "/mover"), "{}")
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isBadRequest());
    }

    // ---------- POST /api/jugadores/{id}/semanas ----------

    @Test
    void nuevaSemanaDa201YNumeraEnOrden() throws Exception {
        String ruta = "/api/jugadores/" + jugador.getId() + "/semanas";

        mvc.perform(post(ruta).with(conCredenciales(entrenador)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value(1))
                .andExpect(jsonPath("$.activa").value(true));

        mvc.perform(post(ruta).with(conCredenciales(entrenador)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value(2))
                .andExpect(jsonPath("$.activa").value(true));
    }

    @Test
    void elJugadorNoAbreUnaSemanaNueva() throws Exception {
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/semanas").with(conCredenciales(jugador)))
                .andExpect(status().isForbidden());
    }
}
