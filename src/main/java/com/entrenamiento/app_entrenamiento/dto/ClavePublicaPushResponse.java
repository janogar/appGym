package com.entrenamiento.app_entrenamiento.dto;

// Clave pública VAPID del servidor, en base64url, para suscribir el navegador
// (T144, decisión 159). clavePublica es null si el servidor no tiene claves.
public record ClavePublicaPushResponse(String clavePublica) {
}
