# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## T151. "Dolor alto" en `/hoy` y aviso `DOLOR_ALTO` — acordado el 2026-12-07

Depende de T149 y del paso 19 (ya en `main`).

- **En `/hoy` (19):** chip "Dolor alto" en la tarjeta de cada jugador, como "RM nuevos" y "comentarios sin leer", con una fila por día (día, valor y zonas, "Mar 8/12 · dolor 4 · rodilla"), "Leído" y link a `/jugadores/:id/plan?plan=…&dia=…`. Lista nueva en `PanelEntrenadorResponse.Jugador`.
- **Umbral (19):** dolor 4 o 5. Entran los días de la semana actual sin leer.
- **Leído:** `POST /api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/sensacion/leido`, solo su entrenador (403; 404 si no hay sensación).
- **Aviso push (19):** tipo `DOLOR_ALTO` para el entrenador, apagable en "Avisos" (seis interruptores). Sale al guardar con dolor ≥ 4 en el alta o en una edición que lo sube desde menos de 4, una vez por día como máximo, en la misma transacción (`AvisoService`). Texto: "<nombre y apellido> terminó con dolor 4 (rodilla)". Tocarlo abre el día, como `DIA_TERMINADO` (ruta en `sw.js`).
- **Edición:** si sube de menos de 4 a 4 o más, `leido_en` vuelve a null y reaparece; si baja de 4, sale de la lista.
- **Migración V39:** suma `DOLOR_ALTO` a los `CHECK` de `aviso.tipo` y `aviso_apagado.tipo`.
- **Terminado cuando:** tests de service y API del panel, de "leído" (permisos), de que el aviso se registra una sola vez por día y de que no se manda con el tipo apagado; Vitest de `PanelEntrenador.test.tsx` y `Avisos.test.tsx` con el interruptor nuevo; `./mvnw verify` en verde.
- Sin decisión nueva: entra en la 160 (el tipo `DOLOR_ALTO` amplía la 159).
