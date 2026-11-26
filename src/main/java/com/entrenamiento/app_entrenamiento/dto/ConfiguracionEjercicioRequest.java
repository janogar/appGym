package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

// Cuerpo de PUT /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}/configuracion.
// Cada modo usa sus campos de serie: REPETICIONES {repeticiones},
// COMBINADAS {repeticiones, repeticionesParte2}, SEGUNDOS {segundos}.
// porcentaje va en % (0 a 115, null = 0); se guarda como fracción.
public record ConfiguracionEjercicioRequest(
        String observacion,
        @NotNull @Size(max = 5) @Valid List<BloqueRequest> bloques) {

    public record BloqueRequest(
            @NotNull Modo modo,
            @DecimalMin("0") @DecimalMax("115") Double porcentaje,
            @NotNull @Size(max = 5) @Valid List<SerieRequest> series) {
    }

    public record SerieRequest(
            @PositiveOrZero Integer repeticiones,
            @PositiveOrZero Integer repeticionesParte2,
            @PositiveOrZero Integer segundos) {
    }

    public enum Modo {
        REPETICIONES,
        COMBINADAS,
        SEGUNDOS
    }
}
