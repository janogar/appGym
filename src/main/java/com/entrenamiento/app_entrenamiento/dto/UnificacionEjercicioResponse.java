package com.entrenamiento.app_entrenamiento.dto;

// Resultado de unificar (decisión 81): el ejercicio que queda y cuántas filas
// pasaron del duplicado a él en cada lugar.
public record UnificacionEjercicioResponse(
        EjercicioResponse ejercicio,
        int ejerciciosPlantilla,
        int seriesPlantilla,
        int ejerciciosPlan,
        int seriesPlan,
        int resultados,
        int rm) {
}
