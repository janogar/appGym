# Estado actual

En qué punto está el proyecto. Se actualiza al cerrar cada tarea, en el mismo commit.

**Última actualización:** 2026-11-26, después de T13.

## Resumen

- **Paso actual:** 4, seguridad. Paso 3 terminado con T13. Las tareas del paso 4 todavía no están definidas.
- **Tarea actual:** planificar el paso 4 (ver `NEXT_ACTION.md`).
- **Rama de trabajo:** `desarrollo`. No se mergea a `main` hasta cerrar el paso 4 (decisión 42).
- **Tests:** 251 en verde con `./mvnw test` (Testcontainers, necesita Docker).
- **La app hoy:** API REST sobre PostgreSQL, sin interfaz (decisión 48): HTTP Basic en una cadena `STATELESS`, solo `/api/**` y Swagger. Tiene `GET /api/yo`, el registro y los jugadores (T4), el catálogo de ejercicios (T5), la lectura del plan (T6), su edición (T7), la configuración de ejercicios (T8), los resultados y RM (T9) y el progreso (T11). Thymeleaf se eliminó en T13.

## Hoja de ruta

Antes era la sección 7 de `ARQUITECTURA.md` (hoy `DECISIONS.md`). Los números de paso son estables.

| Paso | Contenido | Estado |
|---|---|---|
| 1 | Documento de arquitectura (`DECISIONS.md`) | ✅ Hecho |
| 2 | PostgreSQL + Flyway | ✅ Hecho (`503cadc`) |
| 3 | API REST (`/api/**`) sobre el modelo actual: lógica de los controllers a services, con tests, y eliminar Thymeleaf cuando la API la cubra | ✅ Hecho (T0–T13) |
| 4 | Seguridad: JWT, refresh, roles (ADMIN), invitaciones, contraseñas temporales, auditoría | 🟡 Siguiente (tareas por definir) |
| 5 | Endpoints REST por recurso para el resto del modelo de la v1 | ⏳ |
| 6 | ~~Eliminar Thymeleaf~~: absorbido por el paso 3. El número se conserva. | — |
| 7 | Cliente de consola | ⏳ |
| 8 | Web con framework, pensada para celular (decisión 44) | Futuro |

## Paso 3: tareas

Riesgo: B = bajo, M = medio, A = alto. Endpoints de cada tarea en `PROJECT_MAP.md`.

### Base

- [x] **T0. Línea base e infraestructura de tests** (B)
  - Docker levantado y `./mvnw test` en verde: 31 tests, incluido `EliminarEjercicioConHistorialTest`, así que T10 queda en su lugar.
  - `support/DatosDePrueba` y `support/ApiTest`. El helper con `httpBasic` se agrega en T2.

- [x] **T1. Dependencias y Swagger** (B)
  - springdoc 3.2.1 y Bean Validation en `pom.xml`, `OpenApiConfig` con esquema `basic`, `/v3/api-docs/**` y `/swagger-ui/**` públicas. `OpenApiTest` verifica el 200 sin credenciales.

- [x] **T2. Seguridad, errores, ArchUnit y `GET /api/yo`** (M)
  - `SecurityConfig`: `httpBasic`, CSRF ignorado y 401/403 en JSON (`security/RespuestaProblemaJson`) solo en `/api/**`; la web conserva `formLogin` y la redirección a `/login`.
  - `security/UsuarioPrincipal` (principal con id) y `UsuarioAutenticado`; excepciones de `service/excepcion/` y `api/ApiExceptionHandler` con `ProblemDetail`.
  - `GET /api/yo` con `UsuarioService`, `UsuarioResponse` y `UsuarioMapper`. ArchUnit en `ArquitecturaTest`; tests de API en `api/YoControllerTest`.

- [x] **T3. `AccesoJugadorService` (propiedad)** (M)
  - `verificarLectura`, `verificarEscrituraPlan` y `verificarEscrituraPropia`, que reciben `UsuarioAutenticado` y `jugadorId` (decisión 41). Id inexistente, o de un usuario que no es JUGADOR, da 404; id ajeno da 403.
  - 19 unitarios con Mockito en `AccesoJugadorServiceTest` para la matriz completa.

### Usuarios y catálogo

