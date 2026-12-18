package com.entrenamiento.app_entrenamiento.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.AvisoResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.AvisoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

// Avisos del usuario autenticado (T143, decisión 159): cada uno ve y marca
// leídos solo los suyos.
@RestController
@RequestMapping("/api/yo/avisos")
@Tag(name = "Avisos", description = "Avisos del entrenador y del jugador")
public class AvisoController {

    private static final String SIN_CREDENCIALES = "Sin credenciales o credenciales incorrectas";

    private final AvisoService avisos;

    public AvisoController(AvisoService avisos) {
        this.avisos = avisos;
    }

    @GetMapping
    @Operation(summary = "Avisos del usuario autenticado",
            description = "Del más nuevo al más viejo; se borran a los 90 días.")
    @ApiResponse(responseCode = "200", description = "Los avisos del usuario autenticado")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    public List<AvisoResponse> listar(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return avisos.listar(principal.usuarioAutenticado());
    }

    @PostMapping("/{id}/leido")
    @Operation(summary = "Marcar un aviso como leído", description = "Solo su destinatario; idempotente.")
    @ApiResponse(responseCode = "200", description = "El aviso marcado como leído")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "El aviso es de otro usuario")
    @ApiResponse(responseCode = "404", description = "Aviso inexistente")
    public AvisoResponse marcarLeido(@AuthenticationPrincipal UsuarioPrincipal principal, @PathVariable int id) {
        return avisos.marcarLeido(principal.usuarioAutenticado(), id);
    }

    @PostMapping("/leidos")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Marcar todos los avisos como leídos",
            description = "Solo los del usuario autenticado; idempotente.")
    @ApiResponse(responseCode = "204", description = "Los avisos sin leer quedaron leídos")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    public void marcarTodosLeidos(@AuthenticationPrincipal UsuarioPrincipal principal) {
        avisos.marcarTodosLeidos(principal.usuarioAutenticado());
    }
}
