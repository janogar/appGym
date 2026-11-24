package com.entrenamiento.app_entrenamiento.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Entrenamiento;
import com.entrenamiento.app_entrenamiento.model.Usuario;

// Verifica que la infraestructura de tests funciona: datos de prueba,
// MockMvc autenticado y visibilidad de los datos dentro de la transacción.
class ApiTestInfraestructuraTest extends ApiTest {

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void creaEntrenadorYJugadorRelacionadosConPasswordUtilizable() {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);

        assertThat(jugador.getEntrenador().getId()).isEqualTo(entrenador.getId());
        assertThat(passwordEncoder.matches(DatosDePrueba.PASSWORD, jugador.getPasswordHash())).isTrue();
        assertThat(jugador.getEmail()).isNotEqualTo(entrenador.getEmail());
    }

    @Test
    void creaDiaConEjerciciosEnOrden() {
        Usuario jugador = datos.jugadorDe(datos.entrenador());
        Ejercicio primero = datos.ejercicio("P");
        Ejercicio segundo = datos.ejercicio("R");

        Entrenamiento dia = datos.diaConEjercicios(jugador, 1, primero, segundo);

        assertThat(dia.getEjercicios())
                .extracting(e -> e.getEjercicio().getId())
                .containsExactly(primero.getId(), segundo.getId());
    }

    @Test
    void mockMvcVeLosDatosDeLaTransaccionDelTest() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);

        mvc.perform(get("/jugadores").with(como(entrenador)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("jugadores",
                        Matchers.contains(Matchers.hasProperty("id", Matchers.is(jugador.getId())))));
    }
}
