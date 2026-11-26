# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T18. ADMIN: lectura y alta de entrenadores (M)

Quinta tarea del paso 4 (lista en `CURRENT_STATE.md`, "Paso 4: tareas"). Desde T17 el registro crea solo jugadores, así que hoy no hay forma de crear un ENTRENADOR por la API. Esta tarea le da al ADMIN el alta de entrenadores y la lectura sin verificar propiedad (decisiones 13 y 56, sección 4).

### Qué hacer

1. **Lectura del ADMIN.** `AccesoJugadorService.verificarLectura` deja pasar al ADMIN sin verificar propiedad (decisión 13); un id inexistente o que no es de un JUGADOR sigue dando 404. `verificarEscrituraPlan` y `verificarEscrituraPropia` le siguen dando 403: el ADMIN no edita planes, RM ni resultados.
2. **Alta de entrenadores.** Endpoint solo ADMIN que crea un ENTRENADOR activo con nombre, apellido, email y una contraseña temporal, con `debeCambiarPassword=true` (sección 5, "Contraseñas"). Email repetido da 409; otro rol da 403. La contraseña cumple el mínimo de 10 de `UsuarioService`.
3. **Swagger.** Documentar el endpoint nuevo; `OpenApiTest` ajusta la cantidad de operaciones.
4. **Tests.** Unitarios de la matriz de `AccesoJugadorService` con el ADMIN (lee, no escribe) y del alta. De API: el ADMIN lee el plan, el RM, los resultados y el progreso de un jugador cualquiera; el ADMIN recibe 403 al editar el plan o cargar un resultado o un RM; alta de entrenador 201 con `debeCambiarPassword`, 400, 409 y 403 de ENTRENADOR y JUGADOR; el entrenador creado hace login y genera códigos.
5. **Documentación.** README (cómo el ADMIN da de alta un entrenador) y `PROJECT_MAP.md` (endpoint y tests).

### Archivos

- `service/AccesoJugadorService.java`, `service/UsuarioService.java` (o un service nuevo del ADMIN en `service/`)
- `api/UsuarioController.java` o un controller nuevo del ADMIN en `api/`
- Un record nuevo en `dto/` para el alta
- `src/test/java/.../service/AccesoJugadorServiceTest.java`, `service/UsuarioServiceTest.java`, `config/OpenApiTest.java`, tests de API afectados y los nuevos
- `README.md`, `docs/PROJECT_MAP.md`

### Terminado cuando

- El ADMIN lee los datos de cualquier jugador y recibe 403 al escribir en ellos.
- El ADMIN da de alta un ENTRENADOR con contraseña temporal y `debeCambiarPassword=true`; otro rol recibe 403.
- El entrenador creado puede hacer login y generar códigos de invitación.
- `./mvnw test` en verde.

### Fuera de alcance

- Hacer cumplir `debeCambiarPassword`, cambio y reset de contraseñas (T19); bloqueos (T20); auditoría (T21).
- Baja de entrenadores, reasignación, desactivar y reactivar (paso 5, decisión 56).
- Que el ADMIN gestione el catálogo de ejercicios o unifique (paso 5).
- Mergear a `main` (decisión 42).

### A decidir al empezar

- Ruta del alta (por ejemplo `POST /api/entrenadores` o `POST /api/admin/entrenadores`) y forma de la respuesta.
- Si la contraseña temporal la elige el ADMIN en el request o la genera el servidor y la devuelve una sola vez.
- Qué listados de lectura suma el ADMIN en esta tarea (por ejemplo, entrenadores y todos los jugadores) o si alcanza con los endpoints por id que ya existen.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, y códigos de invitación y registro de T17, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
