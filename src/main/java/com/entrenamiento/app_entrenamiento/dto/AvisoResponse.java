package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;

import com.entrenamiento.app_entrenamiento.model.TipoAviso;

// Aviso del usuario autenticado (T143, decisión 159). jugadorId y jugadorNombre
// son los del jugador al que se refiere el hecho. planId, diaId, clipId y
// ejercicioId son null si el aviso no los lleva o si se borró lo que
// referenciaban; leidoEn es null mientras no se marque leído.
public record AvisoResponse(
        int id,
        TipoAviso tipo,
        int jugadorId,
        String jugadorNombre,
        Integer planId,
        Integer diaId,
        Integer clipId,
        Integer ejercicioId,
        String ejercicioNombre,
        Instant creadoEn,
        Instant leidoEn) {
}
