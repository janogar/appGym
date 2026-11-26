package com.entrenamiento.app_entrenamiento.api;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.CargarRMRequest;
import com.entrenamiento.app_entrenamiento.dto.RMEjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.RegistroRMResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.RegistroRMService;

import jakarta.validation.Valid;

// RM del jugador (decisión 41). Lectura: el propio jugador o su entrenador.
// Carga: solo el propio jugador.
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/rm")
public class RMController {

    private final RegistroRMService registroRMService;

    public RMController(RegistroRMService registroRMService) {
        this.registroRMService = registroRMService;
    }

    @GetMapping
    public List<RMEjercicioResponse> listar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId) {
        return registroRMService.listar(principal.usuarioAutenticado(), jugadorId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegistroRMResponse cargar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @Valid @RequestBody CargarRMRequest request) {
        return registroRMService.cargar(principal.usuarioAutenticado(), jugadorId, request);
    }
}
