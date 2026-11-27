package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;
import java.time.LocalDate;

// Un plan del jugador en la lista, sin sus partes. plantillaId es la
// plantilla de origen (null si se borró); semanas es la cantidad.
public record PlanAsignadoListaResponse(
        int id,
        Integer plantillaId,
        String nombre,
        LocalDate fechaInicio,
        boolean activo,
        Instant asignadoEn,
        int semanas) {
}
