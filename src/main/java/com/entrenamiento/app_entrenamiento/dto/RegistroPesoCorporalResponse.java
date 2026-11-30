package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;
import java.time.LocalDate;

// Un registro de peso corporal del jugador (decisión 127).
public record RegistroPesoCorporalResponse(
        int id,
        double peso,
        LocalDate fecha,
        Instant creadoEn) {
}
