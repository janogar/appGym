package com.entrenamiento.app_entrenamiento.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.model.Usuario;

// Base para tests de integración con MockMvc y PostgreSQL (Testcontainers).
// Cada test corre en una transacción que se revierte al terminar: MockMvc
// ejecuta el request en el mismo hilo, así que también se revierte lo que
// escriben los controllers.
@SpringBootTest
@AutoConfigureMockMvc
@Import({ PostgresTestcontainersConfig.class, DatosDePrueba.class })
@Transactional
public abstract class ApiTest {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected DatosDePrueba datos;

    // Autentica el request como ese usuario, sin pasar por el login.
    // Sirve para los controllers web; en /api/** usar conCredenciales.
    protected static RequestPostProcessor como(Usuario usuario) {
        return user(usuario.getEmail()).roles(usuario.getRol().name());
    }

    // Manda HTTP Basic real con la contraseña de DatosDePrueba: pasa por
    // UsuarioDetailsService y deja el principal con id.
    protected static RequestPostProcessor conCredenciales(Usuario usuario) {
        return httpBasic(usuario.getEmail(), DatosDePrueba.PASSWORD);
    }
}
