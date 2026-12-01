package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;

// Entrada del vocabulario aprendido de un entrenador (decisión 140).
public record VocabularioEntrenadorResponse(
        int id,
        String texto,
        int ejercicioId,
        String ejercicioNombre,
        boolean ejercicioActivo,
        int confirmaciones,
        Instant actualizadoEn) {
}
