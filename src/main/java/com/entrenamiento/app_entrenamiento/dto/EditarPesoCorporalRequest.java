package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

// Cuerpo de PUT /api/jugadores/{jugadorId}/peso-corporal/{pesoId} (decisión 127).
// peso > 0 y fecha no futura se validan en el service.
public record EditarPesoCorporalRequest(
        @NotNull Double peso,
        @NotNull LocalDate fecha) {
}
