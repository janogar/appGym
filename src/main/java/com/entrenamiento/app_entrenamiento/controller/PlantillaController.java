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
import com.entrenamiento.app_entrenamiento.dto.AsignarPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.CrearPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.EntrenadorDestinoRequest;
import com.entrenamiento.app_entrenamiento.dto.MoverDiaPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.MoverPosicionRequest;
import com.entrenamiento.app_entrenamiento.dto.ObservacionEjercicioPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResumenResponse;
import com.entrenamiento.app_entrenamiento.dto.PlantillaResponse;
import com.entrenamiento.app_entrenamiento.dto.PlantillaResumenResponse;
import com.entrenamiento.app_entrenamiento.dto.ReemplazarEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.RenombrarDiaPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.RenombrarPlantillaRequest;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.AsignacionPlanService;
import com.entrenamiento.app_entrenamiento.service.EdicionPlantillaService;
import com.entrenamiento.app_entrenamiento.service.PlantillaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// Plantillas del entrenador (sección 5, decisión 26): las crea, lee, edita y
// borra su entrenador; el ADMIN las lee (decisión 13) y pasa a otro entrenador
// las de uno dado de baja (decisión 83); un jugador no las ve.
@RestController
@RequestMapping("/api/plantillas")
@Tag(name = "Plantillas", description = "Plantillas privadas de cada entrenador; el ADMIN las lee")
public class PlantillaController {

    private static final String COMPLETA = "La plantilla completa, después del cambio";
    private static final String PROHIBIDO = "Plantilla de otro entrenador, o el usuario es ADMIN o JUGADOR";
    private static final String POSICION = "Posición fuera de 1 a la cantidad de partes";
    private static final String DESACTIVADO = "Un ejercicio o ejercicio base está desactivado";

    private final PlantillaService plantillaService;
    private final EdicionPlantillaService edicion;
    private final AsignacionPlanService asignacion;

