# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T4. Usuarios (paso 3, riesgo medio)

### Qué hacer

1. `UsuarioService.registrar` y `UsuarioService.crearJugador`, con la lógica de `RegistroController` y `JugadorController`: trim y minúsculas, regex de email, contraseña ≥ 8, email único sin distinguir mayúsculas. El alta y la creación de días van en una transacción.
2. El registro sigue aceptando el rol ENTRENADOR (bloqueante del paso 4, documentado con un test).
3. Endpoints de la tabla de `PROJECT_MAP.md`: `POST /api/registro` (público), `GET /api/jugadores`, `POST /api/jugadores` y `GET /api/jugadores/{id}`. Los tres últimos usan `AccesoJugadorService` (T3) cuando corresponde.
4. Unitarios por rama de validación; tests de API para 201, 400, 409, 403 de un jugador ajeno y el orden por nombre.

### Archivos

`service/UsuarioService.java`, un controller nuevo en `api/` (y `dto/` con los requests y responses), `SecurityConfig` solo para dejar pública `/api/registro`, y los tests en `src/test/.../service/` y `src/test/.../api/`. Referencia de la lógica actual: `controller/RegistroController.java` y `controller/JugadorController.java` (no se tocan hasta T13).

### Terminado cuando

- Los endpoints de punto 3 responden como describe el punto 4 y la lógica de validación está en el service.
- `./mvnw test` en verde (60 tests al cerrar T3, más los nuevos).

Los documentos de `docs/` y el commit los resuelve `/cierre` (un solo commit, decisión 43).

### Fuera de alcance

Cambiar la contraseña mínima a 10 o pedir apellido (paso 4, decisión 7), códigos de invitación, el rol ADMIN, y borrar los controllers web.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
