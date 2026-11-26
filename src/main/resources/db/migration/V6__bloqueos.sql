-- Paso 4: bloqueos (decisión 9). Bloqueado es distinto de desactivado.
-- Automático: 15 minutos tras 5 logins fallidos seguidos (bloqueado_hasta);
-- se levanta solo al vencer. Manual: lo pone y lo levanta el ADMIN.

ALTER TABLE usuario
    ADD COLUMN intentos_fallidos integer NOT NULL DEFAULT 0;

ALTER TABLE usuario
    ADD COLUMN bloqueado_hasta timestamp with time zone;

ALTER TABLE usuario
    ADD COLUMN bloqueo_manual boolean NOT NULL DEFAULT false;
