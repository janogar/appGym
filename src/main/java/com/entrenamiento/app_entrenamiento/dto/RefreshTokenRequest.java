package com.entrenamiento.app_entrenamiento.dto;

// Cuerpo de POST /api/auth/refresh y POST /api/auth/logout.
public record RefreshTokenRequest(String refreshToken) {
}
