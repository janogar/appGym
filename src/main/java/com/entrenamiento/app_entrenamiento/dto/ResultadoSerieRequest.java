package com.entrenamiento.app_entrenamiento.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

// Cuerpo de POST /api/jugadores/{id}/dias/{dia}/resultados.
// bloque y serie se numeran desde 1, como en DiaDetalleResponse.
public record ResultadoSerieRequest(
        @NotNull @Positive Integer ejercicioDelDiaId,
        @NotNull @Positive Integer bloque,
        @NotNull @Positive Integer serie,
        @NotNull @PositiveOrZero Double peso,
        @NotNull @PositiveOrZero Integer repeticiones,
        @PositiveOrZero Integer repeticionesParte2,
        @PositiveOrZero Integer segundos,
        @PositiveOrZero Double alturaSaltoCm) {
}
