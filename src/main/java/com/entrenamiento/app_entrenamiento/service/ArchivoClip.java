package com.entrenamiento.app_entrenamiento.service;

import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;

// El archivo de un clip listo para servir (T89): el video MP4 o la portada JPEG.
public record ArchivoClip(Resource recurso, MediaType tipo) {
}
