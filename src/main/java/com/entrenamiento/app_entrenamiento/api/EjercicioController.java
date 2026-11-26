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

import com.entrenamiento.app_entrenamiento.dto.CrearEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.EjercicioResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.EjercicioService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

// Catálogo de ejercicios. /api/** exige autenticación (SecurityConfig);
// el rol ENTRENADOR para crear se comprueba en EjercicioService.
@RestController
@RequestMapping("/api/ejercicios")
@Tag(name = "Ejercicios", description = "Catálogo de ejercicios")
public class EjercicioController {

    private final EjercicioService ejercicioService;

    public EjercicioController(EjercicioService ejercicioService) {
        this.ejercicioService = ejercicioService;
    }

    @GetMapping
    @Operation(summary = "Listar el catálogo de ejercicios")
    @ApiResponse(responseCode = "200", description = "Lista de ejercicios")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    public List<EjercicioResponse> listar() {
        return ejercicioService.listar();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de un ejercicio del catálogo")
    @ApiResponse(responseCode = "200", description = "El ejercicio")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "404", description = "Ejercicio inexistente")
    public EjercicioResponse obtener(@PathVariable int id) {
        return ejercicioService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar un ejercicio al catálogo",
            description = "El tipo es texto libre (WU, P, PLIO…).")
    @ApiResponse(responseCode = "201", description = "Ejercicio creado")
    @ApiResponse(responseCode = "400", description = "Falta el nombre o el tipo")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ENTRENADOR")
    @ApiResponse(responseCode = "409", description = "Ya existe un ejercicio con ese nombre (sin distinguir mayúsculas)")
    public EjercicioResponse crear(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @RequestBody CrearEjercicioRequest request) {
        return ejercicioService.crear(principal.usuarioAutenticado(), request);
    }
}
