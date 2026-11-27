package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de POST y PUT /api/ejercicios. La validación vive en EjercicioService.
// Sin foto ni video (decisión 46).
public record CrearEjercicioRequest(String nombre, String tipo) {
}
