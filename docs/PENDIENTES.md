# Pendientes

Cosas conocidas que quedaron fuera del alcance de un paso y deben resolverse más adelante.

## Paso 3: API REST y eliminación de Thymeleaf

- **FK `resultado_serie.ejercicio_entrenamiento_id` omitida en V1.** Hoy, quitar un ejercicio del día borra su fila de `ejercicio_entrenamiento` y deja resultados huérfanos (SQLite no hacía cumplir las FK, Postgres sí). Decidido: migración V2 que pone en NULL las referencias huérfanas y crea la FK con `ON DELETE SET NULL` (tarea T10 de `PLAN-PASO-3.md`).

## Paso 4: seguridad

- **Bloquea la publicación: el registro libre permite crear cuentas ENTRENADOR.** `/registro` (y `POST /api/registro` en el paso 3) toma el rol del formulario. No se mergea a `main` (que despliega) hasta resolverlo con los códigos de invitación (decisión 16 de `ARQUITECTURA.md`).
- **`DatosUsuariosIniciales` usa contraseñas fijas** (`entrenador123`, `jugador123`). Reemplazar por el alta del primer ADMIN desde variables de entorno (decisión 6 de `ARQUITECTURA.md`).
- **El rol ADMIN necesita una migración V3** (V2 la usa la FK de `resultado_serie`). `usuario.rol` tiene un `CHECK` que solo admite `JUGADOR` y `ENTRENADOR`.

## Sin paso asignado

- **`DatosIniciales` carga los 530 ejercicios sin una transacción única.** Hace un `save` por fila, es lento y, si falla a mitad de camino, deja la carga incompleta.
- **El resumen del día mezcla dos criterios.** Las series completadas se cuentan por semana activa, pero el volumen y el peso máximo salen de los resultados con fecha de hoy. La API del paso 3 conserva este comportamiento.

## Obsoletos

Quedan registrados para no volver a analizarlos. Desaparecen con Thymeleaf en el paso 3.

- **Los kilos de `dia.html` usan `Jugador.obtenerRM`** (último registro de una lista sin orden, buscado por nombre) y no el RM vigente de la decisión 28. La API calcula los kilos con el RM vigente.
- **`serieCompletadaHoy` siempre devuelve `false` para el entrenador** porque `dia.html` la llama sin sesión. La API calcula `completada` para el jugador de la URL.
- **`POST /ejercicios/{id}/rm` no lo puede usar nadie**: `SecurityConfig` exige ENTRENADOR y el controller exige JUGADOR. La ruta desaparece; la API usa `POST /api/jugadores/{id}/rm`.
