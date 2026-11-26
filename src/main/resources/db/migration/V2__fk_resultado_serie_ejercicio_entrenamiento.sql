-- Paso 3: FK de resultado_serie.ejercicio_entrenamiento_id.
-- Al quitar un ejercicio del día se borra su fila; con ON DELETE SET NULL los resultados
-- ya registrados quedan sin esa referencia y se siguen leyendo por ejercicio_id.

-- Resultados que apuntan a un ejercicio del día que ya no existe.
UPDATE resultado_serie r
SET ejercicio_entrenamiento_id = NULL
WHERE r.ejercicio_entrenamiento_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM ejercicio_entrenamiento e WHERE e.id = r.ejercicio_entrenamiento_id
  );

ALTER TABLE resultado_serie
    ADD CONSTRAINT fk_resultado_serie_ejercicio_entrenamiento
    FOREIGN KEY (ejercicio_entrenamiento_id) REFERENCES ejercicio_entrenamiento (id)
    ON DELETE SET NULL;

CREATE INDEX ix_resultado_serie_ejercicio_entrenamiento
    ON resultado_serie (ejercicio_entrenamiento_id);
