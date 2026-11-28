package com.entrenamiento.app_entrenamiento.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.CodigoInvitacionResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.CodigoInvitacionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

// Códigos de invitación del entrenador autenticado (decisión 16).
@RestController
@RequestMapping("/api/codigos-invitacion")
@Tag(name = "Códigos de invitación")
public class CodigoInvitacionController {

    private final CodigoInvitacionService codigoInvitacionService;

    public CodigoInvitacionController(CodigoInvitacionService codigoInvitacionService) {
        this.codigoInvitacionService = codigoInvitacionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Generar un código de invitación",
            description = "De un solo uso; vence a los 7 días. Sirve para que un jugador se registre "
                    + "como jugador del entrenador autenticado.")
    @ApiResponse(responseCode = "201", description = "Código creado, en estado PENDIENTE")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ENTRENADOR")
    public CodigoInvitacionResponse generar(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return codigoInvitacionService.generar(principal.usuarioAutenticado());
    }

    @GetMapping
    @Operation(summary = "Códigos del entrenador autenticado, del más nuevo al más viejo")
    @ApiResponse(responseCode = "200", description = "Lista de códigos con su estado")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ENTRENADOR")
    public List<CodigoInvitacionResponse> listar(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return codigoInvitacionService.listar(principal.usuarioAutenticado());
    }

    @PostMapping("/{id}/revocar")
    @Operation(summary = "Revocar un código de invitación propio",
            description = "Uno ya revocado o vencido queda como está.")
    @ApiResponse(responseCode = "200", description = "El código, revocado")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ENTRENADOR")
    @ApiResponse(responseCode = "404", description = "Código inexistente o de otro entrenador")
    @ApiResponse(responseCode = "409", description = "El código ya se usó")
    public CodigoInvitacionResponse revocar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        return codigoInvitacionService.revocar(principal.usuarioAutenticado(), id);
    }
}
