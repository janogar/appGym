package com.entrenamiento.app_entrenamiento.dto;

import jakarta.validation.constraints.NotNull;

// Cuerpo de POST /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}/mover.
public record MoverEjercicioRequest(@NotNull Direccion direccion) {

    public enum Direccion {
        ARRIBA,
        ABAJO
    }
}
