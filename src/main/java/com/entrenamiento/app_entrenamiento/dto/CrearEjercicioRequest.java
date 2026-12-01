package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de POST y PUT /api/ejercicios. La validación vive en EjercicioService.
// Sin foto (decisión 46); video acepta un link de YouTube opcional (decisión 129);
// rmBaseId, rmEstimadoDeId y rmEstimadoPorcentaje configuran el RM base y estimado (decisión 137).
public record CrearEjercicioRequest(
        String nombre,
        String tipo,
        String video,
        Integer rmBaseId,
        Integer rmEstimadoDeId,
        Double rmEstimadoPorcentaje) {

    public CrearEjercicioRequest(String nombre, String tipo, String video) {
        this(nombre, tipo, video, null, null, null);
    }
}
