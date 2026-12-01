package com.entrenamiento.app_entrenamiento.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Cuerpo de PUT …/dias/{diaId}/ejercicios, en la plantilla y en el plan
// asignado (decisión 139): el nuevo contenido del día, al menos un ejercicio,
// cada uno como en el alta de un ejercicio (decisión 70). Reemplaza a todos los
// que tiene, todo o nada.
public record ReemplazarDiaRequest(
        @NotNull @Size(min = 1) @Valid List<CrearPlantillaRequest.@NotNull Ejercicio> ejercicios) {
}
