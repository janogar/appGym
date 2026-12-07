package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;
import java.util.List;

import com.entrenamiento.app_entrenamiento.model.ZonaDolor;

// Sensación al terminar un día del plan asignado (T149, decisión 160). zonas
// va en el orden del enum; editadoEn es null si nunca se editó y leidoEn, si
// el entrenador no la leyó (todavía no se usa).
public record SensacionDiaResponse(
        int id,
        int diaId,
        int cansancio,
        int esfuerzo,
        int dolor,
        List<ZonaDolor> zonas,
        Instant creadoEn,
        Instant editadoEn,
        Instant leidoEn) {
}
