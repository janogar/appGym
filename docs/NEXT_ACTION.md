# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T7. Edición del plan (paso 3, riesgo medio)

### Qué hacer

1. Endpoints de la tabla de `PROJECT_MAP.md`, todos con acceso de "Escritura del plan" (`AccesoJugadorService.verificarEscrituraPlan`, decisión 41):
   - `PATCH /api/jugadores/{id}/dias/{dia}`: renombrar el día.
   - `POST /api/jugadores/{id}/dias/{dia}/ejercicios`: agregar un ejercicio del catálogo.
   - `DELETE /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}`: quitar un ejercicio del día.
   - `POST /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}/mover`: subir o bajar.
   - `POST /api/jugadores/{id}/semanas`: nueva semana.
2. Los services lanzan excepciones de dominio en vez de ignorar (decisión 40). Un día, ejercicio del catálogo o ejercicio del día inexistente da 404, y uno de otro jugador también da 404. Un nombre vacío o en blanco da 400, y el nombre se guarda con trim.
3. Mover en los bordes (el primero no sube, el último no baja) responde sin error y sin cambios, como hoy.
4. Requests con Bean Validation en `dto/`.

### Archivos

El service de edición del plan en `service/` (puede ser `PlanService` de T6 o uno nuevo), `api/DiaController.java` (T6) o un controller nuevo para las semanas, los requests en `dto/`, y los tests en `src/test/.../service/` y `src/test/.../api/`. Referencia de la lógica actual: `controller/EntrenamientoController.java` (`POST /dia/{dia}/editar`, `/dia/{dia}/ejercicios/agregar`, `/dia/{dia}/ejercicio/{id}/eliminar`, `/subir`, `/bajar` y `/semana/nueva`), `service/EntrenamientoService.java` (`cambiarNombreDia`, `agregarEjercicioAlDia`, `eliminarEjercicioDelDia`, `moverEjercicioArriba` y `moverEjercicioAbajo`) y `service/SemanaEntrenamientoService.java` (`iniciarNuevaSemana`). Los controllers web y las plantillas no se tocan hasta T13.

### Terminado cuando

- Los endpoints del punto 1 responden con los códigos de los puntos 2 y 3.
- Tests: bordes de mover, nombre vacío 400, nombre con trim, ejercicio del día de otro jugador 404, un JUGADOR que edita recibe 403, entrenador ajeno 403.
- `./mvnw test` en verde (131 tests al cerrar T6, más los nuevos).

Los documentos de `docs/` y el commit los resuelve `/cierre` (un solo commit, decisión 43).

### Fuera de alcance

Configurar ejercicios (T8), registrar resultados o RM (T9), la FK de `resultado_serie` (T10): quitar un ejercicio con resultados sigue dejándolos huérfanos. Tampoco entran cambiar el modelo de `Entrenamiento` ni borrar los controllers web o las plantillas.

### Nota para esta tarea

Antes de escribir, confirmar con el usuario qué devuelven los endpoints de edición: el `DiaDetalleResponse` de T6 o 204. También el formato de `mover` (por ejemplo `{"direccion": "ARRIBA" | "ABAJO"}`). `Ejercicio` hoy no tiene campo "activo", así que la decisión 21 (no agregar ejercicios desactivados) todavía no aplica.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
