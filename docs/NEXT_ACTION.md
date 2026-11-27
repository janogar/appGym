# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T32. Comentarios por día (B)

Octava tarea del modelo nuevo de planes (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). El plan asignado ya se lee y se edita (T28, decisión 73), sus días se mueven (T29, 74), tiene resultados por serie (T30, 75) y progreso (T31, 76). Falta el comentario por día del plan (sección 5: "lo escribe el jugador y lo lee el entrenador, sin respuestas"; decisión 36).

### Qué hacer

1. **Al empezar, proponer al usuario y acordar** antes de escribir código:
   - la tabla nueva (por ejemplo `comentario_dia`, con FK a `plan_asignado_dia` y `UNIQUE` del día) y sus campos: texto, fecha de creación y fecha de edición (36); el largo máximo del texto;
   - qué pasa con el comentario si el entrenador quita el día o su semana (73): se borra con el día o queda sin día, como los resultados (75);
   - las rutas (por ejemplo `PUT` y `DELETE` bajo `/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/comentario`) y qué responden; si el comentario va en la lectura del plan (73) o en un `GET` propio;
   - si se puede comentar un día futuro, si hay un límite de días para editar (como los 7 de la decisión 32) y si se puede comentar en un plan inactivo;
   - si el jugador puede borrar su comentario.

   Si el acuerdo agrega reglas nuevas, van como decisión nueva solo con su aprobación.
2. Escribir y editar (escritura propia, decisión 41): solo el propio jugador; su entrenador, el ADMIN (decisión 13) y otro jugador reciben 403. Leen el jugador, su entrenador y el ADMIN.
3. Un comentario por día: restricción en la base (`UNIQUE`). Al editarlo se guarda la fecha de edición (36); "hoy" y los instantes salen del `Clock` (T24).
4. DTO como records en `dto`, mapper manual (39), errores con `ProblemDetail` (40).
5. Tests:
   - de migración: el `UNIQUE` del día y la FK;
   - unitarios del service: alta, edición con fecha de edición, las reglas que se acuerden (día futuro, plazo, plan inactivo), 403 y 404;
   - de API: éxito leído desde la base, 400, 403 (entrenador, ADMIN, otro jugador), 404 y 401; el entrenador lee el comentario;
   - actualizar el conteo de operaciones de `OpenApiTest`.

### Archivos

- Migración `V14__…`, entidad y repositorio del comentario
- `service/` (un service nuevo de comentarios), `api/` (controller a acordar), `service.mapper` si hace falta
- `dto`: request y response del comentario; `PlanAsignadoResponse`, `PlanAsignadoMapper` y `PlanAsignadoService` si el comentario va en la lectura del plan
- Los tests de esas clases, `config/OpenApiTest` y un test de migración
- `docs/PROJECT_MAP.md`: endpoints, paquetes, migraciones y tests

### Terminado cuando

- El jugador escribe y edita el comentario de un día de su plan; queda la fecha de edición.
- Un segundo comentario del mismo día no se crea (también por la restricción en la base).
- El entrenador y el ADMIN leen el comentario; el entrenador, el ADMIN y otro jugador reciben 403 al escribirlo.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` documenta lo nuevo.

### Fuera de alcance

- Respuestas a comentarios (sección 5: "sin respuestas").
- Borrar el modelo viejo y sus endpoints: T33.
- Edición y borrado de RM a mano: T34.
- Cambiar la asignación (72), la edición (73), el movimiento de días (74), los resultados (75) o el progreso (76).

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21, plantillas de T25, edición de plantillas de T26, asignación de T27, lectura y edición del plan asignado de T28, mover días de T29, resultados del plan de T30 y progreso del plan de T31, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** `RMControllerTest`, `ProgresoControllerTest` y `DiaControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa ahora `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina pueden fallar. En la Mac de desarrollo no pasa. `PlanAsignadoControllerTest` (T28 y T29) `ResultadoPlanControllerTest` (T30) y `ProgresoPlanControllerTest` (T31) toman "hoy" del `Clock` de la app y no tienen este problema.
