package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;

// Un RM cargado por el jugador.
public record RegistroRMResponse(
        int id,
        int ejercicioId,
        String ejercicioNombre,
        double peso,
        LocalDate fecha) {
}
