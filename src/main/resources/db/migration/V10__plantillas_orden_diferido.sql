-- T26: edición de plantillas. Al quitar o mover una semana, un ejercicio o una
-- serie, las demás se renumeran (1, 2, …) y Hibernate actualiza fila por fila:
-- con UNIQUE inmediatos, un número intermedio choca con el de otra fila. Estas
-- tres restricciones pasan a comprobarse al confirmar la transacción.
-- uq_plantilla_dia_numero queda inmediata: un día se mueve a un número libre.

ALTER TABLE plantilla_semana
    DROP CONSTRAINT uq_plantilla_semana_numero,
    ADD CONSTRAINT uq_plantilla_semana_numero UNIQUE (plantilla_id, numero) DEFERRABLE INITIALLY DEFERRED;

ALTER TABLE plantilla_ejercicio
    DROP CONSTRAINT uq_plantilla_ejercicio_orden,
    ADD CONSTRAINT uq_plantilla_ejercicio_orden UNIQUE (dia_id, orden) DEFERRABLE INITIALLY DEFERRED;

ALTER TABLE plantilla_serie
    DROP CONSTRAINT uq_plantilla_serie_orden,
    ADD CONSTRAINT uq_plantilla_serie_orden UNIQUE (ejercicio_dia_id, orden) DEFERRABLE INITIALLY DEFERRED;
