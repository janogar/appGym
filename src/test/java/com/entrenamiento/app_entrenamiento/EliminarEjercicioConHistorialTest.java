package com.entrenamiento.app_entrenamiento;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

/**
 * H-05 sobre el plan asignado: si el entrenador quita del día un ejercicio con
 * resultados, sus resultados siguen en el historial del jugador, sin serie ni
 * plan (decisión 75).
 */
class EliminarEjercicioConHistorialTest extends ApiTest {

    @Autowired EntityManager em;
    @Autowired Clock clock;

    @Test
    void historialSigueLegibleTrasQuitarElEjercicioDelPlan() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);
        Ejercicio ejercicio = datos.ejercicio("P");
        String base = "/api/jugadores/" + jugador.getId();

        String plantilla = mvc.perform(post("/api/plantillas").with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"H05\", \"semanas\": [{\"dias\": [{\"numero\": 1, "
                                + "\"ejercicios\": [{\"ejercicioId\": " + ejercicio.getId() + ", \"series\": "
                                + "[{\"tipoCarga\": \"KILOS_FIJOS\", \"kilos\": 50, \"repeticiones\": 5}]}]}]}]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String asignados = mvc.perform(post("/api/plantillas/" + JsonPath.read(plantilla, "$.id") + "/asignaciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorIds\": [" + jugador.getId() + "], \"fechaInicio\": \""
                                + LocalDate.now(clock) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        bajarALaBase();
        int plan = JsonPath.read(asignados, "$[0].id");
        String json = mvc.perform(get(base + "/planes/" + plan).with(conCredenciales(jugador)))
                .andReturn().getResponse().getContentAsString();
        int delDia = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].id");
        int serie = JsonPath.read(json, "$.semanas[0].dias[0].ejercicios[0].series[0].id");

        mvc.perform(post(base + "/planes/" + plan + "/series/" + serie + "/resultado")
                        .with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 50, \"repeticiones\": 5}"))
                .andExpect(status().isCreated());
        bajarALaBase();

        mvc.perform(delete(base + "/planes/" + plan + "/ejercicios/" + delDia).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].dias[0].ejercicios").isEmpty());
        bajarALaBase();

        // El resultado conserva su snapshot aunque el ejercicio del plan ya no exista.
        mvc.perform(get(base + "/progreso/ejercicios/" + ejercicio.getId()).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidadSeries").value(1))
                .andExpect(jsonPath("$.resultados[0].serieId").value(nullValue()))
                .andExpect(jsonPath("$.resultados[0].planId").value(nullValue()))
                .andExpect(jsonPath("$.resultados[*].peso").value(contains(50.0)))
                .andExpect(jsonPath("$.resultados[*].repeticiones").value(contains(5)));
    }

    // Escribe en la base y comprueba los UNIQUE diferidos (el test nunca
    // confirma su transacción); lo que se lee después sale de la base.
    private void bajarALaBase() {
        em.flush();
        em.createNativeQuery("SET CONSTRAINTS ALL IMMEDIATE").executeUpdate();
        em.createNativeQuery("SET CONSTRAINTS ALL DEFERRED").executeUpdate();
        em.clear();
    }
}
