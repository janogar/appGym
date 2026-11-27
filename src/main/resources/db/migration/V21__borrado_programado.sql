-- T39 (decisión 84): borrado programado de cuentas y retención de la auditoría.
-- Al borrar una cuenta, sus eventos quedan con actor_id y afectado_id en null
-- (anonimizados), así que afectado_id deja de ser obligatorio. Cada borrado
-- deja un evento BORRADO_CUENTA del sistema.
ALTER TABLE evento_auditoria ALTER COLUMN afectado_id DROP NOT NULL;
ALTER TABLE evento_auditoria DROP CONSTRAINT ck_evento_auditoria_tipo;
ALTER TABLE evento_auditoria ADD CONSTRAINT ck_evento_auditoria_tipo CHECK (tipo IN (
    'LOGIN_FALLIDO', 'BLOQUEO_AUTOMATICO', 'BLOQUEO_MANUAL', 'DESBLOQUEO', 'RESET_PASSWORD', 'ALTA_RM',
    'EDICION_RM', 'BORRADO_RM', 'BORRADO_EJERCICIO', 'DESACTIVACION_EJERCICIO', 'REACTIVACION_EJERCICIO',
    'UNIFICACION_EJERCICIO', 'DESACTIVACION_JUGADOR', 'REACTIVACION_JUGADOR', 'DESACTIVACION_ENTRENADOR',
    'REACTIVACION_ENTRENADOR', 'REASIGNACION_JUGADOR', 'BORRADO_CUENTA'));
