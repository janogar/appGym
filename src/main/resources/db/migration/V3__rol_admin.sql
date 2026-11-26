-- Paso 4: rol ADMIN y cambio de contraseña obligatorio.

ALTER TABLE usuario DROP CONSTRAINT ck_usuario_rol;

ALTER TABLE usuario
    ADD CONSTRAINT ck_usuario_rol CHECK (rol IN ('JUGADOR', 'ENTRENADOR', 'ADMIN'));

ALTER TABLE usuario
    ADD COLUMN debe_cambiar_password boolean NOT NULL DEFAULT false;
