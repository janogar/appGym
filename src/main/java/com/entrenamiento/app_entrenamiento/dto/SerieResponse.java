package com.entrenamiento.app_entrenamiento.dto;

// Serie de un bloque. Los campos que no aplican al modo del bloque van en null.
// kilos es null si el ejercicio no es de tipo P, la serie es por tiempo,
// el bloque no tiene porcentaje o falta el RM.
public record SerieResponse(
        int numero,
        Integer repeticiones,
        Integer repeticionesParte2,
        Integer segundos,
        Double kilos,
        boolean completada) {
}
