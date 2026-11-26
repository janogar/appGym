package com.entrenamiento.app_entrenamiento.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;

class EjercicioControllerTest extends ApiTest {

    @Autowired
    EjercicioRepository ejercicios;

    private static String nuevoEjercicio(String nombre, String tipo) {
        return """
                {"nombre":"%s","tipo":"%s"}
                """.formatted(nombre, tipo);
    }

    private Ejercicio ejercicioConFotoYVideo() {
        Ejercicio ejercicio = datos.ejercicio("P");
        ejercicio.setFoto("foto.jpg");
        ejercicio.setVideo("https://video.test");
        return ejercicios.save(ejercicio);
    }

    // ---------- GET /api/ejercicios ----------

    @Test
    void listarSinCredencialesDa401() throws Exception {
        mvc.perform(get("/api/ejercicios"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listarComoJugadorDevuelveElCatalogoSinFotoNiVideo() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        Ejercicio ejercicio = ejercicioConFotoYVideo();

        mvc.perform(get("/api/ejercicios").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(ejercicio.getId())))
                .andExpect(jsonPath("$[*].nombre", hasItem(ejercicio.getNombre())))
                .andExpect(jsonPath("$[*].foto").doesNotExist())
                .andExpect(jsonPath("$[*].video").doesNotExist());
    }

    // ---------- GET /api/ejercicios/{id} ----------

    @Test
    void obtenerDevuelveElEjercicioSinFotoNiVideo() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        Ejercicio ejercicio = ejercicioConFotoYVideo();

        mvc.perform(get("/api/ejercicios/{id}", ejercicio.getId()).with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ejercicio.getId()))
                .andExpect(jsonPath("$.nombre").value(ejercicio.getNombre()))
                .andExpect(jsonPath("$.tipo").value("P"))
                .andExpect(jsonPath("$.foto").doesNotExist())
                .andExpect(jsonPath("$.video").doesNotExist());
    }

    @Test
    void obtenerInexistenteDa404() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        mvc.perform(get("/api/ejercicios/{id}", Integer.MAX_VALUE).with(conCredenciales(jugador)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }

    // ---------- POST /api/ejercicios ----------

    @Test
    void crearComoEntrenadorDa201() throws Exception {
        Usuario entrenador = datos.entrenador();

        mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoEjercicio("  Sentadilla búlgara T5  ", " P ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nombre").value("Sentadilla búlgara T5"))
                .andExpect(jsonPath("$.tipo").value("P"));

        assertThat(ejercicios.existsByNombreIgnoreCase("Sentadilla búlgara T5")).isTrue();
    }

    @Test
    void crearConDatosInvalidosDa400() throws Exception {
        Usuario entrenador = datos.entrenador();

        mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoEjercicio("Sentadilla", "  ")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Completa el nombre y el tipo del ejercicio."));

        mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void crearConNombreRepetidoDa409SinDistinguirMayusculas() throws Exception {
        Usuario entrenador = datos.entrenador();
        Ejercicio existente = datos.ejercicio("WU");

        mvc.perform(post("/api/ejercicios").with(conCredenciales(entrenador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoEjercicio(existente.getNombre().toUpperCase(), "P")))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void crearComoJugadorDa403() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        mvc.perform(post("/api/ejercicios").with(conCredenciales(jugador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoEjercicio("Ejercicio de jugador T5", "P")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(ejercicios.existsByNombreIgnoreCase("Ejercicio de jugador T5")).isFalse();
    }
}
