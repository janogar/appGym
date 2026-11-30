package com.entrenamiento.app_entrenamiento.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

// Cuerpo de POST y PUT …/planes/{planId}/series/{serieId}/resultado
// (decisión 75): peso y repeticiones obligatorios; el resto, opcional. Todo
// ≥ 0, como la decisión 54; rpe opcional de 1 a 10 (decisión 128).
public record ResultadoPlanRequest(
        @NotNull @PositiveOrZero Double peso,
        @NotNull @PositiveOrZero Integer repeticiones,
        @PositiveOrZero Integer repeticionesParte2,
        @PositiveOrZero Integer duracionSegundos,
        @PositiveOrZero Double alturaSaltoCm,
        @Min(1) @Max(10) Integer rpe) {
}
