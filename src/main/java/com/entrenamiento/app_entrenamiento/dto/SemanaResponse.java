package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;

// Semana de entrenamiento del jugador.
public record SemanaResponse(
        int numero,
        LocalDate fechaInicio,
        LocalDate fechaFin,
        boolean activa) {
}
