# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T39. Borrado programado y retención de la auditoría (A)

Tercera tarea de "Usuarios y administración" del paso 5 (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). Un `@Scheduled` diario, con la zona de T24, borra las cuentas desactivadas hace más de un año con sus datos, tokens y códigos; anonimiza su auditoría y borra la de más de 2 años (sección 5, decisión 17). La desactivación de jugadores (T37, decisión 82) y la baja de entrenadores (T38, decisión 83) guardan `fechaDesactivacion`; los jugadores desactivados de un entrenador dado de baja quedan con él, y `REASIGNACION_JUGADOR` lleva en el detalle ids y nombres de los dos entrenadores (`BajaEntrenadorService.detalle`: "De entrenador 2 (Ana Pérez) a entrenador 3 (Luis)").

### Acordado con el usuario (2026-11-28, con /acordar)

Se propuso sobre lo que deja T38 según su acuerdo (V20, baja de entrenador y `REASIGNACION_JUGADOR` con los nombres de los dos entrenadores en el detalle).

1. **Cuándo corre:** `@Scheduled` con cron configurable `app.borrado.cron`, por defecto todos los días a las 04:00, en la zona de `app.zona-horaria` (T24); `@EnableScheduling`. Sin endpoint para correrlo a mano. En los tests el cron queda apagado (`-`) y se prueba llamando al service con un `Clock` fijo.
2. **Qué cuentas:** `activo=false` y `fechaDesactivacion` anterior a ahora menos 1 año (instante, con el `Clock`). Una cuenta desactivada sin `fechaDesactivacion` (anterior a V19) no se borra. Los ADMIN no se borran (no se desactivan). La reactivación sigue valiendo hasta que el borrado corra: no hay 409 nuevo.
3. **Entrenador con jugadores asignados** (los desactivados que T38 deja con él): no se borra en esa corrida; se borra en una posterior, cuando ya no le quede ninguno (borrados o reasignados).
4. **Qué se borra**, en una transacción por cuenta (una que falla no frena a las demás) y con borrados explícitos en el service, sin `ON DELETE CASCADE` nuevos:
   - Jugador: planes asignados con semanas, días, ejercicios y series (los comentarios caen por cascada), resultados, RM, refresh tokens y el código de invitación que usó.
   - Entrenador: plantillas (los planes que salieron de ellas quedan con `plantilla_id` null), todos sus códigos (usados o no) y refresh tokens. Sus ejercicios quedan en el catálogo (`creado_por_id` pasa a null, V17).
5. **Anonimizar la auditoría:** V21 vuelve nullable `afectado_id`; al borrar la cuenta, sus eventos quedan con `actor_id` y `afectado_id` null, y conservan tipo, fecha y detalle. `EventoAuditoriaResponse.afectadoId` pasa a `Integer`. Los `REASIGNACION_JUGADOR` que nombran al entrenador borrado se reescriben sin nombres, solo con los ids, según el formato de detalle que deje T38.
6. **Retención:** la misma corrida borra los eventos con `fecha` anterior a ahora menos 2 años.
7. **Auditoría del borrado:** un evento `BORRADO_CUENTA` por cuenta: actor null (el sistema), afectado null (ya anonimizado) y el rol en el detalle. La purga de eventos viejos no se audita.
8. **V21:** `afectado_id` nullable y `BORRADO_CUENTA` en el `CHECK` (18 tipos).
9. **Terminado cuando:** con un `Clock` fijo, un jugador y un entrenador desactivados hace más de un año se borran con todo lo del punto 4; uno de menos de un año, uno sin `fechaDesactivacion` y un entrenador con jugadores no se tocan; sus eventos quedan anonimizados y la reasignación sin nombres; los eventos de más de 2 años se borran. Tests unitarios y de integración del service, de migración de V21 y de la configuración del cron; `./mvnw test` en verde.
10. **Decisión 84 (aprobada; entra a `DECISIONS.md` al cerrar T39):**
    > **84. Borrado programado y retención de la auditoría.** Una tarea `@Scheduled` diaria (`app.borrado.cron`, por defecto a las 04:00 en `app.zona-horaria`; sin endpoint) borra las cuentas con `activo=false` y `fechaDesactivacion` de hace más de 1 año según el `Clock` (sin fecha, no se borran), una transacción por cuenta. Del jugador borra planes asignados, resultados, RM, refresh tokens y el código que usó; del entrenador, plantillas, códigos y refresh tokens, y sus ejercicios quedan en el catálogo. Un entrenador con jugadores asignados no se borra hasta que no le quede ninguno. Sus eventos de auditoría quedan con actor y afectado en null (V21 vuelve nullable `afectado_id`) y los `REASIGNACION_JUGADOR` que lo nombran pierden los nombres. Cada borrado deja `BORRADO_CUENTA` (sistema, con el rol en el detalle). La misma corrida borra los eventos de más de 2 años. Aprobada en T39.

