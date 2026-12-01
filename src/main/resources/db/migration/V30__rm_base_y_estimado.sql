-- T96 (decisión 137): RM base por defecto y RM estimado en el catálogo.
-- Agrega rm_base_id, rm_estimado_de_id y rm_estimado_porcentaje a ejercicio,
-- con restricciones CHECK de auto-referencia, par completo y rango (0, 200],
-- e índices sobre ambas FKs.
ALTER TABLE ejercicio
    ADD COLUMN rm_base_id integer REFERENCES ejercicio (id),
    ADD COLUMN rm_estimado_de_id integer REFERENCES ejercicio (id),
    ADD COLUMN rm_estimado_porcentaje double precision,
    ADD CONSTRAINT ck_ejercicio_rm_base_no_propio CHECK (rm_base_id IS NULL OR rm_base_id <> id),
    ADD CONSTRAINT ck_ejercicio_rm_estimado_no_propio CHECK (rm_estimado_de_id IS NULL OR rm_estimado_de_id <> id),
    ADD CONSTRAINT ck_ejercicio_rm_estimado_par CHECK ((rm_estimado_de_id IS NULL) = (rm_estimado_porcentaje IS NULL)),
    ADD CONSTRAINT ck_ejercicio_rm_estimado_porcentaje CHECK (
        rm_estimado_porcentaje IS NULL OR (rm_estimado_porcentaje > 0 AND rm_estimado_porcentaje <= 200));

CREATE INDEX idx_ejercicio_rm_base_id ON ejercicio (rm_base_id);
CREATE INDEX idx_ejercicio_rm_estimado_de_id ON ejercicio (rm_estimado_de_id);
