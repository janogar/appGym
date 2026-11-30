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

import com.entrenamiento.app_entrenamiento.dto.ComentarioDiaRequest;
import com.entrenamiento.app_entrenamiento.dto.ComentarioDiaResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.ComentarioDiaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// Comentario del jugador por día del plan asignado (T32, decisión 36). Lo
// escribe solo el propio jugador; su entrenador, el ADMIN y otro jugador
// reciben 403 (decisiones 13 y 41). La lectura va con el plan (GET …/plan):
// cada día lleva su comentario.
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/comentario")
@Tag(name = "Comentarios del plan", description = "Comentario del jugador por día del plan asignado")
public class ComentarioDiaController {

    private static final String SIN_CREDENCIALES = "Sin credenciales o credenciales incorrectas";
    private static final String PROHIBIDO = "El usuario no es el propio jugador (su entrenador, el ADMIN u otro "
            + "jugador)";
    private static final String NO_ENCONTRADO = "Jugador, plan o día inexistente, o día de otro plan";
    private static final String INVALIDO = "Texto vacío o de más de 1000 caracteres";
    private static final String INACTIVO = "El plan no está activo, o el jugador está desactivado";

    private final ComentarioDiaService comentarios;

    public ComentarioDiaController(ComentarioDiaService comentarios) {
        this.comentarios = comentarios;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Comentar un día del plan",
            description = "Solo en un día de hoy o pasado (según su fechaActual); un comentario por día.")
    @ApiResponse(responseCode = "201", description = "El comentario creado")
    @ApiResponse(responseCode = "400", description = INVALIDO + ", o un día futuro")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO)
    @ApiResponse(responseCode = "409", description = "El día ya tiene un comentario, el plan no está activo o el "
            + "jugador está desactivado")
    public ComentarioDiaResponse crear(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId,
            @Valid @RequestBody ComentarioDiaRequest request) {
        return comentarios.crear(principal.usuarioAutenticado(), jugadorId, planId, diaId, request);
    }

    @PutMapping
    @Operation(summary = "Editar el comentario de un día",
            description = "Reemplaza el texto y guarda la fecha de edición (editadoEn).")
    @ApiResponse(responseCode = "200", description = "El comentario editado")
    @ApiResponse(responseCode = "400", description = INVALIDO)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO + ", o el día no tiene comentario")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public ComentarioDiaResponse editar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId,
            @Valid @RequestBody ComentarioDiaRequest request) {
        return comentarios.editar(principal.usuarioAutenticado(), jugadorId, planId, diaId, request);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar el comentario de un día")
    @ApiResponse(responseCode = "204", description = "Comentario borrado")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO + ", o el día no tiene comentario")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public void borrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId) {
        comentarios.borrar(principal.usuarioAutenticado(), jugadorId, planId, diaId);
    }

    @PostMapping("/leido")
    @Operation(summary = "Marcar como leído el comentario de un día",
            description = "Solo el entrenador del jugador; idempotente.")
    @ApiResponse(responseCode = "200", description = "El comentario marcado como leído")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "El usuario no es el entrenador del jugador")
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO + ", o el día no tiene comentario")
    @ApiResponse(responseCode = "409", description = "El jugador está desactivado")
    public ComentarioDiaResponse marcarLeido(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId) {
        return comentarios.marcarLeido(principal.usuarioAutenticado(), jugadorId, planId, diaId);
    }
}
