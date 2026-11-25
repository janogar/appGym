# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T3. `AccesoJugadorService` (propiedad) (paso 3, riesgo medio)

### Qué hacer

1. `AccesoJugadorService` con `verificarLectura`, `verificarEscrituraPlan` y `verificarEscrituraPropia`. Cada uno recibe `UsuarioAutenticado` y `jugadorId` (decisión 41).
   - Lectura: el propio jugador o su entrenador.
   - Escritura del plan: su entrenador.
   - Escritura propia (resultados y RM): el propio jugador.
2. Un id ajeno lanza `AccesoDenegadoException` (403, decisión 40). Un id inexistente lanza `RecursoNoEncontradoException` (404).
3. Unitarios con Mockito para la matriz completa: jugador propio y ajeno, entrenador propio y ajeno, id inexistente.

### Archivos

`service/AccesoJugadorService.java` y `src/test/.../service/AccesoJugadorServiceTest.java`. Usa `security/UsuarioAutenticado`, `repository/UsuarioRepository` y las excepciones de `service/excepcion/` (creadas en T2).

### Terminado cuando

- Los tres métodos cubren la matriz de la decisión 41 y los unitarios pasan.
- `./mvnw test` en verde (41 tests al cerrar T2, más los nuevos).

Los documentos de `docs/` y el commit los resuelve `/cierre` (un solo commit, decisión 43).

### Fuera de alcance

Usar el service desde endpoints (llega en T4 y siguientes), la excepción del ADMIN (paso 4, punto 13), cualquier endpoint nuevo y cambios en `SecurityConfig`.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
