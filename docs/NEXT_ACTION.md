# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T17. Códigos de invitación y registro (A)

Cuarta tarea del paso 4 (lista en `CURRENT_STATE.md`, "Paso 4: tareas"). El registro deja de ser libre: hace falta un código de invitación de un entrenador y siempre crea un JUGADOR (decisiones 7 y 16). Resuelve los dos bloqueantes del registro ("Problemas conocidos" de `CURRENT_STATE.md`). Es de riesgo alto porque cambia el alta de usuarios y cierra el registro como ENTRENADOR.

### Qué hacer

1. **Migración V5.** `V5__codigo_invitacion.sql`: tabla `codigo_invitacion` con el código, el entrenador que lo creó (FK), creación, vencimiento, uso (quién y cuándo) y revocación; el código es único. Columna `apellido` en `usuario`.
2. **Entidad y repositorio.** `model/CodigoInvitacion` y `repository/CodigoInvitacionRepository`; `Usuario` suma `apellido`. `ddl-auto=validate` tiene que aceptar el mapeo.
3. **Códigos del entrenador.** Endpoints para que un ENTRENADOR genere, liste y revoque sus códigos. Un solo uso y vencen a los 7 días (decisión 16). Otro rol da 403; revocar uno ajeno o inexistente da 404. Las rutas exactas y la forma de las respuestas se deciden al empezar la tarea.
4. **Registro.** `POST /api/registro` recibe nombre, apellido, email, contraseña (mínimo 10) y código (decisión 7). Crea siempre un JUGADOR asignado al entrenador del código, con sus 5 días como hoy, y marca el código como usado en la misma transacción. El rol sale del request. Código inexistente, vencido, usado o revocado: error con `ProblemDetail` (el código HTTP se decide al empezar). La decisión 59 deja de aplicar porque ya no hay rol en el request.
5. **Swagger.** Documentar los endpoints nuevos y el registro nuevo; `OpenApiTest` ajusta la cantidad de operaciones.
6. **Tests.** Unitarios de `UsuarioService.registrar` y del service de códigos. De API: generar, listar y revocar (con 403 de otro rol y 404 de uno ajeno); registro correcto crea un JUGADOR del entrenador del código y el código queda usado; reusar un código, uno vencido o uno revocado falla; contraseña de 9 caracteres da 400; sin apellido da 400; un `rol` en el request no cambia nada.
7. **Documentación.** README (cómo registrarse con código) y `PROJECT_MAP.md` (migración, endpoints, paquetes y tests). Quitar los dos bloqueantes del registro de `CURRENT_STATE.md` al cerrar.

### Archivos

- `src/main/resources/db/migration/V5__codigo_invitacion.sql` (nuevo)
- `model/CodigoInvitacion.java`, `repository/CodigoInvitacionRepository.java` (nuevos); `model/Usuario.java`
- `service/UsuarioService.java` y un service nuevo de códigos en `service/`; `service/mapper/UsuarioMapper.java` si la respuesta suma `apellido`
- `api/UsuarioController.java` y un controller nuevo de códigos en `api/`
- `dto/RegistroRequest.java` y los records nuevos en `dto/`
- `src/test/java/.../api/UsuarioControllerTest.java`, `service/UsuarioServiceTest.java`, `config/OpenApiTest.java` y los tests nuevos
- `README.md`, `docs/PROJECT_MAP.md`

### Terminado cuando

- Un ENTRENADOR genera, lista y revoca sus códigos; otro rol recibe 403.
- `POST /api/registro` con un código válido crea un JUGADOR del entrenador del código, con apellido y contraseña de al menos 10 caracteres, y el código queda usado.
- Un código usado, vencido, revocado o inexistente no registra a nadie.
- Ya no se puede crear un ENTRENADOR ni un ADMIN por el registro.
- `./mvnw test` en verde.

### Fuera de alcance

- Alta de entrenadores por el ADMIN y lectura del ADMIN (T18).
- Cambio y reset de contraseña, y hacer cumplir `debeCambiarPassword` (T19); bloqueos (T20); auditoría (T21).
- Borrar los códigos al borrar una cuenta (decisión 17, paso 5); revocar los códigos pendientes en la baja de un entrenador (decisión 11, paso 5).
- Mergear a `main` (decisión 42).

### A decidir al empezar

- Si el mínimo de 10 caracteres también se aplica a `POST /api/jugadores` (alta de un jugador por su entrenador). Hoy ambos usan `PASSWORD_MINIMA = 8` en `UsuarioService`.
- Formato del código (largo y alfabeto) y si se guarda en claro o con hash.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16 desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