- [x] **T4. Usuarios** (M)
  - `UsuarioService.registrar` y `UsuarioService.crearJugador`, con la lógica de `RegistroController` y `JugadorController`: trim y minúsculas, regex de email, contraseña ≥ 8, email único sin distinguir mayúsculas. El alta y la creación de días van en una transacción.
  - El registro sigue aceptando el rol ENTRENADOR (bloqueante del paso 4, documentado con un test).
  - Unitarios por rama de validación; tests de API para 201, 400, 409, 403 de un jugador ajeno y el orden por nombre.
  - Hecho: `UsuarioService` (`registrar`, `crearJugador`, `listarJugadores`, `buscarJugador`) y `api/UsuarioController`. El rol ENTRENADOR de `GET` y `POST /api/jugadores` se comprueba en el service (403). 22 unitarios y 18 tests de API.

- [x] **T5. Catálogo de ejercicios** (B)
  - `EjercicioService` (listar, obtener, crear), sacado de `EntrenamientoService`.
  - Tests: unitarios y de API (un JUGADOR que crea recibe 403; 404).
  - Hecho: `EjercicioService` y `api/EjercicioController`, sin `foto` ni `video`. Nombre y tipo obligatorios con trim (400); nombre repetido sin distinguir mayúsculas da 409 (decisión 50). 8 unitarios y 8 tests de API.

### Plan

- [x] **T6. Lectura del plan** (A)
  - `DiaDetalleResponse`: ejercicios, bloques y series con `kilos` (RM vigente y redondeo) y `completada`, más `seriesCompletadas` y `seriesTotales`.
  - `DiaMapper` y un cálculo de kilos con `CalculadoraEntrenamiento`.
  - Riesgo alto porque concentra los cálculos que hoy hace `dia.html`.
  - Tests: unitarios de kilos (RM faltante da `null`, desempate de RM por id, tipo distinto de `P` sin kilos, redondeo de .25 hacia arriba) y de API (jugador propio, entrenador propio, ajeno 403, día inexistente 404).
  - Hecho: `PlanService`, `DiaMapper` y `api/DiaController`. El RM vigente se busca por id de ejercicio. `completada` mira la semana activa del jugador de la URL, sin crearla. Los días se crean solo si el jugador no tiene ninguno. 8 unitarios y 7 tests de API.

- [x] **T7. Edición del plan** (M)
  - Renombrar día, agregar, eliminar y mover ejercicio, nueva semana. Los services lanzan 404 o 400 en vez de ignorar.
  - Tests: bordes de mover (el primero no sube, el último no baja, sin error), nombre vacío 400, nombre con trim, ejercicio del día de otro jugador 404, un JUGADOR que edita recibe 403.
  - Hecho: `EdicionPlanService`, los 4 endpoints de edición en `api/DiaController` y `api/SemanaController` (`POST /api/jugadores/{id}/semanas`). Respuestas según la decisión 52. Editar no crea días. 13 unitarios y 15 tests de API.

- [x] **T8. Configuración de ejercicio** (M)
  - `ConfiguracionEjercicioRequest` con Bean Validation y `PUT …/configuracion`. `configurarEjercicio` recibe un command en lugar de 6 arrays.
  - Tests: unitarios parametrizados por modo y de API para 200 y 400.
  - Hecho: `EdicionPlanService.configurarEjercicio` (recibe el request) y `PUT /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}/configuracion` en `api/DiaController`, con 200 y el `DiaDetalleResponse`. Valida todo antes de modificar: un 400 no deja cambios a medias. Forma del JSON y reglas en la decisión 53. `EntrenamientoService` y la web no se tocaron. 13 unitarios y 6 tests de API.

### Resultados, RM y progreso

- [x] **T9. Resultados y RM** (M)
  - `POST …/resultados`: 201; serie repetida en la misma semana da 409; negativos 400; el RM sube si el peso lo supera.
  - `RegistroRMService`: `GET` y `POST /api/jugadores/{id}/rm` (RM vigente más historial por ejercicio; peso ≤ 0 da 400).
  - Un entrenador que carga resultados o RM recibe 403.
  - Hecho: `ResultadoService` y `api/ResultadoController` (`POST …/resultados`), `RegistroRMService` y `api/RMController` (`GET` y `POST …/rm`), con `ResultadoMapper` y `RegistroRMMapper` (regla del RM vigente). Forma del JSON en la decisión 54. La semana activa se crea si no hay, como en la web. `ResultadoSerieService`, `EntrenamientoService` y la web no se tocaron. 27 unitarios y 23 tests de API.

