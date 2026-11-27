package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;
import java.util.List;

// Progreso de un plan asignado (T31, decisión 76). El cumplimiento cuenta las
// series de los días con fechaActual hasta hoy, también las SIN_CARGA
// (decisiones 33 y 34); porcentaje es null si todavía no hay ninguna. Cada
// semana es una semana ISO (inicio el lunes, fin el domingo), de la más vieja
// a la más nueva; su volumen es peso × repeticiones de los resultados del
// plan con fecha en esa semana, sin las series SIN_CARGA.
public record ProgresoPlanResponse(
        int planId,
        int seriesPlanificadas,
        int seriesHechas,
        Double porcentaje,
        List<Semana> semanas) {

    public record Semana(
            LocalDate inicio,
            LocalDate fin,
            int seriesPlanificadas,
            int seriesHechas,
            Double porcentaje,
            double volumen) {
    }
}
