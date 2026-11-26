package com.entrenamiento.app_entrenamiento.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.support.ApiTest;

// PUT de la configuración de un ejercicio del día: solo su entrenador (decisión 41),
// datos inválidos con 400 (decisión 40), 200 con el día actualizado (decisión 52).
class ConfiguracionEjercicioControllerTest extends ApiTest {

    private static final String SERIE_REPS = "{\"repeticiones\": 5}";

    private Usuario entrenador;
    private Usuario jugador;
    private int idSentadilla;

    @BeforeEach
    void preparar() {
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        Entrenamiento dia1 = datos.diaConEjercicios(jugador, 1, datos.ejercicio("P"));
        idSentadilla = dia1.getEjercicios().get(0).getId();
    }

    private String rutaDia(Usuario jugador, int dia) {
        return "/api/jugadores/" + jugador.getId() + "/dias/" + dia;
    }

    private MockHttpServletRequestBuilder configurar(Usuario jugador, int dia, int ejercicioDelDiaId, String cuerpo) {
        return put(rutaDia(jugador, dia) + "/ejercicios/" + ejercicioDelDiaId + "/configuracion")
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo);
    }

    private MockHttpServletRequestBuilder configurar(String cuerpo) {
        return configurar(jugador, 1, idSentadilla, cuerpo);
    }

    private static String bloque(String modo, String porcentaje, String... series) {
        return "{\"modo\": \"" + modo + "\", \"porcentaje\": " + porcentaje
                + ", \"series\": [" + String.join(", ", series) + "]}";
    }

    private static String configuracion(String... bloques) {
        return "{\"observacion\": \"lento\", \"bloques\": [" + String.join(", ", bloques) + "]}";
    }

    @Test
    void elEntrenadorConfiguraYRecibeElDiaActualizado() throws Exception {
        String cuerpo = configuracion(
                bloque("COMBINADAS", "80", "{\"repeticiones\": 3, \"repeticionesParte2\": 2}"),
                bloque("SEGUNDOS", "0", "{\"segundos\": 30}"));

        mvc.perform(configurar(cuerpo).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dia").value(1))
                .andExpect(jsonPath("$.ejercicios[0].observacion").value("lento"))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].numero").value(1))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].modo").value("COMBINADAS"))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].porcentajeRM").value(0.8))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].series[0].repeticiones").value(3))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].series[0].repeticionesParte2").value(2))
                .andExpect(jsonPath("$.ejercicios[0].bloques[1].modo").value("SEGUNDOS"))
                .andExpect(jsonPath("$.ejercicios[0].bloques[1].series[0].segundos").value(30));

        mvc.perform(get(rutaDia(jugador, 1)).with(conCredenciales(jugador)))
                .andExpect(jsonPath("$.ejercicios[0].bloques.length()").value(2))
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].modo").value("COMBINADAS"));
    }

    @Test
    void masDe5BloquesOSeriesDa400() throws Exception {
        String seisBloques = configuracion(Collections.nCopies(6, bloque("REPETICIONES", "70", SERIE_REPS))
                .toArray(String[]::new));
        String seisSeries = configuracion(bloque("REPETICIONES", "70",
                Collections.nCopies(6, SERIE_REPS).toArray(String[]::new)));

        mvc.perform(configurar(seisBloques).with(conCredenciales(entrenador)))
                .andExpect(status().isBadRequest());
        mvc.perform(configurar(seisSeries).with(conCredenciales(entrenador)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void datosInvalidosDan400() throws Exception {
        String[] invalidos = {
                configuracion(bloque("OTRO", "70", SERIE_REPS)),
                configuracion(bloque("REPETICIONES", "120", SERIE_REPS)),
                configuracion(bloque("REPETICIONES", "-5", SERIE_REPS)),
                configuracion(bloque("REPETICIONES", "70", "{\"repeticiones\": -1}")),
                configuracion(bloque("COMBINADAS", "70", "{\"repeticiones\": 3, \"repeticionesParte2\": 0}")),
                configuracion(bloque("REPETICIONES", "70", SERIE_REPS, "{\"repeticiones\": 0}")),
                configuracion(bloque("SEGUNDOS", "0", "{\"segundos\": 30, \"repeticiones\": 5}")),
                "{\"observacion\": \"sin bloques\"}"
        };
        for (String cuerpo : invalidos) {
            mvc.perform(configurar(cuerpo).with(conCredenciales(entrenador)))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void unPorcentajeDe115SeAcepta() throws Exception {
        mvc.perform(configurar(configuracion(bloque("REPETICIONES", "115", SERIE_REPS)))
                        .with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ejercicios[0].bloques[0].porcentajeRM").value(1.15));
    }

    @Test
    void elJugadorYUnEntrenadorAjenoReciben403() throws Exception {
        String cuerpo = configuracion(bloque("REPETICIONES", "70", SERIE_REPS));

        mvc.perform(configurar(cuerpo).with(conCredenciales(jugador)))
                .andExpect(status().isForbidden());
        mvc.perform(configurar(cuerpo).with(conCredenciales(datos.entrenador())))
                .andExpect(status().isForbidden());
    }

    @Test
    void unDiaInexistenteOUnEjercicioDeOtroJugadorDa404() throws Exception {
        String cuerpo = configuracion(bloque("REPETICIONES", "70", SERIE_REPS));
        Usuario otroJugador = datos.jugadorDe(entrenador);
        int idAjeno = datos.diaConEjercicios(otroJugador, 1, datos.ejercicio("P"))
                .getEjercicios().get(0).getId();

        mvc.perform(configurar(jugador, 9, idSentadilla, cuerpo).with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());
        mvc.perform(configurar(jugador, 1, idAjeno, cuerpo).with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());
    }
}
