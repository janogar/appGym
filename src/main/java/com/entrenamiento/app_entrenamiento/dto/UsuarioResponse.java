package com.entrenamiento.app_entrenamiento.dto;

import com.entrenamiento.app_entrenamiento.model.Rol;

// apellido es null en los usuarios que no lo cargaron (los creados antes de
// T17, el ADMIN inicial y los jugadores dados de alta por su entrenador).
// activo es false en una cuenta desactivada (decisiones 82 y 83).
// entrenadorId es el entrenador de un jugador; null en quien no es jugador.
// funciones son las banderas habilitadas del jugador (decisión 127); null en
// quien no es jugador.
public record UsuarioResponse(
        int id,
        String nombre,
        String apellido,
        String email,
        Rol rol,
        boolean activo,
        Integer entrenadorId,
        Funciones funciones) {

    public record Funciones(boolean pesoCorporal, boolean rpe, boolean clips) {
    }
}
