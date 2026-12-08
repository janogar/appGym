-- Esfuerzo de la sesión de 1 a 5 (antes de 1 a 10, decisión 160). Los valores
-- ya cargados se pasan a la escala nueva redondeando hacia arriba la mitad
-- (1-2 → 1, 3-4 → 2, 5-6 → 3, 7-8 → 4, 9-10 → 5).
ALTER TABLE sensacion_dia DROP CONSTRAINT ck_sensacion_dia_esfuerzo;
UPDATE sensacion_dia SET esfuerzo = (esfuerzo + 1) / 2;
ALTER TABLE sensacion_dia ADD CONSTRAINT ck_sensacion_dia_esfuerzo CHECK (esfuerzo BETWEEN 1 AND 5);
