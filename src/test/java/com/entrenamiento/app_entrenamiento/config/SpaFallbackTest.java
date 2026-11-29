package com.entrenamiento.app_entrenamiento.config;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.entrenamiento.app_entrenamiento.support.ApiTest;

// La web (decisión 87): con el index.html de prueba de src/test/resources/static,
// las rutas de la SPA devuelven index.html sin credenciales, los archivos que
// existen se sirven tal cual, los que no existen dan 404 y /api/** sigue como
// antes.
class SpaFallbackTest extends ApiTest {

    private static final String INDEX = "index de prueba (SpaFallbackTest)";

    // La raíz la atiende la página de bienvenida de Spring Boot, que hace un
    // forward a index.html (MockMvc no lo ejecuta: solo se ve el destino).
    @Test
    void laRaizDevuelveIndexSinCredenciales() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("index.html"));
    }

    @Test
    void recargarUnaRutaDeLaSpaDevuelveIndex() throws Exception {
        for (String ruta : new String[] { "/prueba", "/jugadores/7/plan", "/login" }) {
            mvc.perform(get(ruta))
                    .andExpect(status().isOk())
                    .andExpect(header().doesNotExist("Location"))
                    .andExpect(content().string(containsString(INDEX)));
        }
    }

    @Test
    void unaRutaDeLaSpaConTokenTambienDevuelveIndex() throws Exception {
        mvc.perform(get("/prueba").with(conCredenciales(datos.entrenador())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(INDEX)));
    }

    @Test
    void unArchivoEstaticoQueExisteSeSirveTalCual() throws Exception {
        mvc.perform(get("/archivo-de-prueba.txt"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("archivo estatico de prueba")));
    }

    @Test
    void unArchivoEstaticoQueNoExisteDa404SinIndex() throws Exception {
        for (String ruta : new String[] { "/favicon.ico", "/icono-viejo.png", "/jugadores/9/icono.png" }) {
            mvc.perform(get(ruta))
                    .andExpect(status().isNotFound())
                    .andExpect(content().string(not(containsString(INDEX))));
        }
    }

    @Test
    void unaRutaDeLaSpaSinExtensionSigueDandoIndex() throws Exception {
        mvc.perform(get("/jugadores/9/plan"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(INDEX)));
    }

    @Test
    void soloGetEsPublicoFueraDeLaApi() throws Exception {
        mvc.perform(post("/prueba"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"));
    }

    @Test
    void apiInexistenteSinCredencialesSigueDando401() throws Exception {
        for (String ruta : new String[] { "/api/no-existe", "/api" }) {
            mvc.perform(get(ruta))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().doesNotExist("Location"));
        }
    }

    @Test
    void apiInexistenteConCredencialesSigueDando404SinIndex() throws Exception {
        mvc.perform(get("/api/no-existe").with(conCredenciales(datos.entrenador())))
                .andExpect(status().isNotFound())
                .andExpect(content().string(not(containsString(INDEX))));
    }

    @Test
    void unaRutaDeLaApiSigueAtendiendose() throws Exception {
        mvc.perform(get("/api/yo"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/yo").with(conCredenciales(datos.entrenador())))
                .andExpect(status().isOk());
    }

    @Test
    void actuatorSigueProtegido() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isUnauthorized());
    }
}
