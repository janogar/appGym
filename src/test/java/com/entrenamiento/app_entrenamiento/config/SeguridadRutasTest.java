package com.entrenamiento.app_entrenamiento.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.entrenamiento.app_entrenamiento.support.ApiTest;

// Sin interfaz web (T13): fuera de /api/** y Swagger no hay nada que atender,
// y ninguna ruta redirige a /login.
class SeguridadRutasTest extends ApiTest {

    @Test
    void rutaFueraDeLaApiSinCredencialesDa401SinRedirect() throws Exception {
        for (String ruta : new String[] { "/", "/jugadores", "/login" }) {
            mvc.perform(get(ruta))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().doesNotExist("Location"));
        }
    }

    @Test
    void rutaFueraDeLaApiConCredencialesDa404() throws Exception {
        mvc.perform(get("/jugadores").with(conCredenciales(datos.entrenador())))
                .andExpect(status().isNotFound())
                .andExpect(header().doesNotExist("Location"));
    }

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
