-- T83 (decisión 125): marca de lectura del entrenador en el comentario del día.
-- NULL = sin leer; al editar el comentario vuelve a NULL.
ALTER TABLE comentario_dia
    ADD COLUMN leido_en timestamp with time zone;
