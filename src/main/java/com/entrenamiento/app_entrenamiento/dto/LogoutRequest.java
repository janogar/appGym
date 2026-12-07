package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo opcional del logout (T144, decisión 159): el endpoint de la suscripción
// push de este celular, para borrarla.
public record LogoutRequest(String endpointPush) {
}
