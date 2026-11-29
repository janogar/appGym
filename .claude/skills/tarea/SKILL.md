---
name: tarea
description: Trabaja solo en la tarea de docs/NEXT_ACTION.md. No propone mejoras, no mira otras tareas y lee solo los archivos que la tarea necesita.
disable-model-invocation: true
argument-hint: "[id de tarea opcional, ej. T1] [cerrar]"
---

# Tarea enfocada

Tu único trabajo en esta sesión es la tarea de `docs/NEXT_ACTION.md`. Argumento del usuario: $ARGUMENTS

## 1. Qué leer (y nada más)

Leé en este orden y no abras otros documentos:

1. `docs/NEXT_ACTION.md`, completo. Define la tarea, los archivos, cuándo está terminada y qué queda fuera de alcance.
2. `docs/DECISIONS.md`: **solo los puntos que NEXT_ACTION cita** (por ejemplo "decisión 38"). Buscalos por número; no leas el resto.
3. `docs/PROJECT_MAP.md`: solo las secciones que necesites para ubicar los archivos de la tarea (paquetes, endpoints, tests).
4. Los archivos de código listados en "Archivos" de NEXT_ACTION.

No leas `docs/CURRENT_STATE.md` ni `docs/SESSION_LOG.md`: las otras tareas no te incumben.

La palabra "cerrar" en el argumento no es parte del id de la tarea: ver el paso 4 de "Terminar". Si el argumento nombra una tarea distinta de la de NEXT_ACTION, pará y preguntá cuál es la correcta antes de leer nada más.

### Buscar archivos

- Usá primero las rutas exactas de NEXT_ACTION y PROJECT_MAP. Base del código: `src/main/java/com/entrenamiento/app_entrenamiento/`; tests: `src/test/java/com/entrenamiento/app_entrenamiento/`.
- Si necesitás un archivo que no está listado (por ejemplo, para ver cómo se usa una clase), buscalo con un `grep` puntual por el nombre de la clase o método. Nada de recorridos amplios del repo.
- No abras `_viejos/`, `target/` ni las plantillas de `templates/`, salvo que la tarea lo pida.

## 2. Plan antes de tocar nada

Antes de editar, escribí en 3 a 5 líneas:

- qué tarea vas a hacer;
- qué archivos vas a crear o modificar;
- cómo vas a comprobar que está terminada.

### ¿Es la mejor forma de hacerlo?

Antes de empezar, revisá tu propio plan con esa pregunta. No es para el usuario: es una segunda mirada tuya para no quedarte con la primera idea que se te ocurrió. Respondela en 2 a 4 líneas debajo del plan, mirando:

- **Lo que ya existe:** ¿hay en el código una clase, un patrón o una utilidad que ya resuelva parte de esto y que el plan debería reutilizar en lugar de escribir algo nuevo?
- **Simplicidad:** ¿hay una forma más simple, con menos archivos o menos código, que cumpla igual cada punto de "Terminado cuando"?
- **Coherencia:** ¿el plan sigue cómo está hecho el resto del proyecto y lo que dice `docs/DECISIONS.md`?
- **Riesgos:** ¿hay un caso borde, un efecto sobre otra parte del código o un test que el plan no contempla?

Si encontrás una forma mejor, corregí el plan y decí en una línea qué cambiaste y por qué. Si no, decí en una línea por qué el plan es el adecuado.

La forma mejor tiene que entrar en lo que pide la tarea: la pregunta no habilita a agrandar el alcance, tocar archivos fuera de la lista ni adelantar otras tareas. Si la única forma mejor que ves requiere eso, no la apliques: seguí con el plan original y mencionala en "Visto de paso".

El plan (con esta revisión) es informativo: **no esperes respuesta** y seguí, salvo en estos casos, en que preguntás y esperás:

- NEXT_ACTION pide "proponer al usuario y acordar" y no tiene una sección "Acordado con el usuario" que lo cubra;
- algo de NEXT_ACTION es ambiguo o contradice el código, o un acuerdo de "Acordado con el usuario" ya no encaja con el código actual (por ejemplo, porque se acordó antes de que la tarea anterior estuviera hecha). No lo resuelvas por tu cuenta.

## 3. Reglas mientras trabajás

- **Solo lo que pide la tarea.** No refactorices, no renombres, no reformatees, no actualices dependencias ni agregues tests o funcionalidades que la tarea no menciona.
- **No toques archivos fuera de la lista** de NEXT_ACTION. Si de verdad hace falta uno más, explicá por qué y pedí permiso antes de editarlo.
- **"Fuera de alcance" es una prohibición**, no una sugerencia.
- **Lo que veas de paso, no lo arregles.** Si encontrás un bug, código feo o una mejora posible, anotalo en una lista "Visto de paso" para el reporte final y seguí con la tarea.
- **Respetá `docs/DECISIONS.md`.** Si la tarea parece pedir algo que la contradice, pará y preguntá.
- No propongas tareas siguientes ni adelantes trabajo de otras tareas.

### Tests y comprobaciones (para no gastar de más)

- **Mientras trabajás**, corré solo los tests de lo que tocaste: `./mvnw test -Dtest=<Clase>` en el backend, o `npm test -- <archivo>` dentro de `web/`. Nunca la suite completa en el medio.
- **Al final**, una sola corrida completa (punto 1 de "Terminar"): `./mvnw clean verify` si la tarea tocó `web/`, `./mvnw clean test` si no. Mandá la salida a un archivo y leé solo el resumen (`grep` de `Tests run`, `BUILD` y los errores).
- Si esa corrida falla, corregí y corré solo los tests que fallaron; después, una sola corrida completa más. No la repitas si después no cambió código (editar documentos de `docs/` no cuenta).
- **Builds y mediciones:** si un criterio pide medir algo (tamaños del build, tiempos), un solo `npx vite build` (o el comando que corresponda) por intento, y leé solo las líneas que importan. No crees tests ni scripts temporales para medir. Si después de 2 o 3 intentos el criterio no se cumple, no sigas probando: frená y preguntá (en modo noche, dejá la propuesta escrita), con lo que probaste y lo que midió cada intento.
- **Navegador, servidor y GitHub:** no abras el navegador, no entres por `ssh` al servidor ni mires `gh run`, salvo que "Terminado cuando" lo pida con esas palabras. Los tests son la comprobación. Si algo solo se puede ver a mano, anotalo en el reporte como "no probado a mano" y seguí.

## 4. Terminar

1. Hacé la corrida completa final (ver "Tests y comprobaciones") y verificá cada punto de "Terminado cuando" de NEXT_ACTION.
2. Reportá de forma breve:
   - qué cambiaste (archivos);
   - el resultado de los tests (cuántos, en verde o no);
   - cada criterio de terminado: cumplido o no;
   - "Visto de paso": la lista de lo que anotaste, sin proponer arreglarlo. Omitila si está vacía.
3. Si el argumento **no** incluye la palabra "cerrar": no commitees y no actualices los documentos de `docs/`. Eso lo hace `/cierre`; decíselo al usuario en una línea.
4. Si el argumento incluye "cerrar" (por ejemplo `/tarea T1 cerrar`): después del reporte, leé `.claude/skills/cierre/SKILL.md` y seguí sus pasos al pie de la letra. Eso incluye la pregunta única de aprobación (trabajo, decisión nueva y commit) antes de tocar los documentos. Los tests que ya corriste en el punto 1 valen para la verificación del cierre si después no cambió nada.
