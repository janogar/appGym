package com.entrenamiento.app_entrenamiento.dto;

import jakarta.validation.constraints.NotBlank;

// Cuerpo de PATCH /api/plantillas/{id}. El nombre se guarda con trim.
public record RenombrarPlantillaRequest(@NotBlank String nombre) {
}
