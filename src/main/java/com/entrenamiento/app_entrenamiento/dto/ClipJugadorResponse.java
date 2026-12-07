package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;
import java.time.LocalDate;

// Un clip de técnica en la lista del jugador, con o sin serie en el plan (T140,
// decisión 158). serie es la descripción de la serie que guardó el clip; seBorraEl
// es el día (en la zona de la app) en que lo borra el vencimiento. comentario es
// el del entrenador (null si no dejó ninguno).
public record ClipJugadorResponse(
        int id,
        int ejercicioId,
        String ejercicioNombre,
        LocalDate fecha,
        String serie,
        String comentario,
        Instant creadoEn,
        LocalDate seBorraEl) {
}
