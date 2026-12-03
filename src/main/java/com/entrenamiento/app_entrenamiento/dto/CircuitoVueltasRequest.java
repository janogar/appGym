package com.entrenamiento.app_entrenamiento.dto;

import jakarta.validation.constraints.Positive;

// Cuerpo de PATCH …/ejercicios/{ejercicioId}/circuito/vueltas, en la
// plantilla y en el plan asignado (decisión 153): vueltas >= 1 o null si son
// libres.
public record CircuitoVueltasRequest(
        @Positive Integer vueltas) {
}
