package com.entrenamiento.app_entrenamiento.api;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.DiaDetalleResponse;
import com.entrenamiento.app_entrenamiento.dto.DiaResumenResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.PlanService;

// Lectura del plan del jugador: el propio jugador o su entrenador (decisión 41).
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/dias")
public class DiaController {

    private final PlanService planService;

    public DiaController(PlanService planService) {
        this.planService = planService;
    }

    @GetMapping
    public List<DiaResumenResponse> dias(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId) {
        return planService.listarDias(principal.usuarioAutenticado(), jugadorId);
    }

    @GetMapping("/{dia}")
    public DiaDetalleResponse dia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia) {
        return planService.obtenerDia(principal.usuarioAutenticado(), jugadorId, dia);
    }
}
