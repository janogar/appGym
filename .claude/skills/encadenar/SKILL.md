---
name: encadenar
description: Coordina las tareas de docs/NEXT_ACTION.md, una por vez. Abre una sesión nueva por tarea, que sigue las skills tarea y cierre, revisa lo que dejó y pregunta antes de pasar a la siguiente.
disable-model-invocation: true
argument-hint: "[opcional: cantidad máxima de tareas, ej. 3]"
---

# Encadenar tareas

Esta sesión **coordina**: no escribe código, no edita documentos de `docs/` y no commitea. Cada tarea la hace una sesión aparte, que el usuario ve en la barra lateral y donde responde sus preguntas. Argumento del usuario: $ARGUMENTS

## 1. Antes de abrir una sesión

Comprobá, y si algo falla, decíselo al usuario y no abras nada:

- La rama es `desarrollo` (`git rev-parse --abbrev-ref HEAD`).
- El árbol está limpio (`git status --short` vacío).
- No hay otra sesión de tarea de esta coordinación todavía trabajando o esperando al usuario.
- `docs/NEXT_ACTION.md` tiene una tarea (`## T<n>. <título>`).

Anotá el `HEAD` actual (`git rev-parse --short HEAD`) y el id de la tarea.

## 2. Abrir la sesión de la tarea

Usá `start_session` con `initiation: "user_asked"` (el usuario lo pidió al escribir `/encadenar` o al decir que sí a la siguiente), `context: "fresh"`, `use_worktree: false` (trabaja en esta misma carpeta y en `desarrollo`), `model: "claude-sonnet-5-5"` y título `T<n>. <título>`.

`prompt` (cambiá T<n>):

> Trabajá la tarea T<n> de `docs/NEXT_ACTION.md`. Leé `.claude/skills/tarea/SKILL.md` y seguilo al pie de la letra con el argumento `T<n> cerrar`, como si el usuario hubiera escrito `/tarea T<n> cerrar`; al final eso te lleva a `.claude/skills/cierre/SKILL.md`. Todo lo que esas skills mandan preguntar, acordar o aprobar, preguntáselo al usuario en este chat y esperá su respuesta: él está mirando. No hagas push, merge, reset ni cambies de rama.

`background`: que es un proyecto Spring Boot con un flujo de tareas documentado en `docs/`, que esta sesión la abrió `/encadenar` y que al terminar otra sesión revisa el commit.

Decile al usuario en una línea qué sesión abriste, con su link, y terminá tu turno. **No esperes ni consultes su estado:** la app te despierta cuando la sesión termina un turno.

## 3. Cuando la sesión termina un turno

La sesión de tarea termina un turno también cuando le hace una pregunta al usuario. Mirá `git rev-parse --short HEAD`:

- **Sigue igual que antes:** la sesión está esperando al usuario o no terminó. Decí en una línea "T<n> espera tu respuesta en [la sesión](link)" y terminá el turno. No respondas por el usuario ni le mandes mensajes a la sesión.
- **Hay commit nuevo:** revisá, sin tocar nada:
  1. `git status --short` está vacío.
  2. `docs/NEXT_ACTION.md` pasó a otra tarea.
  3. `git show --stat HEAD`: qué archivos cambió.
  4. `./mvnw test` en segundo plano. Anotá cuántos tests pasaron.

Reportale al usuario en pocas líneas: tarea, commit, archivos, tests y cada control (bien o mal). Si algo falló, decí qué y no sigas.

## 4. La siguiente

Si todo está bien, preguntá si arrancás la siguiente tarea (nombrala). **Sin un sí explícito del usuario no abras otra sesión.** Si el argumento traía una cantidad máxima, no la pases.

Nunca pushees: eso lo hace el usuario cuando revisa.
