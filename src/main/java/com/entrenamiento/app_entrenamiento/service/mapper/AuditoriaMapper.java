package com.entrenamiento.app_entrenamiento.service.mapper;

import com.entrenamiento.app_entrenamiento.dto.EventoAuditoriaResponse;
import com.entrenamiento.app_entrenamiento.model.EventoAuditoria;

// Mapeo manual EventoAuditoria -> DTO (decisión 39). Solo lo usan los services.
public final class AuditoriaMapper {

    private AuditoriaMapper() {
    }

    public static EventoAuditoriaResponse aResponse(EventoAuditoria evento) {
        return new EventoAuditoriaResponse(
                evento.getId(),
                evento.getTipo(),
                evento.getActor() == null ? null : evento.getActor().getId(),
                evento.getAfectado() == null ? null : evento.getAfectado().getId(),
                evento.getFecha(),
                evento.getDetalle());
    }
}
