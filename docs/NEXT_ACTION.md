# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T20. Bloqueos (M)

Séptima tarea del paso 4 (lista en `CURRENT_STATE.md`, "Paso 4: tareas"). Hoy un usuario puede probar contraseñas sin límite y el ADMIN no tiene forma de bloquear a nadie. Esta tarea suma los dos tipos de bloqueo de la decisión 9 y hace que un usuario bloqueado no loguee ni renueve tokens (sección 3).

### Qué hacer

1. **Migración V6.** Columnas en `usuario` para los intentos fallidos seguidos, el vencimiento del bloqueo automático y el bloqueo manual (la forma exacta, a decidir al empezar). `Usuario` mapea las columnas nuevas.
2. **Bloqueo automático.** 5 logins fallidos seguidos bloquean al usuario 15 minutos; se levanta solo al vencer. Un login correcto pone el contador en 0. Mientras está bloqueado, el login falla aunque la contraseña sea correcta.
3. **Bloqueo manual.** Endpoints solo ADMIN para bloquear a un usuario y levantar el bloqueo (manual o automático). Al bloquear se revocan sus refresh tokens (`RefreshTokenService.revocarTodos`, de T19). Usuario inexistente da 404; otro rol da 403.
4. **Login y refresh.** Un usuario bloqueado (manual o automático vigente) no loguea ni renueva tokens (sección 3): login 401 con el mismo `detail` que cualquier fallo (decisión 60) y refresh 401.
5. **Swagger.** Documentar los endpoints nuevos; `OpenApiTest` ajusta la cantidad de operaciones.
6. **Tests.** Unitarios del contador y de los bloqueos. De API: 5 fallos bloquean y el 6.º intento con la contraseña correcta da 401; al vencer (simulando la fecha) vuelve a entrar; un login correcto reinicia el contador; bloqueo manual 200/204 y el login y el refresh dan 401; levantar el bloqueo devuelve el acceso; 403 de ENTRENADOR y JUGADOR, 404.
7. **Documentación.** README (bloqueos) y `PROJECT_MAP.md` (migración, endpoints y tests).

### Archivos

- `src/main/resources/db/migration/V6__bloqueos.sql`, `model/Usuario.java`
- `service/LoginService.java`, `service/UsuarioDetailsService.java` y `security/UsuarioPrincipal.java` (o un `AuthenticationEventPublisher`/listener en `security/`), según dónde se cuenten los fallos y se rechace al bloqueado
- `service/RefreshTokenService.java` (el refresh de un bloqueado da 401)
- Un service de bloqueos en `service/` (o en `UsuarioService`), un controller en `api/` (o `UsuarioController`) y records nuevos en `dto/` si hacen falta
- Tests unitarios y de API afectados y nuevos, `config/OpenApiTest.java`
- `README.md`, `docs/PROJECT_MAP.md`

### Terminado cuando

- 5 logins fallidos seguidos bloquean al usuario 15 minutos y el bloqueo se levanta solo al vencer; un login correcto reinicia el contador.
- El ADMIN bloquea y desbloquea usuarios; otro rol recibe 403; al bloquear se revocan los refresh tokens.
- Un usuario bloqueado no loguea ni renueva tokens (401).
- `./mvnw test` en verde.

### Fuera de alcance

- Auditoría de los logins fallidos, bloqueos y desbloqueos (T21).
- Desactivar, reactivar o dar de baja usuarios (paso 5, decisión 56): bloqueado es distinto de desactivado (decisión 9).
- Limitar intentos del registro u otros endpoints.
- Mergear a `main` (decisión 42).

### A decidir al empezar

- Forma de las columnas: por ejemplo `intentos_fallidos`, `bloqueado_hasta` (automático) y `bloqueo_manual` (boolean) o un enum de tipo de bloqueo.
- Rutas y respuestas (por ejemplo `POST /api/usuarios/{id}/bloquear` y `/desbloquear`, 204), y si el desbloqueo del ADMIN también levanta un bloqueo automático vigente.
- Qué pasa con el access token vigente de un usuario bloqueado: sigue valiendo hasta 15 minutos, como en las decisiones 60 y 64, salvo que se decida otra cosa.
- Si un login fallido de un email inexistente cuenta para algo (no hay usuario al que bloquear).

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, y cambio y reset de contraseña con el 403 de `debeCambiarPassword` de T19, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
