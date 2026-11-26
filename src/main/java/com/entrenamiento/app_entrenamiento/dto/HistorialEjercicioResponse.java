package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

// Historial del jugador en un ejercicio. Los RM no se repiten acá: salen de
// GET /api/jugadores/{id}/rm.
public record HistorialEjercicioResponse(
        int ejercicioId,
        String ejercicioNombre,
        int cantidadSeries,
        double pesoMaximo,
        double volumenTotal,
        List<ResultadoHistorialResponse> resultados) {
}
