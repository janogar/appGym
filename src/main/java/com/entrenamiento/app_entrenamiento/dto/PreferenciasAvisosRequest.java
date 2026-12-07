package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

import com.entrenamiento.app_entrenamiento.model.TipoAviso;

// Tipos de aviso que el usuario apaga (T144, decisión 159): reemplaza los
// apagados que tenía. Los que no están en la lista quedan encendidos.
public record PreferenciasAvisosRequest(List<TipoAviso> apagados) {
}
