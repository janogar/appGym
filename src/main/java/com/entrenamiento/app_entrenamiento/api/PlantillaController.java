package com.entrenamiento.app_entrenamiento.api;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.CrearPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.PlantillaResponse;
import com.entrenamiento.app_entrenamiento.dto.PlantillaResumenResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.PlantillaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// Plantillas del entrenador (sección 5, decisión 26): las crea y lee su
// entrenador; el ADMIN las lee (decisión 13); un jugador no las ve.
@RestController
@RequestMapping("/api/plantillas")
@Tag(name = "Plantillas", description = "Plantillas privadas de cada entrenador; el ADMIN las lee")
public class PlantillaController {

    private final PlantillaService plantillaService;

    public PlantillaController(PlantillaService plantillaService) {
        this.plantillaService = plantillaService;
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
}
