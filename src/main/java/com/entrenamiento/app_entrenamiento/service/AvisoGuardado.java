package com.entrenamiento.app_entrenamiento.service;

import com.entrenamiento.app_entrenamiento.model.TipoAviso;

// Evento que publica AvisoService por cada aviso guardado (T144, decisión 159).
// Lo escucha EnvioPushListener después del commit. Lleva lo necesario para
// armar el aviso push sin volver a leer la base.
public record AvisoGuardado(
        int avisoId,
        int destinatarioId,
        TipoAviso tipo,
        int jugadorId,
        String jugadorNombre,
        Integer planId,
        Integer diaId,
        Integer clipId,
        Integer ejercicioId,
        String ejercicioNombre) {
}
