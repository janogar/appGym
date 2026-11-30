package com.entrenamiento.app_entrenamiento.dto;

// Un ejercicio del catálogo activo parecido a un nombre (T82), con su puntaje
// de 0 a 100; 100 es el mismo nombre normalizado.
public record EjercicioSimilarResponse(int id, String nombre, String tipo, int puntaje) {
}
