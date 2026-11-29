package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;

// Plantilla en el listado, sin sus partes. activa es false si su entrenador
// está dado de baja, como en PlantillaResponse (decisión 83).
public record PlantillaResumenResponse(
        int id,
        String nombre,
        int entrenadorId,
        boolean activa,
        Instant creadaEn,
        int cantidadSemanas) {
}
