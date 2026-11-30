package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.RegistroPesoCorporalRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

// Peso corporal por jugador (T85, decisión 127).
class PesoCorporalControllerTest extends ApiTest {

    @Autowired
    RegistroPesoCorporalRepository pesos;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    Clock clock;

    private Usuario entrenador;
    private Usuario otroEntrenador;
    private Usuario jugador;
    private Usuario otroJugador;
    private Usuario admin;
    private LocalDate hoy;

    @BeforeEach
    void preparar() {
        entrenador = datos.entrenador();
        otroEntrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        otroJugador = datos.jugadorDe(entrenador);
        admin = usuarios.save(new Usuario("Admin", "admin-peso@test", "x", Rol.ADMIN, true));
        hoy = LocalDate.now(clock);
    }

    private String base() {
        return "/api/jugadores/" + jugador.getId() + "/peso-corporal";
    }

    private void activarPeso(boolean activa) throws Exception {
        mvc.perform(patch("/api/jugadores/" + jugador.getId() + "/funciones")
                        .with(conCredenciales(entrenador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pesoCorporal\": " + activa + "}"))
                .andExpect(status().isOk());
    }

    @Test
    void conFuncionApagadaEscrituraDa409YLaLecturaSigueDisponible() throws Exception {
        activarPeso(true);
        String creado = mvc.perform(post(base()).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 78.5, \"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(creado, "$.id");
        activarPeso(false);

        mvc.perform(post(base()).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 79}"))
                .andExpect(status().isConflict());
        mvc.perform(put(base() + "/" + id).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 79, \"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isConflict());
        mvc.perform(delete(base() + "/" + id).with(conCredenciales(jugador)))
                .andExpect(status().isConflict());

        for (Usuario lector : new Usuario[] { jugador, entrenador, admin }) {
            mvc.perform(get(base()).with(conCredenciales(lector)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", contains(id)));
        }
    }

    @Test
    void cargaEdicionYBorradoOrdenadosPorFechaYDesempatePorId() throws Exception {
        activarPeso(true);

        String viejoJson = mvc.perform(post(base()).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 81.2, \"fecha\": \"" + hoy.minusDays(10) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int viejoId = JsonPath.read(viejoJson, "$.id");

        String primeroHoyJson = mvc.perform(post(base()).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 80.5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fecha").value(hoy.toString()))
                .andReturn().getResponse().getContentAsString();
        int primeroHoyId = JsonPath.read(primeroHoyJson, "$.id");

        String segundoHoyJson = mvc.perform(post(base()).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 80.0, \"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int segundoHoyId = JsonPath.read(segundoHoyJson, "$.id");

        mvc.perform(get(base()).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(segundoHoyId, primeroHoyId, viejoId)));

        // Editar una fecha vieja sin plazo y moverlo al frente.
        mvc.perform(put(base() + "/" + viejoId).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 79.4, \"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.peso").value(79.4));

        // Borrar el vigente deja como vigente al anterior.
        mvc.perform(delete(base() + "/" + segundoHoyId).with(conCredenciales(jugador)))
                .andExpect(status().isNoContent());

        mvc.perform(get(base()).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(primeroHoyId, viejoId)));
    }

    @Test
    void validacionesPermisos404YJugadorDesactivado() throws Exception {
        activarPeso(true);
        String creado = mvc.perform(post(base()).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 80}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(creado, "$.id");
        long cantidad = pesos.count();

        mvc.perform(get(base())).andExpect(status().isUnauthorized());
        mvc.perform(post(base()).contentType(MediaType.APPLICATION_JSON).content("{\"peso\": 80}"))
                .andExpect(status().isUnauthorized());

        for (Usuario ajeno : new Usuario[] { otroJugador, otroEntrenador }) {
            mvc.perform(get(base()).with(conCredenciales(ajeno))).andExpect(status().isForbidden());
        }
        for (Usuario noPropio : new Usuario[] { entrenador, admin, otroJugador, otroEntrenador }) {
            mvc.perform(post(base()).with(conCredenciales(noPropio))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"peso\": 80}"))
                    .andExpect(status().isForbidden());
            mvc.perform(put(base() + "/" + id).with(conCredenciales(noPropio))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"peso\": 80, \"fecha\": \"" + hoy + "\"}"))
                    .andExpect(status().isForbidden());
            mvc.perform(delete(base() + "/" + id).with(conCredenciales(noPropio)))
                    .andExpect(status().isForbidden());
        }

        for (String cuerpoInvalido : new String[] {
                "{}",
                "{\"peso\": 0}",
                "{\"peso\": -1}",
                "{\"peso\": 80, \"fecha\": \"" + hoy.plusDays(1) + "\"}"
        }) {
            mvc.perform(post(base()).with(conCredenciales(jugador))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(cuerpoInvalido))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
        for (String edicionInvalida : new String[] {
                "{\"peso\": 80}",
                "{\"peso\": 0, \"fecha\": \"" + hoy + "\"}",
                "{\"peso\": 80, \"fecha\": \"" + hoy.plusDays(1) + "\"}"
        }) {
            mvc.perform(put(base() + "/" + id).with(conCredenciales(jugador))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(edicionInvalida))
                    .andExpect(status().isBadRequest());
        }

        // Registro ajeno o inexistente da 404.
        mvc.perform(put("/api/jugadores/" + otroJugador.getId() + "/peso-corporal/" + id)
                        .with(conCredenciales(otroJugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 70, \"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isConflict()); // otroJugador tiene función apagada
        otroJugador.setUsaPesoCorporal(true);
        usuarios.save(otroJugador);
        mvc.perform(put("/api/jugadores/" + otroJugador.getId() + "/peso-corporal/" + id)
                        .with(conCredenciales(otroJugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 70, \"fecha\": \"" + hoy + "\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete(base() + "/999999").with(conCredenciales(jugador))).andExpect(status().isNotFound());
        mvc.perform(get("/api/jugadores/999999/peso-corporal").with(conCredenciales(admin)))
                .andExpect(status().isNotFound());

        // Jugador desactivado: lectura 200, escritura 409.
        mvc.perform(post("/api/jugadores/" + jugador.getId() + "/desactivar").with(conCredenciales(entrenador)))
                .andExpect(status().isOk());
        mvc.perform(get(base()).with(conCredenciales(entrenador))).andExpect(status().isOk());
        mvc.perform(post(base()).with(conCredenciales(jugador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 75}"))
                .andExpect(status().isConflict());
        assertThat(pesos.count()).isEqualTo(cantidad);
    }
}
