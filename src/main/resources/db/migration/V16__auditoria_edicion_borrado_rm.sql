-- T34 (decisión 79): edición y borrado de RM en la auditoría.
ALTER TABLE evento_auditoria DROP CONSTRAINT ck_evento_auditoria_tipo;
ALTER TABLE evento_auditoria ADD CONSTRAINT ck_evento_auditoria_tipo CHECK (tipo IN (
    'LOGIN_FALLIDO', 'BLOQUEO_AUTOMATICO', 'BLOQUEO_MANUAL', 'DESBLOQUEO', 'RESET_PASSWORD', 'ALTA_RM',
    'EDICION_RM', 'BORRADO_RM'));
