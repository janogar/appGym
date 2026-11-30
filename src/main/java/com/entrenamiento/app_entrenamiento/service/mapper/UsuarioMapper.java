package com.entrenamiento.app_entrenamiento.service.mapper;

import java.time.Instant;

import com.entrenamiento.app_entrenamiento.dto.UsuarioAdminResponse;
import com.entrenamiento.app_entrenamiento.dto.UsuarioResponse;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;

// Mapeo manual Usuario -> DTO (decisión 39). Solo lo usan los services.
public final class UsuarioMapper {

    private UsuarioMapper() {
    }

    public static UsuarioResponse aResponse(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getApellido(),
                usuario.getEmail(),
                usuario.getRol(),
                usuario.isActivo(),
                entrenadorId(usuario),
                funciones(usuario));
    }

    // Listado del ADMIN (decisión 109). ahora sale del Clock: decide si un
    // bloqueo automático sigue vigente.
    public static UsuarioAdminResponse aAdminResponse(Usuario usuario, Instant ahora) {
        Instant hasta = usuario.getBloqueadoHasta();
        return new UsuarioAdminResponse(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getApellido(),
                usuario.getEmail(),
                usuario.getRol(),
                usuario.isActivo(),
                entrenadorId(usuario),
                usuario.isDebeCambiarPassword(),
                usuario.estaBloqueado(ahora),
                usuario.isBloqueoManual(),
                hasta != null && hasta.isAfter(ahora) ? hasta : null,
                usuario.getFechaDesactivacion());
    }

    private static Integer entrenadorId(Usuario usuario) {
        return usuario.getRol() == Rol.JUGADOR && usuario.getEntrenador() != null
                ? usuario.getEntrenador().getId()
                : null;
    }

    private static UsuarioResponse.Funciones funciones(Usuario usuario) {
        return usuario.getRol() == Rol.JUGADOR
                ? new UsuarioResponse.Funciones(
                        usuario.isUsaPesoCorporal(),
                        usuario.isUsaRpe(),
                        usuario.isUsaClips())
                : null;
    }
}
