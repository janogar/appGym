# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T8. Configuración de ejercicio (paso 3, riesgo medio)

### Qué hacer

1. `PUT /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}/configuracion`, con acceso de "Escritura del plan" (`AccesoJugadorService.verificarEscrituraPlan`, decisión 41).
2. `ConfiguracionEjercicioRequest` en `dto/` con Bean Validation, en JSON estructurado: `{observacion, bloques: [{modo, porcentaje, series: [...]}]}` con `modo` en `REPETICIONES`, `COMBINADAS` o `SEGUNDOS` (sección "Cambios de comportamiento que trae la API" de `CURRENT_STATE.md`).
3. Se mantienen las reglas actuales: máximo 5 bloques y 5 series por bloque, el % solo aplica a ejercicios de tipo `P`, un bloque sin datos se omite, y una serie combinada necesita las dos partes mayores a 0. Un valor inválido da 400 en vez de convertirse en 0 (decisión 40).
4. `configurarEjercicio` recibe un command (o el request) en lugar de los 6 arrays. Día o ejercicio del día inexistente, o de otro jugador, da 404.
5. La respuesta sigue la decisión 52: `DiaDetalleResponse` con 200.

### Archivos

`service/EdicionPlanService.java` (T7) o un service nuevo, `api/DiaController.java`, el request en `dto/`, y los tests en `src/test/.../service/` y `src/test/.../api/`. Referencia de la lógica actual: `controller/EntrenamientoController.java` (`GET` y `POST /dia/{dia}/ejercicio/{ejercicioEntrenamientoId}/configurar`) y `service/EntrenamientoService.java` (`configurarEjercicio` y `configurarEjercicioEnEntrenamiento`). Los controllers web y las plantillas no se tocan hasta T13.

### Terminado cuando

- El endpoint responde 200 con el día actualizado, 400 con datos inválidos, 403 y 404 según las decisiones 40 y 41.
- Tests: unitarios parametrizados por modo (`REPETICIONES`, `COMBINADAS`, `SEGUNDOS`), % ignorado en tipo distinto de `P`, bloque sin datos omitido, más de 5 bloques o series 400, combinada con una parte en 0 400; de API para 200, 400, 403 (JUGADOR y entrenador ajeno) y 404.
- `./mvnw test` en verde (159 tests al cerrar T7, más los nuevos).

Los documentos de `docs/` y el commit los resuelve `/cierre` (un solo commit, decisión 43).

### Fuera de alcance

Registrar resultados o RM (T9), la FK de `resultado_serie` (T10), cambiar el modelo de `BloqueCarga` o `EjercicioEntrenamiento`, y borrar los controllers web o las plantillas.

### Nota para esta tarea

Antes de escribir, confirmar con el usuario la forma exacta de `series` en cada modo (por ejemplo `{repeticiones}`, `{repeticiones, repeticionesParte2}` o `{segundos}`) y si una serie con 0 dentro de un bloque con datos se omite (como hoy) o da 400.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
