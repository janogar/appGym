package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

// Ejercicio dentro de un día. "id" es el del ejercicio del día, no el del catálogo.
public record EjercicioDelDiaResponse(
        int id,
        EjercicioResponse ejercicio,
        String observacion,
        List<BloqueResponse> bloques) {
}
