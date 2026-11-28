package com.entrenamiento.app_entrenamiento.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.support.ApiTest;

// Credenciales incorrectas, usuario inactivo y tokens inválidos: AuthControllerTest.
class YoControllerTest extends ApiTest {

    @Test
    void sinCredencialesDa401EnJson() throws Exception {
        mvc.perform(get("/api/yo"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void devuelveLosDatosDelUsuarioAutenticado() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        mvc.perform(get("/api/yo").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(jugador.getId()))
                .andExpect(jsonPath("$.nombre").value(jugador.getNombre()))
                .andExpect(jsonPath("$.email").value(jugador.getEmail()))
                .andExpect(jsonPath("$.rol").value("JUGADOR"));
    }
}
