# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T9. Resultados y RM (paso 3, riesgo medio)

### Qué hacer

1. `POST /api/jugadores/{id}/dias/{dia}/resultados`, con acceso de "Escritura propia" (`AccesoJugadorService.verificarEscrituraPropia`, decisión 41). Responde 201. Una serie ya registrada en la misma semana da 409. Valores negativos dan 400 (decisión 40). Si el peso supera el RM vigente, el RM sube, como hoy.
2. `RegistroRMService` con `GET /api/jugadores/{id}/rm` (acceso de "Lectura") y `POST /api/jugadores/{id}/rm` (acceso de "Escritura propia"). El GET devuelve el RM vigente (decisión 28) y el historial por ejercicio. En el POST, un peso ≤ 0 da 400 para todo RM cargado (sección "Cambios de comportamiento que trae la API" de `CURRENT_STATE.md`), y no se acepta una fecha futura (decisión 28).
3. Un entrenador que carga resultados o RM recibe 403.
4. Requests y responses en `dto/` con Bean Validation. Mapper manual en `service.mapper` (decisión 39).

### Archivos

`service/ResultadoSerieService.java` o un service nuevo para los resultados, `service/RegistroRMService.java` (nuevo), los controllers en `api/`, requests y responses en `dto/`, y los tests en `src/test/.../service/` y `src/test/.../api/`.

Referencia de la lógica actual:
- `controller/EntrenamientoController.java`: `POST …/bloque/{bloque}/serie/{serie}/resultado`, `GET` y `POST /ejercicios/{id}/rm`, `GET /perfil` y `POST /perfil/rm`.
- `controller/JugadorController.java`: `GET /jugadores/{id}/rm`.
- `service/EntrenamientoService.java`: `guardarResultadoSerie` y `actualizarRMSiSuperaRM`.

Los controllers web y las plantillas no se tocan hasta T13.

### Terminado cuando

- Los endpoints responden según las decisiones 40 y 41:
  - `POST …/resultados`: 201, 400, 403, 404 y 409.
  - `GET …/rm`: 200, 403 y 404.
  - `POST …/rm`: 201, 400 y 403.
- Tests:
  - Unitarios: serie repetida en la misma semana da 409, negativos dan 400, el RM sube solo si el peso lo supera, peso ≤ 0 da 400, fecha futura da 400, y el RM vigente desempata por id.
  - De API: 201, 400, 403 (un entrenador que carga resultados o RM, y un jugador ajeno), 404 y 409.
- `./mvnw test` en verde (178 tests al cerrar T8, más los nuevos).

Los documentos de `docs/` y el commit los resuelve `/cierre` (un solo commit, decisión 43).

### Fuera de alcance

- La FK de `resultado_serie` (T10).
- Resumen, estadísticas e historiales (T11).
- Editar o borrar resultados (decisión 32; es del modelo nuevo).
- La decisión 29 (RM según la fecha del día, que necesita días con fecha).
- Cambiar el modelo de `ResultadoSerie` o `RegistroRM`.
- Borrar los controllers web o las plantillas.

### Nota para esta tarea

Antes de escribir, confirmá con el usuario estos puntos:
- La forma exacta del request de resultados. La web lleva ejercicio, bloque y serie en la ruta; en la API, ¿van en el cuerpo?
- Qué campos lleva: peso, repeticiones, `duracionSegundos`, `alturaSaltoCm`. Según las decisiones 31 y 45, verificá cuáles existen hoy en `ResultadoSerie`.
- Si el `GET …/rm` devuelve una lista por ejercicio o solo los vigentes más un historial aparte.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
