-- Decisión 155: unificación de RM por familias de ejercicios.
-- 1) Borra 5 duplicados literales y 10 renglones con series o notas pegadas
--    solo si son iniciales (creado_por_id IS NULL) y no están en uso en ninguna
--    tabla (igual que V24, chequeando también rm_base_id, rm_estimado_de_id y
--    vocabulario_entrenador).
-- 2) Asigna rm_base_id a las 66 variantes limpias (y a los duplicados/basura
--    que sigan existiendo por estar en uso), solo cuando rm_base_id IS NULL
--    para no pisar personalizaciones previas.
-- 3) Asigna los 3 RM estimados por defecto (CARGADA = 100% ENVION,
--    2T = 100% ENVION, SENTADILLA X DELANTE = 85% SENTADILLA) solo cuando
--    rm_estimado_de_id y rm_estimado_porcentaje están en NULL.

WITH pares (duplicado, queda) AS (VALUES
    ('ARRANQUE DE FZA + SENTADILLA', 'ARRANQUE DE FUERZA + SENTADILLA DE ARRANQUE'),
    ('CARGADA POT CAB BAJOS', 'CARGADA CAB BAJOS POT'),
    ('SALIDA DE ENVION + TIRON', 'SALIDA + TIRON DE ENVION'),
    ('PRES TRAS NUCA TOMA DE ARRANQUE', 'FZA TRAS NUCA TOMA DE ARRANQUE'),
    ('SENTADILLA X DEL', 'SENTADILLA X DELANTE')
)
DELETE FROM ejercicio e
USING pares p
WHERE e.nombre = p.duplicado
  AND e.creado_por_id IS NULL
  AND EXISTS (SELECT 1 FROM ejercicio q WHERE q.nombre = p.queda AND q.activo AND q.id <> e.id)
  AND NOT EXISTS (SELECT 1 FROM plantilla_ejercicio x WHERE x.ejercicio_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM plantilla_serie x WHERE x.ejercicio_base_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM plan_asignado_ejercicio x WHERE x.ejercicio_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM plan_asignado_serie x WHERE x.ejercicio_base_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM resultado_serie_plan x WHERE x.ejercicio_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM registrorm x WHERE x.ejercicio_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM ejercicio x WHERE x.rm_base_id = e.id OR x.rm_estimado_de_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM vocabulario_entrenador x WHERE x.ejercicio_id = e.id);

WITH basura (nombre) AS (VALUES
    ('ENVION : 50%/2+2 60%/2+2 70%/2+1 80%1+1 90%/1+1×3'),
    ('ENVION:60%/3'),
    ('TIRON DE ARR :100%/3'),
    ('TIRON DE ENV:'),
    ('SENTADILLA 4/3/3/2/2 (REGULA EL PESO SEGUN TE DUELA LA RODILLA)'),
    ('EL BANCO PLANO HACELO ASI'),
    ('CARGADAS COLGADO DE POT 1 PIERNA 4/4 3/3 2/2 (PESO CONTROLABLE)'),
    ('RECOMENDACION: DOMINADAS Y REMO EN MAQUINA AGARRE CERRADO O "V"'),
    ('SI SOBRA TIEMPO BICEPS CON POLEA'),
    ('Y EN VEZ DE FZA POS ESTOCADA HACE FZA CON IMPULSO')
)
DELETE FROM ejercicio e
USING basura b
WHERE e.nombre = b.nombre
  AND e.creado_por_id IS NULL
  AND NOT EXISTS (SELECT 1 FROM plantilla_ejercicio x WHERE x.ejercicio_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM plantilla_serie x WHERE x.ejercicio_base_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM plan_asignado_ejercicio x WHERE x.ejercicio_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM plan_asignado_serie x WHERE x.ejercicio_base_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM resultado_serie_plan x WHERE x.ejercicio_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM registrorm x WHERE x.ejercicio_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM ejercicio x WHERE x.rm_base_id = e.id OR x.rm_estimado_de_id = e.id)
  AND NOT EXISTS (SELECT 1 FROM vocabulario_entrenador x WHERE x.ejercicio_id = e.id);

