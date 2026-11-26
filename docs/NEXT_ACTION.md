# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T11. Progreso (paso 3, riesgo bajo)

### Qué hacer

1. `ProgresoService` con cuatro lecturas, cada una con su record de response:
   - resumen del día (series completadas y pendientes, volumen, peso máximo);
   - estadísticas del jugador;
   - historial general de resultados;
   - historial por ejercicio.
2. Endpoints, todos con acceso "Lectura" (decisión 41):
   - `GET /api/jugadores/{id}/dias/{dia}/resumen`
   - `GET /api/jugadores/{id}/resultados`
   - `GET /api/jugadores/{id}/estadisticas`
   - `GET /api/jugadores/{id}/ejercicios/{ejercicioId}/historial`
3. Pasar a tests de API los escenarios de `controller/HistorialEjercicioSeguridadTest`: el entrenador ve solo a sus jugadores, no ve los de otro entrenador, y el jugador ve solo lo suyo.

### Archivos

`service/ProgresoService.java`, un controller nuevo en `api/` y sus records en `dto/` (nuevos), y sus tests en `service/` y `api/`.

Referencia: `controller/EntrenamientoController` (`GET /dia/{dia}/resumen`, `GET /historial`, `GET /ejercicios/{id}/historial`), `controller/JugadorController` (`GET /jugadores/{id}/estadisticas`), `service/ResultadoSerieService` (volumen, peso máximo, conteos) y `controller/HistorialEjercicioSeguridadTest`.

### Terminado cuando

- Los 4 endpoints responden 200 al jugador y a su entrenador, 403 a un entrenador ajeno y a otro jugador, y 404 a un jugador o ejercicio inexistente.
- Tests:
  - Unitarios: 0 series da 0 %, las pendientes no bajan de 0, el volumen incluye la parte 2.
  - De API: los escenarios de `HistorialEjercicioSeguridadTest`.
  - Un resultado cuyo ejercicio del día se quitó (referencia en NULL, T10) aparece en el historial con su ejercicio, peso y repeticiones.
- `./mvnw test` en verde (230 tests al cerrar T10, más los nuevos).

Los documentos de `docs/` y el commit los resuelve `/cierre` (un solo commit, decisión 43).

### Fuera de alcance

- Cambiar el criterio mixto del resumen del día (semana activa para las series, fecha de hoy para volumen y peso máximo): se conserva (problema conocido).
- Borrar `HistorialEjercicioSeguridadTest` o tocar los controllers web y las plantillas (T13).
- Cambiar las entidades o las migraciones.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- Desde T10, `resultado_serie.ejercicio_entrenamiento_id` puede ser NULL (ejercicio del día quitado). `ResultadoMapper.aResponse` (T9) lee `getEjercicioEntrenamiento().getId()`: si T11 lo reusa para el historial, tiene que admitir NULL.
