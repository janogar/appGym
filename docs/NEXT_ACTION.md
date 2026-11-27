# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T26. Edición de plantillas (M)

Segunda tarea del modelo nuevo de planes (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). Sobre las plantillas de T25 (`Plantilla > PlantillaSemana > PlantillaDia > PlantillaEjercicio > PlantillaSerie`, V9), el entrenador agrega, quita y mueve semanas, días, ejercicios y series, y borra la plantilla entera. Las plantillas son privadas de su entrenador (decisión 26); el ADMIN las lee pero no las escribe (decisiones 13 y 26).

### Qué hacer

1. **Al empezar, proponer al usuario y acordar** antes de escribir código: las rutas (colgadas de `/api/plantillas/{id}/…`), los cuerpos y las respuestas de cada operación, y si entran también cambios sobre partes existentes (renombrar la plantilla o un día, cambiar una serie) o solo agregar, quitar y mover. Si el acuerdo agrega reglas nuevas, van como decisión nueva solo con su aprobación.
2. Agregar, quitar y mover semanas, días, ejercicios y series. Después de quitar o mover, las semanas (`numero`) y los ejercicios y series (`orden`) quedan numerados seguido, sin huecos. Los días conservan su número de 1 a 7 (decisión 22): moverlos es cambiar el número, sin repetir en la semana.
3. Borrar la plantilla con todas sus partes. No afecta planes asignados (decisión 26; `PlanAsignado` llega en T27).
4. Escribe solo su entrenador: otro entrenador, el ADMIN y un jugador reciben 403; una plantilla o parte inexistente (o de otra plantilla), 404.
5. Ojo con las restricciones `UNIQUE` de V9 sobre (`plantilla_id`, `numero`), (`semana_id`, `numero`), (`dia_id`, `orden`) y (`ejercicio_dia_id`, `orden`): al renumerar, Hibernate puede chocar con ellas en el flush. Si hace falta, una `V10` las vuelve `DEFERRABLE INITIALLY DEFERRED` (o se renumera en dos pasos); acordarlo con el usuario.
6. DTO como records en `dto`, mapper manual en `service.mapper` (decisión 39) y errores con `ProblemDetail` (decisión 40).
7. Tests: unitarios del service y de API (cada operación con su éxito, 400, 403 de otro entrenador, del ADMIN y de un jugador, 404, 401; renumeración sin huecos; borrar deja la base sin partes huérfanas). Si hay `V10`, su test de migración. Actualizar el conteo de operaciones de `OpenApiTest`.

### Archivos

- `service/PlantillaService` (o un service nuevo de edición de plantillas, a acordar), `api/PlantillaController`, `service/mapper/PlantillaMapper`
- `model/Plantilla*`, si hacen falta métodos para quitar y mover partes
- `dto`: requests nuevos de la edición
- `src/main/resources/db/migration/V10__…sql`, solo si se acuerda
- Los tests de esas clases (`PlantillaServiceTest`, `PlantillaControllerTest` o tests nuevos) y `config/OpenApiTest`
- `docs/PROJECT_MAP.md`: endpoints, migración (si hay) y tests

### Terminado cuando

- El entrenador agrega, quita y mueve semanas, días, ejercicios y series de su plantilla, y la numeración queda seguida.
- El entrenador borra su plantilla y no quedan semanas, días, ejercicios ni series huérfanos.
- Otro entrenador, el ADMIN y un jugador reciben 403 al editar o borrar.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` documenta los endpoints y tests nuevos.

### Fuera de alcance

- Asignar plantillas a jugadores y `PlanAsignado`: T27.
- Fechas de los días y cálculo de kilos según el tipo de carga: T27 y T28.
- Tocar el modelo viejo (`Entrenamiento`, `EjercicioEntrenamiento`, `BloqueCarga`, `SemanaEntrenamiento`) o sus endpoints: se borran en T33.
- Pasar plantillas de un entrenador dado de baja a otro: T38.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21 y plantillas de T25, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** `RMControllerTest`, `ProgresoControllerTest` y `DiaControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa ahora `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina pueden fallar. En la Mac de desarrollo no pasa.
