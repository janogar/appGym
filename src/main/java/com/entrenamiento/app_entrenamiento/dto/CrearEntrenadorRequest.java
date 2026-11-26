package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de POST /api/entrenadores (solo ADMIN). password es la contraseña
// temporal que elige el ADMIN. La validación vive en UsuarioService.
public record CrearEntrenadorRequest(String nombre, String apellido, String email, String password) {
}
