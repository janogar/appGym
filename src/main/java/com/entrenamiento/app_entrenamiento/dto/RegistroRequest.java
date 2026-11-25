package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de POST /api/registro. La validación vive en UsuarioService.
public record RegistroRequest(String nombre, String email, String password, String rol) {
}
