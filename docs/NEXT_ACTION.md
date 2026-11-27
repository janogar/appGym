# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T38. Baja de entrenador y reasignación de jugadores (A)

Segunda tarea de "Usuarios y administración" del paso 5 (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). El ADMIN da de baja entrenadores y reasigna jugadores (sección 4). Un entrenador con jugadores activos no se puede desactivar: antes el ADMIN reasigna sus jugadores, con su historial; sus códigos pendientes se revocan, sus ejercicios quedan en el catálogo y sus plantillas quedan inactivas, y el ADMIN puede pasarlas a otro entrenador (decisión 11, única excepción a la lectura de plantillas del ADMIN, decisión 26). Un jugador cambia de entrenador solo por reasignación del ADMIN; se conserva el historial y el entrenador anterior deja de verlo (decisión 12). La baja es una desactivación (`activo=false`, `fechaDesactivacion`, sección 5) y queda en la auditoría (sección 5). La desactivación de jugadores ya existe (T37, decisión 82).

### Acordado con el usuario (2026-11-28, en el cierre de T37)

1. **Reasignar:** `POST /api/jugadores/{id}/reasignar` con `{entrenadorId}`, 200 con el jugador; solo el ADMIN (los demás, 403). Jugador inexistente o que no es jugador, 404; sin `entrenadorId` o con su entrenador actual, 400; destino inexistente o que no es entrenador, 404; destino dado de baja, 409. Un jugador desactivado también se reasigna (sigue desactivado). Planes, resultados, RM y comentarios siguen con el jugador: el nuevo entrenador los lee y escribe y el anterior recibe 403 (el acceso sale de `jugador.entrenador`; no se migran datos).
2. **Baja de entrenador:** `POST /api/entrenadores/{id}/desactivar` y `…/reactivar`, solo el ADMIN, 200 con el entrenador, idempotentes (repetir no cambia nada ni deja evento). Id inexistente o que no es de un entrenador, 404; con jugadores activos, 409. Los jugadores desactivados no impiden la baja y quedan con él (el ADMIN los lee y puede reasignarlos). Al desactivar: `fechaDesactivacion`, se revocan sus refresh tokens y sus códigos pendientes (no usados ni revocados). Al reactivar, los códigos revocados no vuelven.
3. **Plantillas inactivas, sin columna:** una plantilla está inactiva si su entrenador está dado de baja; `PlantillaResponse` suma `activa`. Si el entrenador se reactiva, sus plantillas vuelven solas.
4. **Pasar una plantilla:** `POST /api/plantillas/{id}/transferir` con `{entrenadorId}`, solo el ADMIN, 200 con la plantilla. 409 si su entrenador sigue activo o si el destino está dado de baja; 404 de plantilla o destino inexistente o de un destino que no es entrenador. Los planes ya asignados desde ella no cambian.
5. **Auditoría:** `DESACTIVACION_ENTRENADOR` y `REACTIVACION_ENTRENADOR` (actor el ADMIN, afectado el entrenador, sin detalle) y `REASIGNACION_JUGADOR` (afectado el jugador; detalle con ids y nombres de los dos entrenadores). El pase de plantillas no se audita. Una acción rechazada o repetida no deja evento.
6. **V20:** suma esos 3 tipos al `CHECK` de la auditoría (17 tipos); sin columnas nuevas.
7. **`UsuarioResponse`** suma `entrenadorId` (null en quien no es jugador).
8. **Decisión 83 (aprobada; entra a `DECISIONS.md` al cerrar T38):**
   > **83. Baja de entrenador y reasignación.** `POST /api/jugadores/{id}/reasignar` con `{entrenadorId}` (solo ADMIN, 200 con el jugador) cambia su entrenador; el historial sigue con el jugador, el nuevo lo lee y escribe y el anterior recibe 403; un jugador desactivado también se reasigna. `POST /api/entrenadores/{id}/desactivar` y `…/reactivar` (solo ADMIN, 200, idempotentes) dan de baja y reactivan; con jugadores activos, 409; los desactivados quedan con él. La baja guarda `fechaDesactivacion` y revoca sus refresh tokens y sus códigos pendientes. Una plantilla está inactiva si su entrenador está dado de baja (`PlantillaResponse.activa`); `POST /api/plantillas/{id}/transferir` con `{entrenadorId}` (solo ADMIN) la pasa a un entrenador activo si la suya está inactiva (409 si no), sin tocar los planes ya asignados. 404 de ids inexistentes o de otro rol; 400 sin `entrenadorId` o con el mismo; 409 con destino dado de baja. Auditoría (V20): `DESACTIVACION_ENTRENADOR`, `REACTIVACION_ENTRENADOR` y `REASIGNACION_JUGADOR`, este con los dos entrenadores en el detalle. `UsuarioResponse` suma `entrenadorId`. Aprobada en T38.

