package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de POST /api/jugadores. La validación vive en UsuarioService.
public record CrearJugadorRequest(String nombre, String email, String password) {
}
