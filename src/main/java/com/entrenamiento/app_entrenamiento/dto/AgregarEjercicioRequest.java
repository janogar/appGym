package com.entrenamiento.app_entrenamiento.dto;

import jakarta.validation.constraints.NotNull;

// Cuerpo de POST /api/jugadores/{id}/dias/{dia}/ejercicios: id del ejercicio del catálogo.
public record AgregarEjercicioRequest(@NotNull Integer ejercicioId) {
}
