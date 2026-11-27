package com.entrenamiento.app_entrenamiento.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Cuerpo de POST y PUT …/planes/{planId}/dias/{diaId}/comentario (T32): el
// texto, de 1 a 1000 caracteres y no en blanco.
public record ComentarioDiaRequest(@NotBlank @Size(max = 1000) String texto) {
}
