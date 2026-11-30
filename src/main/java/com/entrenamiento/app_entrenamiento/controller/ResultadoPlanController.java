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

import com.entrenamiento.app_entrenamiento.dto.ResultadoPlanRequest;
import com.entrenamiento.app_entrenamiento.dto.ResultadoPlanResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.ResultadoPlanService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// Resultado de una serie del plan asignado (T30, decisión 75). Lo escribe solo
// el propio jugador; su entrenador, el ADMIN y otro jugador reciben 403
// (decisiones 13, 32 y 41). La lectura va con el plan (GET …/plan).
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/planes/{planId}/series/{serieId}/resultado")
@Tag(name = "Resultados del plan", description = "Resultado de cada serie del plan asignado")
public class ResultadoPlanController {

    private static final String SIN_CREDENCIALES = "Sin credenciales o credenciales incorrectas";
    private static final String PROHIBIDO = "El usuario no es el propio jugador (su entrenador, el ADMIN u otro "
            + "jugador)";
    private static final String NO_ENCONTRADO = "Jugador, plan o serie inexistente, o serie de otro plan";
    private static final String INACTIVO = "El plan no está activo, o el jugador está desactivado";
    private static final String RM = "Una serie de 1 repetición con más peso que el RM vigente del ejercicio sube "
            + "el RM (rmActualizado) y queda en la auditoría; las de más repeticiones no lo tocan.";

    private final ResultadoPlanService resultados;

    public ResultadoPlanController(ResultadoPlanService resultados) {
        this.resultados = resultados;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar el resultado de una serie",
            description = "Solo en un día de hoy o pasado (según su fechaActual). Peso y repeticiones son "
                    + "obligatorios; repeticionesParte2, duracionSegundos, alturaSaltoCm y rpe (1 a 10, solo con "
                    + "la función rpe activa), opcionales. " + RM,
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = ResultadoPlanRequest.class),
                    examples = @ExampleObject(name = "Peso y repeticiones",
                            value = "{\"peso\": 80, \"repeticiones\": 8}"))))
    @ApiResponse(responseCode = "201", description = "El resultado registrado, con rmActualizado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos o un día futuro")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO)
    @ApiResponse(responseCode = "409", description = "La serie ya tiene un resultado, el plan no está activo, el "
            + "jugador está desactivado o se envió rpe con la función apagada")
    public ResultadoPlanResponse registrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int serieId,
            @Valid @RequestBody ResultadoPlanRequest request) {
        return resultados.registrar(principal.usuarioAutenticado(), jugadorId, planId, serieId, request);
    }

    @PutMapping
    @Operation(summary = "Editar el resultado de una serie",
            description = "Hasta 7 días después de la carga; reemplaza todos los campos (con la función rpe "
                    + "apagada conserva el rpe previo si no se envía rpe). " + RM + " Editar nunca baja el RM.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = ResultadoPlanRequest.class),
                    examples = @ExampleObject(name = "Peso y repeticiones",
                            value = "{\"peso\": 80, \"repeticiones\": 8}"))))
    @ApiResponse(responseCode = "200", description = "El resultado editado, con rmActualizado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos, o pasaron más de 7 días desde la carga")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO + ", o la serie no tiene resultado")
    @ApiResponse(responseCode = "409", description = INACTIVO + ", o se envió rpe con la función apagada")
    public ResultadoPlanResponse editar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int serieId,
            @Valid @RequestBody ResultadoPlanRequest request) {
        return resultados.editar(principal.usuarioAutenticado(), jugadorId, planId, serieId, request);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar el resultado de una serie",
            description = "Hasta 7 días después de la carga. El RM que haya subido se queda.")
    @ApiResponse(responseCode = "204", description = "Resultado borrado")
    @ApiResponse(responseCode = "400", description = "Pasaron más de 7 días desde la carga")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = NO_ENCONTRADO + ", o la serie no tiene resultado")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public void borrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int serieId) {
        resultados.borrar(principal.usuarioAutenticado(), jugadorId, planId, serieId);
    }
}
