package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

// Cuerpo de POST …/planes/{planId}/dias/{diaId}/mover: la fecha actual nueva
// del día (T29). El número del día no cambia.
public record MoverDiaPlanRequest(@NotNull LocalDate fecha) {
}
