package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

// Cuerpo de PUT /api/jugadores/{id}/rm/{rmId} (decisión 79). Peso y fecha son
// obligatorios; el ejercicio no cambia. El peso > 0 y la fecha no futura se
// validan en RegistroRMService, como en el alta.
public record EditarRMRequest(
        @NotNull Double peso,
        @NotNull LocalDate fecha) {
}
