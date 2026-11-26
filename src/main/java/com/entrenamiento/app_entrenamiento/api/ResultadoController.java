package com.entrenamiento.app_entrenamiento.api;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.ResultadoSerieRequest;
import com.entrenamiento.app_entrenamiento.dto.ResultadoSerieResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.ResultadoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// Resultados de series del jugador. Solo el propio jugador (decisión 41).
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/dias/{dia}/resultados")
@Tag(name = "Resultados", description = "Resultados de las series del jugador")
public class ResultadoController {

    private final ResultadoService resultadoService;

    public ResultadoController(ResultadoService resultadoService) {
        this.resultadoService = resultadoService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar el resultado de una serie",
            description = "Solo el propio jugador. Bloque y serie se numeran desde 1. "
                    + "Si el peso supera el RM vigente, se guarda un RM nuevo.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = ResultadoSerieRequest.class),
                    examples = @ExampleObject(name = "Serie de repeticiones", value = """
                            {"ejercicioDelDiaId": 12, "bloque": 1, "serie": 2, "peso": 80, "repeticiones": 5}
                            """))))
    @ApiResponse(responseCode = "201", description = "Resultado guardado")
    @ApiResponse(responseCode = "400", description = "Datos negativos o faltantes, o bloque o serie inexistentes")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador")
    @ApiResponse(responseCode = "404", description = "Jugador, día o ejercicio del día inexistente")
    @ApiResponse(responseCode = "409", description = "Esa serie ya está registrada esta semana")
    public ResultadoSerieResponse registrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia,
            @Valid @RequestBody ResultadoSerieRequest request) {
        return resultadoService.registrar(principal.usuarioAutenticado(), jugadorId, dia, request);
    }
}
