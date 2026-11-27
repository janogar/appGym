package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de PATCH /api/plantillas/{id}/dias/{diaId}. El nombre del día es
// opcional: vacío o null lo borra; si no, se guarda con trim.
public record RenombrarDiaPlantillaRequest(String nombre) {
}