- [x] **T10. FK de `resultado_serie`** (M)
  - `V2__fk_resultado_serie_ejercicio_entrenamiento.sql`: pone en NULL las referencias huérfanas, crea la FK con `ON DELETE SET NULL` y un índice sobre la columna.
  - Ampliar `EliminarEjercicioConHistorialTest`: la referencia queda en NULL y el historial se lee bien. Test de que un id inexistente se rechaza.
  - El rol ADMIN pasa a V3.
  - Hecho: V2 con la FK `fk_resultado_serie_ejercicio_entrenamiento` y el índice. `EliminarEjercicioConHistorialTest` ampliado (referencia en NULL, peso y repeticiones; id inexistente rechazado por la FK) y `MigracionFkResultadoSerieTest` (V2 sobre una base con huérfanos). Entidades sin cambios. 2 tests nuevos.

- [x] **T11. Progreso** (B)
  - `ProgresoService`: resumen del día, estadísticas, historial general e historial por ejercicio, cada uno como record.
  - Pasar a tests de API los escenarios de `HistorialEjercicioSeguridadTest`.
  - Tests: unitarios (0 series da 0 %, pendientes con mínimo 0, el volumen incluye la parte 2) y de API.
  - Hecho: `ProgresoService`, `api/ProgresoController` (4 endpoints) y `ProgresoMapper`, que admite el ejercicio del día en NULL (T10). Reusa `ResultadoSerieService` y `EntrenamientoService` sin cambiarlos. Forma de las respuestas en la decisión 55. 12 unitarios y 13 tests de API.

### Cierre

- [x] **T12. Revisión de cobertura** (B)
  - Recorrer la tabla de endpoints de `PROJECT_MAP.md` contra los controllers web y confirmar que todo está cubierto.
  - Revisar Swagger: descripciones, ejemplos y códigos de respuesta.
  - Hecho: todas las rutas web que hacen algo tienen endpoint; 7 rutas figuran como "sin equivalente" con su motivo en `PROJECT_MAP.md`. Los 8 controllers de `api/` tienen `@Tag`, `@Operation` y un `@ApiResponse` por código real; `OpenApiConfig.erroresComoProblemDetail` documenta los 4xx como `ProblemDetail`; ejemplos en configuración, resultado y mover; el registro figura como público. 2 tests nuevos en `OpenApiTest`. Ningún endpoint cambió.

- [x] **T13. Eliminar Thymeleaf** (M)
  - Borrar `controller/*`, `templates/`, `config/WebModelAdvice.java`, `model/Jugador.java`, `spring-boot-starter-thymeleaf`, `formLogin` y los métodos de service que solo usaban los controllers web.
  - Cadena `STATELESS`, sin CSRF, solo `/api/**` y Swagger; cualquier otra ruta da 404 o 401.
  - Borrar `HistorialEjercicioSeguridadTest` (cubierto en T11).
  - Actualizar `README.md` y `PROJECT_MAP.md`.
  - Hecho: web borrada y métodos solo web quitados de `EntrenamientoService` y `ResultadoSerieService` (comprobado con grep). Se quitó el `import ...controller.*` sin uso de 18 archivos (aprobado en la sesión). `SecurityConfig` con una cadena `STATELESS`, sin CSRF, `formLogin` ni logout; 401/403 siempre en JSON. Fuera de `/api/**` y Swagger: 401 sin credenciales, 404 con credenciales, sin redirect (`config/SeguridadRutasTest`, 4 tests). `ApiTestInfraestructuraTest` usa `GET /api/jugadores`.

### Cambios de comportamiento que trae la API

