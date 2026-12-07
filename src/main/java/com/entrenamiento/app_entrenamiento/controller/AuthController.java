package com.entrenamiento.app_entrenamiento.controller;

import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.entrenamiento.app_entrenamiento.dto.LoginRequest;
import com.entrenamiento.app_entrenamiento.dto.LoginResponse;
import com.entrenamiento.app_entrenamiento.dto.LogoutRequest;
import com.entrenamiento.app_entrenamiento.service.LoginService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

// El refresh token viaja solo en la cookie refresh_token (decisiones 88 y 92).
// La cookie no se declara como parámetro en OpenAPI (hidden) para que no entre
// en los tipos generados de la web.
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticación", description = "Login, renovación del access token y logout")
public class AuthController {

    private final LoginService loginService;

    public AuthController(LoginService loginService) {
        this.loginService = loginService;
    }

    // Público (ver SecurityConfig). El 401 no dice si falló la contraseña o
    // si el usuario no existe o está inactivo.
    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Iniciar sesión (público)",
            description = "Devuelve un access token JWT de 15 minutos y deja el refresh token, de 7 días, en la "
                    + "cookie `refresh_token` (HttpOnly, Secure, SameSite=Strict, Path=/api/auth). El access "
                    + "token se usa como `Authorization: Bearer <accessToken>` (en Swagger, con \"Authorize\"); "
                    + "la cookie la manda el navegador en POST /api/auth/refresh y /logout.")
    @ApiResponse(responseCode = "200", description = "Access token, tipo Bearer y segundos de vida",
            headers = @Header(name = HttpHeaders.SET_COOKIE, description = "Cookie `refresh_token` nueva",
                    schema = @Schema(type = "string")))
    @ApiResponse(responseCode = "401",
            description = "Email o contraseña incorrectos, o usuario inactivo o bloqueado. "
                    + "5 contraseñas incorrectas seguidas bloquean al usuario 15 minutos")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest request) {
        try {
            return RefreshTokenCookie.respuesta(loginService.login(request));
        } catch (AuthenticationException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email o contraseña incorrectos");
        }
    }

    // Público. Rota el refresh token: el usado queda revocado. Si llega uno ya
    // revocado se revocan todos los del usuario (decisión 8). El cuerpo se ignora.
    @PostMapping("/refresh")
    @SecurityRequirements
    @Operation(summary = "Renovar el access token (público)",
            description = "Lee el refresh token de la cookie `refresh_token` y devuelve un access token nuevo, "
                    + "con la cookie rotada. El refresh token usado deja de servir; si se presenta uno ya usado, "
                    + "se revocan todos los del usuario. El cuerpo se ignora.")
    @ApiResponse(responseCode = "200", description = "Access token nuevo",
            headers = @Header(name = HttpHeaders.SET_COOKIE, description = "Cookie `refresh_token` rotada",
                    schema = @Schema(type = "string")))
    @ApiResponse(responseCode = "401",
            description = "Sin cookie, o refresh token inexistente, vencido, revocado o de un usuario inactivo "
                    + "o bloqueado. La respuesta borra la cookie",
            headers = @Header(name = HttpHeaders.SET_COOKIE,
                    description = "Cookie `refresh_token` borrada (Max-Age=0)", schema = @Schema(type = "string")))
    public ResponseEntity<LoginResponse> refresh(
            @Parameter(hidden = true) @CookieValue(name = RefreshTokenCookie.NOMBRE, required = false)
            String refreshToken) {
        Optional<LoginService.Sesion> sesion = refreshToken == null
                ? Optional.empty()
                : loginService.renovar(refreshToken);
        return RefreshTokenCookie.respuesta(sesion.orElseThrow(AuthController::refreshInvalido));
    }

    // Público y siempre 204: no dice si el token existía. Siempre borra la cookie.
    @PostMapping("/logout")
    @SecurityRequirements
    @Operation(summary = "Cerrar sesión (público)",
            description = "Revoca el refresh token de la cookie `refresh_token` y la borra. Responde 204 aunque "
                    + "no haya cookie o el token no exista o ya no sirva. El access token sigue valiendo hasta "
                    + "que vence (15 minutos como máximo). El cuerpo es opcional: `endpointPush` es el endpoint de "
                    + "la suscripción push de este celular, para borrarla (solo si es del dueño del refresh token).")
    @ApiResponse(responseCode = "204", description = "Refresh token revocado",
            headers = @Header(name = HttpHeaders.SET_COOKIE,
                    description = "Cookie `refresh_token` borrada (Max-Age=0)", schema = @Schema(type = "string")))
    public ResponseEntity<Void> logout(
            @Parameter(hidden = true) @CookieValue(name = RefreshTokenCookie.NOMBRE, required = false)
            String refreshToken,
            @RequestBody(required = false) LogoutRequest request) {
        if (refreshToken != null) {
            loginService.logout(refreshToken, request == null ? null : request.endpointPush());
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, RefreshTokenCookie.borrar().toString())
                .build();
    }

    // El mismo 401 en ProblemDetail que antes, más la cookie borrada.
    private static ErrorResponseException refreshInvalido() {
        ErrorResponseException e = new ErrorResponseException(HttpStatus.UNAUTHORIZED,
                ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Refresh token inválido"), null);
        e.getHeaders().add(HttpHeaders.SET_COOKIE, RefreshTokenCookie.borrar().toString());
        return e;
    }
}
