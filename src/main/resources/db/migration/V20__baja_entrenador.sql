-- T38 (decisión 83): baja de entrenador y reasignación de jugadores.
-- Sin columnas nuevas: la baja usa usuario.activo y usuario.fecha_desactivacion
-- (V19), y una plantilla está inactiva si su entrenador está dado de baja.
ALTER TABLE evento_auditoria DROP CONSTRAINT ck_evento_auditoria_tipo;
ALTER TABLE evento_auditoria ADD CONSTRAINT ck_evento_auditoria_tipo CHECK (tipo IN (
    'LOGIN_FALLIDO', 'BLOQUEO_AUTOMATICO', 'BLOQUEO_MANUAL', 'DESBLOQUEO', 'RESET_PASSWORD', 'ALTA_RM',
    'EDICION_RM', 'BORRADO_RM', 'BORRADO_EJERCICIO', 'DESACTIVACION_EJERCICIO', 'REACTIVACION_EJERCICIO',
    'UNIFICACION_EJERCICIO', 'DESACTIVACION_JUGADOR', 'REACTIVACION_JUGADOR', 'DESACTIVACION_ENTRENADOR',
    'REACTIVACION_ENTRENADOR', 'REASIGNACION_JUGADOR'));
