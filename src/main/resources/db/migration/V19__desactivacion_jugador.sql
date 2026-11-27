-- T37 (decisión 82): desactivar y reactivar jugadores.
-- fecha_desactivacion: cuándo se desactivó la cuenta (sección 5). Null en los
-- activos; la reactivación la vuelve a null.
ALTER TABLE usuario ADD COLUMN fecha_desactivacion timestamp with time zone;

-- Desactivación y reactivación de jugadores en la auditoría.
ALTER TABLE evento_auditoria DROP CONSTRAINT ck_evento_auditoria_tipo;
ALTER TABLE evento_auditoria ADD CONSTRAINT ck_evento_auditoria_tipo CHECK (tipo IN (
    'LOGIN_FALLIDO', 'BLOQUEO_AUTOMATICO', 'BLOQUEO_MANUAL', 'DESBLOQUEO', 'RESET_PASSWORD', 'ALTA_RM',
    'EDICION_RM', 'BORRADO_RM', 'BORRADO_EJERCICIO', 'DESACTIVACION_EJERCICIO', 'REACTIVACION_EJERCICIO',
    'UNIFICACION_EJERCICIO', 'DESACTIVACION_JUGADOR', 'REACTIVACION_JUGADOR'));