### Qué hacer

1. Implementar lo acordado en un service nuevo de borrado programado, con la tarea `@Scheduled` y su configuración.
2. Tests unitarios y de integración del service, de migración de `V21`, de la configuración del cron y de la auditoría anonimizada.

### Archivos

- Un service nuevo de borrado (y la clase con `@Scheduled`/`@EnableScheduling`, en `config` o junto al service), `src/main/resources/application.properties` (`app.borrado.cron`) y `src/test/resources/config/application.properties` (cron apagado)
- `model/EventoAuditoria` y `model/TipoEventoAuditoria` (`BORRADO_CUENTA`), `dto/EventoAuditoriaResponse` (`afectadoId` como `Integer`) y `service/mapper/AuditoriaMapper`
- Repositorios que hagan falta (`UsuarioRepository`, `PlanAsignadoRepository`, `ResultadoSeriePlanRepository`, `RegistroRMRepository`, `RefreshTokenRepository`, `CodigoInvitacionRepository`, `PlantillaRepository`, `EjercicioRepository`, `EventoAuditoriaRepository`)
- Migración `V21__…` y su test de migración
- Tests: los del service, `api/AuditoriaControllerTest` si cambia la respuesta, `service/AuditoriaServiceTest`
- `docs/PROJECT_MAP.md` (migraciones, configuración y tests)

### Terminado cuando

- Con un `Clock` fijo, un jugador y un entrenador desactivados hace más de un año se borran con todo lo del punto 4 del acuerdo.
- Uno desactivado hace menos de un año, uno sin `fechaDesactivacion` y un entrenador con jugadores asignados no se tocan.
- Los eventos de las cuentas borradas quedan anonimizados, la reasignación sin nombres, cada borrado deja `BORRADO_CUENTA` y los eventos de más de 2 años se borran.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` y `CURRENT_STATE.md` reflejan la migración, la configuración y la decisión nueva.

### Fuera de alcance

- Un endpoint para correr el borrado a mano.
- Desactivar o borrar administradores.
- Merge a `main` (decisión 42): T40.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`. Después de borrar clases (T33) también conviene `./mvnw clean test`, para que no queden clases ni reportes viejos en `target/`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21, plantillas de T25, edición de plantillas de T26, asignación de T27, lectura y edición del plan asignado de T28, mover días de T29, resultados del plan de T30, progreso del plan de T31, comentarios por día de T32, el alta de un jugador sin plan de T33, la edición y el borrado de RM de T34, el ciclo de vida de los ejercicios de T35, la unificación de T36, la desactivación y reactivación de jugadores de T37 y la baja de entrenador, la reasignación y el pase de plantillas de T38, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` (los de edición y borrado de T34 usan el `Clock`) en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina puede fallar. También pasa en la Mac de desarrollo cuando está en CET, entre las 00:00 y las 04:00 (visto en T37): correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`. Los tests del plan asignado toman "hoy" del `Clock` de la app y no tienen este problema.
- **V15 en el servidor (T33).** Si el servidor ya arrancó con V1–V14, V15 borra las tablas viejas con lo que tengan (decisión 48: nadie depende de esos datos).
