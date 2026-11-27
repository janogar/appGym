# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T29. Mover días (M)

Quinta tarea del modelo nuevo de planes (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). Cada día del plan asignado guarda `fechaOriginal` y `fechaActual` desde T27 (decisión 72), y hasta ahora siempre son iguales. En esta tarea, el jugador y el entrenador cambian la `fechaActual` de un día (decisiones 23 y 24). La lectura y la edición del plan (T28, decisión 73) ya devuelven las dos fechas y calculan el RM con `fechaActual`.

### Qué hacer

1. **Al empezar, proponer al usuario y acordar** antes de escribir código:
   - la ruta y el cuerpo para mover un día (por ejemplo `POST /api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/mover` con `{fecha}`) y qué responde (el plan completo, como T28);
   - si el entrenador también puede cambiar el número del día en la semana (el "mover día" que T28 dejó afuera) o solo la fecha;
   - qué significa "vale la del entrenador" (decisión 24): por ejemplo, si un día que movió el entrenador ya no lo puede mover el jugador;
   - si dos días pueden quedar en la misma `fechaActual`, si un día puede salir de su semana y si se puede volver a la `fechaOriginal`;
   - qué pasa con la `fechaActual` de un día movido cuando su semana se renumera (T28 la corre los mismos días que la `fechaOriginal`);
   - si se puede mover un día de un plan inactivo (T28 no deja editarlo: 409).

   Si el acuerdo agrega reglas nuevas, van como decisión nueva solo con su aprobación.
2. Jugador (decisión 23): mueve solo días sin resultados y nunca a una fecha pasada, ni desde un día pasado. "Hoy" sale del `Clock` de `app.zona-horaria` (T24). Todavía no hay resultados sobre el plan nuevo (T30): todos los días cuentan como "sin resultados". Dejar el chequeo en un lugar que T30 pueda completar.
3. Entrenador (decisión 24): cambia la fecha; si los dos la cambian, vale la del entrenador.
4. Acceso con `AccesoJugadorService` (decisión 41): mueve el propio jugador o su entrenador; el ADMIN recibe 403 (decisión 13), igual que otro jugador y un entrenador ajeno. Una parte de otro plan o inexistente da 404.
5. DTO como records en `dto`, errores con `ProblemDetail` (decisión 40).
6. Tests:
   - unitarios del service: el jugador mueve a hoy o a una fecha futura; a una fecha pasada o desde un día pasado, 400; la regla del entrenador; 403 y 404;
   - de API: éxito leído desde la base (`fechaOriginal` sin cambios, `fechaActual` nueva), el RM según la fecha nueva, 400, 403 (ADMIN, otro jugador, entrenador ajeno), 404 y 401;
   - actualizar el conteo de operaciones de `OpenApiTest`.

### Archivos

- `model/PlanAsignadoDia` (método para mover) y, si hace falta guardar quién movió el día, una migración `V12__…` y la entidad
- `service/` (mover días: un service nuevo o `EdicionPlanAsignadoService`, a acordar), `api/PlanAsignadoController`
- `dto`: request de mover
- Los tests de esas clases y `config/OpenApiTest`
- `docs/PROJECT_MAP.md`: endpoints, paquetes, migraciones y tests

### Terminado cuando

- El jugador mueve un día suyo sin resultados a hoy o a una fecha futura; a una fecha pasada, 400.
- El entrenador cambia la fecha de un día de su jugador y vale la suya, como se acuerde.
- `fechaOriginal` no cambia; la lectura del plan muestra la `fechaActual` nueva y usa el RM según esa fecha.
- El ADMIN, otro jugador y un entrenador ajeno reciben 403.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` documenta lo nuevo.

### Fuera de alcance

- Resultados sobre el plan nuevo: T30. Progreso: T31. Comentarios: T32.
- Tocar el modelo viejo (`Entrenamiento`, `EjercicioEntrenamiento`, `BloqueCarga`, `SemanaEntrenamiento`) o sus endpoints: se borran en T33.
- Cambiar la asignación de T27 (decisión 72) o las operaciones de edición de T28 (decisión 73), salvo lo que se acuerde sobre la fecha de los días movidos.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21, plantillas de T25, edición de plantillas de T26, asignación de T27 y lectura y edición del plan asignado de T28, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** `RMControllerTest`, `ProgresoControllerTest` y `DiaControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa ahora `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina pueden fallar. En la Mac de desarrollo no pasa. `PlanAsignadoControllerTest` (T28) toma "hoy" del `Clock` de la app y no tiene este problema.
