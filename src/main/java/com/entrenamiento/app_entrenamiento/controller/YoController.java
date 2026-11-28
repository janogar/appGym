package com.entrenamiento.app_entrenamiento.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.CambiarPasswordRequest;
import com.entrenamiento.app_entrenamiento.dto.LoginResponse;
import com.entrenamiento.app_entrenamiento.dto.UsuarioResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.LoginService;
import com.entrenamiento.app_entrenamiento.service.PasswordService;
import com.entrenamiento.app_entrenamiento.service.UsuarioService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/yo")
@Tag(name = "Usuarios", description = "Registro, usuario autenticado y jugadores del entrenador")
public class YoController {

    private final UsuarioService usuarioService;
    private final PasswordService passwordService;
    private final LoginService loginService;

    public YoController(UsuarioService usuarioService, PasswordService passwordService, LoginService loginService) {
        this.usuarioService = usuarioService;
        this.passwordService = passwordService;
        this.loginService = loginService;
    }

    // Datos del usuario autenticado.
    @GetMapping
    @Operation(summary = "Datos del usuario autenticado")
    @ApiResponse(responseCode = "200", description = "El usuario autenticado")
    @ApiResponse(responseCode = "401", description = "Sin credenciales, credenciales incorrectas o usuario inactivo")
    public UsuarioResponse yo(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return usuarioService.buscarPorId(principal.usuarioAutenticado().id());
    }

    // Único endpoint autenticado que responde con debeCambiarPassword=true
    // (ver SecurityConfig). Devuelve un access token nuevo, ya sin esa
    // restricción, y la cookie refresh_token nueva (decisión 88).
    @PostMapping("/password")
    @Operation(summary = "Cambiar la contraseña propia",
            description = "Recibe la contraseña actual y la nueva (al menos 10 caracteres). Revoca todos los "
                    + "refresh tokens del usuario y devuelve un access token nuevo, en el mismo formato que el "
                    + "login, con una cookie `refresh_token` nueva. Con debeCambiarPassword=true es, junto con "
                    + "el logout, lo único que responde: el resto de /api/** da 403 hasta cambiar la contraseña.")
    @ApiResponse(responseCode = "200", description = "Contraseña cambiada; access token nuevo",
            headers = @Header(name = HttpHeaders.SET_COOKIE, description = "Cookie `refresh_token` nueva",
                    schema = @Schema(type = "string")))
    @ApiResponse(responseCode = "400", description = "Contraseña actual incorrecta o nueva demasiado corta")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    public ResponseEntity<LoginResponse> cambiarPassword(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @RequestBody CambiarPasswordRequest request) {
        UsuarioAutenticado autenticado = principal.usuarioAutenticado();
        passwordService.cambiar(autenticado, request);
        return RefreshTokenCookie.respuesta(loginService.nuevaSesion(autenticado.id(), autenticado.rol()));
    }
}
