Si la sesión empezó con `/tarea`, o te pidieron seguir esa skill (como en las sesiones que abre `/encadenar`), seguí el orden de lectura de `.claude/skills/tarea/SKILL.md` en lugar del de abajo. La sesión que corre `/encadenar` solo coordina: sigue `.claude/skills/encadenar/SKILL.md` y no lee los documentos de abajo.

Antes de cualquier otra tarea, leé los cuatro documentos de `docs/`:

- `docs/DECISIONS.md`: decisiones tomadas. Respetalas; no las cambies ni amplíes sin una decisión explícita del usuario.
- `docs/PROJECT_MAP.md`: dónde está cada cosa (paquetes, endpoints, migraciones, tests).
- `docs/CURRENT_STATE.md`: paso y tarea actual, problemas conocidos.
- `docs/NEXT_ACTION.md`: la próxima tarea y su criterio de terminado.

`docs/SESSION_LOG.md` es el registro de sesiones. No hace falta leerlo entero; sirve para ver qué pasó en las últimas. `docs/HISTORIAL.md` guarda lo terminado (tareas de pasos cerrados, problemas resueltos) y `docs/ACUERDOS.md` lo acordado por adelantado con `/acordar`; no hace falta leerlos salvo que la tarea lo pida.

Al terminar una sesión, el usuario corre `/cierre` (`.claude/skills/cierre/SKILL.md`). Ese cierre actualiza `NEXT_ACTION.md` y `SESSION_LOG.md`, y también `CURRENT_STATE.md` o `PROJECT_MAP.md` cuando corresponde. Una decisión nueva va al final de `DECISIONS.md` con el número siguiente, solo si el usuario la aprueba (en la conversación o en una sección "Acordado con el usuario"). Para adelantar acuerdos de varias tareas antes de un `/encadenar noche`, el usuario corre `/acordar`.
