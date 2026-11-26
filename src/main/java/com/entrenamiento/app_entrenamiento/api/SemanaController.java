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

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

// Semanas del jugador. Abrir una nueva es escritura del plan: su entrenador (decisión 41).
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/semanas")
@Tag(name = "Semanas", description = "Semanas de entrenamiento del jugador")
public class SemanaController {

    private final EdicionPlanService edicionPlanService;

    public SemanaController(EdicionPlanService edicionPlanService) {
        this.edicionPlanService = edicionPlanService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Abrir una semana nueva", description = "Solo su entrenador. Cierra la semana activa y abre la siguiente.")
    @ApiResponse(responseCode = "201", description = "Semana creada")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el entrenador del jugador")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente")
    public SemanaResponse nuevaSemana(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId) {
        return edicionPlanService.nuevaSemana(principal.usuarioAutenticado(), jugadorId);
    }
}
