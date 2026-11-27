# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T28. Lectura y edición del plan asignado (A)

Cuarta tarea del modelo nuevo de planes (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). El jugador, su entrenador y el ADMIN leen el plan asignado (T27, decisión 72) con la fecha de cada día y los kilos de cada serie; el entrenador edita su contenido (decisión 24). La edición del plan no toca la plantilla de origen ni al revés (decisión 26).

### Qué hacer

1. **Al empezar, proponer al usuario y acordar** antes de escribir código:
   - las rutas de lectura (por ejemplo `GET /api/jugadores/{jugadorId}/plan` para el activo, y si se leen también los inactivos o una lista de planes) y la forma de la respuesta (plan completo con semanas, días con `fechaActual` y `fechaOriginal`, ejercicios y series con `kilos`);
   - las operaciones de edición del entrenador y sus rutas: si son las mismas 17 de T26 (decisión 71) sobre el plan asignado o un subconjunto, y qué responden;
   - qué pasa al agregar un día o una semana con las fechas (decisión 22) y al cambiar el número de un día, sin adelantar el "mover días" de T29;
   - si se puede editar un plan inactivo.

   Si el acuerdo agrega reglas nuevas, van como decisión nueva solo con su aprobación.
2. Kilos de cada serie según el tipo de carga: `PORCENTAJE_RM` = porcentaje (guardado en %, 75 = 75 %, no como fracción como en el modelo viejo) del RM del ejercicio base, con el redondeo de la decisión 30 (`CalculadoraEntrenamiento`); `KILOS_FIJOS` = los kilos; `SIN_CARGA` = null. Sin RM del ejercicio base, `kilos` es null (como la decisión 51).
3. RM según la fecha del día (decisión 29): un día pasado usa el RM vigente en su `fechaActual` (decisión 28, el de fecha más reciente hasta ese día, desempate por id); un día de hoy o futuro, el RM actual. "Hoy" sale del `Clock` de `app.zona-horaria` (T24). Todavía no hay resultados sobre el plan nuevo (T30): todos los días cuentan como "sin resultados".
4. Acceso con `AccesoJugadorService` (decisión 41): leen el jugador, su entrenador y el ADMIN (decisión 13); edita solo su entrenador; el ADMIN y el jugador reciben 403 al editar. Una parte de otro plan o inexistente da 404.
5. Métodos de edición en `PlanAsignado*` como los de `Plantilla*` (renumerar sin huecos; los días conservan su número). Los `UNIQUE` de orden ya son diferidos en V11.
6. DTO como records en `dto`, mapper manual en `service.mapper` (decisión 39) y errores con `ProblemDetail` (decisión 40).
7. Tests:
   - unitarios del cálculo de kilos (cada tipo de carga, ejercicio base distinto, sin RM, redondeo) y del RM según la fecha (día pasado con un RM posterior, día futuro, desempate);
   - unitarios del service y de API de lectura y de cada operación de edición: éxito leído desde la base, 400, 403 (ADMIN y jugador al editar, entrenador ajeno), 404 y 401; que editar el plan no cambia la plantilla;
   - actualizar el conteo de operaciones de `OpenApiTest`.

### Archivos

- `model/PlanAsignado*` (métodos de edición), `repository/PlanAsignadoRepository` y, si hace falta una consulta del RM por fecha, `repository/RegistroRMRepository`
- `service/` (lectura y edición del plan asignado, a acordar), `service/mapper/PlanAsignadoMapper`, `api/` (controller, a acordar)
- `dto`: responses del plan completo y requests de la edición (reutilizando los de plantillas si encajan)
- Los tests de esas clases y `config/OpenApiTest`
- `docs/PROJECT_MAP.md`: endpoints, paquetes y tests

### Terminado cuando

- El jugador, su entrenador y el ADMIN leen el plan asignado con la fecha de cada día y los kilos de cada serie según su tipo de carga y el RM según la fecha.
- El entrenador edita el contenido del plan asignado como se acuerde, sin afectar la plantilla de origen.
- El ADMIN y el jugador reciben 403 al editar; un entrenador ajeno, 403 al leer y al editar.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` documenta lo nuevo.

### Fuera de alcance

- Mover días (jugador y entrenador), `fechaActual` distinta de `fechaOriginal`: T29.
- Resultados sobre el plan nuevo: T30. Progreso: T31. Comentarios: T32.
- Tocar el modelo viejo (`Entrenamiento`, `EjercicioEntrenamiento`, `BloqueCarga`, `SemanaEntrenamiento`) o sus endpoints: se borran en T33.
- Cambiar la asignación de T27 (decisión 72).

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21 plantillas de T25, edición de plantillas de T26 y asignación de T27, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** `RMControllerTest`, `ProgresoControllerTest` y `DiaControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa ahora `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina pueden fallar. En la Mac de desarrollo no pasa.
