package com.entrenamiento.app_entrenamiento.dto;

import java.time.LocalDate;
import java.util.List;

// RM de un jugador en un ejercicio: el vigente (decisión 28) y el historial,
// del más reciente al más viejo.
public record RMEjercicioResponse(
        int ejercicioId,
        String ejercicioNombre,
        Item vigente,
        List<Item> historial) {

    public record Item(int id, double peso, LocalDate fecha) {
    }
}
