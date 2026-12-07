package com.entrenamiento.app_entrenamiento.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.SensacionDiaRequest;
import com.entrenamiento.app_entrenamiento.dto.SensacionDiaResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.SensacionDiaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// Sensación del jugador al terminar el día del plan asignado (cansancio,
// esfuerzo de la sesión, dolor y zonas; T149, decisión 160). Lo escribe solo
// el propio jugador cuando tiene activa la función rpe; su entrenador, el
// ADMIN y otro jugador reciben 403 (decisiones 13 y 41). La lectura va con el
// plan (GET …/plan): cada día lleva su sensación.
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/sensacion")
@Tag(name = "Sensación del día", description = "Cómo terminó el jugador el día del plan asignado")
public class SensacionDiaController {

    private static final String SIN_CREDENCIALES = "Sin credenciales o credenciales incorrectas";
    private static final String PROHIBIDO = "El usuario no es el propio jugador (su entrenador, el ADMIN u otro "
            + "jugador)";
    private static final String NO_ENCONTRADO = "Jugador, plan o día inexistente, o día de otro plan";
    private static final String INVALIDO = "Cansancio, esfuerzo o dolor faltantes o fuera de rango (esfuerzo de 1 a 10, "
            + "los otros de 1 a 5), una zona desconocida o zonas con dolor 1";
    private static final String INACTIVO_O_APAGADO = "El plan no está activo, el jugador está desactivado o la "
            + "función de RPE está apagada";

    private final SensacionDiaService sensaciones;

    public SensacionDiaController(SensacionDiaService sensaciones) {
        this.sensaciones = sensaciones;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar cómo terminó el jugador un día del plan",
            description = "Solo en un día de hoy o pasado (según su fechaActual) y con la función rpe activa; "
                    + "una sensación por día.")
    @ApiResponse(responseCode = "201", description = "La sensación creada")
    @ApiResponse(responseCode = "400", description = INVALIDO + ", o un día futuro")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO)
    @ApiResponse(responseCode = "409", description = "El día ya tiene una sensación, el plan no está activo, el "
            + "jugador está desactivado o la función de RPE está apagada")
    public SensacionDiaResponse crear(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId,
            @Valid @RequestBody SensacionDiaRequest request) {
        return sensaciones.crear(principal.usuarioAutenticado(), jugadorId, planId, diaId, request);
    }

    @PutMapping
    @Operation(summary = "Editar cómo terminó el jugador un día del plan",
            description = "Reemplaza cansancio, esfuerzo, dolor y zonas y guarda la fecha de edición (editadoEn).")
    @ApiResponse(responseCode = "200", description = "La sensación editada")
    @ApiResponse(responseCode = "400", description = INVALIDO)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO + ", o el día no tiene sensación")
    @ApiResponse(responseCode = "409", description = INACTIVO_O_APAGADO)
    public SensacionDiaResponse editar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId,
            @Valid @RequestBody SensacionDiaRequest request) {
        return sensaciones.editar(principal.usuarioAutenticado(), jugadorId, planId, diaId, request);
    }

    @PostMapping("/leido")
    @Operation(summary = "Marcar como leída la sensación de un día",
            description = "Solo el entrenador del jugador; idempotente.")
    @ApiResponse(responseCode = "200", description = "La sensación marcada como leída")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "El usuario no es el entrenador del jugador")
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO + ", o el día no tiene sensación")
    @ApiResponse(responseCode = "409", description = "El jugador está desactivado")
    public SensacionDiaResponse marcarLeidoSensacion(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId) {
        return sensaciones.marcarLeido(principal.usuarioAutenticado(), jugadorId, planId, diaId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar cómo terminó el jugador un día del plan")
    @ApiResponse(responseCode = "204", description = "Sensación borrada")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO + ", o el día no tiene sensación")
    @ApiResponse(responseCode = "409", description = INACTIVO_O_APAGADO)
    public void borrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId) {
        sensaciones.borrar(principal.usuarioAutenticado(), jugadorId, planId, diaId);
    }
}
