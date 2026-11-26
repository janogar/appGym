package com.entrenamiento.app_entrenamiento.service.mapper;

import com.entrenamiento.app_entrenamiento.dto.SemanaResponse;
import com.entrenamiento.app_entrenamiento.model.SemanaEntrenamiento;

// Mapeo manual SemanaEntrenamiento -> DTO (decisión 39). Solo lo usan los services.
public final class SemanaMapper {

    private SemanaMapper() {
    }

    public static SemanaResponse aResponse(SemanaEntrenamiento semana) {
        return new SemanaResponse(
                semana.getNumeroSemana(),
                semana.getFechaInicio(),
                semana.getFechaFin(),
                semana.isActiva());
    }
}
