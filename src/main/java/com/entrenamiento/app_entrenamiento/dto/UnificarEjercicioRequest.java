package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de POST /api/ejercicios/{id}/unificar (decisión 81): el ejercicio que
// queda; {id} es el duplicado. La validación vive en UnificacionEjercicioService.
public record UnificarEjercicioRequest(Integer ejercicioId) {
}
