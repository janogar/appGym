package com.entrenamiento.app_entrenamiento;

import org.springframework.context.annotation.Import;
import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;

/** Sin ADMIN_EMAIL ni ADMIN_PASSWORD, el arranque no crea usuarios: ni fijos ni ADMIN. */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class DatosInicialesTest {

    @Autowired UsuarioRepository usuarios;

    @Test
    void arranqueSinVariablesNoCreaUsuariosFijosNiAdmin() {
        assertThat(usuarios.findByEmail("entrenador@local")).isEmpty();
        assertThat(usuarios.findByEmail("jugador@local")).isEmpty();
        assertThat(usuarios.existsByRol(Rol.ADMIN)).isFalse();
    }
}
