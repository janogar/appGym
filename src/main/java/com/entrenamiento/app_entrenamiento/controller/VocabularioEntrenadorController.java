package com.entrenamiento.app_entrenamiento.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.VocabularioEntrenadorResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.VocabularioEntrenadorService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

// Vocabulario aprendido por el entrenador al armar planes (decisión 140).
@RestController
@RequestMapping("/api/entrenador/vocabulario")
@Tag(name = "Vocabulario del entrenador", description = "Vocabulario aprendido por el entrenador al armar planes")
public class VocabularioEntrenadorController {

    private final VocabularioEntrenadorService service;

    public VocabularioEntrenadorController(VocabularioEntrenadorService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Listar el vocabulario aprendido del entrenador",
            description = "Devuelve las parejas texto-ejercicio aprendidas por el entrenador autenticado.")
    @ApiResponse(responseCode = "200", description = "El vocabulario aprendido del entrenador")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es entrenador")
    public List<VocabularioEntrenadorResponse> listar(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return service.listar(principal.usuarioAutenticado());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar una entrada del vocabulario aprendido",
            description = "Elimina una pareja texto-ejercicio aprendida por el entrenador autenticado.")
    @ApiResponse(responseCode = "204", description = "Entrada borrada")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es entrenador")
    @ApiResponse(responseCode = "404", description = "Entrada de vocabulario no encontrada")
    public void borrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        service.borrar(principal.usuarioAutenticado(), id);
    }
}
