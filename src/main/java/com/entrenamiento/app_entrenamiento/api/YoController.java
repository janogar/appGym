package com.entrenamiento.app_entrenamiento.api;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.UsuarioResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.UsuarioService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/yo")
@Tag(name = "Usuarios", description = "Registro, usuario autenticado y jugadores del entrenador")
public class YoController {

    private final UsuarioService usuarioService;

    public YoController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    // Datos del usuario autenticado.
    @GetMapping
    @Operation(summary = "Datos del usuario autenticado")
    @ApiResponse(responseCode = "200", description = "El usuario autenticado")
    @ApiResponse(responseCode = "401", description = "Sin credenciales, credenciales incorrectas o usuario inactivo")
    public UsuarioResponse yo(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return usuarioService.buscarPorId(principal.usuarioAutenticado().id());
    }
}
