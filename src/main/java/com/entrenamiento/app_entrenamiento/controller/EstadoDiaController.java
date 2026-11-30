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

import com.entrenamiento.app_entrenamiento.dto.EstadoDiaRequest;
import com.entrenamiento.app_entrenamiento.dto.EstadoDiaResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.EstadoDiaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// Estado del jugador antes del día del plan asignado ("cómo llega": sueño,
// fatiga y dolor; T86, decisión 128). Lo escribe solo el propio jugador cuando
// tiene activa la función rpe; su entrenador, el ADMIN y otro jugador reciben
// 403 (decisiones 13 y 41). La lectura va con el plan (GET …/plan): cada día
// lleva su estado.
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/estado")
@Tag(name = "Estado del día", description = "Cómo llega el jugador antes del día del plan asignado")
public class EstadoDiaController {

    private static final String SIN_CREDENCIALES = "Sin credenciales o credenciales incorrectas";
    private static final String PROHIBIDO = "El usuario no es el propio jugador (su entrenador, el ADMIN u otro "
            + "jugador)";
    private static final String NO_ENCONTRADO = "Jugador, plan o día inexistente, o día de otro plan";
    private static final String INVALIDO = "Sueño, fatiga o dolor faltantes o fuera de 1 a 5";
    private static final String INACTIVO_O_APAGADO = "El plan no está activo, el jugador está desactivado o la "
            + "función de RPE está apagada";

    private final EstadoDiaService estados;

    public EstadoDiaController(EstadoDiaService estados) {
        this.estados = estados;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar cómo llega el jugador a un día del plan",
            description = "Solo en un día de hoy o pasado (según su fechaActual) y con la función rpe activa; "
                    + "un estado por día.")
    @ApiResponse(responseCode = "201", description = "El estado creado")
    @ApiResponse(responseCode = "400", description = INVALIDO + ", o un día futuro")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO)
    @ApiResponse(responseCode = "409", description = "El día ya tiene un estado, el plan no está activo, el "
            + "jugador está desactivado o la función de RPE está apagada")
    public EstadoDiaResponse crear(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId,
            @Valid @RequestBody EstadoDiaRequest request) {
        return estados.crear(principal.usuarioAutenticado(), jugadorId, planId, diaId, request);
    }

    @PutMapping
    @Operation(summary = "Editar cómo llega el jugador en un día del plan",
            description = "Reemplaza sueño, fatiga y dolor y guarda la fecha de edición (editadoEn).")
    @ApiResponse(responseCode = "200", description = "El estado editado")
    @ApiResponse(responseCode = "400", description = INVALIDO)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO + ", o el día no tiene estado")
    @ApiResponse(responseCode = "409", description = INACTIVO_O_APAGADO)
    public EstadoDiaResponse editar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId,
            @Valid @RequestBody EstadoDiaRequest request) {
        return estados.editar(principal.usuarioAutenticado(), jugadorId, planId, diaId, request);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar cómo llega el jugador en un día del plan")
    @ApiResponse(responseCode = "204", description = "Estado borrado")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO + ", o el día no tiene estado")
    @ApiResponse(responseCode = "409", description = INACTIVO_O_APAGADO)
    public void borrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId) {
        estados.borrar(principal.usuarioAutenticado(), jugadorId, planId, diaId);
    }
}
