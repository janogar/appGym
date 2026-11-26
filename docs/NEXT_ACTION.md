# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T23. `UNIQUE` en `usuario.email` (B)

Primera tarea del paso 5 (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). Hoy `usuario.email` es `varchar(255)` sin `NOT NULL` ni `UNIQUE` (V1): solo lo controla `existsByEmailIgnoreCase`, así que dos altas simultáneas con el mismo email quedan duplicadas y después `findByEmail` falla con 500 y ese usuario no puede loguearse.

### Qué hacer

1. `V8__email_unico.sql`: `NOT NULL` en `usuario.email` y un índice único sobre `lower(email)`, que es el mismo criterio que `existsByEmailIgnoreCase` (sin distinguir mayúsculas). La base del servidor arranca vacía (decisión 48), así que la migración no limpia duplicados ni nulos: si los hubiera, falla.
2. `Usuario.email` con `@Column(nullable = false)`. Hibernate solo valida (`ddl-auto=validate`), así que el índice no se declara en la entidad.
3. En `UsuarioService` (`registrar`, `crearJugador` y `crearEntrenador`), el alta que choca con el índice da el mismo 409 (`Conflicto`) que hoy da el email repetido, no un 500. El `save` tiene que llegar a la base dentro del método (`saveAndFlush`) para poder traducir la `DataIntegrityViolationException`.
4. Tests:
   - de integración: la base rechaza un segundo usuario con el mismo email en otras mayúsculas, y un usuario sin email;
   - unitarios en `UsuarioServiceTest`: si el repositorio lanza `DataIntegrityViolationException`, cada alta lanza `Conflicto`.

### Archivos

- `src/main/resources/db/migration/V8__email_unico.sql` (nuevo)
- `src/main/java/com/entrenamiento/app_entrenamiento/model/Usuario.java`
- `src/main/java/com/entrenamiento/app_entrenamiento/service/UsuarioService.java`
- `src/test/java/com/entrenamiento/app_entrenamiento/service/UsuarioServiceTest.java`
- Un test de integración nuevo para el índice, al estilo de `MigracionFkResultadoSerieTest`.
- `docs/PROJECT_MAP.md`: V8 en "Estructura del repo" y "Migraciones".

### Terminado cuando

- V8 aplica sobre una base vacía y `./mvnw test` está en verde.
- La base rechaza un email repetido sin distinguir mayúsculas y un email nulo.
- Las tres altas de `UsuarioService` dan 409 cuando choca el índice.
- `PROJECT_MAP.md` lista V8.

### Fuera de alcance

- La zona horaria (T24) y cualquier otra restricción de la base, como la de "serie ya registrada" (T30).
- Cambiar la normalización del email (trim y minúsculas), que ya hacen el alta, el login y `PrimerAdmin`.
- `UNIQUE` en `ejercicio.nombre` (decisión 50).
- Tocar `ApiExceptionHandler` o `PrimerAdmin`.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20 y auditoría de T21, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
