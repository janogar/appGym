package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;

// Resumen de un día del plan. Criterio mixto (se conserva de la web): las
// series completadas son las de la semana activa; ejercicios realizados,
// volumen y peso máximo salen de los resultados de ese día con fecha de hoy.
public record ResumenDiaResponse(
        int dia,
        String nombre,
        LocalDate fecha,
        int seriesTotales,
        int seriesCompletadas,
        int seriesPendientes,
        double porcentajeCompletado,
        int ejerciciosRealizados,
        double volumenTotal,
        double pesoMaximo) {
}
