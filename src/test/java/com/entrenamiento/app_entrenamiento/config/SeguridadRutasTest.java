package com.entrenamiento.app_entrenamiento.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.entrenamiento.app_entrenamiento.support.ApiTest;

// Sin login por formulario (T13): ninguna ruta redirige a /login. Las rutas
// de la web (GET fuera de /api/**) las cubre SpaFallbackTest.
class SeguridadRutasTest extends ApiTest {

    @Test
    void logoutNoExisteNiRedirige() throws Exception {
        mvc.perform(post("/logout"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"));
    }

    @Test
    void swaggerUiEsPublico() throws Exception {
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }
}
