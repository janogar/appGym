package com.entrenamiento.app_entrenamiento.dto;

// expiraEn: segundos de vida del access token. refreshToken: opaco, dura 7 días.
public record LoginResponse(String accessToken, String tipo, long expiraEn, String refreshToken) {
}
