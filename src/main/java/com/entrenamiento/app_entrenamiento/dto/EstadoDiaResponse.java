package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;

// Estado previo de un día del plan asignado (T86, decisión 128). editadoEn
// es null si nunca se editó.
public record EstadoDiaResponse(
        int id,
        int diaId,
        int sueno,
        int fatiga,
        int dolor,
        Instant creadoEn,
        Instant editadoEn) {
}
