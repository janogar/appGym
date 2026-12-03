package com.entrenamiento.app_entrenamiento.controller;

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

import com.entrenamiento.app_entrenamiento.dto.AgregarSeriesRequest;
import com.entrenamiento.app_entrenamiento.dto.CircuitoVueltasRequest;
import com.entrenamiento.app_entrenamiento.dto.ReemplazarDiaRequest;
import com.entrenamiento.app_entrenamiento.dto.ReemplazarSeriesRequest;
import com.entrenamiento.app_entrenamiento.dto.CrearPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.MoverDiaPlanRequest;
import com.entrenamiento.app_entrenamiento.dto.MoverPosicionRequest;
import com.entrenamiento.app_entrenamiento.dto.ObservacionEjercicioPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoListaResponse;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResponse;
import com.entrenamiento.app_entrenamiento.dto.ReemplazarEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.RenombrarDiaPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.RenombrarPlantillaRequest;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.EdicionPlanAsignadoService;
import com.entrenamiento.app_entrenamiento.service.MovimientoDiaService;
import com.entrenamiento.app_entrenamiento.service.PlanAsignadoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// Planes asignados de un jugador (T28): los leen el jugador, su entrenador y
// el ADMIN; edita el contenido solo su entrenador (decisiones 13, 24 y 41).
@RestController
@RequestMapping("/api/jugadores/{jugadorId}")
@Tag(name = "Planes asignados", description = "Lectura y edición del plan asignado de un jugador")
public class PlanAsignadoController {

    private static final String COMPLETO = "El plan completo, después del cambio";
    private static final String SIN_CREDENCIALES = "Sin credenciales o credenciales incorrectas";
    private static final String PROHIBIDO_LEER = "Jugador de otro entrenador, u otro jugador";
    private static final String PROHIBIDO = "Jugador de otro entrenador, o el usuario es ADMIN o JUGADOR";
    private static final String INACTIVO = "El plan no está activo, o el jugador está desactivado";
    private static final String INACTIVO_O_EJERCICIO =
            INACTIVO + ", o un ejercicio o ejercicio base está desactivado";
    private static final String POSICION = "Posición fuera de 1 a la cantidad de partes";

    private final PlanAsignadoService planService;
    private final EdicionPlanAsignadoService edicion;
    private final MovimientoDiaService movimiento;

    public PlanAsignadoController(
            PlanAsignadoService planService, EdicionPlanAsignadoService edicion, MovimientoDiaService movimiento) {
        this.planService = planService;
        this.edicion = edicion;
        this.movimiento = movimiento;
    }

    // Lectura

