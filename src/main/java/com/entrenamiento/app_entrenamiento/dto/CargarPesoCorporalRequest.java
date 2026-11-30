package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

// Cuerpo de POST /api/jugadores/{jugadorId}/peso-corporal (decisión 127).
// fecha es opcional (null = hoy). peso > 0 y fecha no futura se validan en el service.
public record CargarPesoCorporalRequest(
        @NotNull Double peso,
        LocalDate fecha) {
}
