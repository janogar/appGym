package com.entrenamiento.app_entrenamiento.service.mapper;

import com.entrenamiento.app_entrenamiento.dto.ResultadoSerieResponse;
import com.entrenamiento.app_entrenamiento.model.ResultadoSerie;

// Mapeo manual ResultadoSerie -> DTO (decisión 39). Solo lo usan los services.
public final class ResultadoMapper {

    private ResultadoMapper() {
    }

    public static ResultadoSerieResponse aResponse(ResultadoSerie resultado, boolean rmActualizado) {
        return new ResultadoSerieResponse(
                resultado.getId(),
                resultado.getEjercicioEntrenamiento().getId(),
                resultado.getEjercicio().getId(),
                resultado.getNumeroBloque(),
                resultado.getNumeroSerie(),
                resultado.getFecha(),
                resultado.getPeso(),
                resultado.getRepeticiones(),
                resultado.getRepeticionesParte2(),
                resultado.getSegundos(),
                resultado.getAlturaSaltoCm(),
                rmActualizado);
    }
}
