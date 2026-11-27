package com.entrenamiento.app_entrenamiento.service.mapper;

import com.entrenamiento.app_entrenamiento.dto.PlanAsignadoResumenResponse;
import com.entrenamiento.app_entrenamiento.model.PlanAsignado;

// Mapeo manual PlanAsignado -> DTO (decisión 39). Solo lo usan los services.
public final class PlanAsignadoMapper {

    private PlanAsignadoMapper() {
    }

    public static PlanAsignadoResumenResponse aResumen(PlanAsignado plan) {
        return new PlanAsignadoResumenResponse(
                plan.getId(),
                plan.getJugador().getId(),
                plan.getPlantillaId(),
                plan.getNombre(),
                plan.getFechaInicio(),
                plan.getSemanas().size());
    }
}
