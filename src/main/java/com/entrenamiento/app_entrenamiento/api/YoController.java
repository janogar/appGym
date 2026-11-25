package com.entrenamiento.app_entrenamiento.api;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.UsuarioResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.UsuarioService;

@RestController
@RequestMapping("/api/yo")
public class YoController {

    private final UsuarioService usuarioService;

    public YoController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    // Datos del usuario autenticado.
    @GetMapping
    public UsuarioResponse yo(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return usuarioService.buscarPorId(principal.usuarioAutenticado().id());
    }
}
