package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;

// Día marcado como terminado por el jugador (T143, decisión 159).
public record DiaTerminadoResponse(int diaId, Instant terminadoEn) {
}
