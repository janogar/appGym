package com.entrenamiento.app_entrenamiento.service.mapper;

import com.entrenamiento.app_entrenamiento.dto.EjercicioResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;

// Mapeo manual Ejercicio -> DTO (decisión 39). Solo lo usan los services.
// foto no se expone (decisión 46); video sí (decisión 129).
public final class EjercicioMapper {

    private EjercicioMapper() {
    }

    public static EjercicioResponse aResponse(Ejercicio ejercicio) {
        return new EjercicioResponse(
                ejercicio.getId(),
                ejercicio.getNombre(),
                ejercicio.getTipo(),
                ejercicio.isActivo(),
                ejercicio.getCreadoPor() == null ? null : ejercicio.getCreadoPor().getId(),
                ejercicio.getVideo());
    }
}
