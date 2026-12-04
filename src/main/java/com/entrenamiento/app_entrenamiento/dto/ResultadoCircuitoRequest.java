package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

// Cuerpo de POST y PUT …/planes/{planId}/ejercicios/{ejercicioId}/circuito
// (decisión 154): vueltasCompletadas (>= 1) y duracionSegundos (>= 0)
// obligatorios; tiemposVueltas opcional (si viene con elementos, su cantidad
// debe coincidir con vueltasCompletadas).
public record ResultadoCircuitoRequest(
        @NotNull @Min(1) Integer vueltasCompletadas,
        @NotNull @PositiveOrZero Integer duracionSegundos,
        List<@NotNull @PositiveOrZero Integer> tiemposVueltas) {
}
