package com.entrenamiento.app_entrenamiento.dto;

// Suscripción push del navegador (T144, decisión 159): endpoint https y las
// claves p256dh (65 bytes, empieza con 0x04) y auth (16 bytes) en base64url.
public record SuscripcionPushRequest(String endpoint, String p256dh, String auth) {
}
