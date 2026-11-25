package com.entrenamiento.app_entrenamiento.security;

import com.entrenamiento.app_entrenamiento.model.Rol;

// Usuario autenticado tal como lo ven los controllers y services (decisión 41).
public record UsuarioAutenticado(int id, Rol rol) {
}
