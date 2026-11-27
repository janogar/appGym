# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T33. Retirar el modelo viejo (M)

Novena tarea del modelo nuevo de planes (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). El modelo nuevo ya cubre plantillas (T25, T26), asignación (T27), lectura y edición del plan (T28), mover días (T29), resultados (T30), progreso (T31) y comentarios (T32). Falta borrar el modelo viejo de días, que convive con el nuevo desde T25, sin migrar datos (decisiones 48, 49 y 69).

### Qué hacer

1. **Al empezar, proponer al usuario y acordar** antes de borrar:
   - la lista exacta de lo que se borra (ver "Archivos") y lo que queda: `RegistroRM` y sus endpoints (`GET` y `POST …/rm`), el catálogo de ejercicios y `CalculadoraEntrenamiento.redondearPeso`, que usa el plan asignado;
   - la migración `V15__…` que borra las tablas viejas: `entrenamiento`, `entrenamiento_ejercicios`, `ejercicio_entrenamiento`, `ejercicio_entrenamiento_bloques`, `bloque_carga`, `bloque_repeticiones`, `bloque_repeticiones_parte2`, `bloque_segundos`, `semana_entrenamiento` y `resultado_serie` (V1 y V2), en el orden que pidan las FK;
   - qué pasa al crear un jugador (registro y `POST /api/jugadores`): hoy `UsuarioService` le crea 5 días viejos con `EntrenamientoService.crearEntrenamientosParaJugador`. Sin modelo viejo, el jugador nace sin plan hasta que su entrenador le asigne uno (T27);
   - qué hacer con los tests que hoy usan el modelo viejo para probar otra cosa: el alta de RM por resultado en `AuditoriaControllerTest` (pasarla al resultado del plan, decisión 68), el acceso del ADMIN en `AdminAccesoControllerTest` (pasarlo al plan asignado) y `EliminarEjercicioConHistorialTest` y `MigracionFkResultadoSerieTest`, que prueban tablas que desaparecen.
2. Borrar entidades, repositorios, services, mappers, DTO, controllers y endpoints del modelo viejo, `entrenamientos.csv` y su carga en `DatosIniciales`, y el constructor de `EntrenamientoService` que crea 5 días sin jugador.
3. Que nada del modelo nuevo dependa de lo borrado. `ArquitecturaTest` sigue en verde.
4. Tests:
   - borrar los que solo prueban el modelo viejo;
   - adaptar los que lo usan para probar otra cosa (punto 1);
   - de migración: después de V15, las tablas viejas no existen y las nuevas (plantillas, planes, resultados, comentarios, RM) siguen;
   - actualizar el conteo de operaciones de `OpenApiTest`.
5. `CURRENT_STATE.md`: los problemas conocidos que desaparecen en T33 (kilos del modelo viejo, RM con cualquier serie, resumen mixto del día, 5 días sin jugador) pasan a resueltos.

### Archivos

- `model/`: `Entrenamiento`, `EjercicioEntrenamiento`, `BloqueCarga`, `SemanaEntrenamiento`, `ResultadoSerie`
- `repository/`: `EntrenamientoRepository`, `SemanaEntrenamientoRepository`, `ResultadoSerieRepository`
- `service/`: `EntrenamientoService`, `SemanaEntrenamientoService`, `ResultadoSerieService`, `PlanService`, `EdicionPlanService`, `ResultadoService`, `ProgresoService`; `UsuarioService` (sin la creación de días); `service.mapper`: `DiaMapper`, `SemanaMapper`, `ResultadoMapper`, `ProgresoMapper`
- `api/`: `DiaController`, `SemanaController`, `ResultadoController`, `ProgresoController`
- `dto`: los records que solo usan esos controllers (por ejemplo `DiaResumenResponse`, `DiaDetalleResponse`, `EjercicioDelDiaResponse`, `BloqueResponse`, `SerieResponse`, `RenombrarDiaRequest`, `AgregarEjercicioRequest`, `MoverEjercicioRequest`, `SemanaResponse`, `ConfiguracionEjercicioRequest`, `ResultadoSerieRequest`, `ResultadoSerieResponse`, `ResumenDiaResponse`, `EstadisticasJugadorResponse`, `ResultadoHistorialResponse`, `HistorialEjercicioResponse`); comprobar con `grep` que nadie más los use
- `util/CalculadoraEntrenamiento.calcularPeso` si queda sin uso; `init/DatosIniciales` y `src/main/resources/entrenamientos.csv`
- Migración `V15__…` y un test de migración
- Tests: los del modelo viejo (`DiaControllerTest`, `EdicionPlanControllerTest`, `ConfiguracionEjercicioControllerTest`, `ResultadoControllerTest`, `ProgresoControllerTest`, `EdicionPlanServiceTest`, `ResultadoServiceTest`, `ProgresoServiceTest`, `DiaMapperTest`, …) y los que lo usan de paso (`AuditoriaControllerTest`, `AdminAccesoControllerTest`, `UsuarioControllerTest`, `UsuarioServiceTest`, `support/DatosDePrueba`, `support/ApiTestInfraestructuraTest`, `EliminarEjercicioConHistorialTest`, `MigracionFkResultadoSerieTest`); `config/OpenApiTest`
- `docs/PROJECT_MAP.md` (paquetes, modelo, endpoints, migraciones y tests) y `README.md` si nombra el modelo viejo

### Terminado cuando

- No quedan entidades, tablas, endpoints ni tests del modelo viejo; `grep` de `Entrenamiento`, `BloqueCarga`, `SemanaEntrenamiento` y `ResultadoSerie\b` en `src/` no encuentra nada.
- Crear un jugador ya no crea días.
- El alta de RM por resultado y el acceso del ADMIN siguen probados, sobre el plan asignado.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` y `CURRENT_STATE.md` reflejan lo borrado.

### Fuera de alcance

- Cambiar el modelo nuevo (decisiones 70 a 77), salvo lo que haga falta para que compile sin el viejo.
- Edición y borrado de RM a mano: T34.
- Ciclo de vida y unificación de ejercicios: T35 y T36.
- Merge a `main` (decisión 42): T40.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21, plantillas de T25, edición de plantillas de T26, asignación de T27, lectura y edición del plan asignado de T28, mover días de T29, resultados del plan de T30, progreso del plan de T31 y comentarios por día de T32, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** `RMControllerTest`, `ProgresoControllerTest` y `DiaControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa ahora `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina pueden fallar. En la Mac de desarrollo no pasa. `PlanAsignadoControllerTest` (T28 y T29) `ResultadoPlanControllerTest` (T30) y `ProgresoPlanControllerTest` (T31) toman "hoy" del `Clock` de la app y no tienen este problema.
