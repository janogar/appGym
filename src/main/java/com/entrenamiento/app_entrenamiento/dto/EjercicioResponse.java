package com.entrenamiento.app_entrenamiento.dto;

// Ejercicio del catálogo. Sin foto (decisión 46), con link de YouTube
// opcional en video (decisión 129). creadoPorId es null en los ejercicios
// iniciales (decisión 80). rmBase* y rmEstimado* son opcionales (decisión 137).
public record EjercicioResponse(
        int id,
        String nombre,
        String tipo,
        boolean activo,
        Integer creadoPorId,
        String video,
        Integer rmBaseId,
        String rmBaseNombre,
        Integer rmEstimadoDeId,
        String rmEstimadoDeNombre,
        Double rmEstimadoPorcentaje) {
}