    @GetMapping("/plan")
    @Operation(summary = "El plan activo del jugador, completo",
            description = "Cada día con fechaOriginal y fechaActual; cada serie con sus kilos: PORCENTAJE_RM, el % "
                    + "del RM del ejercicio base (el vigente en la fecha de un día pasado, el actual para hoy o un "
                    + "día futuro), redondeado a 0,5 kg, o null sin RM; KILOS_FIJOS, los kilos; SIN_CARGA, null.")
    @ApiResponse(responseCode = "200", description = "El plan activo con semanas, días, ejercicios y series")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO_LEER)
    @ApiResponse(responseCode = "404", description = "Jugador inexistente o sin plan activo")
    public PlanAsignadoResponse activo(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId) {
        return planService.activo(principal.usuarioAutenticado(), jugadorId);
    }

    @GetMapping("/planes")
    @Operation(summary = "Planes del jugador, del más nuevo al más viejo",
            description = "Activos e inactivos, sin sus partes.")
    @ApiResponse(responseCode = "200", description = "Lista de planes")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO_LEER)
    @ApiResponse(responseCode = "404", description = "Jugador inexistente")
    public List<PlanAsignadoListaResponse> listar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId) {
        return planService.listar(principal.usuarioAutenticado(), jugadorId);
    }

    @GetMapping("/planes/{planId}")
    @Operation(summary = "Un plan del jugador, completo",
            description = "Activo o inactivo, con las fechas y los kilos como en GET /plan.")
    @ApiResponse(responseCode = "200", description = "El plan con semanas, días, ejercicios y series")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO_LEER)
    @ApiResponse(responseCode = "404", description = "Jugador inexistente, o plan inexistente o de otro jugador")
    public PlanAsignadoResponse obtener(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId) {
        return planService.obtener(principal.usuarioAutenticado(), jugadorId, planId);
    }

    // Edición. Solo su entrenador; el ADMIN y el jugador reciben 403. Un plan
    // inactivo da 409; una parte inexistente o de otro plan, 404.

    @PatchMapping("/planes/{planId}")
    @Operation(summary = "Renombrar un plan")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Nombre vacío")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador o plan inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse renombrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @Valid @RequestBody RenombrarPlantillaRequest request) {
        return edicion.renombrar(principal.usuarioAutenticado(), jugadorId, planId, request.nombre());
    }

    @PostMapping("/planes/{planId}/semanas")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar una semana al final",
            description = "Con sus días, ejercicios y series, con las reglas de las plantillas. Cada día toma la "
                    + "fecha que le da su semana y su número.")
    @ApiResponse(responseCode = "201", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Datos inválidos, día repetido o campos que no corresponden "
            + "al tipo de carga")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan, ejercicio o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO_O_EJERCICIO)
    public PlanAsignadoResponse agregarSemana(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @Valid @RequestBody CrearPlantillaRequest.Semana request) {
        return edicion.agregarSemana(principal.usuarioAutenticado(), jugadorId, planId, request);
    }

    @DeleteMapping("/planes/{planId}/semanas/{semanaId}")
    @Operation(summary = "Quitar una semana",
            description = "Las demás se renumeran 1, 2, … sin huecos y sus días toman la fecha de su número nuevo.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o semana inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse quitarSemana(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int semanaId) {
        return edicion.quitarSemana(principal.usuarioAutenticado(), jugadorId, planId, semanaId);
    }

    @PostMapping("/planes/{planId}/semanas/{semanaId}/mover")
    @Operation(summary = "Mover una semana a otra posición",
            description = "posicion va de 1 a la cantidad de semanas; quedan renumeradas sin huecos y sus días "
                    + "toman la fecha de su número nuevo.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = POSICION)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o semana inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse moverSemana(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int semanaId,
            @Valid @RequestBody MoverPosicionRequest request) {
        return edicion.moverSemana(principal.usuarioAutenticado(), jugadorId, planId, semanaId, request.posicion());
    }

    @PostMapping("/planes/{planId}/semanas/{semanaId}/dias")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar un día a una semana",
            description = "Número de 1 a 7, libre en la semana; con sus ejercicios y series. Toma la fecha que le "
                    + "da su semana y su número.")
    @ApiResponse(responseCode = "201", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Datos inválidos, día ocupado o campos que no corresponden "
            + "al tipo de carga")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan, semana, ejercicio o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO_O_EJERCICIO)
    public PlanAsignadoResponse agregarDia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int semanaId,
            @Valid @RequestBody CrearPlantillaRequest.Dia request) {
        return edicion.agregarDia(principal.usuarioAutenticado(), jugadorId, planId, semanaId, request);
    }

    @DeleteMapping("/planes/{planId}/dias/{diaId}")
    @Operation(summary = "Quitar un día", description = "Los demás días conservan su número y su fecha.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o día inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse quitarDia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId) {
        return edicion.quitarDia(principal.usuarioAutenticado(), jugadorId, planId, diaId);
    }

    @PatchMapping("/planes/{planId}/dias/{diaId}")
    @Operation(summary = "Renombrar un día", description = "Vacío o null borra el nombre.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Cuerpo inválido")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o día inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse renombrarDia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId,
            @RequestBody RenombrarDiaPlantillaRequest request) {
        return edicion.renombrarDia(principal.usuarioAutenticado(), jugadorId, planId, diaId, request.nombre());
    }

    // Mover un día (T29): lo hacen el propio jugador y su entrenador.
    @PostMapping("/planes/{planId}/dias/{diaId}/mover")
    @Operation(summary = "Mover un día a otra fecha",
            description = "Cambia la fechaActual del día; fechaOriginal y el número no cambian. Cualquier fecha: "
                    + "dos días pueden quedar en la misma y un día puede salir de su semana. El jugador mueve solo "
                    + "días sin resultados, nunca a una fecha pasada ni desde un día pasado, y no un día que movió "
                    + "el entrenador. El entrenador mueve a cualquier fecha y su fecha vale sobre la del jugador.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = MoverDiaPlanRequest.class),
                    examples = @ExampleObject(name = "Mover al jueves", value = "{\"fecha\": \"2026-12-10\"}"))))
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Sin fecha; o el jugador mueve a una fecha pasada, desde un "
            + "día pasado o un día con resultados")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = "Jugador de otro entrenador, otro jugador, o el usuario es ADMIN")
    @ApiResponse(responseCode = "404", description = "Jugador, plan o día inexistente")
    @ApiResponse(responseCode = "409", description = "El plan no está activo, el jugador está desactivado, o el "
            + "jugador mueve un día que movió el entrenador")
    public PlanAsignadoResponse moverDia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId,
            @Valid @RequestBody MoverDiaPlanRequest request) {
        return movimiento.mover(principal.usuarioAutenticado(), jugadorId, planId, diaId, request.fecha());
    }

    @PostMapping("/planes/{planId}/dias/{diaId}/ejercicios")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar un ejercicio al final del día", description = "Con sus series.")
    @ApiResponse(responseCode = "201", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Datos inválidos o campos que no corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan, día, ejercicio o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO_O_EJERCICIO)
    public PlanAsignadoResponse agregarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId,
            @Valid @RequestBody CrearPlantillaRequest.Ejercicio request) {
        return edicion.agregarEjercicio(principal.usuarioAutenticado(), jugadorId, planId, diaId, request);
    }

    @PutMapping("/planes/{planId}/dias/{diaId}/ejercicios")
    @Operation(summary = "Reemplazar el contenido del día",
            description = "Al menos un ejercicio, cada uno como en el alta (con su observación, su bloque y sus "
                    + "series). Reemplazan a todos los que tiene el día, todo o nada. Con alguna serie hecha en "
                    + "el día no se reemplaza.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Ningún ejercicio, datos inválidos o campos que no "
            + "corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan, día, ejercicio o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO_O_EJERCICIO + " o el día tiene series hechas")
    public PlanAsignadoResponse reemplazarDia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int diaId,
            @Valid @RequestBody ReemplazarDiaRequest request) {
        return edicion.reemplazarDia(principal.usuarioAutenticado(), jugadorId, planId, diaId, request.ejercicios());
    }

    @DeleteMapping("/planes/{planId}/ejercicios/{ejercicioId}")
    @Operation(summary = "Quitar un ejercicio del día", description = "Los demás se renumeran sin huecos.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o ejercicio del día inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse quitarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId) {
        return edicion.quitarEjercicio(principal.usuarioAutenticado(), jugadorId, planId, ejercicioId);
    }

    @PostMapping("/planes/{planId}/ejercicios/{ejercicioId}/mover")
    @Operation(summary = "Mover un ejercicio dentro de su día",
            description = "posicion va de 1 a la cantidad de ejercicios del día; quedan renumerados sin huecos.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = POSICION)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o ejercicio del día inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse moverEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId,
            @Valid @RequestBody MoverPosicionRequest request) {
        return edicion.moverEjercicio(
                principal.usuarioAutenticado(), jugadorId, planId, ejercicioId, request.posicion());
    }

    @PostMapping("/planes/{planId}/ejercicios/{ejercicioId}/bloque")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar un ejercicio al final de un bloque",
            description = "Inserta el ejercicio al final del bloque que contiene a ejercicioId, con "
                    + "combinadoConAnterior en true (ignora el del body) y renumera 1..N.")
    @ApiResponse(responseCode = "201", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Datos inválidos o campos que no corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan, ejercicio del día, ejercicio o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO_O_EJERCICIO)
    public PlanAsignadoResponse agregarEjercicioAlBloque(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId,
            @Valid @RequestBody CrearPlantillaRequest.Ejercicio request) {
        return edicion.agregarEjercicioAlBloque(
                principal.usuarioAutenticado(), jugadorId, planId, ejercicioId, request);
    }

    @PostMapping("/planes/{planId}/ejercicios/{ejercicioId}/bloque/mover")
    @Operation(summary = "Mover un bloque entero a otra posición del día",
            description = "posicion va de 1 a la cantidad de bloques del día (contando cada ejercicio suelto como "
                    + "un bloque de 1); conserva el orden interno de todos los bloques y renumera 1..N.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Posición fuera de 1 a la cantidad de bloques del día")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o ejercicio del día inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse moverBloque(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId,
            @Valid @RequestBody MoverPosicionRequest request) {
        return edicion.moverBloque(
                principal.usuarioAutenticado(), jugadorId, planId, ejercicioId, request.posicion());
    }

    @PostMapping("/planes/{planId}/ejercicios/{ejercicioId}/bloque/deshacer")
    @Operation(summary = "Deshacer un bloque dejando sus ejercicios sueltos",
            description = "Pone combinadoConAnterior en false en todos los ejercicios del bloque sin cambiar el orden; "
                    + "idempotente si ya está suelto.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o ejercicio del día inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse deshacerBloque(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId) {
        return edicion.deshacerBloque(principal.usuarioAutenticado(), jugadorId, planId, ejercicioId);
    }

    @PostMapping("/planes/{planId}/ejercicios/{ejercicioId}/bloque/sacar")
    @Operation(summary = "Sacar un ejercicio de su bloque dejando unido al resto",
            description = "Si está en el medio del bloque, pasa suelto justo debajo del bloque; idempotente si ya "
                    + "está suelto.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o ejercicio del día inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse sacarDelBloque(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId) {
        return edicion.sacarDelBloque(principal.usuarioAutenticado(), jugadorId, planId, ejercicioId);
    }

    @PatchMapping("/planes/{planId}/ejercicios/{ejercicioId}/circuito/vueltas")
    @Operation(summary = "Cambiar las vueltas de un circuito",
            description = "Vale desde cualquier ejercicio del circuito. vueltas >= 1 fija la cantidad; null las "
                    + "deja libres.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "El ejercicio no pertenece a un circuito o vueltas < 1")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o ejercicio del día inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse cambiarVueltasCircuito(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId,
            @Valid @RequestBody CircuitoVueltasRequest request) {
        return edicion.cambiarVueltasCircuito(
                principal.usuarioAutenticado(), jugadorId, planId, ejercicioId, request.vueltas());
    }

    @PostMapping("/planes/{planId}/ejercicios/{ejercicioId}/circuito/deshacer")
    @Operation(summary = "Deshacer un circuito dejando sus ejercicios sueltos",
            description = "Pone combinadoConAnterior y circuito en false y vueltas en null en todo el circuito sin "
                    + "cambiar el orden; idempotente si no es un circuito.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o ejercicio del día inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse deshacerCircuito(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId) {
        return edicion.deshacerCircuito(principal.usuarioAutenticado(), jugadorId, planId, ejercicioId);
    }

    @PostMapping("/planes/{planId}/ejercicios/{ejercicioId}/unir")
    @Operation(summary = "Unir un ejercicio al bloque del anterior",
            description = "Los ejercicios seguidos unidos forman un bloque que se hace combinado (A1, A2, …).")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Es el primer ejercicio del día")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o ejercicio del día inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse unirEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId) {
        return edicion.unirEjercicio(principal.usuarioAutenticado(), jugadorId, planId, ejercicioId);
    }

    @PostMapping("/planes/{planId}/ejercicios/{ejercicioId}/separar")
    @Operation(summary = "Separar un ejercicio del bloque del anterior", description = "Empieza un bloque nuevo.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o ejercicio del día inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse separarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId) {
        return edicion.separarEjercicio(principal.usuarioAutenticado(), jugadorId, planId, ejercicioId);
    }

    @PostMapping("/planes/{planId}/ejercicios/{ejercicioId}/reemplazar")
    @Operation(summary = "Reemplazar un ejercicio del día por otro del catálogo",
            description = "Conserva la observación, el bloque y las series. Las series en % que tomaban el RM "
                    + "del ejercicio reemplazado pasan a tomar el del nuevo. Con alguna serie hecha no se reemplaza.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Cuerpo inválido")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan, ejercicio del día o ejercicio nuevo inexistente")
    @ApiResponse(responseCode = "409",
            description = INACTIVO + ", el ejercicio nuevo está desactivado o el del día tiene series hechas")
    public PlanAsignadoResponse reemplazarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId,
            @Valid @RequestBody ReemplazarEjercicioRequest request) {
        return edicion.reemplazarEjercicio(
                principal.usuarioAutenticado(), jugadorId, planId, ejercicioId, request.ejercicioId());
    }

    @PatchMapping("/planes/{planId}/ejercicios/{ejercicioId}")
    @Operation(summary = "Cambiar la observación de un ejercicio del día", description = "Vacía o null la borra.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Cuerpo inválido")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o ejercicio del día inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse cambiarObservacion(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId,
            @RequestBody ObservacionEjercicioPlantillaRequest request) {
        return edicion.cambiarObservacion(
                principal.usuarioAutenticado(), jugadorId, planId, ejercicioId, request.observacion());
    }

    @PostMapping("/planes/{planId}/ejercicios/{ejercicioId}/series")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar una serie al final del ejercicio",
            description = "Con las reglas de las plantillas para cada tipo de carga.")
    @ApiResponse(responseCode = "201", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Datos inválidos o campos que no corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan, ejercicio del día o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO_O_EJERCICIO)
    public PlanAsignadoResponse agregarSerie(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId,
            @Valid @RequestBody CrearPlantillaRequest.Serie request) {
        return edicion.agregarSerie(principal.usuarioAutenticado(), jugadorId, planId, ejercicioId, request);
    }

    @PostMapping("/planes/{planId}/ejercicios/{ejercicioId}/series/varias")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar varias series al final del ejercicio",
            description = "De 1 a 20, cada una con las reglas de las plantillas para su tipo de carga. Se agregan "
                    + "todas o ninguna.")
    @ApiResponse(responseCode = "201", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Ninguna serie o más de 20, datos inválidos o campos que no "
            + "corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan, ejercicio del día o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO_O_EJERCICIO)
    public PlanAsignadoResponse agregarSeries(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId,
            @Valid @RequestBody AgregarSeriesRequest request) {
        return edicion.agregarSeries(
                principal.usuarioAutenticado(), jugadorId, planId, ejercicioId, request.series());
    }

    @PutMapping("/planes/{planId}/ejercicios/{ejercicioId}/series")
    @Operation(summary = "Reemplazar todas las series del ejercicio",
            description = "De 1 a 20, cada una con las reglas de las plantillas para su tipo de carga. Reemplazan "
                    + "a todas las que tiene, todo o nada. observacion null deja la que tiene; vacía la borra. Con "
                    + "alguna serie hecha no se reemplazan: se edita serie por serie.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Ninguna serie o más de 20, datos inválidos o campos que no "
            + "corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan, ejercicio del día o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO_O_EJERCICIO + " o el ejercicio tiene series hechas")
    public PlanAsignadoResponse reemplazarSeries(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int ejercicioId,
            @Valid @RequestBody ReemplazarSeriesRequest request) {
        return edicion.reemplazarSeries(principal.usuarioAutenticado(), jugadorId, planId, ejercicioId,
                request.series(), request.observacion());
    }

    @DeleteMapping("/planes/{planId}/series/{serieId}")
    @Operation(summary = "Quitar una serie", description = "Las demás se renumeran sin huecos.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o serie inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse quitarSerie(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int serieId) {
        return edicion.quitarSerie(principal.usuarioAutenticado(), jugadorId, planId, serieId);
    }

    @PostMapping("/planes/{planId}/series/{serieId}/mover")
    @Operation(summary = "Mover una serie dentro de su ejercicio",
            description = "posicion va de 1 a la cantidad de series del ejercicio; quedan renumeradas sin huecos.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = POSICION)
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan o serie inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO)
    public PlanAsignadoResponse moverSerie(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int serieId,
            @Valid @RequestBody MoverPosicionRequest request) {
        return edicion.moverSerie(principal.usuarioAutenticado(), jugadorId, planId, serieId, request.posicion());
    }

    @PutMapping("/planes/{planId}/series/{serieId}")
    @Operation(summary = "Reemplazar una serie",
            description = "Carga y volumen con las reglas de las plantillas; conserva su orden.")
    @ApiResponse(responseCode = "200", description = COMPLETO)
    @ApiResponse(responseCode = "400", description = "Datos inválidos o campos que no corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Jugador, plan, serie o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = INACTIVO_O_EJERCICIO)
    public PlanAsignadoResponse reemplazarSerie(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int jugadorId,
            @PathVariable int planId,
            @PathVariable int serieId,
            @Valid @RequestBody CrearPlantillaRequest.Serie request) {
        return edicion.reemplazarSerie(principal.usuarioAutenticado(), jugadorId, planId, serieId, request);
    }
}
