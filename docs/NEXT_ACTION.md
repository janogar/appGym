# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T19. Contraseñas (M)

Sexta tarea del paso 4 (lista en `CURRENT_STATE.md`, "Paso 4: tareas"). Desde T14 y T18 hay usuarios con `debeCambiarPassword=true` (el primer ADMIN y los entrenadores que da de alta el ADMIN), pero nada lo hace cumplir y no hay forma de cambiar ni de resetear una contraseña. Esta tarea suma el cambio propio, la restricción de la decisión 15 y el reset del ADMIN (decisiones 15 y 56, sección 5 "Contraseñas").

### Qué hacer

1. **Cambio de contraseña propio.** Endpoint autenticado que recibe la contraseña actual y la nueva (mínimo 10, como `UsuarioService`). Si la actual no coincide, error sin cambiar nada. Al cambiarla, `debeCambiarPassword` pasa a `false`.
2. **Hacer cumplir `debeCambiarPassword`.** Con `debeCambiarPassword=true` el usuario solo puede cambiar la contraseña y hacer logout; el resto de `/api/**` da 403 (decisión 15). El login y el refresh siguen funcionando para que pueda llegar al cambio.
3. **Reset del ADMIN.** Endpoint solo ADMIN que le asigna a un usuario una contraseña temporal (mínimo 10) con `debeCambiarPassword=true` y revoca todos sus refresh tokens (sección 5; `RefreshTokenService`). Usuario inexistente da 404; otro rol da 403. El ADMIN nunca ve contraseñas.
4. **Swagger.** Documentar los endpoints nuevos y el 403 por `debeCambiarPassword`; `OpenApiTest` ajusta la cantidad de operaciones.
5. **Tests.** Unitarios del cambio y del reset. De API: cambio 200/204 y login con la nueva; actual incorrecta y nueva corta dan error sin cambiar; con `debeCambiarPassword=true` un endpoint cualquiera da 403 y el cambio y el logout funcionan; después del cambio el acceso vuelve; reset 403 de ENTRENADOR y JUGADOR, 404, y el refresh token anterior del usuario deja de servir.
6. **Documentación.** README (cambio de contraseña, primer login del ADMIN y de un entrenador nuevo, reset) y `PROJECT_MAP.md` (endpoints y tests).

### Archivos

- `service/UsuarioService.java` o un service nuevo de contraseñas en `service/`; `service/RefreshTokenService.java` (revocar todos)
- `service/LoginService.java` y `security/JwtAUsuarioPrincipal.java` o `config/SecurityConfig.java`, según cómo se haga cumplir `debeCambiarPassword`
- Un controller en `api/` (o `AuthController`/`UsuarioController`) y records nuevos en `dto/`
- Tests unitarios y de API afectados y nuevos, `config/OpenApiTest.java`
- `README.md`, `docs/PROJECT_MAP.md`

### Terminado cuando

- Un usuario cambia su contraseña con la actual y una nueva de al menos 10, y `debeCambiarPassword` queda en `false`.
- Con `debeCambiarPassword=true`, todo `/api/**` da 403 salvo el cambio de contraseña y el logout.
- El ADMIN resetea la contraseña de un usuario con una temporal; el usuario queda con `debeCambiarPassword=true` y sin refresh tokens válidos; otro rol recibe 403.
- `./mvnw test` en verde.

### Fuera de alcance

- Bloqueos e intentos fallidos (T20); auditoría de los resets (T21).
- Recuperación de contraseña por email (sección 5: no existe).
- Desactivar, reactivar o dar de baja usuarios (paso 5, decisión 56).
- Mergear a `main` (decisión 42).

### A decidir al empezar

- Cómo se hace cumplir `debeCambiarPassword`: el principal se arma desde el token sin ir a la base (decisión 60), así que hace falta un claim en el access token, una consulta a la base por pedido o un filtro. Y qué pasa con el access token vigente al cambiar la contraseña (sigue valiendo hasta 15 minutos, como en la decisión 60, o se emite uno nuevo).
- Rutas (por ejemplo `POST /api/yo/password` y `POST /api/usuarios/{id}/reset-password`), códigos de respuesta y si la contraseña temporal del reset la elige el ADMIN (como en T18) o la genera el servidor.
- Si el cambio propio revoca los otros refresh tokens del usuario.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, y alta de entrenadores y lectura del ADMIN de T18, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
