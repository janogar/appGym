package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;
import java.time.LocalDate;

// Resultado de una serie del plan asignado. fecha es la fecha actual del día;
// registradoEn, el instante de la carga. rmActualizado es true si este alta o
// esta edición subió el RM (decisión 68).
public record ResultadoPlanResponse(
        int id,
        int serieId,
        int ejercicioId,
        LocalDate fecha,
        Instant registradoEn,
        double peso,
        int repeticiones,
        Integer repeticionesParte2,
        Integer duracionSegundos,
        Double alturaSaltoCm,
        Integer rpe,
        boolean rmActualizado) {
}
