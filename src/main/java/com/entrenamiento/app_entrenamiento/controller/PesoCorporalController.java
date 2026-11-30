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

import com.entrenamiento.app_entrenamiento.dto.CargarPesoCorporalRequest;
import com.entrenamiento.app_entrenamiento.dto.EditarPesoCorporalRequest;
import com.entrenamiento.app_entrenamiento.dto.RegistroPesoCorporalResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.PesoCorporalService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// Peso corporal del jugador (decisión 127). Lectura: el propio jugador, su
// entrenador o el ADMIN. Carga, edición y borrado: solo el propio jugador
// cuando tiene la función activada.
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/peso-corporal")
@Tag(name = "Peso corporal", description = "Registro de peso corporal del jugador")
public class PesoCorporalController {

    private static final String CONFLICTO =
            "El jugador está desactivado o la función de peso corporal está apagada";

    private final PesoCorporalService pesoCorporalService;

    public PesoCorporalController(PesoCorporalService pesoCorporalService) {
        this.pesoCorporalService = pesoCorporalService;
    }

    @GetMapping
    @Operation(summary = "Historial de peso corporal del jugador",
            description = "Ordenado del más nuevo al más viejo (el primero es el vigente). "
                    + "Lo ven el propio jugador, su entrenador y el ADMIN, también con la función apagada.")
    @ApiResponse(responseCode = "200", description = "Lista de registros de peso corporal")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador, su entrenador ni el ADMIN")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente")
    public List<RegistroPesoCorporalResponse> listar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId) {
        return pesoCorporalService.listar(principal.usuarioAutenticado(), jugadorId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cargar un peso corporal",
            description = "Solo el propio jugador con la función activada. Sin fecha, se toma la de hoy.")
    @ApiResponse(responseCode = "201", description = "Peso corporal guardado")
    @ApiResponse(responseCode = "400", description = "Peso faltante o menor o igual a 0, o fecha futura")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente")
    @ApiResponse(responseCode = "409", description = CONFLICTO)
    public RegistroPesoCorporalResponse cargar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @Valid @RequestBody CargarPesoCorporalRequest request) {
        return pesoCorporalService.cargar(principal.usuarioAutenticado(), jugadorId, request);
    }

    @PutMapping("/{pesoId}")
    @Operation(summary = "Editar un registro de peso corporal",
            description = "Solo el propio jugador con la función activada, sin plazo.")
    @ApiResponse(responseCode = "200", description = "Peso corporal editado")
    @ApiResponse(responseCode = "400", description = "Peso faltante o menor o igual a 0, o fecha faltante o futura")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente, o registro inexistente o de otro jugador")
    @ApiResponse(responseCode = "409", description = CONFLICTO)
    public RegistroPesoCorporalResponse editar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int pesoId,
            @Valid @RequestBody EditarPesoCorporalRequest request) {
        return pesoCorporalService.editar(principal.usuarioAutenticado(), jugadorId, pesoId, request);
    }

    @DeleteMapping("/{pesoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar un registro de peso corporal",
            description = "Solo el propio jugador con la función activada, sin plazo.")
    @ApiResponse(responseCode = "204", description = "Peso corporal borrado")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente, o registro inexistente o de otro jugador")
    @ApiResponse(responseCode = "409", description = CONFLICTO)
    public void borrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int pesoId) {
        pesoCorporalService.borrar(principal.usuarioAutenticado(), jugadorId, pesoId);
    }
}
