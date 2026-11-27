package com.entrenamiento.app_entrenamiento.model;

// Eventos auditados en el paso 4 (decisión 58). Los demás se agregan con la
// función que los produce; cada uno nuevo va también al CHECK de la tabla.
public enum TipoEventoAuditoria {
    LOGIN_FALLIDO,
    BLOQUEO_AUTOMATICO,
    BLOQUEO_MANUAL,
    DESBLOQUEO,
    RESET_PASSWORD,
    ALTA_RM,
    EDICION_RM,
    BORRADO_RM,
    BORRADO_EJERCICIO,
    DESACTIVACION_EJERCICIO,
    REACTIVACION_EJERCICIO,
    UNIFICACION_EJERCICIO,
    DESACTIVACION_JUGADOR,
    REACTIVACION_JUGADOR,
    DESACTIVACION_ENTRENADOR,
    REACTIVACION_ENTRENADOR,
    REASIGNACION_JUGADOR,
    BORRADO_CUENTA
}
