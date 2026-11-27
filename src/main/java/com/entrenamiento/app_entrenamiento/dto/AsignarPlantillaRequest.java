package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

// Cuerpo de POST /api/plantillas/{id}/asignaciones: los jugadores, sin
// repetir, y la fecha de inicio del plan (puede ser pasada).
public record AsignarPlantillaRequest(
        @NotEmpty List<@NotNull Integer> jugadorIds,
        @NotNull LocalDate fechaInicio) {
}
