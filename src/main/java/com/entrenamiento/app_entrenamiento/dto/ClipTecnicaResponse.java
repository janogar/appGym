package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;

// Un clip de técnica de una serie (T89, decisión 123). comentario y
// comentadoEn son el comentario del entrenador (null si no dejó ninguno). El
// video y la portada se piden con un enlace firmado (ClipEnlaceResponse).
public record ClipTecnicaResponse(
        int id,
        int serieId,
        int duracionSegundos,
        long tamanoBytes,
        Instant creadoEn,
        String comentario,
        Instant comentadoEn) {
}
