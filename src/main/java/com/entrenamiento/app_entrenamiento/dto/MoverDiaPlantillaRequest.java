package com.entrenamiento.app_entrenamiento.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

// Cuerpo de POST /api/plantillas/{id}/dias/{diaId}/mover: el número nuevo del
// día en su semana, de 1 a 7 (decisión 22) y libre.
public record MoverDiaPlantillaRequest(@NotNull @Min(1) @Max(7) Integer numero) {
}
