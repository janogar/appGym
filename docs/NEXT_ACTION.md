# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T30. Resultados sobre el plan nuevo (A)

Sexta tarea del modelo nuevo de planes (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). El plan asignado ya se lee, se edita (T28, decisión 73) y sus días se mueven (T29, decisión 74). Los resultados todavía se guardan sobre el modelo viejo (`ResultadoSerie` con `EjercicioEntrenamiento` y `SemanaEntrenamiento`, endpoint de la decisión 54). En esta tarea, el jugador registra el resultado de cada serie del plan asignado.

### Qué hacer

1. **Al empezar, proponer al usuario y acordar** antes de escribir código:
   - la tabla nueva (por ejemplo `resultado_serie_plan`, con FK a `plan_asignado_serie`) o reusar `resultado_serie`. Campos: peso, repeticiones, `repeticionesParte2`, `duracionSegundos` (31), `alturaSaltoCm` (45) y fecha;
   - las rutas (por ejemplo `POST`, `PUT` y `DELETE` bajo `/api/jugadores/{jugadorId}/planes/{planId}/series/{serieId}/resultado`) y qué responden: el resultado con `rmActualizado` (como la decisión 54) o el plan completo con cada serie marcada como hecha (33);
   - qué fecha se usa para "día futuro" y para los 7 días de edición (32): la `fechaActual` del día (decisión 74) o la fecha de carga;
   - si se pueden cargar resultados en un plan inactivo;
   - qué hace el borrado de un resultado que subió el RM (decisión 68): si el RM se queda o se borra.

   Si el acuerdo agrega reglas nuevas, van como decisión nueva solo con su aprobación.
2. Registrar (escritura propia, decisión 41): solo el propio jugador; su entrenador, el ADMIN (decisión 13) y otro jugador reciben 403. El entrenador no edita resultados (32). Nada en días futuros (32); "hoy" sale del `Clock` (T24).
3. "Serie ya registrada" como restricción en la base (`UNIQUE`, problema conocido del paso 5): un segundo resultado de la misma serie da 409.
4. Editar y borrar: el jugador, hasta 7 días después (32).
5. RM automático (decisión 68): sube solo si la serie es de 1 repetición y el peso supera el RM vigente; queda como `ALTA_RM` en la auditoría (decisión 66). Las series de más repeticiones no tocan el RM.
6. Completar el chequeo de "sin resultados" de `MovimientoDiaService.tieneResultados` (T29): un día con resultados no lo mueve el jugador (400).
7. La lectura del plan (T28) marca cada serie como hecha (33), si así se acuerda en el punto 1.
8. DTO como records en `dto`, errores con `ProblemDetail` (decisión 40).
9. Tests:
   - de migración: el `UNIQUE` de la serie y la FK;
   - unitarios del service: alta, día futuro (400), serie repetida (409), edición y borrado dentro y fuera de los 7 días, RM que sube solo con 1 repetición y su auditoría, 403 y 404;
   - de API: éxito leído desde la base, 400, 403 (entrenador, ADMIN, otro jugador), 404, 409 y 401; un día con resultados que el jugador ya no puede mover;
   - actualizar el conteo de operaciones de `OpenApiTest`.

### Archivos

- Migración `V13__…`, entidad y repositorio del resultado sobre el plan nuevo
- `service/` (un service nuevo de resultados del plan), `service/MovimientoDiaService` (chequeo de resultados), `api/` (`PlanAsignadoController` o un controller nuevo, a acordar)
- `dto`: request y response del resultado; `PlanAsignadoResponse` y `PlanAsignadoMapper` si la serie lleva "hecha"
- `AuditoriaService` (solo para usarlo; no cambiarlo)
- Los tests de esas clases, `config/OpenApiTest` y un test de migración
- `docs/PROJECT_MAP.md`: endpoints, paquetes, migraciones y tests

### Terminado cuando

- El jugador registra el resultado de una serie de un día de hoy o pasado; de un día futuro, 400; la misma serie dos veces, 409 (también por la restricción en la base).
- El jugador edita y borra un resultado dentro de los 7 días; después, el error que se acuerde.
- El RM sube solo con una serie de 1 repetición que supera el vigente y queda en la auditoría.
- El entrenador, el ADMIN y otro jugador reciben 403 al escribir resultados.
- Un día con resultados ya no lo mueve el jugador (T29).
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` documenta lo nuevo.

### Fuera de alcance

- Progreso sobre el modelo nuevo (volumen, cumplimiento, peso máximo): T31. Comentarios: T32.
- Tocar el modelo viejo (`ResultadoSerie`, `ResultadoService`, `Entrenamiento`, `EjercicioEntrenamiento`, `BloqueCarga`, `SemanaEntrenamiento`) o sus endpoints: se borran en T33. El problema conocido "el RM sube con cualquier serie" del modelo viejo desaparece con T33.
- Edición y borrado de RM a mano: T34.
- Cambiar la asignación (72), la edición (73) o el movimiento de días (74), salvo el chequeo de resultados del punto 6.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21, plantillas de T25, edición de plantillas de T26, asignación de T27, lectura y edición del plan asignado de T28 y mover días de T29, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** `RMControllerTest`, `ProgresoControllerTest` y `DiaControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa ahora `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina pueden fallar. En la Mac de desarrollo no pasa. `PlanAsignadoControllerTest` (T28 y T29) toma "hoy" del `Clock` de la app y no tiene este problema.
