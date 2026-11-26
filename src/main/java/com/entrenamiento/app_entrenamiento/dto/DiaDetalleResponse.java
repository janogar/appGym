package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

// Día del plan con sus ejercicios, bloques y series. Los kilos y "completada"
// se calculan para el jugador de la URL.
public record DiaDetalleResponse(
        int dia,
        String nombre,
        List<EjercicioDelDiaResponse> ejercicios,
        int seriesCompletadas,
        int seriesTotales) {
}
