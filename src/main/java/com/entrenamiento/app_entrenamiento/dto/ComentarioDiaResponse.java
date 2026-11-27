package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;

// Comentario de un día del plan asignado (T32). creadoEn es el instante del
// alta; editadoEn, el de la última edición (null si nunca se editó).
public record ComentarioDiaResponse(int id, int diaId, String texto, Instant creadoEn, Instant editadoEn) {
}
