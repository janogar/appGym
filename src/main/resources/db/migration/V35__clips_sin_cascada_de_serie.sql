-- T139 (decisión 158): el clip de técnica deja de borrarse con la serie. Guarda el
-- ejercicio, la fecha del día y la descripción de la serie, así dura sus 30 días
-- aunque el entrenador cambie el plan. Solo lo borran el jugador, el vencimiento
-- (decisión 84) o el borrado de la cuenta (la cascada desde el jugador se mantiene).
ALTER TABLE clip_tecnica
    ADD COLUMN ejercicio_id integer,
    ADD COLUMN fecha        date,
    ADD COLUMN serie_texto  varchar(100);

-- Relleno de los clips existentes desde su serie. serie_texto sigue el mismo
-- formato que ClipTecnicaService.textoSerie: volumen y, si hay carga, " · " + carga.
-- Números con hasta 2 decimales, sin ceros finales y con coma decimal.
UPDATE clip_tecnica c
SET ejercicio_id = x.ejercicio_id,
    fecha        = x.fecha,
    serie_texto  = x.volumen || x.carga
FROM (
    SELECT s.id AS serie_id,
           e.ejercicio_id AS ejercicio_id,
           d.fecha_actual AS fecha,
           CASE
               WHEN s.al_maximo THEN 'máx. reps'
               WHEN s.segundos IS NOT NULL THEN
                   CASE
                       WHEN s.segundos < 60 THEN s.segundos || ' s'
                       WHEN s.segundos % 60 = 0 THEN (s.segundos / 60) || ' min'
                       ELSE (s.segundos / 60) || ' min ' || (s.segundos % 60) || ' s'
                   END
               ELSE
                   COALESCE(s.repeticiones::text, '0')
                   || COALESCE('+' || s.repeticiones_parte2::text, '')
                   || CASE
                          WHEN COALESCE(s.repeticiones::text, '0')
                               || COALESCE('+' || s.repeticiones_parte2::text, '') = '1'
                          THEN ' rep'
                          ELSE ' reps'
                      END
           END AS volumen,
           CASE
               WHEN s.tipo_carga = 'KILOS_FIJOS' AND s.kilos IS NOT NULL THEN
                   ' · ' || replace(rtrim(rtrim(to_char(s.kilos::numeric, 'FM999990.00'), '0'), '.'), '.', ',')
                   || ' kg'
               WHEN s.tipo_carga = 'PORCENTAJE_RM' AND s.porcentaje_rm IS NOT NULL THEN
                   ' · ' || replace(rtrim(rtrim(to_char(s.porcentaje_rm::numeric, 'FM999990.00'), '0'), '.'), '.', ',')
                   || ' %'
               ELSE ''
           END AS carga
    FROM plan_asignado_serie s
    JOIN plan_asignado_ejercicio e ON e.id = s.ejercicio_dia_id
    JOIN plan_asignado_dia d ON d.id = e.dia_id
) x
WHERE c.serie_id = x.serie_id;

ALTER TABLE clip_tecnica
    ALTER COLUMN ejercicio_id SET NOT NULL,
    ALTER COLUMN fecha SET NOT NULL,
    ALTER COLUMN serie_texto SET NOT NULL;

-- Sin ON DELETE: un ejercicio con clips no se borra del catálogo (el borrado ya
-- convierte la violación en 409).
ALTER TABLE clip_tecnica
    ADD CONSTRAINT fk_clip_tecnica_ejercicio FOREIGN KEY (ejercicio_id)
        REFERENCES ejercicio (id);

CREATE INDEX ix_clip_tecnica_ejercicio ON clip_tecnica (ejercicio_id);

-- La serie pasa a ser opcional: si el entrenador la quita, el clip queda con serie_id
-- en NULL. uq_clip_tecnica_serie se mantiene (varios NULL no chocan entre sí).
ALTER TABLE clip_tecnica ALTER COLUMN serie_id DROP NOT NULL;
ALTER TABLE clip_tecnica DROP CONSTRAINT fk_clip_tecnica_serie;
ALTER TABLE clip_tecnica
    ADD CONSTRAINT fk_clip_tecnica_serie FOREIGN KEY (serie_id)
        REFERENCES plan_asignado_serie (id) ON DELETE SET NULL;
