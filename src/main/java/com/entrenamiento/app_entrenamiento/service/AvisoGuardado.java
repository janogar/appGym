package com.entrenamiento.app_entrenamiento.service;

import com.entrenamiento.app_entrenamiento.model.TipoAviso;

// Evento que publica AvisoService por cada aviso guardado (T144, decisión 159).
// Lo escucha EnvioPushListener después del commit. Lleva lo necesario para
// armar el aviso push sin volver a leer la base. detalle solo lo lleva
// DOLOR_ALTO (T151); en los demás tipos es null.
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
        String ejercicioNombre,
        String detalle) {
}
