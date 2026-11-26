package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de POST /api/registro (decisión 7). No lleva rol: el registro crea
// siempre un JUGADOR. La validación vive en UsuarioService.
public record RegistroRequest(String nombre, String apellido, String email, String password, String codigo) {
}
