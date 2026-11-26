# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T13. Eliminar Thymeleaf (paso 3, riesgo medio)

### Qué hacer

1. Borrar la interfaz web: `controller/*` (`EntrenamientoController`, `JugadorController`, `RegistroController`), `src/main/resources/templates/` (incluido `fragments/`), `config/WebModelAdvice.java`, `model/Jugador.java` y la dependencia `spring-boot-starter-thymeleaf` de `pom.xml`.
2. Borrar de los services los métodos que solo usaban los controllers web (por ejemplo, lo que usa `Jugador` en `EntrenamientoService`). Antes de borrar uno, confirmar con `grep` que nada de `api/`, `service/` ni de los tests lo usa.
3. `SecurityConfig`: una sola cadena `STATELESS`, sin `formLogin` ni CSRF, que solo atiende `/api/**` y Swagger (`/v3/api-docs/**`, `/swagger-ui/**`). Cualquier otra ruta da 404 o 401, nunca un redirect a `/login`.
4. Tests: borrar `controller/HistorialEjercicioSeguridadTest` (cubierto por `api/ProgresoControllerTest` desde T11) y ajustar `support/ApiTestInfraestructuraTest`, que hoy llama a `GET /jugadores` (web). Agregar un test de que una ruta fuera de `/api/**` no redirige a `/login`.
5. Actualizar `README.md` (describe la app web) y `PROJECT_MAP.md` (paquetes, tests y la tabla de rutas web, que deja de tener sentido).

### Archivos

`controller/*`, `templates/`, `config/WebModelAdvice.java`, `config/SecurityConfig.java`, `model/Jugador.java`, `service/EntrenamientoService.java` (y otros services solo si tienen métodos que usaba únicamente la web), `pom.xml`, `test/.../controller/HistorialEjercicioSeguridadTest.java`, `test/.../support/ApiTestInfraestructuraTest.java`, un test nuevo de seguridad si hace falta, `README.md` y `docs/PROJECT_MAP.md`.

### Terminado cuando

- No queda ningún controller web, plantilla ni la dependencia de Thymeleaf; la app arranca y `/swagger-ui` y `/api/**` funcionan.
- Una ruta fuera de `/api/**` y de Swagger da 404 o 401, sin redirect a `/login`. Lo comprueba un test.
- `ArquitecturaTest` sigue en verde.
- `./mvnw test` en verde (257 al cerrar T12, menos los de `HistorialEjercicioSeguridadTest`, más los nuevos).
- `README.md` y `PROJECT_MAP.md` describen la app como API.

Los documentos de `docs/` y el commit los resuelve `/cierre` (un solo commit, decisión 43).

### Fuera de alcance

- Agregar endpoints o cambiar el comportamiento de los existentes.
- JWT, roles nuevos, invitaciones o cualquier cosa del paso 4. HTTP Basic se mantiene (decisión 38).
- Cambiar las entidades JPA o las migraciones. `Jugador` no es una entidad: es una clase que solo usaba `dia.html`.
- Construir otra interfaz: la app queda sin interfaz hasta el paso 8 (decisión 48).

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
