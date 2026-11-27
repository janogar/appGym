# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T37. Desactivar y reactivar jugadores (M)

Primera tarea de "Usuarios y administración" del paso 5 (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). Un jugador lo desactivan y reactivan su entrenador o el ADMIN (decisión 10; sección 4). La baja deja la cuenta con `activo=false` y `fechaDesactivacion`, y se puede reactivar dentro del año (sección 5; el borrado programado es T39). Un desactivado no loguea ni renueva tokens (sección 3; ya lo hacen `UsuarioDetailsService` y `RefreshTokenService`). El entrenador ve en modo lectura los datos de un jugador desactivado hasta su borrado (decisión 14). Las desactivaciones y reactivaciones quedan en la auditoría (sección 5, decisión 58).

### Acordado con el usuario (2026-11-28, en el cierre de T36)

1. **Rutas:** `POST /api/jugadores/{id}/desactivar` y `…/reactivar`, con 200 y el `UsuarioResponse`; idempotentes: repetir la acción no cambia nada ni deja evento (como los ejercicios, decisión 80).
2. **Quién:** su entrenador o el ADMIN. Otro entrenador, un jugador (también el propio) u otro rol reciben 403; un id inexistente o que no es de un jugador, 404.
3. **V19:** `usuario.fecha_desactivacion` (`timestamptz`, null en los activos; la reactivación la vuelve a null) y `DESACTIVACION_JUGADOR` y `REACTIVACION_JUGADOR` en el `CHECK` de la auditoría.
4. **Sesión:** al desactivar se revocan sus refresh tokens (como el bloqueo manual, T20); el access token sigue hasta vencer (15 minutos como máximo). El login y el refresh ya rechazan a un inactivo.
5. **Modo lectura (decisión 14):** toda escritura sobre un jugador desactivado (plan, días, asignación, resultados, RM y comentarios) da 409 desde `AccesoJugadorService.verificarEscrituraPlan` y `verificarEscrituraPropia`. La lectura de su entrenador y del ADMIN no cambia.
6. **Respuesta y listado:** `UsuarioResponse` suma `activo` (sin `fechaDesactivacion`); `GET /api/jugadores` lista también a los desactivados.
7. **Auditoría:** actor (el entrenador o el ADMIN), el jugador como afectado y sin detalle; una acción rechazada no deja evento.
8. **Decisión 82 (aprobada; entra a `DECISIONS.md` al cerrar T37):**
   > **82. Desactivar y reactivar jugadores.** `POST /api/jugadores/{id}/desactivar` y `…/reactivar` devuelven 200 con el jugador y son idempotentes (repetir no cambia nada ni deja evento). Los hacen su entrenador o el ADMIN (10); otro entrenador, un jugador u otro rol reciben 403; un id inexistente o que no es de un jugador, 404. V19 suma `usuario.fecha_desactivacion` (null en los activos; la reactivación la vuelve a null) y los tipos `DESACTIVACION_JUGADOR` y `REACTIVACION_JUGADOR` al `CHECK`. Al desactivar se revocan sus refresh tokens; el access token sigue hasta vencer. Un desactivado no loguea ni renueva (sección 3). Modo lectura (14): su entrenador y el ADMIN lo siguen leyendo, y toda escritura sobre él (plan, días, asignación, resultados, RM y comentarios) da 409 desde `AccesoJugadorService`. `UsuarioResponse` suma `activo` y `GET /api/jugadores` lista también a los desactivados. Auditoría: actor, el jugador como afectado y sin detalle. Aprobada en T37.

### Qué hacer

1. Implementar lo acordado en `UsuarioService` (o un service aparte), `UsuarioController` y `AccesoJugadorService`.
2. Tests unitarios y de API de cada caso acordado (el desactivado no loguea ni renueva; su entrenador lo lee pero no escribe; la reactivación devuelve todo), de migración de `V19`, de auditoría y el conteo de operaciones de `OpenApiTest`.

### Archivos

- `model/Usuario` (`fechaDesactivacion`), `model/TipoEventoAuditoria`
- `service/UsuarioService` (o un service nuevo), `service/AccesoJugadorService`, `service/RefreshTokenService` si hace falta, `api/UsuarioController`
- `dto/UsuarioResponse` y `service/mapper/UsuarioMapper` (`activo`)
- Migración `V19__…` y su test de migración
- Tests: `service/UsuarioServiceTest` (o el del service nuevo), `service/AccesoJugadorServiceTest`, `api/UsuarioControllerTest`, `api/AuthControllerTest` (login y refresh del desactivado), los de API de las escrituras que ahora dan 409, `api/AuditoriaControllerTest`, `config/OpenApiTest`
- `docs/PROJECT_MAP.md` (endpoints, migraciones y tests)

### Terminado cuando

- El entrenador del jugador y el ADMIN lo desactivan y reactivan; los demás reciben 403 sin cambios.
- Un jugador desactivado no loguea ni renueva tokens; su entrenador y el ADMIN siguen leyendo sus datos, y las escrituras acordadas se rechazan.
- Al reactivarlo, vuelve a loguear y a escribir como antes, con todos sus datos.
- La desactivación y la reactivación quedan en la auditoría; una rechazada no deja evento.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` y `CURRENT_STATE.md` reflejan los endpoints, la migración y la decisión nueva.

### Fuera de alcance

- La baja de entrenadores y la reasignación de jugadores: T38.
- El borrado programado de cuentas desactivadas hace más de un año y la retención de la auditoría: T39.
- Desactivar entrenadores o administradores.
- Merge a `main` (decisión 42): T40.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`. Después de borrar clases (T33) también conviene `./mvnw clean test`, para que no queden clases ni reportes viejos en `target/`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21, plantillas de T25, edición de plantillas de T26, asignación de T27, lectura y edición del plan asignado de T28, mover días de T29, resultados del plan de T30, progreso del plan de T31, comentarios por día de T32, el alta de un jugador sin plan de T33, la edición y el borrado de RM de T34, el ciclo de vida de los ejercicios de T35 y la unificación de T36, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` (los de edición y borrado de T34 usan el `Clock`) en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina puede fallar. En la Mac de desarrollo no pasa. Los tests del plan asignado toman "hoy" del `Clock` de la app y no tienen este problema.
- **V15 en el servidor (T33).** Si el servidor ya arrancó con V1–V14, V15 borra las tablas viejas con lo que tengan (decisión 48: nadie depende de esos datos).
