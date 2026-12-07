-- T151: aviso DOLOR_ALTO para el entrenador (sexto interruptor). Se suma a los
-- CHECK de aviso.tipo y aviso_apagado.tipo, y al índice parcial de una sola vez
-- por día (uq_aviso_tipo_dia).
ALTER TABLE aviso DROP CONSTRAINT ck_aviso_tipo;
ALTER TABLE aviso ADD CONSTRAINT ck_aviso_tipo CHECK (tipo IN ('ENTRENAMIENTO_EMPEZADO', 'DIA_TERMINADO',
    'RM_NUEVO', 'CLIP_SUBIDO', 'COMENTARIO', 'DOLOR_ALTO', 'CLIP_COMENTADO', 'PLAN_ASIGNADO'));

ALTER TABLE aviso_apagado DROP CONSTRAINT ck_aviso_apagado_tipo;
ALTER TABLE aviso_apagado ADD CONSTRAINT ck_aviso_apagado_tipo CHECK (tipo IN ('ENTRENAMIENTO_EMPEZADO',
    'DIA_TERMINADO', 'RM_NUEVO', 'CLIP_SUBIDO', 'COMENTARIO', 'DOLOR_ALTO', 'CLIP_COMENTADO', 'PLAN_ASIGNADO'));

DROP INDEX uq_aviso_tipo_dia;
CREATE UNIQUE INDEX uq_aviso_tipo_dia ON aviso (tipo, dia_id)
    WHERE tipo IN ('ENTRENAMIENTO_EMPEZADO', 'DIA_TERMINADO', 'DOLOR_ALTO');
