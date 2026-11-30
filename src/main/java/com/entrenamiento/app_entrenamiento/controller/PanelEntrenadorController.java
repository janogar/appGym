package com.entrenamiento.app_entrenamiento.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.PanelEntrenadorResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.PanelEntrenadorService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

// Panel del entrenador "Hoy / esta semana" (T83, decisión 125).
@RestController
@RequestMapping("/api/entrenador/panel")
@Tag(name = "Panel del entrenador", description = "Vista de hoy y de la semana de los jugadores activos del entrenador")
public class PanelEntrenadorController {

    private final PanelEntrenadorService panel;

    public PanelEntrenadorController(PanelEntrenadorService panel) {
        this.panel = panel;
    }

    @GetMapping
    @Operation(summary = "Panel de hoy y esta semana del entrenador",
            description = "Devuelve todos los jugadores activos del entrenador con su estado de hoy, cumplimiento semanal, RM nuevos y comentarios sin leer.")
    @ApiResponse(responseCode = "200", description = "El panel del entrenador")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es entrenador")
    public PanelEntrenadorResponse obtener(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return panel.panel(principal.usuarioAutenticado());
    }
}
