package com.entrenamiento.app_entrenamiento.dto;

// Ejercicio del catálogo. Sin foto ni video (decisión 46). creadoPorId es null
// en los ejercicios iniciales (decisión 80).
public record EjercicioResponse(int id, String nombre, String tipo, boolean activo, Integer creadoPorId) {
}
