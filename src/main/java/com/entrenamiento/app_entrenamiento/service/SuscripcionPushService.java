package com.entrenamiento.app_entrenamiento.service;

import java.net.URI;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.PreferenciasAvisosRequest;
import com.entrenamiento.app_entrenamiento.dto.PreferenciasAvisosResponse;
import com.entrenamiento.app_entrenamiento.dto.SuscripcionPushRequest;
import com.entrenamiento.app_entrenamiento.dto.SuscripcionPushResponse;
import com.entrenamiento.app_entrenamiento.model.AvisoApagado;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.SuscripcionPush;
import com.entrenamiento.app_entrenamiento.model.TipoAviso;
import com.entrenamiento.app_entrenamiento.repository.AvisoApagadoRepository;
import com.entrenamiento.app_entrenamiento.repository.SuscripcionPushRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.mapper.SuscripcionPushMapper;

// Suscripciones push de los celulares y tipos de aviso que cada usuario apaga
// (T144, decisión 159). El endpoint identifica al celular: si ya existe, se
// reasigna al usuario actual (mismo celular, otro login). Cada usuario toca
// solo lo suyo. El entrenador tiene cinco interruptores y el jugador dos.
@Service
@Transactional
public class SuscripcionPushService {

    private static final List<TipoAviso> TIPOS_ENTRENADOR = List.of(
            TipoAviso.ENTRENAMIENTO_EMPEZADO, TipoAviso.DIA_TERMINADO, TipoAviso.RM_NUEVO,
            TipoAviso.CLIP_SUBIDO, TipoAviso.COMENTARIO, TipoAviso.DOLOR_ALTO);
    private static final List<TipoAviso> TIPOS_JUGADOR = List.of(
            TipoAviso.CLIP_COMENTADO, TipoAviso.PLAN_ASIGNADO);

    private final SuscripcionPushRepository suscripciones;
    private final AvisoApagadoRepository apagados;
    private final Clock clock;

    public SuscripcionPushService(
            SuscripcionPushRepository suscripciones, AvisoApagadoRepository apagados, Clock clock) {
        this.suscripciones = suscripciones;
        this.apagados = apagados;
        this.clock = clock;
    }

    // Alta, o reasignación si el endpoint ya existía (con claves nuevas).
    public SuscripcionPushResponse suscribir(UsuarioAutenticado autenticado, SuscripcionPushRequest request) {
        if (request == null) {
            throw new DatosInvalidosException("Falta la suscripción");
        }
        String endpoint = validarEndpoint(request.endpoint());
        validarClave(request.p256dh(), CifradoPush.LARGO_PUNTO, "p256dh");
        validarClave(request.auth(), CifradoPush.LARGO_AUTH, "auth");
        try {
            CifradoPush.clavePublica(Base64.getUrlDecoder().decode(request.p256dh()));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new DatosInvalidosException("La clave p256dh no es un punto P-256 válido");
        }
        SuscripcionPush suscripcion = suscripciones.findByEndpoint(endpoint).orElse(null);
        if (suscripcion == null) {
            suscripcion = suscripciones.save(new SuscripcionPush(
                    autenticado.id(), endpoint, request.p256dh(), request.auth(), clock.instant()));
        } else {
            suscripcion.reasignar(autenticado.id(), request.p256dh(), request.auth());
        }
        return SuscripcionPushMapper.aResponse(suscripcion);
    }

    // Borra solo la del propio usuario; si no existe o es de otro, no hace nada.
    public void desuscribir(UsuarioAutenticado autenticado, String endpoint) {
        if (endpoint != null) {
            suscripciones.borrarDelUsuarioPorEndpoint(autenticado.id(), endpoint);
        }
    }

    // Logout: la suscripción de este celular, si es de ese usuario.
    public void borrarDelUsuarioPorEndpoint(int usuarioId, String endpoint) {
        if (endpoint != null) {
            suscripciones.borrarDelUsuarioPorEndpoint(usuarioId, endpoint);
        }
    }

    @Transactional(readOnly = true)
    public PreferenciasAvisosResponse preferencias(UsuarioAutenticado autenticado) {
        Set<TipoAviso> apagadosDelUsuario = apagados.findByUsuarioId(autenticado.id()).stream()
                .map(AvisoApagado::getTipo)
                .collect(Collectors.toSet());
        return new PreferenciasAvisosResponse(tiposDe(autenticado.rol()).stream()
                .map(tipo -> new PreferenciasAvisosResponse.Preferencia(tipo, !apagadosDelUsuario.contains(tipo)))
                .toList());
    }

    // Reemplaza los tipos apagados del usuario. Uno que no es de su rol da 400.
    public PreferenciasAvisosResponse actualizar(UsuarioAutenticado autenticado, PreferenciasAvisosRequest request) {
        if (request == null || request.apagados() == null) {
            throw new DatosInvalidosException("Faltan los tipos de aviso apagados");
        }
        List<TipoAviso> permitidos = tiposDe(autenticado.rol());
        for (TipoAviso tipo : request.apagados()) {
            if (tipo == null || !permitidos.contains(tipo)) {
                throw new DatosInvalidosException("Tipo de aviso que no corresponde al rol: " + tipo);
            }
        }
        apagados.borrarDelUsuario(autenticado.id());
        apagados.saveAll(request.apagados().stream()
                .distinct()
                .map(tipo -> new AvisoApagado(autenticado.id(), tipo))
                .toList());
        return preferencias(autenticado);
    }

    private static List<TipoAviso> tiposDe(Rol rol) {
        return switch (rol) {
            case ENTRENADOR -> TIPOS_ENTRENADOR;
            case JUGADOR -> TIPOS_JUGADOR;
            default -> List.of();
        };
    }

    // URL absoluta https con host.
    private static String validarEndpoint(String endpoint) {
        if (endpoint == null || endpoint.isBlank()) {
            throw new DatosInvalidosException("Falta el endpoint");
        }
        try {
            URI uri = URI.create(endpoint);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
                throw new DatosInvalidosException("El endpoint debe ser una URL https");
            }
        } catch (IllegalArgumentException e) {
            throw new DatosInvalidosException("El endpoint no es una URL válida");
        }
        return endpoint;
    }

    // base64url que decodifica al largo esperado; el punto P-256 empieza con 0x04.
    private static void validarClave(String valor, int largo, String nombre) {
        byte[] bytes;
        try {
            bytes = valor == null ? null : Base64.getUrlDecoder().decode(valor);
        } catch (IllegalArgumentException e) {
            bytes = null;
        }
        if (bytes == null || bytes.length != largo || (largo == CifradoPush.LARGO_PUNTO && bytes[0] != 0x04)) {
            throw new DatosInvalidosException("La clave " + nombre + " no es válida");
        }
    }
}
