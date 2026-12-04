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

import com.entrenamiento.app_entrenamiento.dto.ResultadoCircuitoRequest;
import com.entrenamiento.app_entrenamiento.dto.ResultadoCircuitoResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.ResultadoCircuitoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// Resultado de un circuito del plan asignado (T129, decisión 154). Ligado al
// primer ejercicio del circuito; lo escribe solo el propio jugador (41).
// La lectura va con el plan (GET …/plan).
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/circuito")
@Tag(name = "Resultados del circuito", description = "Resultado de cada circuito del plan asignado")
public class ResultadoCircuitoController {

    private static final String SIN_CREDENCIALES = "Sin credenciales o credenciales incorrectas";
    private static final String PROHIBIDO = "El usuario no es el propio jugador (su entrenador, el ADMIN u otro "
            + "jugador)";
    private static final String NO_ENCONTRADO = "Jugador, plan o ejercicio inexistente, o ejercicio de otro plan";
    private static final String INACTIVO = "El plan no está activo, o el jugador está desactivado";

    private final ResultadoCircuitoService resultados;

    public ResultadoCircuitoController(ResultadoCircuitoService resultados) {
        this.resultados = resultados;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar el resultado de un circuito",
            description = "Ligado al primer ejercicio del circuito, solo en un día de hoy o pasado (según su "
                    + "fechaActual). vueltasCompletadas (>= 1) y duracionSegundos (>= 0) son obligatorios; "
                    + "tiemposVueltas es opcional (si se envía con elementos, debe coincidir con vueltasCompletadas).",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = ResultadoCircuitoRequest.class),
                    examples = @ExampleObject(name = "Circuito de 5 vueltas",
                            value = "{\"vueltasCompletadas\": 5, \"duracionSegundos\": 1112, "
                                    + "\"tiemposVueltas\": [215, 220, 225, 230, 222]}"))))
    @ApiResponse(responseCode = "201", description = "El resultado del circuito registrado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos, ejercicio que no es inicio de circuito o día futuro")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO)
    @ApiResponse(responseCode = "409", description = "El circuito ya tiene un resultado, " + INACTIVO)
    public ResultadoCircuitoResponse registrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId,
            @Valid @RequestBody ResultadoCircuitoRequest request) {
        return resultados.registrar(principal.usuarioAutenticado(), jugadorId, planId, ejercicioId, request);
    }

    @PutMapping
    @Operation(summary = "Editar el resultado de un circuito",
            description = "Hasta 7 días después de la carga; reemplaza vueltas, duración y tiempos por vuelta.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = ResultadoCircuitoRequest.class),
                    examples = @ExampleObject(name = "Circuito editado",
                            value = "{\"vueltasCompletadas\": 5, \"duracionSegundos\": 1100, "
                                    + "\"tiemposVueltas\": [210, 220, 225, 225, 220]}"))))
    @ApiResponse(responseCode = "200", description = "El resultado del circuito editado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos, ejercicio que no es inicio de circuito o "
            + "pasaron más de 7 días desde la carga")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO + ", o el circuito no tiene resultado")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public ResultadoCircuitoResponse editar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId,
            @Valid @RequestBody ResultadoCircuitoRequest request) {
        return resultados.editar(principal.usuarioAutenticado(), jugadorId, planId, ejercicioId, request);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar el resultado de un circuito",
            description = "Hasta 7 días después de la carga.")
    @ApiResponse(responseCode = "204", description = "Resultado del circuito borrado")
    @ApiResponse(responseCode = "400", description = "Ejercicio que no es inicio de circuito o pasaron más de 7 días "
            + "desde la carga")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO + ", o el circuito no tiene resultado")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public void borrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId) {
        resultados.borrar(principal.usuarioAutenticado(), jugadorId, planId, ejercicioId);
    }
}
