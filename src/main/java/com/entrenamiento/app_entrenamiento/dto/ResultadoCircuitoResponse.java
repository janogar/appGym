package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

// Resultado de un circuito del plan asignado (T129, decisión 154). fecha es la
// fechaActual del día; registradoEn, el instante de la carga.
public record ResultadoCircuitoResponse(
        int id,
        int ejercicioDiaId,
        LocalDate fecha,
        Instant registradoEn,
        int vueltasCompletadas,
        int duracionSegundos,
        List<Integer> tiemposVueltas) {
}
