# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T25. Plantillas: esquema y lectura (A)

Primera tarea del modelo nuevo de planes del paso 5 (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). Crea las tablas y entidades de `Plantilla > Semana > Día > EjercicioDelDía > Serie` (sección 5 de `DECISIONS.md`) y los endpoints para que el entrenador cree y lea sus plantillas. El modelo nuevo va en tablas nuevas y convive con el viejo hasta T33 (decisión 69).

### Qué hacer

1. **Al empezar, proponer al usuario y acordar** antes de escribir código: las tablas y columnas de la migración, las rutas de los endpoints y la forma de los DTO. No están en `DECISIONS.md`. Si el acuerdo agrega reglas nuevas, van como decisión nueva solo con su aprobación.
2. Migración `V9` con las tablas nuevas: plantilla (con su entrenador dueño), semana, día (número del 1 al 7 dentro de la semana, decisión 22), ejercicio del día y serie. Cada serie lleva el tipo de carga (`PORCENTAJE_RM`, `KILOS_FIJOS` o `SIN_CARGA`) y, si es en %, el ejercicio base del que toma el RM, que por defecto es el mismo ejercicio (decisión 27).
3. Entidades JPA en `model` y repositorios en `repository`.
4. Endpoints para que el entrenador cree una plantilla y lea las suyas (listado y detalle). Las plantillas son privadas de su entrenador (decisión 26); el ADMIN las lee pero no las escribe (decisiones 13 y 26); un jugador recibe 403.
5. DTO como records en `dto`, un mapper manual en `service.mapper` (decisión 39) y errores con `ProblemDetail` (decisión 40).
6. Tests: migración (Testcontainers), unitarios del service y de API (201/200, 400, 403 de otro entrenador y de un jugador, 404, 401, lectura del ADMIN). Actualizar el conteo de operaciones de `OpenApiTest`.

### Archivos

- `src/main/resources/db/migration/V9__plantillas.sql` (o el nombre que se acuerde)
- `model`, `repository`, `service` (service nuevo de plantillas), `service.mapper`, `dto` y `api` (controller nuevo): clases nuevas
- Los tests nuevos de esas clases y `config/OpenApiTest`
- `docs/PROJECT_MAP.md`: modelo, migración, paquetes, endpoints y tests

### Terminado cuando

- `V9` aplica sobre la base de los tests y Hibernate valida el esquema (`ddl-auto=validate`).
- Un entrenador crea una plantilla con semanas, días, ejercicios y series de los tres tipos de carga, y la lee completa.
- Otro entrenador y un jugador reciben 403; el ADMIN la lee.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` documenta tablas, endpoints y tests nuevos.

### Fuera de alcance

- Editar plantillas (agregar, quitar o mover partes) y borrarlas: T26.
- Asignar plantillas a jugadores y `PlanAsignado`: T27. Fechas de los días: T27 y T28.
- Cálculo de kilos según el tipo de carga: T28.
- Tocar el modelo viejo (`Entrenamiento`, `EjercicioEntrenamiento`, `BloqueCarga`, `SemanaEntrenamiento`) o sus endpoints: se borran en T33.
- Pasar plantillas de un entrenador dado de baja a otro: T38.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20 y auditoría de T21, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** `RMControllerTest`, `ProgresoControllerTest` y `DiaControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa ahora `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina pueden fallar. En la Mac de desarrollo no pasa.
