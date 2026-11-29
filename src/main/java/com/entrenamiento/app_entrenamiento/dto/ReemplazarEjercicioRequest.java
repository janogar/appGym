package com.entrenamiento.app_entrenamiento.dto;

import jakarta.validation.constraints.NotNull;

// Cuerpo de POST …/ejercicios/{ejercicioId}/reemplazar, en la plantilla y en el
// plan asignado: el ejercicio del catálogo que pasa a ocupar ese lugar del día.
public record ReemplazarEjercicioRequest(@NotNull Integer ejercicioId) {
}
