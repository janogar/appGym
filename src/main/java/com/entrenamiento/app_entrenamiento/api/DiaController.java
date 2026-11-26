package com.entrenamiento.app_entrenamiento.api;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.AgregarEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.ConfiguracionEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.DiaDetalleResponse;
import com.entrenamiento.app_entrenamiento.dto.DiaResumenResponse;
import com.entrenamiento.app_entrenamiento.dto.MoverEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.RenombrarDiaRequest;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.EdicionPlanService;
import com.entrenamiento.app_entrenamiento.service.PlanService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// Días del plan del jugador (decisión 41). Lectura: el propio jugador o su
// entrenador. Edición: solo su entrenador.
@RestController
@RequestMapping("/api/jugadores/{jugadorId}/dias")
@Tag(name = "Días", description = "Plan del jugador: lo ven él y su entrenador; lo edita solo su entrenador")
public class DiaController {

    private final PlanService planService;
    private final EdicionPlanService edicionPlanService;

    public DiaController(PlanService planService, EdicionPlanService edicionPlanService) {
        this.planService = planService;
        this.edicionPlanService = edicionPlanService;
    }

    @GetMapping
    @Operation(summary = "Los 5 días del plan del jugador",
            description = "Si el jugador todavía no tiene días, se crean.")
    @ApiResponse(responseCode = "200", description = "Días ordenados")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador ni su entrenador")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente")
    public List<DiaResumenResponse> dias(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId) {
        return planService.listarDias(principal.usuarioAutenticado(), jugadorId);
    }

    @GetMapping("/{dia}")
    @Operation(summary = "Detalle de un día: ejercicios, bloques, series y kilos según el RM vigente")
    @ApiResponse(responseCode = "200", description = "El día")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador ni su entrenador")
    @ApiResponse(responseCode = "404", description = "Jugador o día inexistente")
    public DiaDetalleResponse dia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia) {
        return planService.obtenerDia(principal.usuarioAutenticado(), jugadorId, dia);
    }

    @PatchMapping("/{dia}")
    @Operation(summary = "Renombrar un día")
    @ApiResponse(responseCode = "200", description = "El día actualizado")
    @ApiResponse(responseCode = "400", description = "Nombre vacío")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el entrenador del jugador")
    @ApiResponse(responseCode = "404", description = "Jugador o día inexistente")
    public DiaDetalleResponse renombrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia,
            @Valid @RequestBody RenombrarDiaRequest request) {
        return edicionPlanService.renombrarDia(principal.usuarioAutenticado(), jugadorId, dia, request);
    }

    @PostMapping("/{dia}/ejercicios")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar un ejercicio del catálogo al día")
    @ApiResponse(responseCode = "201", description = "El día con el ejercicio agregado")
    @ApiResponse(responseCode = "400", description = "Falta ejercicioId")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el entrenador del jugador")
    @ApiResponse(responseCode = "404", description = "Jugador, día o ejercicio inexistente")
    public DiaDetalleResponse agregarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia,
            @Valid @RequestBody AgregarEjercicioRequest request) {
        return edicionPlanService.agregarEjercicio(principal.usuarioAutenticado(), jugadorId, dia, request);
    }

    @DeleteMapping("/{dia}/ejercicios/{ejercicioDelDiaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Quitar un ejercicio del día",
            description = "Sus resultados se conservan en el historial.")
    @ApiResponse(responseCode = "204", description = "Ejercicio quitado")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el entrenador del jugador")
    @ApiResponse(responseCode = "404", description = "Jugador, día o ejercicio del día inexistente")
    public void quitarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia,
            @PathVariable int ejercicioDelDiaId) {
        edicionPlanService.quitarEjercicio(principal.usuarioAutenticado(), jugadorId, dia, ejercicioDelDiaId);
    }

    @PostMapping("/{dia}/ejercicios/{ejercicioDelDiaId}/mover")
    @Operation(summary = "Subir o bajar un ejercicio en el orden del día",
            description = "En los bordes (el primero no sube, el último no baja) no cambia nada.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = MoverEjercicioRequest.class),
                    examples = @ExampleObject(name = "Subir", value = """
                            {"direccion": "ARRIBA"}
                            """))))
    @ApiResponse(responseCode = "200", description = "El día con el nuevo orden")
    @ApiResponse(responseCode = "400", description = "Falta la dirección o no es ARRIBA ni ABAJO")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el entrenador del jugador")
    @ApiResponse(responseCode = "404", description = "Jugador, día o ejercicio del día inexistente")
    public DiaDetalleResponse moverEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia,
            @PathVariable int ejercicioDelDiaId,
            @Valid @RequestBody MoverEjercicioRequest request) {
        return edicionPlanService.moverEjercicio(
                principal.usuarioAutenticado(), jugadorId, dia, ejercicioDelDiaId, request);
    }

    @PutMapping("/{dia}/ejercicios/{ejercicioDelDiaId}/configuracion")
    @Operation(summary = "Configurar bloques y series de un ejercicio del día",
            description = "Hasta 5 bloques de hasta 5 series. Cada modo usa sus campos: "
                    + "REPETICIONES {repeticiones}, COMBINADAS {repeticiones, repeticionesParte2}, "
                    + "SEGUNDOS {segundos}. El porcentaje va de 0 a 115.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = ConfiguracionEjercicioRequest.class),
                    examples = @ExampleObject(name = "Un bloque de cada modo", value = """
                            {
                              "observacion": "Bajar lento",
                              "bloques": [
                                {"modo": "REPETICIONES", "porcentaje": 75,
                                 "series": [{"repeticiones": 8}, {"repeticiones": 8}]},
                                {"modo": "COMBINADAS", "porcentaje": 60,
                                 "series": [{"repeticiones": 5, "repeticionesParte2": 3}]},
                                {"modo": "SEGUNDOS",
                                 "series": [{"segundos": 30}]}
                              ]
                            }
                            """))))
    @ApiResponse(responseCode = "200", description = "El día con el ejercicio configurado")
    @ApiResponse(responseCode = "400", description = "Más de 5 bloques o series, modo desconocido, "
            + "porcentaje fuera de 0–115, valores negativos o en 0, o campos de otro modo")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el entrenador del jugador")
    @ApiResponse(responseCode = "404", description = "Jugador, día o ejercicio del día inexistente")
    public DiaDetalleResponse configurarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int dia,
            @PathVariable int ejercicioDelDiaId,
            @Valid @RequestBody ConfiguracionEjercicioRequest request) {
        return edicionPlanService.configurarEjercicio(
                principal.usuarioAutenticado(), jugadorId, dia, ejercicioDelDiaId, request);
    }
}
