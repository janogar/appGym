# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T10. FK de `resultado_serie` (paso 3, riesgo medio)

### Qué hacer

1. Migración `V2__fk_resultado_serie_ejercicio_entrenamiento.sql`:
   - pone en NULL las referencias a `ejercicio_entrenamiento` que ya no existen (huérfanas);
   - crea la FK `resultado_serie.ejercicio_entrenamiento_id` → `ejercicio_entrenamiento.id` con `ON DELETE SET NULL`;
   - crea un índice sobre `resultado_serie.ejercicio_entrenamiento_id`.
2. Ampliar `EliminarEjercicioConHistorialTest`: al quitar un ejercicio del día, la referencia de sus resultados queda en NULL y el historial se sigue leyendo bien.
3. Un test de que un `ejercicio_entrenamiento_id` inexistente se rechaza al guardar un resultado.
4. El rol ADMIN pasa a V3 (solo cambia el número en los documentos; la migración V3 es del paso 4).

### Archivos

`src/main/resources/db/migration/V2__fk_resultado_serie_ejercicio_entrenamiento.sql` (nuevo) y `src/test/java/.../EliminarEjercicioConHistorialTest.java`. Si el test del id inexistente no encaja ahí, va en un test nuevo junto a él.

Referencia: `src/main/resources/db/migration/V1__esquema_inicial.sql` (tabla `resultado_serie` y nombres de columnas), `model/ResultadoSerie.java` y `service/EdicionPlanService.quitarEjercicio` (hoy deja resultados huérfanos).

### Terminado cuando

- Flyway aplica V2 sobre una base vacía y sobre una con resultados huérfanos (decisión 2: no se migran datos de SQLite).
- Hibernate sigue validando el esquema (`ddl-auto=validate`) sin cambios en las entidades.
- Tests:
  - Quitar un ejercicio del día deja en NULL `ejercicio_entrenamiento_id` de sus resultados, que se siguen leyendo con su ejercicio, peso y repeticiones.
  - Un id inexistente de `ejercicio_entrenamiento` se rechaza por la FK.
- `./mvnw test` en verde (228 tests al cerrar T9, más los nuevos).

Los documentos de `docs/` y el commit los resuelve `/cierre` (un solo commit, decisión 43).

### Fuera de alcance

- La migración V3 y el rol ADMIN (paso 4).
- Cambiar las entidades `ResultadoSerie` o `EjercicioEntrenamiento`.
- Resumen, estadísticas e historiales (T11).
- Tocar los controllers web o las plantillas (T13).

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- `ResultadoMapper.aResponse` (T9) lee `getEjercicioEntrenamiento().getId()`: solo se usa con el resultado recién creado, que siempre tiene referencia. Si T11 lo reusa para el historial, tiene que admitir NULL.
