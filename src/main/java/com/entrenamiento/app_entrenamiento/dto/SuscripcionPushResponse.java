package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;

// Suscripción push registrada (T144, decisión 159). No devuelve las claves.
public record SuscripcionPushResponse(int id, String endpoint, Instant creadoEn) {
}
