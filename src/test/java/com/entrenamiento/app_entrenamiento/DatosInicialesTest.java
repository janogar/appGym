package com.entrenamiento.app_entrenamiento;

import org.springframework.context.annotation.Import;
import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;

/** H-04: los usuarios iniciales deben quedar con contraseña persistida. */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class DatosInicialesTest {

    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;

    @Test
    void usuariosInicialesTienenPasswordPersistidaYJugadorTieneEntrenador() {
        var entrenador = usuarios.findByEmail("entrenador@local").orElseThrow();
        var jugador = usuarios.findByEmail("jugador@local").orElseThrow();

        assertThat(entrenador.getPasswordHash()).isNotEqualTo("NO_LOGIN_CONFIGURADO");
        assertThat(encoder.matches("entrenador123", entrenador.getPasswordHash())).isTrue();
        assertThat(encoder.matches("jugador123", jugador.getPasswordHash())).isTrue();
        assertThat(jugador.getEntrenador()).isNotNull();
        assertThat(jugador.getEntrenador().getId()).isEqualTo(entrenador.getId());
    }
}
