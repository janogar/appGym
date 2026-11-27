package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;
import java.util.List;

// Historial del jugador en un ejercicio sobre el plan asignado (T31, decisión
// 76): todos sus resultados, de cualquier plan y también los que quedaron sin
// serie (serieId y planId null), del más nuevo al más viejo. pesoMaximo sale de
// los resultados, no de los RM (decisión 35); null sin resultados.
public record HistorialEjercicioPlanResponse(
        int ejercicioId,
        String ejercicioNombre,
        int cantidadSeries,
        Double pesoMaximo,
        List<Resultado> resultados) {

    public record Resultado(
            int id,
            Integer serieId,
            Integer planId,
            LocalDate fecha,
            double peso,
            int repeticiones,
            Integer repeticionesParte2,
            Integer duracionSegundos,
            Double alturaSaltoCm) {
    }
}
