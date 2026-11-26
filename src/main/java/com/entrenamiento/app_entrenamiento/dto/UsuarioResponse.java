package com.entrenamiento.app_entrenamiento.dto;

import com.entrenamiento.app_entrenamiento.model.Rol;

// apellido es null en los usuarios que no lo cargaron (los creados antes de
// T17, el ADMIN inicial y los jugadores dados de alta por su entrenador).
public record UsuarioResponse(int id, String nombre, String apellido, String email, Rol rol) {
}
