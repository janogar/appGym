package com.entrenamiento.app_entrenamiento.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.HistorialEjercicioPlanResponse;
import com.entrenamiento.app_entrenamiento.dto.ProgresoPlanResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.ProgresoPlanService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

// Progreso sobre el plan asignado (T31, decisión 76). Leen el jugador, su
// entrenador y el ADMIN (decisiones 13 y 41).
@RestController
@RequestMapping("/api/jugadores/{jugadorId}")
@Tag(name = "Progreso del plan", description = "Cumplimiento, volumen y peso máximo sobre el plan asignado")
public class ProgresoPlanController {

    private static final String SIN_CREDENCIALES = "Sin credenciales o credenciales incorrectas";
    private static final String PROHIBIDO = "Jugador de otro entrenador, u otro jugador";

    private final ProgresoPlanService progreso;

    public ProgresoPlanController(ProgresoPlanService progreso) {
        this.progreso = progreso;
    }

    @GetMapping("/planes/{planId}/progreso")
    @Operation(summary = "Progreso de un plan: cumplimiento y volumen por semana ISO",
            description = "Cumplimiento: series hechas sobre planificadas de los días con fechaActual hasta hoy, "
                    + "también las SIN_CARGA (porcentaje null si todavía no hay ninguna). Por semana ISO (lunes a "
                    + "domingo): el mismo cumplimiento y el volumen (peso × repeticiones) de los resultados con fecha "
                    + "en esa semana, sin las series SIN_CARGA. También para un plan inactivo.")
    @ApiResponse(responseCode = "200", description = "El progreso del plan")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador inexistente, o plan inexistente o de otro jugador")
    public ProgresoPlanResponse delPlan(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId) {
        return progreso.delPlan(principal.usuarioAutenticado(), jugadorId, planId);
    }

    @GetMapping("/progreso/ejercicios/{ejercicioId}")
    @Operation(summary = "Historial y peso máximo del jugador en un ejercicio",
            description = "Todos sus resultados sobre el plan asignado, de cualquier plan y también los de series "
                    + "que el entrenador quitó (serieId y planId null), del más nuevo al más viejo. pesoMaximo sale "
                    + "de los resultados, no de los RM; null sin resultados.")
    @ApiResponse(responseCode = "200", description = "El historial del ejercicio")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador o ejercicio inexistente")
    public HistorialEjercicioPlanResponse historialDeEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int ejercicioId) {
        return progreso.historialDeEjercicio(principal.usuarioAutenticado(), jugadorId, ejercicioId);
    }
}
