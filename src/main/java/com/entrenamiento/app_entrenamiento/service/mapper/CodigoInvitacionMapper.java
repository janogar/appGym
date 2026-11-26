package com.entrenamiento.app_entrenamiento.service.mapper;

import java.time.Instant;

import com.entrenamiento.app_entrenamiento.dto.CodigoInvitacionResponse;
import com.entrenamiento.app_entrenamiento.dto.CodigoInvitacionResponse.Estado;
import com.entrenamiento.app_entrenamiento.model.CodigoInvitacion;

// Mapeo manual CodigoInvitacion -> DTO (decisión 39). Solo lo usan los services.
public final class CodigoInvitacionMapper {

    private CodigoInvitacionMapper() {
    }

    public static CodigoInvitacionResponse aResponse(CodigoInvitacion codigo, Instant ahora) {
        return new CodigoInvitacionResponse(
                codigo.getId(),
                codigo.getCodigo(),
                estado(codigo, ahora),
                codigo.getCreadoEn(),
                codigo.getVenceEn(),
                codigo.getUsadoEn(),
                codigo.getUsadoPor() == null ? null : codigo.getUsadoPor().getId(),
                codigo.getRevocadoEn());
    }

    // Usado pesa más que revocado y revocado más que vencido.
    static Estado estado(CodigoInvitacion codigo, Instant ahora) {
        if (codigo.isUsado()) {
            return Estado.USADO;
        }
        if (codigo.isRevocado()) {
            return Estado.REVOCADO;
        }
        if (codigo.isVencido(ahora)) {
            return Estado.VENCIDO;
        }
        return Estado.PENDIENTE;
    }
}
