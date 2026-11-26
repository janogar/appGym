package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;

// Resultado de una serie en el historial. ejercicioDelDiaId es null si el
// ejercicio se quitó del día (la FK queda en NULL, T10).
public record ResultadoHistorialResponse(
        int id,
        LocalDate fecha,
        int dia,
        int ejercicioId,
        String ejercicioNombre,
        Integer ejercicioDelDiaId,
        int bloque,
        int serie,
        double peso,
        int repeticiones,
        int repeticionesParte2,
        int segundos,
        Double alturaSaltoCm) {
}
