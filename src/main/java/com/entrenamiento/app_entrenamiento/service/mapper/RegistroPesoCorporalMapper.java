package com.entrenamiento.app_entrenamiento.service.mapper;

import com.entrenamiento.app_entrenamiento.dto.RegistroPesoCorporalResponse;
import com.entrenamiento.app_entrenamiento.model.RegistroPesoCorporal;

// Mapeo manual RegistroPesoCorporal -> DTO (decisión 39).
public final class RegistroPesoCorporalMapper {

    private RegistroPesoCorporalMapper() {
    }

    public static RegistroPesoCorporalResponse aResponse(RegistroPesoCorporal registro) {
        return new RegistroPesoCorporalResponse(
                registro.getId(),
                registro.getPeso(),
                registro.getFecha(),
                registro.getCreadoEn());
    }
}
