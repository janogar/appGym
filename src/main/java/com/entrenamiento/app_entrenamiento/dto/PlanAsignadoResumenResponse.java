package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;

// Plan asignado, sin sus partes. plantillaId es la plantilla de origen (null
// si se borró); semanas es la cantidad.
public record PlanAsignadoResumenResponse(
        int id,
        int jugadorId,
        Integer plantillaId,
        String nombre,
        LocalDate fechaInicio,
        int semanas) {
}
