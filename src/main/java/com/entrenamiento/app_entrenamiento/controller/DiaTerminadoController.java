package com.entrenamiento.app_entrenamiento.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.DiaTerminadoResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.DiaTerminadoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

// Botón "Día terminado" (T143, decisión 159). Lo toca solo el propio jugador;
// su entrenador, el ADMIN y otro jugador reciben 403 (decisiones 13 y 41).
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/terminado")
@Tag(name = "Día terminado", description = "Botón \"Día terminado\" del jugador en un día del plan asignado")
public class DiaTerminadoController {

    private static final String SIN_CREDENCIALES = "Sin credenciales o credenciales incorrectas";
    private static final String PROHIBIDO = "El usuario no es el propio jugador (su entrenador, el ADMIN u otro "
            + "jugador)";
    private static final String NO_ENCONTRADO = "Jugador, plan o día inexistente, o día de otro plan";
    private static final String FUTURO = "El día todavía no llegó (fecha actual posterior a hoy)";
    private static final String INACTIVO = "El plan no está activo, o el jugador está desactivado";

    private final DiaTerminadoService diaTerminado;

    public DiaTerminadoController(DiaTerminadoService diaTerminado) {
        this.diaTerminado = diaTerminado;
    }

    @PostMapping
    @Operation(summary = "Marcar un día como terminado",
            description = "Solo en un día de hoy o pasado. Avisa al entrenador una sola vez por día; idempotente.")
    @ApiResponse(responseCode = "200", description = "El día terminado, con el instante en que se marcó")
    @ApiResponse(responseCode = "400", description = FUTURO)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO)
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public DiaTerminadoResponse marcar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId) {
        return diaTerminado.marcar(principal.usuarioAutenticado(), jugadorId, planId, diaId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Quitar la marca de día terminado",
            description = "No vuelve a avisar al entrenador; idempotente.")
    @ApiResponse(responseCode = "204", description = "Marca quitada")
    @ApiResponse(responseCode = "400", description = FUTURO)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO)
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public void quitar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId) {
        diaTerminado.quitar(principal.usuarioAutenticado(), jugadorId, planId, diaId);
    }
}
