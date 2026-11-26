package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de POST /api/usuarios/{id}/reset-password (solo ADMIN). password es
// la contraseña temporal que elige el ADMIN. La validación vive en PasswordService.
public record ResetPasswordRequest(String password) {
}
