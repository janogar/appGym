package com.entrenamiento.app_entrenamiento.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import jakarta.servlet.http.Cookie;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.controller.RefreshTokenCookie;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.service.LoginService;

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

    @Autowired
    protected LoginService loginService;

    // Autentica el request como ese usuario, sin pasar por el login.
    // Sirve para los controllers web; en /api/** usar conCredenciales.
    protected static RequestPostProcessor como(Usuario usuario) {
        return user(usuario.getEmail()).roles(usuario.getRol().name());
    }

    // Manda un access token real (Authorization: Bearer) emitido para ese
    // usuario: pasa por la validación JWT y deja el principal con id y rol.
    protected RequestPostProcessor conCredenciales(Usuario usuario) {
        return conToken(loginService.emitirToken(usuario.getId(), usuario.getRol()));
    }

    protected static RequestPostProcessor conToken(String token) {
        return request -> {
            request.addHeader("Authorization", "Bearer " + token);
            return request;
        };
    }

    // Cookie refresh_token que dejó la respuesta (decisión 88). Falla si no hay.
    protected static Cookie cookieRefresh(ResultActions resultado) {
        Cookie cookie = resultado.andReturn().getResponse().getCookie(RefreshTokenCookie.NOMBRE);
        assertThat(cookie).as("cookie " + RefreshTokenCookie.NOMBRE).isNotNull();
        return cookie;
    }

    // Valor del refresh token de la cookie de la respuesta.
    protected static String refreshTokenDeLaCookie(ResultActions resultado) {
        return cookieRefresh(resultado).getValue();
    }

    // Cookie refresh_token para mandar en un request.
    protected static Cookie conCookieRefresh(String refreshToken) {
        return new Cookie(RefreshTokenCookie.NOMBRE, refreshToken);
    }
}
