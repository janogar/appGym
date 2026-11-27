# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T24. Zona horaria (decisión 5) (M)

Segunda tarea del paso 5 (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). La decisión 5 pide una zona configurable (`app.zona-horaria`), pero hoy hay 10 `LocalDate.now()` con la zona del servidor. Si el servidor corre en UTC, un resultado cargado de noche en Argentina queda con la fecha del día siguiente. Va antes de que el plan asignado tenga fechas (T27 y T28).

### Qué hacer

1. Propiedad `app.zona-horaria` en `application.properties`, leída de una variable de entorno con un valor por defecto. **Al empezar, preguntar al usuario qué zona va por defecto** (por ejemplo `America/Argentina/Buenos_Aires`); no está en `DECISIONS.md`.
2. Un bean `Clock` (`Clock.system(ZoneId.of(...))`) en una clase nueva de `config/`. Si la zona no es válida, la app no arranca.
3. Reemplazar los 10 `LocalDate.now()` por `LocalDate.now(clock)`, con el `Clock` inyectado por constructor:
   - `ProgresoService` (1), `ResultadoService` (1), `RegistroRMService` (1), `EntrenamientoService` (4), `SemanaEntrenamientoService` (3).
4. Tests:
   - adaptar los unitarios que construyen esos servicios (`ResultadoServiceTest`, `RegistroRMServiceTest`, `ProgresoServiceTest`, `EdicionPlanServiceTest` si hace falta) con un `Clock` fijo;
   - un unitario donde un `Clock` fijo en `02:00Z` con la zona de Argentina dé la fecha del día anterior (por ejemplo, en el alta de RM con fecha null);
   - uno de integración (o de contexto) que confirme que el bean toma `app.zona-horaria`.

### Archivos

- `src/main/resources/application.properties`
- `src/main/java/com/entrenamiento/app_entrenamiento/config/` (clase nueva para el `Clock`)
- `src/main/java/com/entrenamiento/app_entrenamiento/service/`: `ProgresoService`, `ResultadoService`, `RegistroRMService`, `EntrenamientoService`, `SemanaEntrenamientoService`
- Los tests unitarios de esos servicios y uno nuevo para la configuración
- `README.md`: la variable nueva en la tabla de "Despliegue"
- `docs/PROJECT_MAP.md`: la propiedad en "Estructura del repo" y la clase nueva en "Paquetes"

### Terminado cuando

- No queda ningún `LocalDate.now()` sin `Clock` en `src/main/java`.
- `app.zona-horaria` cambia la fecha de "hoy" y hay un test que lo prueba con un `Clock` fijo.
- `./mvnw test` está en verde.
- README y `PROJECT_MAP.md` documentan la variable.

### Fuera de alcance

- Los `Instant.now()` (tokens, bloqueos, códigos, auditoría): ya son instantes en UTC, como pide la decisión 5.
- La tarea diaria programada (`@Scheduled`, T39) y las fechas del plan asignado (T27 y T28).
- Cambiar qué fecha usa cada cálculo (por ejemplo, el criterio mezclado del resumen del día, que desaparece en T31).
- Cualquier otro cambio en los servicios que se tocan.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20 y auditoría de T21, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
