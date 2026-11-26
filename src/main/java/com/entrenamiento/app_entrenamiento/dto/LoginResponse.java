package com.entrenamiento.app_entrenamiento.dto;

// expiraEn: segundos de vida del access token.
public record LoginResponse(String accessToken, String tipo, long expiraEn) {
}
