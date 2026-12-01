package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Cuerpo de PUT …/ejercicios/{ejercicioId}/series, en la plantilla y en el plan
// asignado (decisión 138): las nuevas series del ejercicio, de 1 a 20, cada una
// con las reglas del alta (decisión 70). Reemplazan a todas, todo o nada.
// observacion null deja la que tiene; vacía la borra.
public record ReemplazarSeriesRequest(
        @NotNull @Size(min = 1, max = AgregarSeriesRequest.MAXIMO) @Valid List<CrearPlantillaRequest.@NotNull Serie> series,
        String observacion) {
}
