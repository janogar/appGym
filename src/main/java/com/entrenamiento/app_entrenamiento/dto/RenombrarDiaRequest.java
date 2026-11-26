package com.entrenamiento.app_entrenamiento.dto;

import jakarta.validation.constraints.NotBlank;

// Cuerpo de PATCH /api/jugadores/{id}/dias/{dia}. El nombre se guarda con trim.
public record RenombrarDiaRequest(@NotBlank String nombre) {
}
