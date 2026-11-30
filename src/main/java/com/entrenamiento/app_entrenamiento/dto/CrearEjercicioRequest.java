package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de POST y PUT /api/ejercicios. La validación vive en EjercicioService.
// Sin foto (decisión 46); video acepta un link de YouTube opcional (decisión 129).
public record CrearEjercicioRequest(String nombre, String tipo, String video) {
}
