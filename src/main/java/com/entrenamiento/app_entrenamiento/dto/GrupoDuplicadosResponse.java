package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

// Ejercicios activos que pueden ser el mismo (T82), ordenados por nombre, con
// el puntaje más alto entre dos de ellos. Ninguno se une solo: los unifica el
// ADMIN (decisión 81).
public record GrupoDuplicadosResponse(int puntaje, List<EjercicioResponse> ejercicios) {
}
