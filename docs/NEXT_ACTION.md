# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T5. Catálogo de ejercicios (paso 3, riesgo bajo)

### Qué hacer

1. `EjercicioService` (listar, obtener, crear), sacado de `EntrenamientoService` (`obtenerEjercicios`, `obtenerEjercicio`, `guardarEjercicio`), con la validación que hoy hace `EntrenamientoController.POST /ejercicios/nuevo`. Los datos inválidos lanzan `DatosInvalidosException` (decisión 40).
2. Endpoints de la tabla de `PROJECT_MAP.md`: `GET /api/ejercicios` y `GET /api/ejercicios/{id}` (autenticado) y `POST /api/ejercicios` (ENTRENADOR). La comprobación del rol ENTRENADOR va en el service, como en T4.
3. `EjercicioMapper` en `service.mapper` (decisión 39) y los DTOs de request y response. Las columnas `foto` y `video` no se exponen (decisión 46).
4. Unitarios por rama de validación y tests de API: 201, 400, 409 si el nombre ya existe (solo si hoy se rechaza; ver la nota abajo), 403 para un JUGADOR que crea y 404 para un id inexistente.

### Archivos

`service/EjercicioService.java`, `service/mapper/EjercicioMapper.java`, un controller nuevo en `api/` y `dto/` con el request y el response, y los tests en `src/test/.../service/` y `src/test/.../api/`. Referencia de la lógica actual: `controller/EntrenamientoController.java` (`/ejercicios`, `/ejercicios/nuevo`) y `service/EntrenamientoService.java`; no se tocan hasta T13.

### Terminado cuando

- Los endpoints del punto 2 responden como describe el punto 4 y la validación está en el service.
- `./mvnw test` en verde (100 tests al cerrar T4, más los nuevos).

Los documentos de `docs/` y el commit los resuelve `/cierre` (un solo commit, decisión 43).

### Fuera de alcance

Exponer `foto` y `video`, editar o borrar ejercicios, paginación, cambiar el modelo de `Ejercicio` y borrar los controllers web.

### Nota para esta tarea

Antes de escribir la validación, leer `EntrenamientoController.POST /ejercicios/nuevo` y `EntrenamientoService.guardarEjercicio` para copiar solo las reglas que existen hoy (nombre, tipo, duplicados). Si el código actual no rechaza nombres repetidos, no agregar ese 409: preguntar antes.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
