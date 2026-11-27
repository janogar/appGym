package com.entrenamiento.app_entrenamiento.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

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
    void mockMvcVeLosDatosDeLaTransaccionDelTest() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario jugador = datos.jugadorDe(entrenador);

        mvc.perform(get("/api/jugadores").with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(jugador.getId()));
    }
}
