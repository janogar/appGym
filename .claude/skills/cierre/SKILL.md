---
name: cierre
description: Cierra la sesión de trabajo. Verifica que la tarea esté aprobada y en verde, actualiza NEXT_ACTION.md, SESSION_LOG.md y, si corresponde, CURRENT_STATE.md, PROJECT_MAP.md y DECISIONS.md, y commitea con una sola confirmación.
disable-model-invocation: true
argument-hint: "[notas opcionales sobre la sesión]"
---

# Cierre de sesión

Cerrá la sesión de trabajo actual siguiendo estos pasos en orden. Notas del usuario: $ARGUMENTS

## 1. Verificación

- Si en esta sesión ya corriste la suite completa (por ejemplo, en `/tarea`) y después no cambió código, usá ese resultado: no la vuelvas a correr. Editar documentos de `docs/` no cuenta como cambio. Si no la corriste, una sola vez: `./mvnw clean verify` si cambió algo de `web/`, `./mvnw clean test` si no (necesita Docker). Anotá cuántos tests pasaron y si alguno falló.
- Si hay tests en rojo, no cierres la tarea como terminada: el cierre igual se registra, pero la tarea queda abierta y el fallo pasa a pendientes.
- Revisá `git status` y `git diff --stat` para saber qué cambió en la sesión.

## 2. Aprobación (una sola pregunta)

Si el usuario todavía no aprobó explícitamente el trabajo en esta conversación, hacé **una sola pregunta** que cubra todo:

- el trabajo de la sesión, en 3 a 5 líneas, con el resultado de los tests;
- la decisión nueva, con su número y su texto, si en la sesión se tomó una que todavía no está aprobada;
- el commit: código y documentos juntos (decisión 43), con su mensaje.

"¿Aprobás el trabajo, la decisión N y el commit?". **No sigas hasta tener un sí.** Si no lo aprueba, no actualices nada: preguntá qué falta y terminá. Un sí a esta pregunta vale también como confirmación del commit del paso 4: no vuelvas a preguntar.

## 3. Actualizar los documentos

Leé de cada archivo solo la parte que vas a cambiar (con `grep -n` y lecturas por rango); no los leas enteros ni los reescribas de memoria.

### `docs/NEXT_ACTION.md` (siempre)

Es corto: leelo entero.

- Si la tarea de la sesión quedó terminada: reescribí el archivo con la tarea siguiente, tomada de la lista de tareas del paso actual de `docs/CURRENT_STATE.md`, con el mismo formato (qué hacer, archivos, cuándo está terminada, fuera de alcance).
  - Si `docs/ACUERDOS.md` tiene una sección de esa tarea, copiala a `NEXT_ACTION.md` como **"Acordado con el usuario (AAAA-MM-DD, con /acordar)"** en lugar del paso "proponer y acordar", y borrala de `ACUERDOS.md` (si queda vacío de secciones, dejá solo el título y la línea de explicación).
- Si quedó a medias: dejá la misma tarea y agregá una sección "Avance" con lo hecho y lo que falta.
- Si surgió algo pendiente que hay que verificar más tarde, agregalo en una sección "Verificación pendiente".

#### Acuerdo adelantado de la tarea siguiente

Si la tarea siguiente pide "proponer al usuario y acordar" antes de codificar y no tiene ya un acuerdo de `ACUERDOS.md`, adelantá ese acuerdo ahora, que el usuario está presente. Va como pregunta aparte de la del paso 2, porque es de otra tarea:

1. Leé solo lo que haga falta para proponer (los archivos que nombra la tarea y los puntos de `DECISIONS.md` que cita).
2. Mostrale la propuesta: preguntas numeradas con opciones y la recomendada marcada, qué se crea, borra o cambia, y la decisión nueva con su número y su texto si hace falta una.
3. Si la aprueba (aunque sea con cambios), reemplazá en `NEXT_ACTION.md` el paso "proponer y acordar" por una sección **"Acordado con el usuario (AAAA-MM-DD, en el cierre de T<n>)"** con lo que quedó decidido. Una decisión nueva aprobada se anota ahí con su número y su texto, y entra a `DECISIONS.md` al cerrar la tarea que la implementa.
4. Si no la aprueba, prefiere dejarlo para después o no hay nadie presente (por ejemplo, una sesión en modo noche de `/encadenar`), dejá el paso "proponer y acordar" como estaba.

La sesión de la tarea siguiente toma esa sección como el acuerdo con el usuario y no vuelve a preguntar lo que ya está acordado. Lo que la sección no cubra se pregunta como siempre.

### `docs/SESSION_LOG.md` (siempre)

Leé solo las primeras 15 líneas (`sed -n 1,15p`) y agregá la entrada nueva **arriba de todo**, después de la línea de explicación, breve, con este formato:

```markdown
## AAAA-MM-DD — <tarea o tema>

- **Objetivo:** qué se buscaba en la sesión.
- **Resultado:** qué quedó hecho (commits si los hay).
- **Verificaciones:** tests (cuántos, en verde o no) y cualquier otra comprobación.
- **Pendientes:** lo nuevo que queda abierto, o "ninguno".
```

En "Pendientes" va solo lo que apareció en esta sesión. Lo que sigue abierto de antes ya está en `CURRENT_STATE.md`: no lo repitas.

Si el archivo no existe, crealo con el título `# Registro de sesiones` y una línea que explique que la entrada más nueva va primero.

### `docs/CURRENT_STATE.md` (si cambió el estado o hay algo visto de paso)

- Si se cerró una tarea: marcala `[x]` con su "Hecho:", cambiá "Tarea actual" y "Tests" en "Resumen", y la fecha de "Última actualización".
- Si cambió el paso de la hoja de ruta, o apareció o se resolvió un problema conocido, actualizá esa parte.
- **"Visto de paso":** cada punto del reporte de `/tarea` va a "Problemas conocidos" > "Sin paso asignado", en una línea, salvo que ya esté. Si la tarea resolvió uno de esa lista, sacalo de ahí y anotalo en `docs/HISTORIAL.md` (sección "Problemas resueltos").
- Si se cierra un paso entero de la hoja de ruta, mové su lista de tareas a `docs/HISTORIAL.md` y dejá en `CURRENT_STATE.md` solo su fila de la hoja de ruta.

### `docs/PROJECT_MAP.md` (solo si cambió la estructura)

Actualizalo solo si la sesión agregó, movió o borró paquetes, endpoints, migraciones, dependencias o tests de soporte. Editá solo la sección afectada.

### `docs/DECISIONS.md` (solo con una decisión aprobada)

Una decisión nueva entra como punto siguiente al final del archivo (la sección 8 es la última) solo si el usuario la aprobó: en esta conversación (por ejemplo, en la pregunta del paso 2) o en la sección "Acordado con el usuario" de `NEXT_ACTION.md`. No vuelvas a preguntar por una decisión ya aprobada. Sin aprobación, no la agregues.

## 4. Commit

- Los documentos van en el mismo commit que el código de la tarea (decisión 43). Si el código ya se commiteó, el commit es aparte: `docs: cierre de sesión <fecha>`.
- Con el sí del paso 2, commiteá sin volver a preguntar y mostrá el hash y los archivos. Si ese sí no cubrió el commit (por ejemplo, la aprobación llegó antes en la conversación), preguntá solo por el commit.
- Nunca hagas push ni merge a `main` (decisión 42).
