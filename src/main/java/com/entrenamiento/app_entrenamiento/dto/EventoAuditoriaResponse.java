package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;

import com.entrenamiento.app_entrenamiento.model.TipoEventoAuditoria;

// Evento de auditoría. actorId es null cuando lo produjo el sistema (login
// fallido, bloqueo automático); detalle es null si el evento no lo lleva.
// actorId y afectadoId son null en los eventos de una cuenta borrada (decisión 84).
public record EventoAuditoriaResponse(
        int id,
        TipoEventoAuditoria tipo,
        Integer actorId,
        Integer afectadoId,
        Instant fecha,
        String detalle) {
}
