# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T16. Refresh token y logout (A)

Tercera tarea del paso 4 (lista en `CURRENT_STATE.md`, "Paso 4: tareas"). Agrega el refresh token guardado en la base, con rotación y revocación (decisión 8, sección 3), sobre el login de T15. Es de riesgo alto porque toca el login y la detección de reutilización.

### Qué hacer

1. **Migración V4.** `V4__refresh_token.sql`: tabla de refresh tokens con el usuario (FK), el **hash** del token (nunca el valor en claro), creación, vencimiento y revocación. Índice por hash.
2. **Entidad y repositorio.** `model/RefreshToken` y `repository/RefreshTokenRepository`. `ddl-auto=validate` tiene que aceptar el mapeo.
3. **Emisión en el login.** `POST /api/auth/login` devuelve además un `refreshToken` opaco y aleatorio, que dura 7 días (decisión 8). Se guarda solo su hash. `LoginResponse` suma el campo; lo demás no cambia.
4. **`POST /api/auth/refresh`** (público). Recibe `{refreshToken}`. Si es válido, lo revoca y devuelve un par nuevo (access token y refresh token): rotación. Si se presenta uno ya usado, revoca **todos** los refresh tokens del usuario y da 401 (decisión 8). Vencido, inexistente o de un usuario inactivo: 401 en `ProblemDetail` (sección 3).
5. **`POST /api/auth/logout`.** Recibe `{refreshToken}` y lo revoca (decisión 8). Con `debeCambiarPassword=true` el logout tiene que seguir permitido (decisión 15, aunque esa regla se aplica en T19). Si pide además el access token, se decide al empezar la tarea.
6. **Seguridad y Swagger.** `SecurityConfig` deja públicas las rutas que correspondan. Swagger documenta los dos endpoints con sus códigos; `OpenApiTest` ajusta la cantidad de operaciones y las rutas sin 401.
7. **Tests.** De API: login devuelve refresh token; refresh rota (el viejo deja de servir y el nuevo sí); reutilizar uno usado revoca todos los del usuario; vencido, inexistente o de usuario inactivo da 401; logout revoca. Unitarios del service si hay lógica que lo justifique.
8. **Documentación.** README (cómo renovar y cerrar sesión) y `PROJECT_MAP.md` (migración, endpoints, paquetes y tests).

### Archivos

- `src/main/resources/db/migration/V4__refresh_token.sql` (nuevo)
- `model/RefreshToken.java`, `repository/RefreshTokenRepository.java` (nuevos)
- `service/LoginService.java` o un service nuevo de refresh tokens en `service/`
- `api/AuthController.java`, `dto/LoginResponse.java` y los records nuevos en `dto/`
- `config/SecurityConfig.java`
- `src/test/java/.../api/AuthControllerTest.java`, `config/OpenApiTest.java` y los tests nuevos
- `README.md`, `docs/PROJECT_MAP.md`

### Terminado cuando

- El login devuelve un refresh token de 7 días y en la base solo queda su hash.
- `POST /api/auth/refresh` rota el token; reutilizar uno ya usado revoca todos los del usuario.
- Un refresh token vencido, revocado, inexistente o de un usuario inactivo da 401 en `ProblemDetail`.
- `POST /api/auth/logout` revoca el refresh token.
- `./mvnw test` en verde.

### Fuera de alcance

- Registro con códigos de invitación (T17); permisos del ADMIN (T18).
- Hacer cumplir `debeCambiarPassword` y revocar tokens en el reset de contraseña (T19); bloqueos e intentos fallidos (T20); auditoría (T21).
- Borrar los tokens al borrar una cuenta (decisión 17, paso 5).
- Mergear a `main` (decisión 42).

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