### Qué hacer

1. Implementar lo acordado en un service nuevo (o `DesactivacionJugadorService`), `CodigoInvitacionService`, `PlantillaService`, `UsuarioController` y `PlantillaController`.
2. Tests unitarios y de API de cada caso acordado, de migración de `V20`, de auditoría y el conteo de operaciones de `OpenApiTest`.

### Archivos

- `model/Usuario`, `model/TipoEventoAuditoria`, `dto/UsuarioResponse` y `service/mapper/UsuarioMapper` (`entrenadorId`), `dto/PlantillaResponse` y su mapper (`activa`)
- `service/DesactivacionJugadorService` o un service nuevo, `service/CodigoInvitacionService`, `service/PlantillaService`, `service/RefreshTokenService` si hace falta, `api/UsuarioController`, `api/PlantillaController`
- Repositorios que hagan falta (`UsuarioRepository`, `PlantillaRepository`, `CodigoInvitacionRepository`)
- Migración `V20__…` y su test de migración
- Tests: los del service, `api/UsuarioControllerTest`, `api/PlantillaControllerTest`, `api/CodigoInvitacionControllerTest`, `api/AuthControllerTest` (login del entrenador dado de baja), `api/AuditoriaControllerTest`, `config/OpenApiTest`
- `docs/PROJECT_MAP.md` (endpoints, migraciones y tests)

### Terminado cuando

- El ADMIN reasigna un jugador a otro entrenador: el nuevo lo lee y lo escribe con todo su historial, y el anterior recibe 403.
- Un entrenador con jugadores activos no se da de baja; sin ellos, la baja lo desactiva, revoca sus códigos pendientes y sus refresh tokens, y deja sus plantillas inactivas.
- El ADMIN pasa una plantilla de un entrenador dado de baja a otro entrenador, que la usa como propia.
- Los demás roles reciben 403 sin cambios, y lo acordado queda en la auditoría.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` y `CURRENT_STATE.md` reflejan los endpoints, la migración y la decisión nueva.

### Fuera de alcance

- El borrado programado de cuentas desactivadas hace más de un año y la retención de la auditoría: T39.
- Desactivar administradores.
- Merge a `main` (decisión 42): T40.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`. Después de borrar clases (T33) también conviene `./mvnw clean test`, para que no queden clases ni reportes viejos en `target/`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21, plantillas de T25, edición de plantillas de T26, asignación de T27, lectura y edición del plan asignado de T28, mover días de T29, resultados del plan de T30, progreso del plan de T31, comentarios por día de T32, el alta de un jugador sin plan de T33, la edición y el borrado de RM de T34, el ciclo de vida de los ejercicios de T35, la unificación de T36 y la desactivación y reactivación de jugadores de T37, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` (los de edición y borrado de T34 usan el `Clock`) en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina puede fallar. También pasa en la Mac de desarrollo cuando está en CET, entre las 00:00 y las 04:00 (visto en T37): correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`. Los tests del plan asignado toman "hoy" del `Clock` de la app y no tienen este problema.
- **V15 en el servidor (T33).** Si el servidor ya arrancó con V1–V14, V15 borra las tablas viejas con lo que tengan (decisión 48: nadie depende de esos datos).
