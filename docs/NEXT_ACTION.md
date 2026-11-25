# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T2. Seguridad, errores, ArchUnit y `GET /api/yo` (paso 3, riesgo medio)

### Qué hacer

1. `SecurityConfig`: agregar `httpBasic`, ignorar CSRF en `/api/**`, dejar `/api/**` autenticado y devolver 401 y 403 en JSON. `formLogin` sigue por ahora (decisión 38).
2. `UsuarioAutenticado` y un principal con `id` (ajuste de `UsuarioDetailsService`).
3. Excepciones de dominio y `ApiExceptionHandler` con `ProblemDetail` (decisión 40).
4. `GET /api/yo`, `UsuarioResponse` y `UsuarioMapper` (decisión 39).
5. ArchUnit (`archunit-junit5`): `api` no depende de `repository` ni de clases `@Entity`.
6. Agregar a `support/ApiTest` el helper con HTTP Basic real.

### Archivos

`config/SecurityConfig.java`, `security/*`, `api/ApiExceptionHandler.java`, `api/YoController.java`, `service/excepcion/*`, `dto/UsuarioResponse.java`, `service/mapper/UsuarioMapper.java`, `service/UsuarioDetailsService.java`, `pom.xml`, `support/ApiTest.java`, `src/test/.../ArquitecturaTest.java` y los tests de API.

### Terminado cuando

- Tests de API: sin credenciales 401, contraseña incorrecta 401, usuario inactivo 401, `GET /api/yo` 200.
- ArchUnit en verde.
- Los tests web existentes siguen pasando (`./mvnw test` en verde).

Los documentos de `docs/` y el commit los resuelve `/cierre` (un solo commit, decisión 43).

### Fuera de alcance

`AccesoJugadorService` (T3), el registro y los usuarios (T4), cualquier otro endpoint de `/api/**`, y quitar `formLogin` (T13).

### Verificación pendiente

- `./mvnw test` pasó con 35 tests al cerrar T1, no con los 32 que se esperaban (31 + 1). El 31 de `CURRENT_STATE.md` venía de T0; al empezar T2, correr el conjunto y fijar el número real.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