- **Kilos con el RM vigente.** `dia.html` usaba `Jugador.obtenerRM` (último registro de una lista sin orden, buscado por nombre). La API usa el RM de fecha más reciente con desempate por id (decisión 28) y el redondeo de la decisión 30. Si falta el RM de una serie en %, `kilos` viene `null` y el cliente muestra el aviso.
- **Serie completada por jugador.** `completada` se calcula para el jugador de la URL, también cuando consulta el entrenador.
- **Sin kilos en series por tiempo ni en bloques sin porcentaje.** `kilos` viene `null` en esos casos (`dia.html` mostraba 0 kg). El RM se busca por id de ejercicio, no por nombre (T6).
- **Configuración en JSON estructurado.** `{observacion, bloques: [{modo, porcentaje, series: [...]}]}` con `modo` en `REPETICIONES`, `COMBINADAS` o `SEGUNDOS`. Desaparece el parseo de `b1s1parte1`. Un valor inválido da 400 en vez de convertirse en 0. Se mantienen las reglas: máximo 5 bloques y 5 series, el % solo aplica a ejercicios de tipo `P`, un bloque sin datos se omite, y una serie combinada necesita las dos partes mayores a 0. Cambian (decisión 53): una serie en 0 dentro de un bloque con datos da 400 en vez de omitirse, el % se limita a 0–115 y los bloques se numeran seguido.
- **El peso > 0 vale para todo RM cargado.** Antes solo se exigía desde el perfil.
- **Resultados con errores en vez de redirect silencioso (T9).** Un valor negativo, un día o ejercicio del día inexistente y una serie ya registrada en la semana dan 400, 404 y 409; la web los ignoraba. Un bloque o una serie que no existen en la configuración del ejercicio dan 400 (decisión 54); la web los aceptaba.
- **RM con fecha (T9).** `POST /api/jugadores/{id}/rm` acepta una fecha pasada o de hoy (decisión 28); la web siempre usaba la de hoy. Una fecha futura da 400.
- **El GET de días no escribe.** Los 5 días se crean al dar de alta al jugador (como hoy) y al registrarse como JUGADOR (hoy no se crean). La lectura mantiene una creación idempotente solo para usuarios previos.
- **Nombre de ejercicio único en la API.** `POST /api/ejercicios` rechaza un nombre repetido sin distinguir mayúsculas (409, decisión 50). La web lo aceptaba.
- **Progreso con errores (T11).** Un día, jugador o ejercicio inexistente da 404; la web redirigía. El historial por ejercicio no trae los RM (salen de `GET …/rm`, decisión 55).
- **Se mantiene a propósito:** el resumen del día sigue mezclando semana activa y fecha de hoy (ver problemas conocidos).

## Problemas conocidos

### Bloqueantes para publicar (paso 4)

- **El registro libre permite crear cuentas ENTRENADOR.** `POST /api/registro` toma el rol del request. Se resuelve con los códigos de invitación (decisión 16). Por esto rige la decisión 42.
- **`DatosUsuariosIniciales` usa contraseñas fijas** (`entrenador123`, `jugador123`). Reemplazar por el alta del primer ADMIN desde variables de entorno (decisión 6).
- **El rol ADMIN necesita la migración V3.** `usuario.rol` tiene un `CHECK` que solo admite `JUGADOR` y `ENTRENADOR`.
- **El registro no cumple la decisión 7.** Hoy exige contraseña ≥ 8 y solo pide `nombre`; la decisión 7 pide ≥ 10 y nombre más apellido. T4 conserva el comportamiento actual; se ajusta en el paso 4.

### Sin paso asignado

- **La decisión 29 (RM según la fecha del día) todavía no se aplica.** Los días del modelo actual no tienen fecha; la API usa el RM vigente de hoy. Se resuelve con el modelo nuevo (paso 5).
- **`DatosIniciales` carga los 530 ejercicios sin una transacción única.** Un `save` por fila: lento y, si falla a mitad de camino, deja la carga incompleta.
- **El resumen del día mezcla dos criterios.** Las series completadas se cuentan por semana activa, pero el volumen y el peso máximo salen de los resultados con fecha de hoy. La API del paso 3 conserva este comportamiento.

### Obsoletos (desaparecieron con Thymeleaf en T13)

Quedan registrados para no volver a analizarlos.

- Los kilos de `dia.html` usan `Jugador.obtenerRM` y no el RM vigente de la decisión 28.
- `serieCompletadaHoy` siempre devuelve `false` para el entrenador porque `dia.html` la llama sin sesión.
- `POST /ejercicios/{id}/rm` no lo puede usar nadie: `SecurityConfig` exige ENTRENADOR y el controller exige JUGADOR. La API usa `POST /api/jugadores/{id}/rm`.
