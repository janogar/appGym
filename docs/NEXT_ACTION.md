# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T12. Revisión de cobertura (paso 3, riesgo bajo)

### Qué hacer

1. Recorrer cada ruta de los controllers web (`controller/EntrenamientoController`, `controller/JugadorController`, `controller/RegistroController`) contra la tabla "Endpoints de la API" de `PROJECT_MAP.md` y confirmar que cada una tiene su endpoint en `/api/**`. Las que no lo necesitan (login, pantallas que solo muestran un formulario, como `GET /ejercicios/nuevo` o `GET /dia/{dia}/editar`) se listan como "sin equivalente" con el motivo.
2. Revisar Swagger (`/swagger-ui`, `/v3/api-docs`): cada endpoint de `/api/**` con una descripción corta y los códigos de respuesta que realmente devuelve (200, 201, 204, 400, 401, 403, 404, 409 según el caso), y los ejemplos que hagan falta en los requests.

### Archivos

Los controllers de `api/` (anotaciones de springdoc), `config/OpenApiConfig.java` si hace falta, `test/.../config/OpenApiTest.java` si se agrega una comprobación, y `docs/PROJECT_MAP.md` (la lista de rutas sin equivalente).

### Terminado cuando

- Cada ruta web tiene su endpoint en la tabla de `PROJECT_MAP.md` o figura como "sin equivalente" con el motivo.
- Cada endpoint de `/api/**` aparece en `/v3/api-docs` con descripción y sus códigos de respuesta.
- `./mvnw test` en verde (255 tests al cerrar T11, más los nuevos si los hay).

Los documentos de `docs/` y el commit los resuelve `/cierre` (un solo commit, decisión 43).

### Fuera de alcance

- Agregar endpoints o cambiar el comportamiento de los existentes. Si falta un endpoint, se anota y se decide con el usuario antes de hacer nada.
- Borrar los controllers web, las plantillas o `HistorialEjercicioSeguridadTest` (T13).
- Cambiar las entidades o las migraciones.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
