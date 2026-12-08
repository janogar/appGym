package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

import com.entrenamiento.app_entrenamiento.model.ZonaDolor;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

// Cuerpo de POST y PUT …/planes/{planId}/dias/{diaId}/sensacion (T149,
// decisión 160): cansancio y dolor obligatorios de 1 a 5, esfuerzo de la
// sesión obligatorio de 1 a 5 (V40) y zonas de dolor opcionales (null = ninguna;
// las repetidas se descartan; con dolor 1 no puede haber zonas).
public record SensacionDiaRequest(
        @NotNull @Min(1) @Max(5) Integer cansancio,
        @NotNull @Min(1) @Max(5) Integer esfuerzo,
        @NotNull @Min(1) @Max(5) Integer dolor,
        List<ZonaDolor> zonas) {
}
