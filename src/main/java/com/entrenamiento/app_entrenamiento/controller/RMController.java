package com.entrenamiento.app_entrenamiento.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.CargarRMRequest;
import com.entrenamiento.app_entrenamiento.dto.EditarRMRequest;
import com.entrenamiento.app_entrenamiento.dto.RMEjercicioResponse;
import com.entrenamiento.app_entrenamiento.dto.RegistroRMResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.RegistroRMService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// RM del jugador (decisión 41). Lectura: el propio jugador, su entrenador o el ADMIN.
// Carga, edición y borrado: solo el propio jugador (decisión 79).
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/rm")
@Tag(name = "RM", description = "Repetición máxima del jugador por ejercicio")
public class RMController {

    private static final String DESACTIVADO = "El jugador está desactivado: sus datos son solo de lectura";

    private final RegistroRMService registroRMService;

    public RMController(RegistroRMService registroRMService) {
        this.registroRMService = registroRMService;
    }

    @GetMapping
    @Operation(summary = "RM vigente e historial por ejercicio",
            description = "Lo ven el propio jugador, su entrenador y el ADMIN.")
    @ApiResponse(responseCode = "200", description = "RM por ejercicio")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador, su entrenador ni el ADMIN")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente")
    public List<RMEjercicioResponse> listar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId) {
        return registroRMService.listar(principal.usuarioAutenticado(), jugadorId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cargar un RM", description = "Solo el propio jugador. Sin fecha, se toma la de hoy.")
    @ApiResponse(responseCode = "201", description = "RM guardado")
    @ApiResponse(responseCode = "400", description = "Peso faltante o menor o igual a 0, o fecha futura")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador")
    @ApiResponse(responseCode = "404", description = "Jugador o ejercicio inexistente")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public RegistroRMResponse cargar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @Valid @RequestBody CargarRMRequest request) {
        return registroRMService.cargar(principal.usuarioAutenticado(), jugadorId, request);
    }

    @PutMapping("/{rmId}")
    @Operation(summary = "Editar un RM",
            description = "Solo el propio jugador, sin plazo. Reemplaza peso y fecha; el ejercicio no cambia.")
    @ApiResponse(responseCode = "200", description = "RM editado")
    @ApiResponse(responseCode = "400", description = "Peso faltante o menor o igual a 0, o fecha faltante o futura")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente, o RM inexistente o de otro jugador")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public RegistroRMResponse editar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int rmId,
            @Valid @RequestBody EditarRMRequest request) {
        return registroRMService.editar(principal.usuarioAutenticado(), jugadorId, rmId, request);
    }

    @DeleteMapping("/{rmId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar un RM", description = "Solo el propio jugador, sin plazo.")
    @ApiResponse(responseCode = "204", description = "RM borrado")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente, o RM inexistente o de otro jugador")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public void borrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int rmId) {
        registroRMService.borrar(principal.usuarioAutenticado(), jugadorId, rmId);
    }
}
