package com.entrenamiento.app_entrenamiento.api;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.SemanaResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.EdicionPlanService;

// Semanas del jugador. Abrir una nueva es escritura del plan: su entrenador (decisión 41).
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/semanas")
public class SemanaController {

    private final EdicionPlanService edicionPlanService;

    public SemanaController(EdicionPlanService edicionPlanService) {
        this.edicionPlanService = edicionPlanService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SemanaResponse nuevaSemana(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId) {
        return edicionPlanService.nuevaSemana(principal.usuarioAutenticado(), jugadorId);
    }
}
