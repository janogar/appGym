package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;

// Plantilla en el listado, sin sus partes.
public record PlantillaResumenResponse(
        int id,
        String nombre,
        int entrenadorId,
        Instant creadaEn,
        int cantidadSemanas) {
}
