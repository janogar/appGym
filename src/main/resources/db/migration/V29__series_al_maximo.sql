-- T95 (decisión 136): series a repeticiones máximas ("calidad").
-- Agrega al_maximo a plantilla_serie y plan_asignado_serie y reemplaza el CHECK
-- de volumen por los tres modos mutuamente excluyentes: por repeticiones, por
-- tiempo o al máximo (sin repeticiones, parte 2 ni segundos).
ALTER TABLE plantilla_serie
    ADD COLUMN al_maximo boolean NOT NULL DEFAULT false,
    DROP CONSTRAINT ck_plantilla_serie_volumen,
    ADD CONSTRAINT ck_plantilla_serie_volumen CHECK (
        (NOT al_maximo AND repeticiones IS NOT NULL AND segundos IS NULL)
        OR (NOT al_maximo AND repeticiones IS NULL AND segundos IS NOT NULL)
        OR (al_maximo AND repeticiones IS NULL AND segundos IS NULL));

ALTER TABLE plan_asignado_serie
    ADD COLUMN al_maximo boolean NOT NULL DEFAULT false,
    DROP CONSTRAINT ck_plan_asignado_serie_volumen,
    ADD CONSTRAINT ck_plan_asignado_serie_volumen CHECK (
        (NOT al_maximo AND repeticiones IS NOT NULL AND segundos IS NULL)
        OR (NOT al_maximo AND repeticiones IS NULL AND segundos IS NOT NULL)
        OR (al_maximo AND repeticiones IS NULL AND segundos IS NULL));
