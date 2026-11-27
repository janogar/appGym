package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de PATCH /api/plantillas/{id}/ejercicios/{ejercicioId}. Vacía o null
// borra la observación; si no, se guarda con trim.
public record ObservacionEjercicioPlantillaRequest(String observacion) {
}
