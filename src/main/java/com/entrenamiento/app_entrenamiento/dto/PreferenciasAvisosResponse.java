package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

import com.entrenamiento.app_entrenamiento.model.TipoAviso;

// Tipos de aviso push del rol del usuario y si cada uno está encendido (T144,
// decisión 159). Cinco para el entrenador, dos para el jugador, ninguno para el admin.
public record PreferenciasAvisosResponse(List<Preferencia> tipos) {

    public record Preferencia(TipoAviso tipo, boolean activo) {
    }
}
