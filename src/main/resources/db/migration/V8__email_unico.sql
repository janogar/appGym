-- Paso 5: email obligatorio y único sin distinguir mayúsculas, con el mismo
-- criterio que existsByEmailIgnoreCase. Evita los duplicados de dos altas
-- simultáneas. La base del servidor arranca vacía (decisión 48): no se
-- limpian duplicados ni nulos; si los hubiera, la migración falla.

ALTER TABLE usuario ALTER COLUMN email SET NOT NULL;

CREATE UNIQUE INDEX ux_usuario_email ON usuario (lower(email));
