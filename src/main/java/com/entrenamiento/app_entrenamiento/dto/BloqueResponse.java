package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

// Bloque de un ejercicio del día. modo: REPETICIONES, COMBINADAS o SEGUNDOS.
// porcentajeRM es la fracción guardada (0.85 = 85 %).
public record BloqueResponse(
        int numero,
        String modo,
        double porcentajeRM,
        List<SerieResponse> series) {
}
