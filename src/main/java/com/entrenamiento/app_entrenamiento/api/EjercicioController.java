package com.entrenamiento.app_entrenamiento.api;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.CrearEjercicioRequest;
import com.entrenamiento.app_entrenamiento.dto.EjercicioResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.EjercicioService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

// Catálogo de ejercicios (decisión 80). /api/** exige autenticación
// (SecurityConfig); los roles y el creador se comprueban en EjercicioService.
@RestController
@RequestMapping("/api/ejercicios")
@Tag(name = "Ejercicios", description = "Catálogo de ejercicios")
public class EjercicioController {

    private final EjercicioService ejercicioService;

    public EjercicioController(EjercicioService ejercicioService) {
        this.ejercicioService = ejercicioService;
    }

    @GetMapping
    @Operation(summary = "Listar el catálogo de ejercicios",
            description = "Solo los activos, salvo con incluirInactivos=true.")
    @ApiResponse(responseCode = "200", description = "Lista de ejercicios")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    public List<EjercicioResponse> listar(
            @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        return ejercicioService.listar(incluirInactivos);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de un ejercicio del catálogo", description = "También uno desactivado.")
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
    @ApiResponse(responseCode = "403", description = "El usuario es JUGADOR")
    @ApiResponse(responseCode = "409", description = "Ya existe un ejercicio con ese nombre (sin distinguir mayúsculas)")
    public EjercicioResponse crear(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @RequestBody CrearEjercicioRequest request) {
        return ejercicioService.crear(principal.usuarioAutenticado(), request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Editar el nombre y el tipo de un ejercicio",
            description = "Su creador o el ADMIN; también un ejercicio usado o desactivado.")
    @ApiResponse(responseCode = "200", description = "El ejercicio editado")
    @ApiResponse(responseCode = "400", description = "Falta el nombre o el tipo")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es su creador ni el ADMIN")
    @ApiResponse(responseCode = "404", description = "Ejercicio inexistente")
    @ApiResponse(responseCode = "409", description = "Otro ejercicio ya tiene ese nombre (sin distinguir mayúsculas)")
    public EjercicioResponse editar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @RequestBody CrearEjercicioRequest request) {
        return ejercicioService.editar(principal.usuarioAutenticado(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar un ejercicio sin uso",
            description = "Su creador o el ADMIN. Un ejercicio usado no se borra: se desactiva.")
    @ApiResponse(responseCode = "204", description = "Ejercicio borrado")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es su creador ni el ADMIN")
    @ApiResponse(responseCode = "404", description = "Ejercicio inexistente")
    @ApiResponse(responseCode = "409", description = "El ejercicio está en uso")
    public void borrar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        ejercicioService.borrar(principal.usuarioAutenticado(), id);
    }

    @PostMapping("/{id}/desactivar")
    @Operation(summary = "Desactivar un ejercicio",
            description = "Solo ADMIN. No se agrega a plantillas ni planes; los existentes lo siguen mostrando.")
    @ApiResponse(responseCode = "200", description = "El ejercicio, desactivado")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN")
    @ApiResponse(responseCode = "404", description = "Ejercicio inexistente")
    public EjercicioResponse desactivar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        return ejercicioService.desactivar(principal.usuarioAutenticado(), id);
    }

    @PostMapping("/{id}/reactivar")
    @Operation(summary = "Reactivar un ejercicio", description = "Solo ADMIN.")
    @ApiResponse(responseCode = "200", description = "El ejercicio, activo")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN")
    @ApiResponse(responseCode = "404", description = "Ejercicio inexistente")
    public EjercicioResponse reactivar(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        return ejercicioService.reactivar(principal.usuarioAutenticado(), id);
    }
}
