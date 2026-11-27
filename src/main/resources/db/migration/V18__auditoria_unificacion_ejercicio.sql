-- T36 (decisión 81): unificación de ejercicios en la auditoría.
ALTER TABLE evento_auditoria DROP CONSTRAINT ck_evento_auditoria_tipo;
ALTER TABLE evento_auditoria ADD CONSTRAINT ck_evento_auditoria_tipo CHECK (tipo IN (
    'LOGIN_FALLIDO', 'BLOQUEO_AUTOMATICO', 'BLOQUEO_MANUAL', 'DESBLOQUEO', 'RESET_PASSWORD', 'ALTA_RM',
    'EDICION_RM', 'BORRADO_RM', 'BORRADO_EJERCICIO', 'DESACTIVACION_EJERCICIO', 'REACTIVACION_EJERCICIO',
    'UNIFICACION_EJERCICIO'));
