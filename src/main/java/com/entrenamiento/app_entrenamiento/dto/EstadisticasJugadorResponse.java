package com.entrenamiento.app_entrenamiento.dto;

// Estadísticas sobre todos los resultados del jugador.
public record EstadisticasJugadorResponse(
        int cantidadSeries,
        int cantidadEjercicios,
        double volumenTotal,
        double pesoMaximo) {
}
