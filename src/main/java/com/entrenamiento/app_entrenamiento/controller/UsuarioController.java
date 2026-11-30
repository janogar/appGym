package com.entrenamiento.app_entrenamiento.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.CrearEntrenadorRequest;
import com.entrenamiento.app_entrenamiento.dto.CrearJugadorRequest;
import com.entrenamiento.app_entrenamiento.dto.EntrenadorDestinoRequest;
import com.entrenamiento.app_entrenamiento.dto.FuncionesJugadorRequest;
import com.entrenamiento.app_entrenamiento.dto.RegistroRequest;
import com.entrenamiento.app_entrenamiento.dto.ResetPasswordRequest;
import com.entrenamiento.app_entrenamiento.dto.UsuarioAdminResponse;
import com.entrenamiento.app_entrenamiento.dto.UsuarioResponse;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.BajaEntrenadorService;
import com.entrenamiento.app_entrenamiento.service.BloqueoService;
import com.entrenamiento.app_entrenamiento.service.DesactivacionJugadorService;
import com.entrenamiento.app_entrenamiento.service.PasswordService;
import com.entrenamiento.app_entrenamiento.service.UsuarioService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api")
@Tag(name = "Usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final PasswordService passwordService;
    private final BloqueoService bloqueoService;
    private final DesactivacionJugadorService desactivacionJugadorService;
    private final BajaEntrenadorService bajaEntrenadorService;

    public UsuarioController(
            UsuarioService usuarioService,
            PasswordService passwordService,
            BloqueoService bloqueoService,
            DesactivacionJugadorService desactivacionJugadorService,
            BajaEntrenadorService bajaEntrenadorService) {
        this.usuarioService = usuarioService;
        this.passwordService = passwordService;
        this.bloqueoService = bloqueoService;
        this.desactivacionJugadorService = desactivacionJugadorService;
        this.bajaEntrenadorService = bajaEntrenadorService;
    }

    // Público (ver SecurityConfig).
    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirements
    @Operation(summary = "Registrarse con un código de invitación (público)",
            description = "Crea siempre un JUGADOR del entrenador que generó el código, sin plan hasta que su "
                    + "entrenador le asigne uno, y el código queda usado. Pide nombre, apellido, email, "
                    + "contraseña de al menos 10 caracteres y código. El rol no se elige.")
    @ApiResponse(responseCode = "201", description = "Jugador creado")
    @ApiResponse(responseCode = "400", description = "Faltan campos, email inválido, contraseña corta "
            + "o código inexistente, vencido, usado o revocado")
    @ApiResponse(responseCode = "409", description = "Ya existe un usuario con ese email")
    public UsuarioResponse registrar(@RequestBody RegistroRequest request) {
        return usuarioService.registrar(request);
    }

    // Jugadores del entrenador autenticado, por nombre, también los desactivados.
    @GetMapping("/jugadores")
    @Operation(summary = "Jugadores del entrenador autenticado, ordenados por nombre",
            description = "Incluye a los desactivados, con activo=false.")
    @ApiResponse(responseCode = "200", description = "Lista de jugadores")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ENTRENADOR")
    public List<UsuarioResponse> listarJugadores(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return usuarioService.listarJugadores(principal.usuarioAutenticado());
    }

    @PostMapping("/jugadores")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Dar de alta un jugador del entrenador autenticado",
            description = "Nace sin plan hasta que el entrenador le asigne uno. "
                    + "La contraseña necesita al menos 10 caracteres.")
    @ApiResponse(responseCode = "201", description = "Jugador creado")
    @ApiResponse(responseCode = "400", description = "Falta nombre, email inválido o contraseña corta")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ENTRENADOR")
    @ApiResponse(responseCode = "409", description = "Ya existe un usuario con ese email")
    public UsuarioResponse crearJugador(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @RequestBody CrearJugadorRequest request) {
        return usuarioService.crearJugador(principal.usuarioAutenticado(), request);
    }

    @PostMapping("/entrenadores")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Dar de alta un entrenador (solo ADMIN)",
            description = "Crea un ENTRENADOR activo con nombre, apellido, email y una contraseña temporal "
                    + "de al menos 10 caracteres que elige el ADMIN. El entrenador queda con "
                    + "debeCambiarPassword=true.")
    @ApiResponse(responseCode = "201", description = "Entrenador creado")
    @ApiResponse(responseCode = "400", description = "Faltan campos, email inválido o contraseña corta")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN")
    @ApiResponse(responseCode = "409", description = "Ya existe un usuario con ese email")
    public UsuarioResponse crearEntrenador(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @RequestBody CrearEntrenadorRequest request) {
        return usuarioService.crearEntrenador(principal.usuarioAutenticado(), request);
    }

    @GetMapping("/usuarios")
    @Operation(summary = "Usuarios, ordenados por nombre (solo ADMIN)",
            description = "Todas las cuentas, también las desactivadas (activo=false), ordenadas por nombre, "
                    + "apellido e id, sin paginación. Los filtros rol y entrenadorId son opcionales y se "
                    + "combinan. bloqueado es true con un bloqueo manual o con uno automático todavía vigente; "
                    + "bloqueadoHasta trae el fin del automático vigente y es null si no hay. La lectura no "
                    + "queda en la auditoría.")
    @ApiResponse(responseCode = "200", description = "Lista de usuarios")
    @ApiResponse(responseCode = "400", description = "El rol no existe")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN")
    @ApiResponse(responseCode = "404", description = "entrenadorId inexistente, o no es de un entrenador")
    public List<UsuarioAdminResponse> listarUsuarios(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @Parameter(description = "Solo los usuarios de ese rol")
            @RequestParam(required = false) Rol rol,
            @Parameter(description = "Solo los jugadores de ese entrenador, activos o no")
            @RequestParam(required = false) Integer entrenadorId) {
        return usuarioService.listarParaAdmin(principal.usuarioAutenticado(), rol, entrenadorId);
    }

    @PostMapping("/usuarios/{id}/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Resetear la contraseña de un usuario (solo ADMIN)",
            description = "Asigna una contraseña temporal de al menos 10 caracteres que elige el ADMIN. "
                    + "El usuario queda con debeCambiarPassword=true y se revocan todos sus refresh tokens. "
                    + "El ADMIN nunca ve la contraseña guardada.")
    @ApiResponse(responseCode = "204", description = "Contraseña reseteada")
    @ApiResponse(responseCode = "400", description = "Contraseña temporal corta")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN")
    @ApiResponse(responseCode = "404", description = "Usuario inexistente")
    public void resetearPassword(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @RequestBody ResetPasswordRequest request) {
        passwordService.resetear(principal.usuarioAutenticado(), id, request);
    }

    @PostMapping("/usuarios/{id}/bloquear")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Bloquear un usuario (solo ADMIN)",
            description = "Bloqueo manual: el usuario no puede hacer login ni renovar el token hasta que el "
                    + "ADMIN lo desbloquee. Se revocan todos sus refresh tokens; un access token que ya tenga "
                    + "sigue valiendo hasta que vence (15 minutos como máximo). Bloquear no es desactivar. "
                    + "Si ya estaba bloqueado, responde igual.")
    @ApiResponse(responseCode = "204", description = "Usuario bloqueado")
    @ApiResponse(responseCode = "400", description = "El ADMIN intenta bloquearse a sí mismo")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN")
    @ApiResponse(responseCode = "404", description = "Usuario inexistente")
    public void bloquear(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        bloqueoService.bloquear(principal.usuarioAutenticado(), id);
    }

    @PostMapping("/usuarios/{id}/desbloquear")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Desbloquear un usuario (solo ADMIN)",
            description = "Levanta el bloqueo manual y también el automático (5 logins fallidos seguidos) "
                    + "si sigue vigente, y reinicia el contador de intentos fallidos. "
                    + "Si no estaba bloqueado, responde igual.")
    @ApiResponse(responseCode = "204", description = "Usuario desbloqueado")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN")
    @ApiResponse(responseCode = "404", description = "Usuario inexistente")
    public void desbloquear(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        bloqueoService.desbloquear(principal.usuarioAutenticado(), id);
    }

    @GetMapping("/jugadores/{id}")
    @Operation(summary = "Datos de un jugador",
            description = "Lo ven el propio jugador, su entrenador y el ADMIN; también si está desactivado.")
    @ApiResponse(responseCode = "200", description = "El jugador")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es el propio jugador, su entrenador ni el ADMIN")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente, o el id no es de un jugador")
    public UsuarioResponse jugador(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        return usuarioService.buscarJugador(principal.usuarioAutenticado(), id);
    }

    @PatchMapping("/jugadores/{id}/funciones")
    @Operation(summary = "Activar o desactivar funciones de un jugador (su entrenador)",
            description = "Permite activar o desactivar las funciones opcionales del jugador (peso corporal, "
                    + "RPE y clips de técnica). Solo su entrenador.")
    @ApiResponse(responseCode = "200", description = "El jugador con sus funciones actualizadas")
    @ApiResponse(responseCode = "400", description = "No se envió ninguna función para actualizar")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es su entrenador")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente, o el id no es de un jugador")
    @ApiResponse(responseCode = "409", description = "El jugador está desactivado: sus datos son solo de lectura")
    public UsuarioResponse actualizarFunciones(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @RequestBody(required = false) FuncionesJugadorRequest request) {
        return usuarioService.actualizarFunciones(principal.usuarioAutenticado(), id, request);
    }

    @PostMapping("/jugadores/{id}/desactivar")
    @Operation(summary = "Desactivar un jugador (su entrenador o el ADMIN)",
            description = "La cuenta queda con activo=false y la fecha de desactivación: no puede hacer login "
                    + "ni renovar el token, y se revocan todos sus refresh tokens; un access token que ya tenga "
                    + "sigue valiendo hasta que vence (15 minutos como máximo). Su entrenador y el ADMIN siguen "
                    + "leyendo sus datos, pero toda escritura sobre él (plan, días, asignación, resultados, RM "
                    + "y comentarios) da 409. Si ya estaba desactivado, responde igual y no cambia nada.")
    @ApiResponse(responseCode = "200", description = "El jugador desactivado")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es su entrenador ni el ADMIN")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente, o el id no es de un jugador")
    public UsuarioResponse desactivarJugador(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        return desactivacionJugadorService.desactivar(principal.usuarioAutenticado(), id);
    }

    @PostMapping("/jugadores/{id}/reactivar")
    @Operation(summary = "Reactivar un jugador (su entrenador o el ADMIN)",
            description = "La cuenta vuelve a activo=true, con todos sus datos: puede hacer login y escribir "
                    + "como antes. Si ya estaba activo, responde igual y no cambia nada.")
    @ApiResponse(responseCode = "200", description = "El jugador reactivado")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "No es su entrenador ni el ADMIN")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente, o el id no es de un jugador")
    public UsuarioResponse reactivarJugador(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        return desactivacionJugadorService.reactivar(principal.usuarioAutenticado(), id);
    }

    @PostMapping("/jugadores/{id}/reasignar")
    @Operation(summary = "Reasignar un jugador a otro entrenador (solo ADMIN)",
            description = "Cambia su entrenador; su historial (planes, resultados, RM y comentarios) sigue con él. "
                    + "El nuevo entrenador lo lee y lo escribe; el anterior deja de verlo (403). Un jugador "
                    + "desactivado también se reasigna y sigue desactivado.")
    @ApiResponse(responseCode = "200", description = "El jugador, con su nuevo entrenadorId")
    @ApiResponse(responseCode = "400", description = "Falta entrenadorId o es su entrenador actual")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN")
    @ApiResponse(responseCode = "404", description = "Jugador o entrenador inexistente, o de otro rol")
    @ApiResponse(responseCode = "409", description = "El entrenador de destino está dado de baja")
    public UsuarioResponse reasignarJugador(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id,
            @RequestBody EntrenadorDestinoRequest request) {
        return bajaEntrenadorService.reasignar(principal.usuarioAutenticado(), id, request);
    }

    @PostMapping("/entrenadores/{id}/desactivar")
    @Operation(summary = "Dar de baja un entrenador (solo ADMIN)",
            description = "Solo sin jugadores activos: antes hay que reasignarlos. Los desactivados quedan con "
                    + "él. La cuenta queda con activo=false y la fecha de desactivación: no puede hacer login "
                    + "ni renovar el token, y se revocan sus refresh tokens y sus códigos de invitación "
                    + "pendientes. Sus plantillas quedan inactivas (el ADMIN las puede pasar a otro entrenador) "
                    + "y sus ejercicios, en el catálogo. Si ya estaba dado de baja, responde igual y no cambia "
                    + "nada.")
    @ApiResponse(responseCode = "200", description = "El entrenador dado de baja")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN")
    @ApiResponse(responseCode = "404", description = "Entrenador inexistente, o el id no es de un entrenador")
    @ApiResponse(responseCode = "409", description = "El entrenador tiene jugadores activos")
    public UsuarioResponse desactivarEntrenador(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        return bajaEntrenadorService.desactivar(principal.usuarioAutenticado(), id);
    }

    @PostMapping("/entrenadores/{id}/reactivar")
    @Operation(summary = "Reactivar un entrenador (solo ADMIN)",
            description = "La cuenta vuelve a activo=true y sus plantillas vuelven a estar activas; los "
                    + "códigos revocados en la baja no vuelven. Si ya estaba activo, responde igual y no cambia "
                    + "nada.")
    @ApiResponse(responseCode = "200", description = "El entrenador reactivado")
    @ApiResponse(responseCode = "401", description = "Sin credenciales o credenciales incorrectas")
    @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN")
    @ApiResponse(responseCode = "404", description = "Entrenador inexistente, o el id no es de un entrenador")
    public UsuarioResponse reactivarEntrenador(
            @AuthenticationPrincipal UsuarioPrincipal principal,
            @PathVariable int id) {
        return bajaEntrenadorService.reactivar(principal.usuarioAutenticado(), id);
    }
}
