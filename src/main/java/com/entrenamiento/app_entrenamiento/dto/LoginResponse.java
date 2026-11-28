package com.entrenamiento.app_entrenamiento.dto;

// expiraEn: segundos de vida del access token. El refresh token no va en el
// cuerpo: viaja en la cookie refresh_token (decisión 88).
public record LoginResponse(String accessToken, String tipo, long expiraEn) {
}
