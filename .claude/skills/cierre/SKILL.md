---
name: cierre
description: Cierra la sesión de trabajo. Verifica que la tarea esté aprobada y en verde, actualiza NEXT_ACTION.md, SESSION_LOG.md y, si corresponde, CURRENT_STATE.md y PROJECT_MAP.md, y deja todo listo para commitear.
disable-model-invocation: true
argument-hint: "[notas opcionales sobre la sesión]"
---

# Cierre de sesión

Cerrá la sesión de trabajo actual siguiendo estos pasos en orden. Notas del usuario: $ARGUMENTS

## 1. Aprobación

- Si el usuario todavía no aprobó explícitamente en esta conversación el trabajo de la sesión, resumilo en 3 a 5 líneas y preguntá si lo aprueba. **No sigas hasta tener un sí.**
- Si no lo aprueba, no actualices nada: preguntá qué falta y terminá.

## 2. Verificación

- Corré `./mvnw test` (necesita Docker). Anotá cuántos tests pasaron y si alguno falló.
- Si hay tests en rojo, no cierres la tarea como terminada: el cierre igual se registra, pero la tarea queda abierta y el fallo pasa a pendientes.
- Revisá `git status` y `git diff --stat` para saber qué cambió en la sesión.

## 3. Actualizar los documentos

Leé primero los archivos actuales; no los reescribas de memoria.

### `docs/NEXT_ACTION.md` (siempre)

- Si la tarea de la sesión quedó terminada: reescribí el archivo con la tarea siguiente, tomada de `docs/CURRENT_STATE.md`, con el mismo formato (qué hacer, archivos, cuándo está terminada, fuera de alcance).
- Si quedó a medias: dejá la misma tarea y agregá una sección "Avance" con lo hecho y lo que falta.
- Si surgió algo pendiente que hay que verificar más tarde, agregalo en una sección "Verificación pendiente".

#### Acuerdo adelantado de la tarea siguiente

Si la tarea siguiente pide "proponer al usuario y acordar" antes de codificar, adelantá ese acuerdo ahora, que el usuario está presente:

1. Leé solo lo que haga falta para proponer (los archivos que nombra la tarea y los puntos de `DECISIONS.md` que cita).
2. Mostrale la propuesta: preguntas numeradas con opciones y la recomendada marcada, qué se crea, borra o cambia, y la decisión nueva con su número y su texto si hace falta una.
3. Si la aprueba (aunque sea con cambios), reemplazá en `NEXT_ACTION.md` el paso "proponer y acordar" por una sección **"Acordado con el usuario (AAAA-MM-DD, en el cierre de T<n>)"** con lo que quedó decidido. Una decisión nueva aprobada se anota ahí con su número y su texto, y entra a `DECISIONS.md` al cerrar la tarea que la implementa, como siempre.
4. Si no la aprueba, prefiere dejarlo para después o no hay nadie presente (por ejemplo, una sesión en modo noche de `/encadenar`), dejá el paso "proponer y acordar" como estaba.

La sesión de la tarea siguiente toma esa sección como el acuerdo con el usuario y no vuelve a preguntar lo que ya está acordado. Lo que la sección no cubra se pregunta como siempre.

### `docs/SESSION_LOG.md` (siempre)

Agregá una entrada **arriba de todo** (lo más nuevo primero), breve, con este formato:

```markdown
## AAAA-MM-DD — <tarea o tema>

- **Objetivo:** qué se buscaba en la sesión.
- **Resultado:** qué quedó hecho (commits si los hay).
- **Verificaciones:** tests (cuántos, en verde o no) y cualquier otra comprobación.
- **Pendientes:** lo que queda abierto, o "ninguno".
```

Si el archivo no existe, crealo con el título `# Registro de sesiones` y una línea que explique que la entrada más nueva va primero.

### `docs/CURRENT_STATE.md` (solo si cambió el estado)

Actualizalo solo si se cerró una tarea (marcarla `[x]` y cambiar "Tarea actual"), si cambió el paso de la hoja de ruta, o si apareció o se resolvió un problema conocido. Cambiá también la fecha de "Última actualización". Si nada de eso pasó, no lo toques.

### `docs/PROJECT_MAP.md` (solo si cambió la estructura)

Actualizalo solo si la sesión agregó, movió o borró paquetes, endpoints, migraciones, dependencias o tests de soporte.

### `docs/DECISIONS.md`

No lo modifiques en el cierre. Si en la sesión se tomó una decisión nueva, mencionala al usuario y preguntá si la agrega como punto nuevo al final de la sección 8.

## 4. Commit

- Mostrá un resumen de los archivos de `docs/` que cambiaste.
- Los documentos van en el mismo commit que el código de la tarea (decisión 43). Si el código ya se commiteó, proponé un commit aparte `docs: cierre de sesión <fecha>`.
- **No commitees sin que el usuario lo confirme.** Nunca hagas push ni merge a `main` (decisión 42).
