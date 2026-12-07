package com.entrenamiento.app_entrenamiento.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.entrenamiento.app_entrenamiento.dto.BajaSuscripcionPushRequest;
import com.entrenamiento.app_entrenamiento.dto.ClavePublicaPushResponse;
import com.entrenamiento.app_entrenamiento.dto.PreferenciasAvisosRequest;
import com.entrenamiento.app_entrenamiento.dto.PreferenciasAvisosResponse;
import com.entrenamiento.app_entrenamiento.dto.PruebaPushResponse;
import com.entrenamiento.app_entrenamiento.dto.SuscripcionPushRequest;
import com.entrenamiento.app_entrenamiento.dto.SuscripcionPushResponse;
import com.entrenamiento.app_entrenamiento.security.UsuarioPrincipal;
import com.entrenamiento.app_entrenamiento.service.EnvioPushService;
import com.entrenamiento.app_entrenamiento.service.SuscripcionPushService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

// Avisos push del usuario autenticado (T144, decisión 159): clave pública para
// suscribir el navegador, alta y baja de la suscripción de su celular, prueba
// y tipos de aviso que apaga.
@RestController
@Tag(name = "Avisos push", description = "Suscripción del celular a los avisos push y sus preferencias")
public class PushController {

    private static final String SIN_CREDENCIALES = "Sin credenciales o credenciales incorrectas";

    private final SuscripcionPushService suscripciones;
    private final EnvioPushService envio;

    public PushController(SuscripcionPushService suscripciones, EnvioPushService envio) {
        this.suscripciones = suscripciones;
        this.envio = envio;
    }

    @GetMapping("/api/push/clave-publica")
    @Operation(summary = "Clave pública de los avisos push",
            description = "Clave pública VAPID del servidor, en base64url, para suscribir el navegador. "
                    + "Es null si el servidor no tiene claves configuradas.")
    @ApiResponse(responseCode = "200", description = "La clave pública, o null sin claves")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    public ClavePublicaPushResponse clavePublica() {
        return new ClavePublicaPushResponse(envio.clavePublica());
    }

    @PostMapping("/api/yo/suscripciones-push")
    @Operation(summary = "Suscribir este celular a los avisos push",
            description = "Endpoint https y claves p256dh (65 bytes) y auth (16 bytes) en base64url, tal como "
                    + "las da el navegador. Si el endpoint ya estaba (mismo celular, otro login) se reasigna al "
                    + "usuario autenticado y se actualizan las claves.")
    @ApiResponse(responseCode = "200", description = "La suscripción registrada")
    @ApiResponse(responseCode = "400", description = "Endpoint que no es una URL https, o claves mal formadas")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    public SuscripcionPushResponse suscribir(
            @AuthenticationPrincipal UsuarioPrincipal principal, @RequestBody SuscripcionPushRequest request) {
        return suscripciones.suscribir(principal.usuarioAutenticado(), request);
    }

    @DeleteMapping("/api/yo/suscripciones-push")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Dar de baja la suscripción de este celular",
            description = "Borra solo la suscripción propia con ese endpoint; si no existe o es de otro "
                    + "usuario, no hace nada.")
    @ApiResponse(responseCode = "204", description = "Suscripción borrada, o no había")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    public void desuscribir(
            @AuthenticationPrincipal UsuarioPrincipal principal, @RequestBody BajaSuscripcionPushRequest request) {
        suscripciones.desuscribir(principal.usuarioAutenticado(), request.endpoint());
    }

    @PostMapping("/api/yo/suscripciones-push/prueba")
    @Operation(summary = "Mandar un aviso de prueba",
            description = "Manda un aviso de prueba a todas las suscripciones del usuario, sin mirar sus "
                    + "preferencias. Devuelve a cuántas intentó mandar (0 si no tiene).")
    @ApiResponse(responseCode = "200", description = "Cantidad de suscripciones a las que se intentó mandar")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    @ApiResponse(responseCode = "409", description = "Los avisos push no están configurados en el servidor")
    public PruebaPushResponse prueba(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return new PruebaPushResponse(envio.enviarPrueba(principal.usuarioAutenticado().id()));
    }

    @GetMapping("/api/yo/preferencias-avisos")
    @Operation(summary = "Tipos de aviso push del usuario",
            description = "Los tipos del rol del usuario (cinco el entrenador, dos el jugador, ninguno el "
                    + "admin) y si cada uno está encendido.")
    @ApiResponse(responseCode = "200", description = "Los tipos de aviso y su estado")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    public PreferenciasAvisosResponse preferencias(@AuthenticationPrincipal UsuarioPrincipal principal) {
        return suscripciones.preferencias(principal.usuarioAutenticado());
    }

    @PutMapping("/api/yo/preferencias-avisos")
    @Operation(summary = "Apagar tipos de aviso push",
            description = "Reemplaza los tipos apagados del usuario; los que no figuran quedan encendidos.")
    @ApiResponse(responseCode = "200", description = "Los tipos de aviso y su estado")
    @ApiResponse(responseCode = "400", description = "Falta la lista, o un tipo no corresponde al rol del usuario")
    @ApiResponse(responseCode = "401", description = SIN_CREDENCIALES)
    public PreferenciasAvisosResponse actualizarPreferencias(
            @AuthenticationPrincipal UsuarioPrincipal principal, @RequestBody PreferenciasAvisosRequest request) {
        return suscripciones.actualizar(principal.usuarioAutenticado(), request);
    }
}
