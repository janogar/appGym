package com.entrenamiento.app_entrenamiento.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.entrenamiento.app_entrenamiento.support.DatosDePrueba;

class YoControllerTest extends ApiTest {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void sinCredencialesDa401EnJson() throws Exception {
        mvc.perform(get("/api/yo"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void contrasenaIncorrectaDa401() throws Exception {
        Usuario entrenador = datos.entrenador();

        mvc.perform(get("/api/yo").with(httpBasic(entrenador.getEmail(), "incorrecta")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void usuarioInactivoDa401() throws Exception {
        Usuario inactivo = usuarios.save(new Usuario(
                "inactivo", "inactivo-yo@test",
                passwordEncoder.encode(DatosDePrueba.PASSWORD), Rol.JUGADOR, false));

        mvc.perform(get("/api/yo").with(conCredenciales(inactivo)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void devuelveLosDatosDelUsuarioAutenticado() throws Exception {
        Usuario jugador = datos.jugadorDe(datos.entrenador());

        mvc.perform(get("/api/yo").with(conCredenciales(jugador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(jugador.getId()))
                .andExpect(jsonPath("$.nombre").value(jugador.getNombre()))
                .andExpect(jsonPath("$.email").value(jugador.getEmail()))
                .andExpect(jsonPath("$.rol").value("JUGADOR"));
    }
}
