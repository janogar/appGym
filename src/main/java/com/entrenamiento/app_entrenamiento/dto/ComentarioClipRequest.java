package com.entrenamiento.app_entrenamiento.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Cuerpo de PUT …/clips/{clipId}/comentario (T89): el texto del entrenador, de
// 1 a 1000 caracteres y no en blanco.
public record ComentarioClipRequest(@NotBlank @Size(max = 1000) String texto) {
}
