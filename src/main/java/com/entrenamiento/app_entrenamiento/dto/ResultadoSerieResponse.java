package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;

// Resultado de una serie registrado. rmActualizado es true si el peso
// superó el RM vigente y se guardó un RM nuevo.
public record ResultadoSerieResponse(
        int id,
        int ejercicioDelDiaId,
        int ejercicioId,
        int bloque,
        int serie,
        LocalDate fecha,
        double peso,
        int repeticiones,
        int repeticionesParte2,
        int segundos,
        Double alturaSaltoCm,
        boolean rmActualizado) {
}
