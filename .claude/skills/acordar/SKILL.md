---
name: acordar
description: Adelanta con el usuario los acuerdos de las próximas tareas que piden "proponer y acordar", para que /encadenar noche no frene en cada una. No escribe código.
disable-model-invocation: true
argument-hint: "[cantidad de tareas, ej. 3]"
---

# Acordar tareas por adelantado

El usuario está presente. Tu trabajo es proponerle y acordar, una por vez, las próximas tareas que lo necesitan, y dejar lo acordado escrito. **No escribís código.** Argumento del usuario: $ARGUMENTS

Un número en el argumento es cuántas tareas acordar. Sin número: 3.

## 1. Qué tareas

1. Leé `docs/NEXT_ACTION.md` completo: es la primera tarea candidata.
2. Leé de `docs/CURRENT_STATE.md` solo la lista de tareas del paso actual (la sección "Paso N: tareas"), para saber cuáles siguen, en orden.
3. Leé `docs/ACUERDOS.md`: las tareas que ya tienen una sección ahí se saltean.

Candidatas, en orden: la de `NEXT_ACTION.md` si tiene el paso "proponer al usuario y acordar" y no tiene la sección "Acordado con el usuario"; después las `[ ]` siguientes de `CURRENT_STATE.md` sin sección en `ACUERDOS.md`. Las tareas de "Cierre" de un paso (revisión, merge) no se acuerdan acá. Decí en una línea cuáles vas a acordar.

## 2. Por cada tarea

1. Leé solo lo necesario para proponer: los puntos de `docs/DECISIONS.md` que la tarea cita (buscalos por número), las secciones de `docs/PROJECT_MAP.md` que ubican los archivos y los archivos de código que la tarea toca. `grep` puntuales; nada de recorridos amplios.
2. Si la tarea depende de una anterior todavía no hecha, proponé sobre lo que esa anterior va a dejar según su acuerdo, y decilo.
3. Mostrale la propuesta: preguntas numeradas con opciones y la recomendada marcada (ruta, respuesta, códigos de error, reglas, qué se crea, borra o cambia, cómo se comprueba que está terminada), y la decisión nueva con su número y su texto si hace falta una. Numerá las decisiones nuevas seguidas a partir de la última de `DECISIONS.md` y de las que ya tenga `ACUERDOS.md`.
4. Esperá la respuesta. Si la aprueba (aunque sea con cambios), seguí con la siguiente. Si quiere dejarla para después, pará acá: las tareas siguientes no se acuerdan salteando una.

## 3. Escribir lo acordado

- Si acordaste la tarea de `NEXT_ACTION.md`: reemplazá ahí el paso "proponer y acordar" por una sección **"Acordado con el usuario (AAAA-MM-DD, con /acordar)"**.
- Las demás van a `docs/ACUERDOS.md`, una sección por tarea, en orden: `## T<n>. <título> — acordado el AAAA-MM-DD`, con lo decidido y la decisión nueva (número y texto) si la hay. Si el archivo no existe, crealo con el título `# Acuerdos adelantados` y esta línea: "Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá."
- Las decisiones nuevas **no** entran todavía a `DECISIONS.md`: entran al cerrar la tarea que las implementa.

Mostrá un resumen de lo escrito y commiteá con la confirmación del usuario, solo esos documentos: `docs: acuerdos adelantados de T<n>–T<m>`. Nunca hagas push.
