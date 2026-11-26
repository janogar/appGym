package com.entrenamiento.app_entrenamiento.service.mapper;

import com.entrenamiento.app_entrenamiento.dto.ResultadoHistorialResponse;
import com.entrenamiento.app_entrenamiento.model.EjercicioEntrenamiento;
import com.entrenamiento.app_entrenamiento.model.ResultadoSerie;

// Mapeo manual de resultados para el progreso (decisión 39). Solo lo usan los services.
public final class ProgresoMapper {

    private ProgresoMapper() {
    }

    // Admite el ejercicio del día en NULL (quitado del plan, T10).
    public static ResultadoHistorialResponse aHistorial(ResultadoSerie resultado) {
        EjercicioEntrenamiento delDia = resultado.getEjercicioEntrenamiento();
        return new ResultadoHistorialResponse(
                resultado.getId(),
                resultado.getFecha(),
                resultado.getDia(),
                resultado.getEjercicio().getId(),
                resultado.getEjercicio().getNombre(),
                delDia == null ? null : delDia.getId(),
                resultado.getNumeroBloque(),
                resultado.getNumeroSerie(),
                resultado.getPeso(),
                resultado.getRepeticiones(),
                resultado.getRepeticionesParte2(),
                resultado.getSegundos(),
                resultado.getAlturaSaltoCm());
    }
}
