package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

// Cuerpo de POST /api/jugadores/{id}/rm. fecha es opcional (null = hoy).
// El peso > 0 y la fecha no futura se validan en RegistroRMService.
public record CargarRMRequest(
        @NotNull @Positive Integer ejercicioId,
        @NotNull Double peso,
        LocalDate fecha) {
}
