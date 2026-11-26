package com.entrenamiento.app_entrenamiento.api;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.EstadisticasJugadorResponse;
import com.entrenamiento.app_entrenamiento.dto.HistorialEjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.ResultadoHistorialResponse;
import com.entrenamiento.app_entrenamiento.dto.ResumenDiaResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.ProgresoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

// Progreso del jugador (decisión 41): lo lee el propio jugador o su entrenador.
@RestController
@RequestMapping("/api/jugadores/{jugadorId}")
@Tag(name = "Progreso", description = "Resumen, historial y estadísticas del jugador (lo ven él y su entrenador)")
public class ProgresoController {

    private final ProgresoService progresoService;

    public ProgresoController(ProgresoService progresoService) {
        this.progresoService = progresoService;
    }

    @GetMapping("/dias/{dia}/resumen")
    @Operation(summary = "Resumen de un día: series de la semana activa y volumen de hoy")
    @ApiResponse(responseCode = "200", description = "Resumen del día")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador ni su entrenador")
    @ApiResponse(responseCode = "404", description = "Jugador o día inexistente")
    public ResumenDiaResponse resumenDelDia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia) {
        return progresoService.resumenDelDia(principal.usuarioAutenticado(), jugadorId, dia);
    }

    @GetMapping("/resultados")
    @Operation(summary = "Historial de resultados del jugador")
    @ApiResponse(responseCode = "200", description = "Resultados registrados")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador ni su entrenador")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente")
    public List<ResultadoHistorialResponse> historial(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId) {
        return progresoService.historial(principal.usuarioAutenticado(), jugadorId);
    }

    @GetMapping("/estadisticas")
    @Operation(summary = "Estadísticas del jugador")
    @ApiResponse(responseCode = "200", description = "Estadísticas")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador ni su entrenador")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente")
    public EstadisticasJugadorResponse estadisticas(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId) {
        return progresoService.estadisticas(principal.usuarioAutenticado(), jugadorId);
    }

    @GetMapping("/ejercicios/{ejercicioId}/historial")
    @Operation(summary = "Historial del jugador en un ejercicio del catálogo")
    @ApiResponse(responseCode = "200", description = "Resultados del ejercicio")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador ni su entrenador")
    @ApiResponse(responseCode = "404", description = "Jugador o ejercicio inexistente")
    public HistorialEjercicioResponse historialDeEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int ejercicioId) {
        return progresoService.historialDeEjercicio(principal.usuarioAutenticado(), jugadorId, ejercicioId);
    }
}
