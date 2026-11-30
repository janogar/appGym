package com.entrenamiento.app_entrenamiento.service;

import java.nio.file.Path;

// Convierte el video que sube el jugador (T89, decisión 123). La implementación
// real usa ffmpeg (ConversorFfmpeg); detrás de esta interfaz, los tests de API
// no necesitan ffmpeg.
public interface ConversorVideo {

    // Duración en segundos. DatosInvalidosException si no es un video legible.
    double duracion(Path video);

    // Deja un MP4 de 720p sin audio ni metadatos en `mp4` y su portada JPEG en
    // `portada`. No borra el original.
    void convertir(Path original, Path mp4, Path portada);
}
