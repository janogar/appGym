package com.entrenamiento.app_entrenamiento.dto;

import java.time.Instant;

// Código de invitación de un entrenador. usadoEn, usadoPorId y revocadoEn son
// null mientras no pasa eso.
public record CodigoInvitacionResponse(
        int id,
        String codigo,
        Estado estado,
        Instant creadoEn,
        Instant venceEn,
        Instant usadoEn,
        Integer usadoPorId,
        Instant revocadoEn) {

    public enum Estado {
        PENDIENTE,
        USADO,
        VENCIDO,
        REVOCADO
    }
}
