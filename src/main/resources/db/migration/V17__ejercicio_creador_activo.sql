-- T35 (decisión 80): ciclo de vida de los ejercicios.
-- creado_por_id: quién creó el ejercicio. Null en los que ya existen y en los
-- de DatosIniciales; si se borra la cuenta, el ejercicio queda en el catálogo
-- (decisión 11). activo: un ejercicio desactivado no se agrega a plantillas
-- ni planes (decisión 21).
ALTER TABLE ejercicio ADD COLUMN creado_por_id integer;
ALTER TABLE ejercicio ADD COLUMN activo boolean NOT NULL DEFAULT true;
ALTER TABLE ejercicio ADD CONSTRAINT fk_ejercicio_creado_por
    FOREIGN KEY (creado_por_id) REFERENCES usuario (id) ON DELETE SET NULL;
CREATE INDEX ix_ejercicio_creado_por ON ejercicio (creado_por_id);

-- Borrado, desactivación y reactivación de ejercicios en la auditoría.
ALTER TABLE evento_auditoria DROP CONSTRAINT ck_evento_auditoria_tipo;
ALTER TABLE evento_auditoria ADD CONSTRAINT ck_evento_auditoria_tipo CHECK (tipo IN (
    'LOGIN_FALLIDO', 'BLOQUEO_AUTOMATICO', 'BLOQUEO_MANUAL', 'DESBLOQUEO', 'RESET_PASSWORD', 'ALTA_RM',
    'EDICION_RM', 'BORRADO_RM', 'BORRADO_EJERCICIO', 'DESACTIVACION_EJERCICIO', 'REACTIVACION_EJERCICIO'));
