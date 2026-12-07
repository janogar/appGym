package com.entrenamiento.app_entrenamiento.service.mapper;

import com.entrenamiento.app_entrenamiento.dto.AvisoResponse;
import com.entrenamiento.app_entrenamiento.model.Aviso;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Usuario;

// Mapeo manual Aviso -> DTO (decisión 39).
public final class AvisoMapper {

    private AvisoMapper() {
    }

    public static AvisoResponse aResponse(Aviso aviso) {
        Usuario jugador = aviso.getJugador();
        Ejercicio ejercicio = aviso.getEjercicio();
        return new AvisoResponse(
                aviso.getId(),
                aviso.getTipo(),
                jugador.getId(),
                nombreCompleto(jugador),
                aviso.getPlanId(),
                aviso.getDiaId(),
                aviso.getClipId(),
                ejercicio == null ? null : ejercicio.getId(),
                ejercicio == null ? null : ejercicio.getNombre(),
                aviso.getCreadoEn(),
                aviso.getLeidoEn());
    }

    // Sin apellido (jugadores creados por el entrenador) se muestra solo el nombre.
    public static String nombreCompleto(Usuario usuario) {
        String apellido = usuario.getApellido();
        return apellido == null || apellido.isBlank()
                ? usuario.getNombre()
                : usuario.getNombre() + " " + apellido;
    }
}
