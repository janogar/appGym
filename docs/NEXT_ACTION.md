# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T31. Progreso sobre el modelo nuevo (M)

Séptima tarea del modelo nuevo de planes (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). Desde T30, el jugador registra el resultado de cada serie del plan asignado (`resultado_serie_plan`, decisión 75) y la lectura del plan marca cada serie como hecha (33). El progreso todavía sale del modelo viejo (`ProgresoService`, decisión 55), con el resumen del día que mezcla semana activa y fecha de hoy (problema conocido). En esta tarea, el progreso se calcula sobre el plan asignado y sus resultados.

### Qué hacer

1. **Al empezar, proponer al usuario y acordar** antes de escribir código:
   - las rutas y qué devuelven: volumen por semana ISO, cumplimiento y peso máximo por ejercicio (por ejemplo, bajo `/api/jugadores/{jugadorId}/progreso` o bajo `/planes/{planId}`), y si el historial de un ejercicio sale de `resultado_serie_plan`;
   - qué fecha cuenta para la semana ISO del volumen: la `fecha` del resultado (la `fechaActual` del día, decisión 75) o `registradoEn`;
   - el cumplimiento: series hechas sobre planificadas (33, 34) de qué alcance (un plan, una semana del plan, los días hasta hoy) y si cuentan los resultados que quedaron sin serie (`serie_id` en NULL);
   - qué pasa con los endpoints de progreso viejos (`…/dias/{dia}/resumen`, `…/estadisticas`, `…/resultados`, `…/ejercicios/{ejercicioId}/historial`): se reemplazan en esta tarea o quedan hasta T33.

   Si el acuerdo agrega reglas nuevas, van como decisión nueva solo con su aprobación.
2. Volumen (34): peso × repeticiones por semana ISO (lunes a domingo); las series `SIN_CARGA` no suman volumen, pero sí cumplimiento.
3. Cumplimiento (33, 34): porcentaje de series hechas sobre planificadas.
4. Peso máximo por ejercicio (35): sale de los resultados, no de `RegistroRM`.
5. Lectura (41, 13): el jugador, su entrenador y el ADMIN; otro jugador y un entrenador ajeno, 403. "Hoy" sale del `Clock` (T24).
6. DTO como records en `dto`, mapper manual (39), errores con `ProblemDetail` (40).
7. Tests:
   - unitarios del service o del mapper: volumen por semana ISO (con un resultado en domingo y otro en lunes), `SIN_CARGA` que no suma volumen pero sí cumplimiento, cumplimiento con series hechas y pendientes, peso máximo por ejercicio, 403 y 404;
   - de API: éxito con datos cargados en la base, 403 (otro jugador, entrenador ajeno), 404 y 401;
   - actualizar el conteo de operaciones de `OpenApiTest`.

### Archivos

- `service/` (un service nuevo de progreso del plan, o `ProgresoService` si se acuerda reemplazarlo), `service.mapper` (mapper del progreso), `api/` (controller a acordar)
- `repository/ResultadoSeriePlanRepository` (consultas de progreso)
- `dto`: los response del progreso
- Los tests de esas clases y `config/OpenApiTest`
- `docs/PROJECT_MAP.md`: endpoints, paquetes y tests

### Terminado cuando

- El volumen se calcula por semana ISO con los resultados del plan asignado, sin las series `SIN_CARGA`.
- El cumplimiento cuenta las series hechas sobre las planificadas, con las `SIN_CARGA` incluidas.
- El peso máximo por ejercicio sale de los resultados.
- Leen el jugador, su entrenador y el ADMIN; otro jugador y un entrenador ajeno reciben 403.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` documenta lo nuevo.

### Fuera de alcance

- Comentarios por día: T32.
- Borrar el modelo viejo (`ResultadoSerie`, `ResultadoService`, `Entrenamiento`, `EjercicioEntrenamiento`, `BloqueCarga`, `SemanaEntrenamiento`) y sus endpoints: T33. Solo se tocan los endpoints de progreso viejos si así se acuerda en el punto 1.
- Edición y borrado de RM a mano: T34.
- Cambiar el registro de resultados (75), la asignación (72), la edición (73) o el movimiento de días (74).

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21, plantillas de T25, edición de plantillas de T26, asignación de T27, lectura y edición del plan asignado de T28, mover días de T29 y resultados del plan de T30, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** `RMControllerTest`, `ProgresoControllerTest` y `DiaControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa ahora `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina pueden fallar. En la Mac de desarrollo no pasa. `PlanAsignadoControllerTest` (T28 y T29) y `ResultadoPlanControllerTest` (T30) toman "hoy" del `Clock` de la app y no tienen este problema.
