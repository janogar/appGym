package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;

// Enlaces firmados del video y de la portada de un clip (T89). Son rutas
// relativas a la API, públicas pero con firma, y vencen en venceEn (5 minutos
// después de pedirlos): el <video> no manda el token.
public record ClipEnlaceResponse(String video, String portada, Instant venceEn) {
}
