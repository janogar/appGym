package com.entrenamiento.app_entrenamiento.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;

import com.entrenamiento.app_entrenamiento.dto.LoginResponse;
import com.entrenamiento.app_entrenamiento.service.LoginService;
import com.entrenamiento.app_entrenamiento.service.RefreshTokenService;

// Cookie del refresh token (decisiones 88 y 92): HttpOnly, siempre Secure,
// SameSite=Strict, limitada a /api/auth y con la duración del refresh token.
// La crean login, refresh y POST /api/yo/password; la leen refresh y logout.
public final class RefreshTokenCookie {

    public static final String NOMBRE = "refresh_token";
    public static final String RUTA = "/api/auth";

    private RefreshTokenCookie() {
    }

    public static ResponseCookie crear(String refreshToken) {
        return base(refreshToken).maxAge(RefreshTokenService.DURACION).build();
    }

    // 200 con el cuerpo de la sesión y su refresh token en la cookie.
    public static ResponseEntity<LoginResponse> respuesta(LoginService.Sesion sesion) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, crear(sesion.refreshToken()).toString())
                .body(sesion.respuesta());
    }

    // Misma ruta que la creada, para que el navegador la reemplace y la borre.
    public static ResponseCookie borrar() {
        return base("").maxAge(0).build();
    }

    private static ResponseCookie.ResponseCookieBuilder base(String valor) {
        return ResponseCookie.from(NOMBRE, valor)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(RUTA);
    }
}
