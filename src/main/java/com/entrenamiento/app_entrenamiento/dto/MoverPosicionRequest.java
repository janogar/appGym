package com.entrenamiento.app_entrenamiento.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

// Cuerpo de POST …/mover para semanas, ejercicios y series de una plantilla:
// la posición nueva, de 1 a la cantidad de partes del mismo padre.
public record MoverPosicionRequest(@NotNull @Min(1) Integer posicion) {
}
