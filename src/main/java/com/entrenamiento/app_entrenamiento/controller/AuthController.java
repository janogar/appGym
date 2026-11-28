package com.entrenamiento.app_entrenamiento.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.entrenamiento.app_entrenamiento.dto.LoginRequest;
import com.entrenamiento.app_entrenamiento.dto.LoginResponse;
import com.entrenamiento.app_entrenamiento.dto.RefreshTokenRequest;
import com.entrenamiento.app_entrenamiento.service.LoginService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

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
            description = "Devuelve un access token JWT de 15 minutos y un refresh token de 7 días. "
                    + "El access token se usa como `Authorization: Bearer <accessToken>` (en Swagger, "
                    + "con \"Authorize\"); el refresh token, en POST /api/auth/refresh y /logout.")
    @ApiResponse(responseCode = "200", description = "Access token, tipo Bearer, segundos de vida y refresh token")
    @ApiResponse(responseCode = "401",
            description = "Email o contraseña incorrectos, o usuario inactivo o bloqueado. "
                    + "5 contraseñas incorrectas seguidas bloquean al usuario 15 minutos")
    public LoginResponse login(@RequestBody LoginRequest request) {
        try {
            return loginService.login(request);
        } catch (AuthenticationException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email o contraseña incorrectos");
        }
    }

    // Público. Rota el refresh token: el usado queda revocado. Si llega uno ya
    // revocado se revocan todos los del usuario (decisión 8).
    @PostMapping("/refresh")
    @SecurityRequirements
    @Operation(summary = "Renovar el access token (público)",
            description = "Recibe un refresh token y devuelve un par nuevo (access token y refresh token). "
                    + "El refresh token usado deja de servir; si se presenta uno ya usado, se revocan "
                    + "todos los del usuario.")
    @ApiResponse(responseCode = "200", description = "Access token y refresh token nuevos")
    @ApiResponse(responseCode = "401",
            description = "Refresh token inexistente, vencido, revocado o de un usuario inactivo o bloqueado")
    public LoginResponse refresh(@RequestBody RefreshTokenRequest request) {
        return loginService.renovar(request.refreshToken())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token inválido"));
    }

    // Público y siempre 204: no dice si el token existía.
    @PostMapping("/logout")
    @SecurityRequirements
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cerrar sesión (público)",
            description = "Revoca el refresh token. Responde 204 aunque el token no exista o ya no sirva. "
                    + "El access token sigue valiendo hasta que vence (15 minutos como máximo).")
    @ApiResponse(responseCode = "204", description = "Refresh token revocado")
    public void logout(@RequestBody RefreshTokenRequest request) {
        loginService.logout(request.refreshToken());
    }
}
