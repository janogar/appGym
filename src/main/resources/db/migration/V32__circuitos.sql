-- T128 (decisión 153): circuitos en plantillas y planes asignados.
-- Un circuito es un bloque cuyo primer ejercicio tiene circuito = true y
-- vueltas (null si son libres, >= 1 si son fijas). Los demás ejercicios del
-- circuito van con combinado_con_anterior = true y circuito = false.
ALTER TABLE plantilla_ejercicio
    ADD COLUMN circuito boolean NOT NULL DEFAULT false,
    ADD COLUMN vueltas integer,
    ADD CONSTRAINT ck_plantilla_ejercicio_circuito CHECK (NOT (circuito AND combinado_con_anterior)),
    ADD CONSTRAINT ck_plantilla_ejercicio_vueltas CHECK (vueltas IS NULL OR (circuito AND vueltas >= 1));

ALTER TABLE plan_asignado_ejercicio
    ADD COLUMN circuito boolean NOT NULL DEFAULT false,
    ADD COLUMN vueltas integer,
    ADD CONSTRAINT ck_plan_asignado_ejercicio_circuito CHECK (NOT (circuito AND combinado_con_anterior)),
    ADD CONSTRAINT ck_plan_asignado_ejercicio_vueltas CHECK (vueltas IS NULL OR (circuito AND vueltas >= 1));