    public PlantillaController(
            PlantillaService plantillaService,
            EdicionPlantillaService edicion,
            AsignacionPlanService asignacion) {

        this.plantillaService = plantillaService;
        this.edicion = edicion;
        this.asignacion = asignacion;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear una plantilla completa",
            description = "Semanas numeradas por su posición; días con número de 1 a 7 sin repetir en la "
                    + "semana; ejercicios y series en el orden de la lista. Cada serie usa los campos de su "
                    + "tipo de carga: PORCENTAJE_RM {porcentaje (más de 0 a 115), ejercicioBaseId opcional, "
                    + "por defecto el mismo ejercicio}, KILOS_FIJOS {kilos}, SIN_CARGA ninguno. Repeticiones "
                    + "o segundos, uno solo; repeticionesParte2 solo con repeticiones.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = CrearPlantillaRequest.class),
                    examples = @ExampleObject(name = "Una serie de cada tipo", value = """
                            {
                              "nombre": "Pretemporada",
                              "semanas": [
                                {"dias": [
                                  {"numero": 1, "nombre": "Fuerza", "ejercicios": [
                                    {"ejercicioId": 1, "observacion": "Bajar lento", "series": [
                                      {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 75, "repeticiones": 8},
                                      {"tipoCarga": "KILOS_FIJOS", "kilos": 40, "repeticiones": 5,
                                       "repeticionesParte2": 3},
                                      {"tipoCarga": "SIN_CARGA", "segundos": 30}
                                    ]}
                                  ]}
                                ]}
                              ]
                            }
                            """))))
    @ApiResponse(responseCode = "201", description = "La plantilla creada, completa")
    @ApiResponse(responseCode = "400", description = "Datos inválidos o campos que no corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ENTRENADOR")
    @ApiResponse(responseCode = "404", description = "Ejercicio o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public PlantillaResponse crear(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @Valid @RequestBody CrearPlantillaRequest request) {
        return plantillaService.crear(principal.usuarioAutenticado(), request);
    }

    @GetMapping
    @Operation(summary = "Plantillas, de la más nueva a la más vieja",
            description = "El entrenador ve las suyas; el ADMIN, todas.")
    @ApiResponse(responseCode = "200", description = "Lista de plantillas, sin sus partes")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario es JUGADOR")
    public List<PlantillaResumenResponse> listar(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return plantillaService.listar(principal.usuarioAutenticado());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Una plantilla completa", description = "La lee su entrenador o el ADMIN.")
    @ApiResponse(responseCode = "200", description = "La plantilla con semanas, días, ejercicios y series")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "Plantilla de otro entrenador, o el usuario es JUGADOR")
    @ApiResponse(responseCode = "404", description = "Plantilla inexistente")
    public PlantillaResponse obtener(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        return plantillaService.obtener(principal.usuarioAutenticado(), id);
    }

    @PostMapping("/{id}/transferir")
    @Operation(summary = "Pasar a otro entrenador la plantilla de uno dado de baja (solo ADMIN)",
            description = "Única escritura del ADMIN sobre plantillas (decisiones 11 y 83). La plantilla debe "
                    + "estar inactiva (su entrenador dado de baja) y el destino, activo; queda como propia del "
                    + "destino. Los planes ya asignados desde ella no cambian.")
    @ApiResponse(responseCode = "200", description = "La plantilla completa, ya del nuevo entrenador")
    @ApiResponse(responseCode = "400", description = "Falta entrenadorId o es su entrenador actual")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN")
    @ApiResponse(responseCode = "404", description = "Plantilla o entrenador inexistente, o el destino no es "
            + "ENTRENADOR")
    @ApiResponse(responseCode = "409", description = "Su entrenador sigue activo o el destino está dado de baja")
    public PlantillaResponse transferir(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @RequestBody EntrenadorDestinoRequest request) {
        return plantillaService.transferir(principal.usuarioAutenticado(), id, request);
    }

    // Edición (T26). Escribe solo su entrenador; otro entrenador, el ADMIN y un
    // jugador reciben 403. Una parte inexistente o de otra plantilla, 404.

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar una plantilla con todas sus partes",
            description = "No afecta planes asignados.")
    @ApiResponse(responseCode = "204", description = "Plantilla borrada")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla inexistente")
    public void borrar(@AuthenticationPrincipal UsuarioPrincipal principal, @PathVariable int id) {
        edicion.borrar(principal.usuarioAutenticado(), id);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Renombrar una plantilla")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Nombre vacío")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla inexistente")
    public PlantillaResponse renombrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @Valid @RequestBody RenombrarPlantillaRequest request) {
        return edicion.renombrar(principal.usuarioAutenticado(), id, request.nombre());
    }

    @PostMapping("/{id}/semanas")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar una semana al final",
            description = "Con sus días, ejercicios y series, con las mismas reglas que al crear la plantilla.")
    @ApiResponse(responseCode = "201", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Datos inválidos, día repetido o campos que no corresponden "
            + "al tipo de carga")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla, ejercicio o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public PlantillaResponse agregarSemana(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @Valid @RequestBody CrearPlantillaRequest.Semana request) {
        return edicion.agregarSemana(principal.usuarioAutenticado(), id, request);
    }

    @DeleteMapping("/{id}/semanas/{semanaId}")
    @Operation(summary = "Quitar una semana", description = "Las demás se renumeran 1, 2, … sin huecos.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o semana inexistente")
    public PlantillaResponse quitarSemana(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int semanaId) {
        return edicion.quitarSemana(principal.usuarioAutenticado(), id, semanaId);
    }

    @PostMapping("/{id}/semanas/{semanaId}/mover")
    @Operation(summary = "Mover una semana a otra posición",
            description = "posicion va de 1 a la cantidad de semanas; quedan renumeradas sin huecos.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = POSICION)
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o semana inexistente")
    public PlantillaResponse moverSemana(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int semanaId,
            @Valid @RequestBody MoverPosicionRequest request) {
        return edicion.moverSemana(principal.usuarioAutenticado(), id, semanaId, request.posicion());
    }

    @PostMapping("/{id}/semanas/{semanaId}/dias")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar un día a una semana",
            description = "Número de 1 a 7, libre en la semana; con sus ejercicios y series.")
    @ApiResponse(responseCode = "201", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Datos inválidos, día ocupado o campos que no corresponden "
            + "al tipo de carga")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla, semana, ejercicio o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public PlantillaResponse agregarDia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int semanaId,
            @Valid @RequestBody CrearPlantillaRequest.Dia request) {
        return edicion.agregarDia(principal.usuarioAutenticado(), id, semanaId, request);
    }

    @DeleteMapping("/{id}/dias/{diaId}")
    @Operation(summary = "Quitar un día", description = "Los demás días conservan su número.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o día inexistente")
    public PlantillaResponse quitarDia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int diaId) {
        return edicion.quitarDia(principal.usuarioAutenticado(), id, diaId);
    }

    @PostMapping("/{id}/dias/{diaId}/mover")
    @Operation(summary = "Cambiar el número de un día en su semana",
            description = "numero de 1 a 7, libre en la semana.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Número fuera de 1 a 7 u ocupado en la semana")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o día inexistente")
    public PlantillaResponse moverDia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int diaId,
            @Valid @RequestBody MoverDiaPlantillaRequest request) {
        return edicion.moverDia(principal.usuarioAutenticado(), id, diaId, request.numero());
    }

    @PatchMapping("/{id}/dias/{diaId}")
    @Operation(summary = "Renombrar un día", description = "Un nombre vacío o null lo borra.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Cuerpo inválido")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o día inexistente")
    public PlantillaResponse renombrarDia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int diaId,
            @Valid @RequestBody RenombrarDiaPlantillaRequest request) {
        return edicion.renombrarDia(principal.usuarioAutenticado(), id, diaId, request.nombre());
    }

    @PostMapping("/{id}/dias/{diaId}/ejercicios")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar un ejercicio al final del día", description = "Con sus series.")
    @ApiResponse(responseCode = "201", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Datos inválidos o campos que no corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla, día, ejercicio o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public PlantillaResponse agregarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int diaId,
            @Valid @RequestBody CrearPlantillaRequest.Ejercicio request) {
        return edicion.agregarEjercicio(principal.usuarioAutenticado(), id, diaId, request);
    }

    @PutMapping("/{id}/dias/{diaId}/ejercicios")
    @Operation(summary = "Reemplazar el contenido del día",
            description = "Al menos un ejercicio, cada uno como en el alta (con su observación, su bloque y sus "
                    + "series). Reemplazan a todos los que tiene el día, todo o nada.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Ningún ejercicio, datos inválidos o campos que no "
            + "corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla, día, ejercicio o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public PlantillaResponse reemplazarDia(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int diaId,
            @Valid @RequestBody ReemplazarDiaRequest request) {
        return edicion.reemplazarDia(principal.usuarioAutenticado(), id, diaId, request.ejercicios());
    }

    @DeleteMapping("/{id}/ejercicios/{ejercicioId}")
    @Operation(summary = "Quitar un ejercicio del día", description = "Los demás se renumeran sin huecos.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o ejercicio del día inexistente")
    public PlantillaResponse quitarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId) {
        return edicion.quitarEjercicio(principal.usuarioAutenticado(), id, ejercicioId);
    }

    @PostMapping("/{id}/ejercicios/{ejercicioId}/mover")
    @Operation(summary = "Mover un ejercicio a otra posición del día",
            description = "posicion va de 1 a la cantidad de ejercicios del día; quedan renumerados sin huecos.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = POSICION)
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o ejercicio del día inexistente")
    public PlantillaResponse moverEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId,
            @Valid @RequestBody MoverPosicionRequest request) {
        return edicion.moverEjercicio(principal.usuarioAutenticado(), id, ejercicioId, request.posicion());
    }

    @PostMapping("/{id}/ejercicios/{ejercicioId}/bloque")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar un ejercicio al final de un bloque",
            description = "Inserta el ejercicio al final del bloque que contiene a ejercicioId, con "
                    + "combinadoConAnterior en true (ignora el del body) y renumera 1..N.")
    @ApiResponse(responseCode = "201", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Datos inválidos o campos que no corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla, ejercicio del día, ejercicio o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public PlantillaResponse agregarEjercicioAlBloque(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId,
            @Valid @RequestBody CrearPlantillaRequest.Ejercicio request) {
        return edicion.agregarEjercicioAlBloque(principal.usuarioAutenticado(), id, ejercicioId, request);
    }

    @PostMapping("/{id}/ejercicios/{ejercicioId}/bloque/mover")
    @Operation(summary = "Mover un bloque entero a otra posición del día",
            description = "posicion va de 1 a la cantidad de bloques del día (contando cada ejercicio suelto como "
                    + "un bloque de 1); conserva el orden interno de todos los bloques y renumera 1..N.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Posición fuera de 1 a la cantidad de bloques del día")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o ejercicio del día inexistente")
    public PlantillaResponse moverBloque(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId,
            @Valid @RequestBody MoverPosicionRequest request) {
        return edicion.moverBloque(principal.usuarioAutenticado(), id, ejercicioId, request.posicion());
    }

    @PostMapping("/{id}/ejercicios/{ejercicioId}/bloque/deshacer")
    @Operation(summary = "Deshacer un bloque dejando sus ejercicios sueltos",
            description = "Pone combinadoConAnterior en false en todos los ejercicios del bloque sin cambiar el orden; "
                    + "idempotente si ya está suelto.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o ejercicio del día inexistente")
    public PlantillaResponse deshacerBloque(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId) {
        return edicion.deshacerBloque(principal.usuarioAutenticado(), id, ejercicioId);
    }

    @PostMapping("/{id}/ejercicios/{ejercicioId}/bloque/sacar")
    @Operation(summary = "Sacar un ejercicio de su bloque dejando unido al resto",
            description = "Si está en el medio del bloque, pasa suelto justo debajo del bloque; idempotente si ya "
                    + "está suelto.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o ejercicio del día inexistente")
    public PlantillaResponse sacarDelBloque(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId) {
        return edicion.sacarDelBloque(principal.usuarioAutenticado(), id, ejercicioId);
    }

    @PatchMapping("/{id}/ejercicios/{ejercicioId}/circuito/vueltas")
    @Operation(summary = "Cambiar las vueltas de un circuito",
            description = "Vale desde cualquier ejercicio del circuito. vueltas >= 1 fija la cantidad; null las "
                    + "deja libres.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "El ejercicio no pertenece a un circuito o vueltas < 1")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o ejercicio del día inexistente")
    public PlantillaResponse cambiarVueltasCircuito(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId,
            @Valid @RequestBody CircuitoVueltasRequest request) {
        return edicion.cambiarVueltasCircuito(principal.usuarioAutenticado(), id, ejercicioId, request.vueltas());
    }

    @PostMapping("/{id}/ejercicios/{ejercicioId}/circuito/deshacer")
    @Operation(summary = "Deshacer un circuito dejando sus ejercicios sueltos",
            description = "Pone combinadoConAnterior y circuito en false y vueltas en null en todo el circuito sin "
                    + "cambiar el orden; idempotente si no es un circuito.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o ejercicio del día inexistente")
    public PlantillaResponse deshacerCircuito(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId) {
        return edicion.deshacerCircuito(principal.usuarioAutenticado(), id, ejercicioId);
    }

    @PostMapping("/{id}/ejercicios/{ejercicioId}/unir")
    @Operation(summary = "Unir un ejercicio al bloque del anterior",
            description = "Los ejercicios seguidos unidos forman un bloque que se hace combinado (A1, A2, …).")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Es el primer ejercicio del día")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o ejercicio del día inexistente")
    public PlantillaResponse unirEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId) {
        return edicion.unirEjercicio(principal.usuarioAutenticado(), id, ejercicioId);
    }

    @PostMapping("/{id}/ejercicios/{ejercicioId}/separar")
    @Operation(summary = "Separar un ejercicio del bloque del anterior", description = "Empieza un bloque nuevo.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o ejercicio del día inexistente")
    public PlantillaResponse separarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId) {
        return edicion.separarEjercicio(principal.usuarioAutenticado(), id, ejercicioId);
    }

    @PostMapping("/{id}/ejercicios/{ejercicioId}/reemplazar")
    @Operation(summary = "Reemplazar un ejercicio del día por otro del catálogo",
            description = "Conserva la observación, el bloque y las series. Las series en % que tomaban el RM "
                    + "del ejercicio reemplazado pasan a tomar el del nuevo.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Cuerpo inválido")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla, ejercicio del día o ejercicio nuevo inexistente")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public PlantillaResponse reemplazarEjercicio(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId,
            @Valid @RequestBody ReemplazarEjercicioRequest request) {
        return edicion.reemplazarEjercicio(principal.usuarioAutenticado(), id, ejercicioId, request.ejercicioId());
    }

    @PatchMapping("/{id}/ejercicios/{ejercicioId}")
    @Operation(summary = "Cambiar la observación de un ejercicio del día",
            description = "Una observación vacía o null la borra.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Cuerpo inválido")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o ejercicio del día inexistente")
    public PlantillaResponse cambiarObservacion(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId,
            @Valid @RequestBody ObservacionEjercicioPlantillaRequest request) {
        return edicion.cambiarObservacion(principal.usuarioAutenticado(), id, ejercicioId, request.observacion());
    }

    @PostMapping("/{id}/ejercicios/{ejercicioId}/series")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar una serie al final del ejercicio",
            description = "Con las mismas reglas por tipo de carga que al crear la plantilla.")
    @ApiResponse(responseCode = "201", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Datos inválidos o campos que no corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla, ejercicio del día o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public PlantillaResponse agregarSerie(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId,
            @Valid @RequestBody CrearPlantillaRequest.Serie request) {
        return edicion.agregarSerie(principal.usuarioAutenticado(), id, ejercicioId, request);
    }

    @PostMapping("/{id}/ejercicios/{ejercicioId}/series/varias")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar varias series al final del ejercicio",
            description = "De 1 a 20, cada una con las reglas por tipo de carga del alta. Se agregan todas o "
                    + "ninguna.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = AgregarSeriesRequest.class),
                    examples = @ExampleObject(name = "3x6 al 75 %", value = """
                            {"series": [
                              {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 75, "repeticiones": 6},
                              {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 75, "repeticiones": 6},
                              {"tipoCarga": "PORCENTAJE_RM", "porcentaje": 75, "repeticiones": 6}
                            ]}
                            """))))
    @ApiResponse(responseCode = "201", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Ninguna serie o más de 20, datos inválidos o campos que no "
            + "corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla, ejercicio del día o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public PlantillaResponse agregarSeries(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId,
            @Valid @RequestBody AgregarSeriesRequest request) {
        return edicion.agregarSeries(principal.usuarioAutenticado(), id, ejercicioId, request.series());
    }

    @PutMapping("/{id}/ejercicios/{ejercicioId}/series")
    @Operation(summary = "Reemplazar todas las series del ejercicio",
            description = "De 1 a 20, cada una con las reglas por tipo de carga del alta. Reemplazan a todas las "
                    + "que tiene, todo o nada. observacion null deja la que tiene; vacía la borra.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = ReemplazarSeriesRequest.class),
                    examples = @ExampleObject(name = "4x40kg \"pausa\"", value = """
                            {"series": [{"tipoCarga": "KILOS_FIJOS", "kilos": 40, "repeticiones": 4}],
                             "observacion": "pausa"}
                            """))))
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Ninguna serie o más de 20, datos inválidos o campos que no "
            + "corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla, ejercicio del día o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public PlantillaResponse reemplazarSeries(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int ejercicioId,
            @Valid @RequestBody ReemplazarSeriesRequest request) {
        return edicion.reemplazarSeries(
                principal.usuarioAutenticado(), id, ejercicioId, request.series(), request.observacion());
    }

    @DeleteMapping("/{id}/series/{serieId}")
    @Operation(summary = "Quitar una serie", description = "Las demás se renumeran sin huecos.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o serie inexistente")
    public PlantillaResponse quitarSerie(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int serieId) {
        return edicion.quitarSerie(principal.usuarioAutenticado(), id, serieId);
    }

    @PostMapping("/{id}/series/{serieId}/mover")
    @Operation(summary = "Mover una serie a otra posición del ejercicio",
            description = "posicion va de 1 a la cantidad de series del ejercicio; quedan renumeradas sin huecos.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = POSICION)
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla o serie inexistente")
    public PlantillaResponse moverSerie(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int serieId,
            @Valid @RequestBody MoverPosicionRequest request) {
        return edicion.moverSerie(principal.usuarioAutenticado(), id, serieId, request.posicion());
    }

    @PutMapping("/{id}/series/{serieId}")
    @Operation(summary = "Reemplazar una serie",
            description = "Carga y volumen con las reglas del alta; la serie conserva su orden.")
    @ApiResponse(responseCode = "200", description = COMPLETA)
    @ApiResponse(responseCode = "400", description = "Datos inválidos o campos que no corresponden al tipo de carga")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = PROHIBIDO)
    @ApiResponse(responseCode = "404", description = "Plantilla, serie o ejercicio base inexistente")
    @ApiResponse(responseCode = "409", description = DESACTIVADO)
    public PlantillaResponse reemplazarSerie(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @PathVariable int serieId,
            @Valid @RequestBody CrearPlantillaRequest.Serie request) {
        return edicion.reemplazarSerie(principal.usuarioAutenticado(), id, serieId, request);
    }

    // Asignación (T27): asigna solo su entrenador, y solo a sus jugadores.

    @PostMapping("/{id}/asignaciones")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Asignar la plantilla a uno o varios jugadores",
            description = "Cada jugador recibe una copia independiente, activa, desde fechaInicio (puede ser "
                    + "pasada); su plan activo anterior se desactiva. Todo o nada: si un jugador falla, no se "
                    + "asigna a ninguno.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = AsignarPlantillaRequest.class),
                    examples = @ExampleObject(name = "Dos jugadores",
                            value = "{\"jugadorIds\": [4, 7], \"fechaInicio\": \"2026-12-07\"}"))))
    @ApiResponse(responseCode = "201", description = "Los planes creados, uno por jugador en el orden del pedido")
    @ApiResponse(responseCode = "400", description = "Sin jugadores, jugador repetido o sin fecha de inicio")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "Plantilla o jugador de otro entrenador, o el usuario es "
            + "ADMIN o JUGADOR")
    @ApiResponse(responseCode = "404", description = "Plantilla o jugador inexistente, o el id no es de un jugador")
    @ApiResponse(responseCode = "409", description = "Un ejercicio o ejercicio base de la plantilla está "
            + "desactivado, o un jugador está desactivado")
    public List<PlanAsignadoResumenResponse> asignar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @Valid @RequestBody AsignarPlantillaRequest request) {
        return asignacion.asignar(principal.usuarioAutenticado(), id, request);
    }
}
