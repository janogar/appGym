-- T79 (decisión 121): cada ejercicio de un día de la plantilla y del plan
-- asignado guarda si va combinado con el anterior. Los ejercicios seguidos
-- combinados forman un bloque (A1, A2, B1…). Los que ya existen quedan solos.
ALTER TABLE plantilla_ejercicio
    ADD COLUMN combinado_con_anterior boolean NOT NULL DEFAULT false;

ALTER TABLE plan_asignado_ejercicio
    ADD COLUMN combinado_con_anterior boolean NOT NULL DEFAULT false;
