-- T29: un día cuya fecha cambió el entrenador ya no lo mueve el jugador
-- (decisión 24: si los dos cambian la fecha, vale la del entrenador).
ALTER TABLE plan_asignado_dia
    ADD COLUMN movido_por_entrenador boolean NOT NULL DEFAULT false;
