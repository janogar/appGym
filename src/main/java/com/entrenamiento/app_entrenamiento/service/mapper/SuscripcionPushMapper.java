package com.entrenamiento.app_entrenamiento.service.mapper;

import com.entrenamiento.app_entrenamiento.dto.SuscripcionPushResponse;
import com.entrenamiento.app_entrenamiento.model.SuscripcionPush;

// Mapeo manual SuscripcionPush -> DTO (decisión 39).
public final class SuscripcionPushMapper {

    private SuscripcionPushMapper() {
    }

    public static SuscripcionPushResponse aResponse(SuscripcionPush suscripcion) {
        return new SuscripcionPushResponse(suscripcion.getId(), suscripcion.getEndpoint(), suscripcion.getCreadoEn());
    }
}
