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

// Progreso del jugador (decisión 41): lo lee el propio jugador o su entrenador.
@RestController
@RequestMapping("/api/jugadores/{jugadorId}")
public class ProgresoController {

    private final ProgresoService progresoService;

    public ProgresoController(ProgresoService progresoService) {
        this.progresoService = progresoService;
    }

    @GetMapping("/dias/{dia}/resumen")
    public ResumenDiaResponse resumenDelDia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia) {
        return progresoService.resumenDelDia(principal.usuarioAutenticado(), jugadorId, dia);
    }

    @GetMapping("/resultados")
    public List<ResultadoHistorialResponse> historial(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId) {
        return progresoService.historial(principal.usuarioAutenticado(), jugadorId);
    }

    @GetMapping("/estadisticas")
    public EstadisticasJugadorResponse estadisticas(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId) {
        return progresoService.estadisticas(principal.usuarioAutenticado(), jugadorId);
    }

    @GetMapping("/ejercicios/{ejercicioId}/historial")
    public HistorialEjercicioResponse historialDeEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int ejercicioId) {
        return progresoService.historialDeEjercicio(principal.usuarioAutenticado(), jugadorId, ejercicioId);
    }
}
