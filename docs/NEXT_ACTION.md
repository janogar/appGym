# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T6. Lectura del plan (paso 3, riesgo alto)

### Qué hacer

1. Endpoints de la tabla de `PROJECT_MAP.md`: `GET /api/jugadores/{id}/dias` y `GET /api/jugadores/{id}/dias/{dia}`, con acceso de "Lectura" (`AccesoJugadorService.verificarLectura`, decisión 41).
2. `DiaDetalleResponse`: ejercicios del día, bloques y series con `kilos` y `completada`, más `seriesCompletadas` y `seriesTotales`. La lista de días puede usar un response resumido.
3. `DiaMapper` en `service.mapper` (decisión 39). Los kilos se calculan con `CalculadoraEntrenamiento` y el RM vigente: fecha más reciente con desempate por id (decisión 28) y redondeo de la decisión 30. Si falta el RM de una serie en %, `kilos` es `null`. Un ejercicio de tipo distinto de `P` no lleva kilos.
4. `completada` se calcula para el jugador de la URL, también cuando consulta el entrenador (ver "Cambios de comportamiento" en `CURRENT_STATE.md`).
5. El GET no escribe. Para usuarios previos sin días se mantiene una creación idempotente (ver "Cambios de comportamiento").
6. Tests unitarios de kilos: RM faltante da `null`, desempate de RM por id, tipo distinto de `P` sin kilos y redondeo de .25 hacia arriba. Tests de API: jugador propio 200, entrenador propio 200, ajeno 403 y día inexistente 404.

### Archivos

Un service nuevo de lectura del plan en `service/`, `service/mapper/DiaMapper.java`, un controller nuevo en `api/`, los responses en `dto/`, y los tests en `src/test/.../service/` y `src/test/.../api/`. Referencia de la lógica actual: `controller/EntrenamientoController.java` (`GET /` y `GET /dia/{numero}`), `templates/dia.html` (kilos y `serieCompletadaHoy`), `service/EntrenamientoService.java` (`obtenerEntrenamientos`), `service/ResultadoSerieService.java`, `repository/RegistroRMRepository.java` y `util/CalculadoraEntrenamiento.java`. Los controllers web y las plantillas no se tocan hasta T13.

### Terminado cuando

- Los endpoints del punto 1 responden como describe el punto 6, con los kilos y `completada` calculados en el service o el mapper.
- `./mvnw test` en verde (116 tests al cerrar T5, más los nuevos).

Los documentos de `docs/` y el commit los resuelve `/cierre` (un solo commit, decisión 43).

### Fuera de alcance

Editar el plan (T7), configurar ejercicios (T8), registrar resultados o RM (T9), el resumen del día (T11), cambiar el modelo de `Entrenamiento` y borrar los controllers web o `dia.html`.

### Nota para esta tarea

Es la tarea de riesgo alto del paso 3: `dia.html` hoy usa `Jugador.obtenerRM` (último registro de una lista sin orden, buscado por nombre), y la API cambia a RM vigente (decisión 28). Antes de escribir el cálculo, leer cómo arma `dia.html` los kilos y las series completadas, y preguntar si algo del comportamiento actual no encaja con las decisiones 28 y 30.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
