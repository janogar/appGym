package com.entrenamiento.app_entrenamiento.api;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.entrenamiento.app_entrenamiento.dto.LoginRequest;
import com.entrenamiento.app_entrenamiento.dto.LoginResponse;
import com.entrenamiento.app_entrenamiento.service.LoginService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticación", description = "Login con email y contraseña")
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
            description = "Devuelve un access token JWT de 15 minutos. Se usa como "
                    + "`Authorization: Bearer <accessToken>` (en Swagger, con \"Authorize\").")
    @ApiResponse(responseCode = "200", description = "Access token, tipo Bearer y segundos de vida")
    @ApiResponse(responseCode = "401", description = "Email o contraseña incorrectos, o usuario inactivo")
    public LoginResponse login(@RequestBody LoginRequest request) {
        try {
            return loginService.login(request);
        } catch (AuthenticationException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email o contraseña incorrectos");
        }
    }
}
