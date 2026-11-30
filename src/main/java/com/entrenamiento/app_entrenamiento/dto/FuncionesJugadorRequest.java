package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de PATCH /api/jugadores/{id}/funciones (decisión 127).
// Cada campo es opcional: solo se actualizan las banderas enviadas.
public record FuncionesJugadorRequest(Boolean pesoCorporal, Boolean rpe, Boolean clips) {
}
