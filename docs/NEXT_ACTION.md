# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T36. Unificar ejercicios (A)

Tercera tarea de "RM y ejercicios" del paso 5 (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). Desde T35 el catálogo se edita, se borra sin uso y el ADMIN desactiva y reactiva ejercicios (decisión 80). Falta unificar un duplicado con el ejercicio que queda (decisión 19): solo el ADMIN; RM, resultados y series del duplicado pasan al que queda y el duplicado se desactiva; la operación queda en la auditoría. Es una excepción explícita a "los resultados ya registrados no cambian" y a "copias independientes" (sección 5): solo cambia la referencia al ejercicio; peso, repeticiones y fechas no se tocan. El ADMIN no escribe planes, RM ni resultados salvo esta referencia (decisión 13).

### Qué hacer

1. **Al empezar, proponer al usuario y acordar** antes de codificar:
   - la ruta y su respuesta: por ejemplo `POST /api/ejercicios/{id}/unificar` con `{ejercicioId}` del que queda (o al revés), y qué devuelve (el ejercicio que queda, un resumen con cuántas filas cambiaron);
   - los códigos de error: unificar un ejercicio consigo mismo (400), uno inexistente (404), otro rol (403); si el que queda puede estar desactivado (409) y si el duplicado puede estar ya desactivado;
   - qué referencias cambian: `plantilla_ejercicio.ejercicio_id`, `plantilla_serie.ejercicio_base_id`, `plan_asignado_ejercicio.ejercicio_id`, `plan_asignado_serie.ejercicio_base_id`, `resultado_serie_plan.ejercicio_id` y `registrorm.ejercicio_id` (los seis lugares de "usado" de la decisión 80); si se hace con `UPDATE` masivos en los repositorios o entidad por entidad;
   - qué pasa con los RM: si un jugador tiene RM en los dos ejercicios, los dos historiales se juntan (el vigente sigue la decisión 28) o hay otra regla;
   - si el duplicado se desactiva o se borra después de unificar (decisión 19: se desactiva) y si el que queda conserva su nombre y su creador;
   - la auditoría: tipo (`UNIFICACION_EJERCICIO`), actor, afectado (como en la decisión 80, el propio actor) y detalle (ids y nombres de los dos ejercicios, y quizás cuántas filas cambiaron); la migración `V18__…` que lo suma al `CHECK`;
   - la decisión nueva con su número (81) y su texto.
2. Implementar en `EjercicioService` y `EjercicioController` (o un service aparte), con las consultas de actualización en los repositorios.
3. Tests unitarios y de API de cada caso acordado (los kilos del plan y el progreso del ejercicio que queda reflejan lo unificado), de migración de `V18`, de auditoría y el conteo de operaciones de `OpenApiTest`.

### Archivos

- `service/EjercicioService` (o un `UnificacionEjercicioService` nuevo), `api/EjercicioController`
- `repository/EjercicioRepository`, `PlantillaRepository`, `PlanAsignadoRepository`, `ResultadoSeriePlanRepository`, `RegistroRMRepository` (las actualizaciones de la referencia), o las entidades si se hace entidad por entidad
- `dto`: el request de unificar y su response si hace falta
- `model/TipoEventoAuditoria`
- Migración `V18__…` y su test de migración
- Tests: `service/EjercicioServiceTest` (o el del service nuevo), `api/EjercicioControllerTest`, `api/AuditoriaControllerTest`, `config/OpenApiTest`
- `docs/PROJECT_MAP.md` (endpoints, migraciones y tests)

### Terminado cuando

- Solo el ADMIN unifica; los demás reciben 403 sin cambios.
- Después de unificar, plantillas, planes asignados, resultados y RM del duplicado apuntan al que queda, con peso, repeticiones y fechas sin cambios, y el duplicado queda desactivado.
- La unificación queda en la auditoría; una rechazada no deja evento.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` y `CURRENT_STATE.md` reflejan el endpoint, la migración y la decisión nueva.

### Fuera de alcance

- Cambiar las reglas de edición, borrado y desactivación de ejercicios (decisión 80).
- Exponer `foto` y `video` (decisión 46).
- Desactivar jugadores y baja de entrenadores: T37 y T38.
- Merge a `main` (decisión 42): T40.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`. Después de borrar clases (T33) también conviene `./mvnw clean test`, para que no queden clases ni reportes viejos en `target/`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21, plantillas de T25, edición de plantillas de T26, asignación de T27, lectura y edición del plan asignado de T28, mover días de T29, resultados del plan de T30, progreso del plan de T31, comentarios por día de T32, el alta de un jugador sin plan de T33 y la edición y el borrado de RM de T34 y el ciclo de vida de los ejercicios de T35, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` (los de edición y borrado de T34 usan el `Clock`) en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina puede fallar. En la Mac de desarrollo no pasa. Los tests del plan asignado toman "hoy" del `Clock` de la app y no tienen este problema.
- **V15 en el servidor (T33).** Si el servidor ya arrancó con V1–V14, V15 borra las tablas viejas con lo que tengan (decisión 48: nadie depende de esos datos).
