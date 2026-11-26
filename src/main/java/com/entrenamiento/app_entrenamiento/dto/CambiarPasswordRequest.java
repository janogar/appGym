package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de POST /api/yo/password. La validación vive en PasswordService.
public record CambiarPasswordRequest(String passwordActual, String passwordNueva) {
}
