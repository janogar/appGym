# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T40. Revisión de cobertura, Swagger y merge a `main` (B)

Única tarea de "Cierre" del paso 5 (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). Con T39 terminaron los endpoints y tareas del paso 5 (T23–T39). Como en T12 (ver `HISTORIAL.md`), se recorre lo que hay y se revisa Swagger; después se mergea `desarrollo` a `main` (decisión 42), lo que despliega (`deploy.yml`).

### Qué hacer

1. Recorrer la tabla de endpoints de `PROJECT_MAP.md` contra los controllers de `api/` y confirmar que cada endpoint de los pasos 3 a 5 está en la tabla y tiene tests de API.
2. Revisar Swagger: `@Tag`, `@Operation` y un `@ApiResponse` por código real en cada controller (también los de T23–T39), descripciones al día y ejemplos donde ayuden. Corregir lo que falte sin cambiar el comportamiento de ningún endpoint.
3. Proponer al usuario el merge de `desarrollo` a `main` (decisión 42) con lo que despliega y lo que hay que revisar antes en el servidor (ver "Verificación pendiente"), y hacerlo solo con su aprobación explícita.

### Archivos

- Controllers de `api/` y `config/OpenApiConfig` (solo anotaciones y descripciones de OpenAPI)
- `config/OpenApiTest` si cambian las operaciones documentadas
- `docs/PROJECT_MAP.md` (tabla de endpoints)

### Terminado cuando

- Cada endpoint de `api/` figura en la tabla de `PROJECT_MAP.md` con sus tests.
- Cada operación de Swagger tiene descripción y sus códigos de respuesta reales; `OpenApiTest` en verde.
- `./mvnw test` está en verde.
- El merge a `main` está hecho con la aprobación del usuario, o queda anotado por qué no.

### Fuera de alcance

- Endpoints o comportamiento nuevos; cambios de reglas en `DECISIONS.md`.
- Arreglar los problemas de "Sin paso asignado" de `CURRENT_STATE.md`, salvo la descripción OpenAPI de `GET /api/jugadores/{id}` (visto en T37), que es parte de revisar Swagger.
- Push o merge a `main` sin la aprobación explícita del usuario.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`. Después de borrar clases (T33) también conviene `./mvnw clean test`, para que no queden clases ni reportes viejos en `target/`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21, plantillas de T25, edición de plantillas de T26, asignación de T27, lectura y edición del plan asignado de T28, mover días de T29, resultados del plan de T30, progreso del plan de T31, comentarios por día de T32, el alta de un jugador sin plan de T33, la edición y el borrado de RM de T34, el ciclo de vida de los ejercicios de T35, la unificación de T36, la desactivación y reactivación de jugadores de T37, la baja de entrenador, la reasignación y el pase de plantillas de T38 y el borrado programado de T39 (con la app levantada y `BORRADO_CRON` en un horario cercano, o esperando a las 04:00), desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` (los de edición y borrado de T34 usan el `Clock`) en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina puede fallar. También pasa en la Mac de desarrollo cuando está en CET, entre las 00:00 y las 04:00 (visto en T37): correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`. Los tests del plan asignado toman "hoy" del `Clock` de la app y no tienen este problema.
- **V15 en el servidor (T33).** Si el servidor ya arrancó con V1–V14, V15 borra las tablas viejas con lo que tengan (decisión 48: nadie depende de esos datos).
