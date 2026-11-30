package com.entrenamiento.app_entrenamiento.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

// Cuerpo de POST y PUT …/planes/{planId}/dias/{diaId}/estado (T86,
// decisión 128): sueño, fatiga y dolor obligatorios de 1 a 5.
public record EstadoDiaRequest(
        @NotNull @Min(1) @Max(5) Integer sueno,
        @NotNull @Min(1) @Max(5) Integer fatiga,
        @NotNull @Min(1) @Max(5) Integer dolor) {
}
