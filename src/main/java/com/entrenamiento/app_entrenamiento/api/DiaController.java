package com.entrenamiento.app_entrenamiento.api;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.AgregarEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.ConfiguracionEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.DiaDetalleResponse;
import com.entrenamiento.app_entrenamiento.dto.DiaResumenResponse;
import com.entrenamiento.app_entrenamiento.dto.MoverEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.RenombrarDiaRequest;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.EdicionPlanService;
import com.entrenamiento.app_entrenamiento.service.PlanService;

import jakarta.validation.Valid;

// Días del plan del jugador (decisión 41). Lectura: el propio jugador o su
// entrenador. Edición: solo su entrenador.
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/dias")
public class DiaController {

    private final PlanService planService;
    private final EdicionPlanService edicionPlanService;

    public DiaController(PlanService planService, EdicionPlanService edicionPlanService) {
        this.planService = planService;
        this.edicionPlanService = edicionPlanService;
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

    @PatchMapping("/{dia}")
    public DiaDetalleResponse renombrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia,
            @Valid @RequestBody RenombrarDiaRequest request) {
        return edicionPlanService.renombrarDia(principal.usuarioAutenticado(), jugadorId, dia, request);
    }

    @PostMapping("/{dia}/ejercicios")
    @ResponseStatus(HttpStatus.CREATED)
    public DiaDetalleResponse agregarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia,
            @Valid @RequestBody AgregarEjercicioRequest request) {
        return edicionPlanService.agregarEjercicio(principal.usuarioAutenticado(), jugadorId, dia, request);
    }

    @DeleteMapping("/{dia}/ejercicios/{ejercicioDelDiaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia,
            @PathVariable int ejercicioDelDiaId) {
        edicionPlanService.quitarEjercicio(principal.usuarioAutenticado(), jugadorId, dia, ejercicioDelDiaId);
    }

    @PostMapping("/{dia}/ejercicios/{ejercicioDelDiaId}/mover")
    public DiaDetalleResponse moverEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia,
            @PathVariable int ejercicioDelDiaId,
            @Valid @RequestBody MoverEjercicioRequest request) {
        return edicionPlanService.moverEjercicio(
                principal.usuarioAutenticado(), jugadorId, dia, ejercicioDelDiaId, request);
    }

    @PutMapping("/{dia}/ejercicios/{ejercicioDelDiaId}/configuracion")
    public DiaDetalleResponse configurarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia,
            @PathVariable int ejercicioDelDiaId,
            @Valid @RequestBody ConfiguracionEjercicioRequest request) {
        return edicionPlanService.configurarEjercicio(
                principal.usuarioAutenticado(), jugadorId, dia, ejercicioDelDiaId, request);
    }
}
