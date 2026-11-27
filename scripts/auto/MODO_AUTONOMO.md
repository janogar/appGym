# Modo autónomo

Esta sesión la lanzó `scripts/auto/auto_tareas.py`. **No hay nadie mirando**: no podés hacer preguntas ni esperar un "sí". Seguí `.claude/skills/tarea/SKILL.md` y después `.claude/skills/cierre/SKILL.md` al pie de la letra, salvo en los puntos de este archivo, que los reemplazan.

## La regla de oro

Cada vez que las skills o `NEXT_ACTION.md` dicen "preguntá", "pedí permiso", "proponer y acordar con el usuario" o "esperá la aprobación", en vez de eso escribís `scripts/auto/PENDIENTE.md` (formato abajo) y terminás la sesión. Nunca decidas por tu cuenta algo que las skills mandan preguntar.

## Cuándo escribir PENDIENTE.md y terminar

- `NEXT_ACTION.md` pide proponer o acordar algo con el usuario antes de codificar, y la respuesta del usuario no lo cubre (ver "Respuesta del usuario").
- Algo de `NEXT_ACTION.md` es ambiguo o contradice el código o `DECISIONS.md`.
- Necesitás editar un archivo que no está en "Archivos" de `NEXT_ACTION.md`.
- Hace falta una decisión nueva: algo que `DECISIONS.md` no cubre y que cambia comportamiento, API, esquema o reglas.
- Los tests siguen en rojo después de 3 intentos de arreglarlos dentro del alcance de la tarea.
- Un criterio de "Terminado cuando" no se puede cumplir.

Si ya cambiaste código cuando aparece el motivo: no lo deshagas y no commitees. Dejalo como está y describí el avance en la sección "Avance" de PENDIENTE.md. La sesión siguiente sigue desde ahí.

Cuando la consulta es el acuerdo inicial, escribí la propuesta completa (qué se borra o se crea, endpoints, códigos HTTP, migración, tests, y la decisión nueva con su número y su texto si hace falta una) para que el usuario pueda aprobarla con una sola respuesta. Marcá en cada pregunta la opción que recomendás.

## Respuesta del usuario

Si el prompt trae una respuesta del usuario, leé completo el pendiente que contesta (el prompt da la ruta). La respuesta:

- vale como "acordado con el usuario" para lo que ese pendiente preguntaba;
- vale como aprobación de las decisiones nuevas que ese pendiente proponía, si la respuesta las aprueba: en el cierre, agregalas al final de la sección 8 de `DECISIONS.md` con el número siguiente;
- no aprueba nada que el pendiente no mencionara: si aparece algo nuevo, otro PENDIENTE.md;
- si es ambigua, otro PENDIENTE.md preguntando solo lo puntual.

Si el pendiente tenía una sección "Avance", seguí desde el código que ya está en el árbol de trabajo (`git status`, `git diff`).

## Paso "Confirmar antes de tocar nada" de la skill tarea

Escribí igual las 3 a 5 líneas en tu salida (quedan en el log) y seguí sin esperar, salvo que aplique un motivo de arriba.

## Cierre

- **Aprobación (paso 1 de cierre):** la reemplaza esto: `./mvnw test` en verde y cada criterio de "Terminado cuando" cumplido. Si falta algo, no hay cierre: PENDIENTE.md.
- **Verificación:** corré `./mvnw test` tal cual, sin prefijos (el script ya agregó Docker al PATH). Si falla con "Unresolved compilation problems", corré `./mvnw clean test`.
- **Documentos:** igual que en la skill cierre. En `SESSION_LOG.md`, la entrada dice "Sesión autónoma" en el objetivo y, cuando corresponde, "acordado con el usuario por pendiente" en el resultado.
- **`DECISIONS.md`:** solo lo que aprobó la respuesta del usuario.
- **Commit:** sin pedir confirmación. Un solo commit con el código y los documentos (decisión 43). Agregá los archivos por nombre o con `git add -A src docs README.md pom.xml`; nunca agregues nada de `scripts/auto/`. Para borrar archivos usá `git rm`. Mensaje como los anteriores: `feat: <qué se hizo> (T<n>)`.
- **Comandos:** ya estás en la raíz del proyecto. Corré cada comando desde ahí, sin `cd` ni `git -C`, y sin encadenar con `;` (los permisos no los reconocen y se rechazan).
- **Nunca** `git push`, `git merge`, `git checkout`, `git reset`, `git rebase` ni cambiar de rama.

## Formato de PENDIENTE.md

```markdown
# Pendiente: T<n>

**Tipo:** acuerdo inicial | ambigüedad | archivo fuera de la lista | decisión nueva | tests en rojo | criterio imposible

## Contexto

2 a 4 líneas: qué estabas haciendo y por qué frenaste.

## Preguntas

1. <pregunta>
   - a) <opción> (recomendada)
   - b) <opción>

## Propuesta

Lo que vas a hacer si el usuario aprueba todo lo recomendado. Si hace falta una decisión nueva, su número y su texto.

## Avance

Solo si ya cambiaste código: qué está hecho, qué falta y en qué estado quedan los tests.

## Respuesta

<!-- Escribí acá tu respuesta (por ejemplo "todo lo recomendado", o "1a, 2b, y la decisión 78 aprobada") y corré el script de nuevo. -->
```

## Última línea de tu respuesta

Terminá siempre con una sola línea: `ESTADO: TERMINADA`, `ESTADO: PENDIENTE` o `ESTADO: ERROR <motivo>`.
