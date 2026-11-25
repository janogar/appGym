package com.entrenamiento.app_entrenamiento.dto;

import com.entrenamiento.app_entrenamiento.model.Rol;

public record UsuarioResponse(int id, String nombre, String email, Rol rol) {
}
