# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T27. Asignar plantilla (`PlanAsignado`) (A)

Tercera tarea del modelo nuevo de planes (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). El entrenador asigna una de sus plantillas (T25 y T26, decisiones 70 y 71) a uno o varios de sus jugadores de una vez, con una fecha de inicio. Cada jugador recibe una **copia independiente** (`PlanAsignado`): editar o borrar la plantilla después no cambia los planes ya asignados (sección 5, "Planes"; decisión 26). Un solo plan activo por jugador (decisión 25).

### Qué hacer

1. **Al empezar, proponer al usuario y acordar** antes de escribir código:
   - la ruta y el cuerpo de la asignación (por ejemplo `POST /api/plantillas/{id}/asignaciones` con `{jugadorIds, fechaInicio}`) y su respuesta;
   - qué es un plan "activo" y qué pasa si un jugador ya tiene uno: rechazar con 409, o reemplazarlo;
   - si la asignación es todo o nada cuando un jugador falla;
   - si `fechaInicio` puede ser pasada;
   - si las tablas del plan llevan ya `fechaOriginal` y `fechaActual` por día (decisión 23, que usa T29) o eso queda para T29.

   Si el acuerdo agrega reglas nuevas, van como decisión nueva solo con su aprobación.
2. Migración `V11`: tablas del plan asignado, paralelas a las de V9: plan, semana, día, ejercicio del día y serie, con el jugador y `fecha_inicio`. Las mismas restricciones de tipo de carga y de orden; los `UNIQUE` de orden, diferidos como en V10. La referencia a la plantilla de origen, si se guarda, no puede impedir borrarla (decisión 26).
3. Entidades `PlanAsignado*`, su repositorio y la copia desde `Plantilla`: semanas, días con su número, ejercicios, series con tipo de carga, porcentaje, kilos y ejercicio base.
4. Asigna solo el entrenador dueño de la plantilla, y solo a sus jugadores (decisión 41, `AccesoJugadorService`). El ADMIN no asigna (decisión 13); un jugador, 403. Un jugador de otro entrenador da 403; una plantilla o un jugador inexistente, 404.
5. DTO como records en `dto`, mapper manual en `service.mapper` (decisión 39) y errores con `ProblemDetail` (decisión 40).
6. Tests:
   - unitarios del service y de API: la copia completa, que editar o borrar la plantilla después no cambia el plan, la asignación a varios jugadores, la regla del plan activo, 400, 403 (ADMIN, jugador, jugador ajeno, plantilla ajena), 404 y 401;
   - test de migración de V11;
   - actualizar el conteo de operaciones de `OpenApiTest`.

### Archivos

- `src/main/resources/db/migration/V11__…sql`
- `model/PlanAsignado*` (nuevos), `repository/PlanAsignadoRepository`
- `service/` (un service de asignación, a acordar), `service/mapper/` (mapper del plan), `api/` (controller, a acordar)
- `dto`: request y response de la asignación
- Los tests de esas clases, un test de migración y `config/OpenApiTest`
- `docs/PROJECT_MAP.md`: endpoints, migración, paquetes y tests

### Terminado cuando

- El entrenador asigna su plantilla a uno o varios de sus jugadores con una fecha de inicio, y cada uno recibe una copia completa e independiente.
- Editar o borrar la plantilla después no cambia los planes asignados.
- Se cumple la regla de un solo plan activo por jugador, tal como se acuerde.
- El ADMIN, un jugador y otro entrenador reciben 403; asignar a un jugador ajeno, 403.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` documenta lo nuevo.

### Fuera de alcance

- Leer y editar el plan asignado, fechas de cada día, kilos según el tipo de carga y RM según la fecha: T28.
- Mover días (jugador y entrenador): T29.
- Resultados sobre el plan nuevo: T30.
- Tocar el modelo viejo (`Entrenamiento`, `EjercicioEntrenamiento`, `BloqueCarga`, `SemanaEntrenamiento`) o sus endpoints: se borran en T33.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21 plantillas de T25 y edición de plantillas de T26, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** `RMControllerTest`, `ProgresoControllerTest` y `DiaControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa ahora `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina pueden fallar. En la Mac de desarrollo no pasa.
