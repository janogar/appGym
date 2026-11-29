package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Cuerpo de POST …/ejercicios/{ejercicioId}/series/varias, en la plantilla y en
// el plan asignado (decisión 120): de 1 a 20 series, cada una con las reglas
// del alta (decisión 70). Se agregan al final, todas o ninguna.
public record AgregarSeriesRequest(
        @NotNull @Size(min = 1, max = AgregarSeriesRequest.MAXIMO) @Valid List<CrearPlantillaRequest.@NotNull Serie> series) {

    public static final int MAXIMO = 20;
}
