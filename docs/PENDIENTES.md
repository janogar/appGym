# Pendientes

Cosas conocidas que quedaron fuera del alcance de un paso y deben resolverse más adelante.

## Paso 3: migrar la lógica a services

- **FK `resultado_serie.ejercicio_entrenamiento_id` omitida en V1.** Hoy, quitar un ejercicio del día borra su fila de `ejercicio_entrenamiento` y deja resultados huérfanos (SQLite no hacía cumplir las FK, Postgres sí). Definir cómo se conservan los resultados históricos y recién entonces crear la FK en una migración nueva.

## Paso 4: seguridad

- **`DatosUsuariosIniciales` usa contraseñas fijas** (`entrenador123`, `jugador123`). Reemplazar por el alta del primer ADMIN desde variables de entorno (decisión 6 de `ARQUITECTURA.md`).
- **El rol ADMIN necesita una migración V2.** `usuario.rol` tiene un `CHECK` que solo admite `JUGADOR` y `ENTRENADOR`.

## Sin paso asignado

- **`DatosIniciales` carga los 530 ejercicios sin una transacción única.** Hace un `save` por fila, es lento y, si falla a mitad de camino, deja la carga incompleta.