WITH pares (variante, base) AS (VALUES
    -- ARRANQUE (31 + 2 si sobreviven)
    ('ARRANQUE COLGADO', 'ARRANQUE'),
    ('ARRANQUE COLG. BAJO RODILLAS', 'ARRANQUE'),
    ('ARRANQUE COLGADO SIN DESPLAZAMIENTO', 'ARRANQUE'),
    ('ARRANQUE COLGADO DE POTENCIA', 'ARRANQUE'),
    ('ARRANQUE COLG. POTENCIA SIN DESPLAZAMIENTO', 'ARRANQUE'),
    ('ARRANQUE CABALLETES BAJOS', 'ARRANQUE'),
    ('ARRANQUE CABALLETES ALTOS', 'ARRANQUE'),
    ('ARRANQUE CAB BAJ. POT', 'ARRANQUE'),
    ('ARRANQUE FZA CABALLETES BAJOS', 'ARRANQUE'),
    ('ARRANQUE C/PAUSA RODILLAS', 'ARRANQUE'),
    ('ARRANQUE C/PAUSA 2" EN LA RODILLA', 'ARRANQUE'),
    ('ARRANQUE DE POTENCIA', 'ARRANQUE'),
    ('ARRANQUE DE FUERZA', 'ARRANQUE'),
    ('ARRANQUE ESTRICTO', 'ARRANQUE'),
    ('ARRANQUE ESTRICTO (BARRA SOLA)', 'ARRANQUE'),
    ('ARRANQUE INGLE', 'ARRANQUE'),
    ('TIRON DE ARRANQUE', 'ARRANQUE'),
    ('TIRON ARRANQUE CAB. ALTOS', 'ARRANQUE'),
    ('TIRON DE ARRANQUE CABALLETES BAJOS', 'ARRANQUE'),
    ('SALIDA DE ARRANQUE', 'ARRANQUE'),
    ('SALIDA ARRANQUE CAB. BAJOS', 'ARRANQUE'),
    ('TIRON + ARRANQUE', 'ARRANQUE'),
    ('TIRON + ARRANQUE CABALLETES BAJOS', 'ARRANQUE'),
    ('SALIDA + ARRANQUE', 'ARRANQUE'),
    ('ARRANQUE + ARRANQUE COLGADO', 'ARRANQUE'),
    ('ARRANQUE COLGADO +ARRANQUE', 'ARRANQUE'),
    ('ARRANQUE DE POTENCIA + SENTADILLA DE ARRANQUE', 'ARRANQUE'),
    ('ARRANQUE DE FUERZA + SENTADILLA DE ARRANQUE', 'ARRANQUE'),
    ('METIDAS ARRANQUE', 'ARRANQUE'),
    ('SENTADILLA DE ARRANQUE', 'ARRANQUE'),
    ('SENTADILLA DE ARRANQUE + METIDAS DE ARRANQUE', 'ARRANQUE'),
    ('ARRANQUE DE FZA + SENTADILLA', 'ARRANQUE'),
    ('TIRON DE ARR :100%/3', 'ARRANQUE'),
    -- ENVION (13 + 4 si sobreviven)
    ('ENVION DE POTENCIA', 'ENVION'),
    ('ENVION COLGADO', 'ENVION'),
    ('ENVION COLGADO DE POTENCIA', 'ENVION'),
    ('ENVION CABALLETES ALTOS', 'ENVION'),
    ('ENVION CABALLETES BAJOS', 'ENVION'),
    ('CONEJITOS + ENVION', 'ENVION'),
    ('SALIDA DE ENVION', 'ENVION'),
    ('TIRON DE ENVION', 'ENVION'),
    ('SALIDA + TIRON DE ENVION', 'ENVION'),
    ('TIRON DE ENV CAB BAJO (SIN BRAZOS):', 'ENVION'),
    ('CARGADA + SENTADILLA + 2T', 'ENVION'),
    ('CARGADA DE POT. + 2T', 'ENVION'),
    ('CARGADAS CAB BAJOS + SENT+2T:', 'ENVION'),
    ('SALIDA DE ENVION + TIRON', 'ENVION'),
    ('ENVION : 50%/2+2 60%/2+2 70%/2+1 80%1+1 90%/1+1×3', 'ENVION'),
    ('ENVION:60%/3', 'ENVION'),
    ('TIRON DE ENV:', 'ENVION'),
    -- CARGADA (9 + 1 si sobrevive)
    ('CARGADA DE POTENCIA', 'CARGADA'),
    ('CARGADA COLGADO', 'CARGADA'),
    ('CARGADA COLGADO DE POTENCIA', 'CARGADA'),
    ('CARGADA CABALLETES ALTOS', 'CARGADA'),
    ('CARGADA CABALLETES BAJOS', 'CARGADA'),
    ('CARGADA CAB BAJOS POT', 'CARGADA'),
    ('CARGADAS DE FUERZA', 'CARGADA'),
    ('CARGADA + SENTADILLA', 'CARGADA'),
    ('CARGADA CABALLETES BAJOS + SENTADILLA', 'CARGADA'),
    ('CARGADA POT CAB BAJOS', 'CARGADA'),
    -- 2T (1)
    ('2T POTENCIA', '2T'),
    -- FUERZA C/IMPULSO (4)
    ('CARGADA + FZA C/IMPUSLO', 'FUERZA C/IMPULSO'),
    ('CARGADA DE FZA + FZA C/IMPULSO', 'FUERZA C/IMPULSO'),
    ('CARGADAS COLG POT + FZA C/IMPULSO', 'FUERZA C/IMPULSO'),
    ('FZA C/IMPULSO + 2T', 'FUERZA C/IMPULSO'),
    -- FUERZA ESTRICTA (3 + 1 si sobrevive)
    ('FUERZA ESTRICTA + FZA C/IMPULSO', 'FUERZA ESTRICTA'),
    ('FZA POS ESTOCADA', 'FUERZA ESTRICTA'),
    ('FZA TRAS NUCA TOMA DE ARRANQUE', 'FUERZA ESTRICTA'),
    ('PRES TRAS NUCA TOMA DE ARRANQUE', 'FUERZA ESTRICTA'),
    -- SENTADILLA (0 + 1 si sobrevive)
    ('SENTADILLA 4/3/3/2/2 (REGULA EL PESO SEGUN TE DUELA LA RODILLA)', 'SENTADILLA'),
    -- SENTADILLA X DELANTE (2 + 1 si sobrevive)
    ('SENTADILLA ZOMBIE', 'SENTADILLA X DELANTE'),
    ('ACT ESCAPULAR CON BARRA + SENTADILLA X DEL', 'SENTADILLA X DELANTE'),
    ('SENTADILLA X DEL', 'SENTADILLA X DELANTE'),
    -- PESO MUERTO (2)
    ('DESPEGUE CON BARRA', 'PESO MUERTO'),
    ('DESPEGUE SUMO', 'PESO MUERTO'),
    -- BANCO PLANO (1 + 1 si sobrevive)
    ('BANCO PLANO CON COLCHON, BODOQUE, ROLO EN EL PECHO', 'BANCO PLANO'),
    ('EL BANCO PLANO HACELO ASI', 'BANCO PLANO')
)
UPDATE ejercicio e
SET rm_base_id = (
    SELECT b.id FROM ejercicio b
    WHERE b.nombre = p.base AND b.activo AND b.id <> e.id
    ORDER BY b.id
    LIMIT 1
)
FROM pares p
WHERE e.nombre = p.variante
  AND e.rm_base_id IS NULL
  AND EXISTS (
      SELECT 1 FROM ejercicio b
      WHERE b.nombre = p.base AND b.activo AND b.id <> e.id
  );

WITH estimados (ejercicio, origen, porcentaje) AS (VALUES
    ('CARGADA', 'ENVION', 100.0),
    ('2T', 'ENVION', 100.0),
    ('SENTADILLA X DELANTE', 'SENTADILLA', 85.0)
)
UPDATE ejercicio e
SET rm_estimado_de_id = (
        SELECT b.id FROM ejercicio b
        WHERE b.nombre = est.origen AND b.activo AND b.id <> e.id
        ORDER BY b.id
        LIMIT 1
    ),
    rm_estimado_porcentaje = est.porcentaje
FROM estimados est
WHERE e.nombre = est.ejercicio
  AND e.rm_estimado_de_id IS NULL
  AND e.rm_estimado_porcentaje IS NULL
  AND EXISTS (
      SELECT 1 FROM ejercicio b
      WHERE b.nombre = est.origen AND b.activo AND b.id <> e.id
  );
