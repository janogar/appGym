# Historial

Lo terminado que ya no hace falta para trabajar: listas de tareas de pasos cerrados y problemas resueltos u obsoletos. Se movió desde `CURRENT_STATE.md` para que ese archivo quede corto. No hace falta leerlo para una tarea; sirve para consultar por qué algo es como es.

## Tareas de pasos terminados

### Paso 3: tareas

Riesgo: B = bajo, M = medio, A = alto. Endpoints de cada tarea en `PROJECT_MAP.md`.

#### Base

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

#### Usuarios y catálogo

- [x] **T4. Usuarios** (M)
  - `UsuarioService.registrar` y `UsuarioService.crearJugador`, con la lógica de `RegistroController` y `JugadorController`: trim y minúsculas, regex de email, contraseña ≥ 8, email único sin distinguir mayúsculas. El alta y la creación de días van en una transacción.
  - El registro sigue aceptando el rol ENTRENADOR (bloqueante del paso 4, documentado con un test).
  - Unitarios por rama de validación; tests de API para 201, 400, 409, 403 de un jugador ajeno y el orden por nombre.
  - Hecho: `UsuarioService` (`registrar`, `crearJugador`, `listarJugadores`, `buscarJugador`) y `api/UsuarioController`. El rol ENTRENADOR de `GET` y `POST /api/jugadores` se comprueba en el service (403). 22 unitarios y 18 tests de API.

- [x] **T5. Catálogo de ejercicios** (B)
  - `EjercicioService` (listar, obtener, crear), sacado de `EntrenamientoService`.
  - Tests: unitarios y de API (un JUGADOR que crea recibe 403; 404).
  - Hecho: `EjercicioService` y `api/EjercicioController`, sin `foto` ni `video`. Nombre y tipo obligatorios con trim (400); nombre repetido sin distinguir mayúsculas da 409 (decisión 50). 8 unitarios y 8 tests de API.

#### Plan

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

#### Resultados, RM y progreso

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

#### Cierre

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

#### Cambios de comportamiento que trae la API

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

### Paso 4: tareas

Riesgo: B = bajo, M = medio, A = alto. Alcance según la decisión 56: del rol ADMIN entra solo lo de seguridad.

#### Base

- [x] **T14. Rol ADMIN y primer ADMIN** (M)
  - V3: el `CHECK` de `usuario.rol` admite `ADMIN` y se agrega la columna `debe_cambiar_password`. `Rol.ADMIN`.
  - Al arrancar, si no hay ningún ADMIN, se crea desde `ADMIN_EMAIL` y `ADMIN_PASSWORD` con `debeCambiarPassword=true` (decisión 6).
  - `DatosUsuariosIniciales` deja de crear usuarios con contraseñas fijas; se ajustan `DatosInicialesTest` y el README.
  - Resuelve los bloqueantes de las contraseñas fijas y de la migración V3.
  - Hecho: V3 (`CHECK` con `ADMIN` y `debe_cambiar_password`), `Rol.ADMIN` y `Usuario.debeCambiarPassword`. `DatosUsuariosIniciales` pasó a `init/PrimerAdmin`: sin las variables no crea ADMIN y deja un aviso en el log; si ya hay un ADMIN no toca nada; si el email ya existe, no lo crea. Fuera de la lista, con aprobación: `UsuarioRepository.existsByRol` y el registro rechaza el rol `ADMIN` con 400 (sin esto, cualquiera podía registrarse como ADMIN). `DatosInicialesTest` reescrito y `PrimerAdminTest` con 3 tests.

- [x] **T15. Login con JWT de acceso** (A)
  - `spring-boot-starter-oauth2-resource-server` (decisión 57). `POST /api/auth/login` con email y contraseña devuelve un access token de 15 minutos (sección 3), firmado con `JWT_SECRET`.
  - La cadena valida `Bearer` y HTTP Basic desaparece (decisión 1). El principal lleva el id desde el token.
  - `support/ApiTest` pasa a Bearer; Swagger con esquema `bearer`.
  - Riesgo alto: cambia la autenticación de todos los tests de API.
  - Hecho (`d002c52`): `SecurityConfig` con `JwtEncoder`/`JwtDecoder` HS256 desde `JWT_SECRET` (sin él, o con menos de 32 bytes, la app no arranca) y `oauth2ResourceServer().jwt()`. `LoginService` valida con `UsuarioDetailsService` y emite el token con `sub` = id y `rol`; responde `{accessToken, tipo: "Bearer", expiraEn: 900}` (segundos). Todo fallo de login da el mismo 401. `security/JwtAUsuarioPrincipal` arma el `UsuarioPrincipal` desde el token, sin ir a la base; los controllers no cambiaron. Fuera de la lista, aprobado: `src/test/resources/config/application.properties` con el secreto de los tests. `AuthControllerTest` con 9 tests; `YoControllerTest` y `OpenApiTest` ajustados.

- [x] **T16. Refresh token y logout** (A)
  - V4: tabla de refresh tokens, guardados con hash.
  - Duran 7 días, con rotación; si se reutiliza uno ya usado, se revocan todos los del usuario (decisión 8).
  - `POST /api/auth/refresh` y `POST /api/auth/logout` (revoca el refresh token). Un usuario inactivo no renueva.
  - Hecho: V4 (`refresh_token` con `token_hash` `UNIQUE` e índice por usuario), `RefreshToken`, `RefreshTokenRepository` y `RefreshTokenService`: valor aleatorio de 32 bytes, en la base solo su SHA-256. El login suma `refreshToken` a la respuesta; `/refresh` devuelve un par nuevo con el mismo formato. La rotación es un `UPDATE` condicional (dos pedidos con el mismo token: uno rota y el otro cuenta como reutilización). Cualquier token revocado presentado en `/refresh` revoca todos los del usuario; el logout es público y responde siempre 204 (decisión 61). 10 tests de API nuevos en `AuthControllerTest`, 3 unitarios en `RefreshTokenServiceTest`; `OpenApiTest` con 26 operaciones.

#### Alta de usuarios

- [x] **T17. Códigos de invitación y registro** (A)
  - V5: tabla `codigo_invitacion` y columna `apellido` en `usuario`.
  - El entrenador genera, lista y revoca códigos: un solo uso, vencen a los 7 días (decisión 16).
  - `POST /api/registro` pide nombre, apellido, email, contraseña ≥ 10 y código (decisión 7). Crea siempre un JUGADOR con el entrenador del código y marca el código como usado; el rol ya no viene en el request.
  - Resuelve los bloqueantes del registro como ENTRENADOR y de la decisión 7.
  - Hecho: V5, `CodigoInvitacion`, `CodigoInvitacionRepository` (marca el uso con un `UPDATE` condicional: un código no registra a dos personas), `CodigoInvitacionService`, `CodigoInvitacionMapper` y `api/CodigoInvitacionController` (`POST` y `GET /api/codigos-invitacion`, `POST …/{id}/revocar`). Código de 10 caracteres en claro, sin caracteres ambiguos. El registro crea el JUGADOR con sus 5 días y usa el código en la misma transacción; código inexistente, vencido, usado o revocado da 400 con un solo mensaje. Contraseña mínima 10 también en `POST /api/jugadores`. `UsuarioResponse` suma `apellido`. Fuera de la lista, aprobado en el plan: `CodigoInvitacionMapper` (decisión 39). 14 unitarios y 7 tests de API nuevos; registro reescrito en `UsuarioServiceTest` y `UsuarioControllerTest`; `OpenApiTest` con 29 operaciones.

- [x] **T18. ADMIN: lectura y alta de entrenadores** (M)
  - `AccesoJugadorService` deja leer al ADMIN sin verificar propiedad y le niega la escritura (decisión 13).
  - El ADMIN da de alta entrenadores con contraseña temporal y `debeCambiarPassword=true`.
  - Hecho: `verificarLectura` deja pasar al ADMIN (404 igual con un id inexistente o que no es de un JUGADOR); `verificarEscrituraPlan` y `verificarEscrituraPropia` le siguen dando 403. `UsuarioService.crearEntrenador`, `CrearEntrenadorRequest` y `POST /api/entrenadores` en `api/UsuarioController`: solo ADMIN (403 al resto), nombre, apellido, email y una contraseña temporal de 10 como mínimo que elige el ADMIN; 201 con `UsuarioResponse`, 400 y 409. Sin listados nuevos. 12 unitarios y 11 tests de API nuevos (`AdminAccesoControllerTest` y alta en `UsuarioControllerTest`); `OpenApiTest` con 30 operaciones.

#### Contraseñas, bloqueos y auditoría

- [x] **T19. Contraseñas** (M)
  - Cambio de contraseña propio: actual más nueva ≥ 10.
  - Con `debeCambiarPassword=true`, todo da 403 salvo cambiar la contraseña y el logout (decisión 15).
  - El ADMIN resetea una contraseña con una temporal; el reset revoca los refresh tokens del usuario (sección 5).
  - Hecho: `debeCambiarPassword` viaja como claim del access token (login y refresh); `JwtAUsuarioPrincipal` lo vuelve la authority `PASSWORD_PENDIENTE` y `SecurityConfig` da 403 a todo `/api/**` salvo `POST /api/yo/password` (el logout es público). `PasswordService`: `POST /api/yo/password` revoca todos los refresh tokens y devuelve 200 con un par nuevo sin el claim (400 con la actual incorrecta o la nueva corta); `POST /api/usuarios/{id}/reset-password` (solo ADMIN) asigna la temporal que elige el ADMIN, deja `debeCambiarPassword=true` y revoca los refresh tokens (204, 400, 403, 404). Fuera de la lista, aprobado: `OpenApiConfig` documenta el 403. 8 unitarios y 9 tests de API nuevos; `UsuarioControllerTest` ajustado; `OpenApiTest` con 32 operaciones.

- [x] **T20. Bloqueos** (M)
  - V6: columnas de intentos fallidos y bloqueo.
  - Automático: 15 minutos tras 5 logins fallidos seguidos, se levanta solo. Manual: lo pone y lo levanta solo el ADMIN (decisión 9).
  - Los usuarios bloqueados o inactivos no loguean ni renuevan tokens (sección 3).
  - Hecho: V6 (`intentos_fallidos`, `bloqueado_hasta`, `bloqueo_manual`) y `Usuario.estaBloqueado`. `UsuarioDetailsService` marca al bloqueado como `accountNonLocked=false`: el login falla con `LockedException` antes de comparar la contraseña y da el mismo 401. `BloqueoService`: una contraseña incorrecta de un usuario existente suma (un email inexistente o un intento mientras está bloqueado no); al 5.º fallo bloquea 15 minutos y el contador vuelve a 0; un login correcto lo reinicia. `POST /api/usuarios/{id}/bloquear` y `/desbloquear` (solo ADMIN, 204, idempotentes; bloquear revoca los refresh tokens y da 400 sobre sí mismo; desbloquear levanta también el automático). `RefreshTokenService.rotar` rechaza al bloqueado. Fuera de la lista, aprobado: la descripción del 401 de `AuthController`. 12 unitarios y 12 tests de API nuevos; `OpenApiTest` con 34 operaciones.

- [x] **T21. Auditoría** (M)
  - V7: tabla de auditoría con quién, qué, sobre quién y cuándo.
  - Registra los eventos de funciones que ya existen (decisión 58): logins fallidos, bloqueos y desbloqueos, resets de contraseña y altas de RM.
  - `GET /api/auditoria`, solo ADMIN (decisión 17).
  - Hecho: V7 (`evento_auditoria` con actor nullable y afectado como FK a `usuario`, tipo con `CHECK`, fecha y detalle), `EventoAuditoria`, `TipoEventoAuditoria`, `EventoAuditoriaRepository`, `AuditoriaService`, `AuditoriaMapper` y `api/AuditoriaController` (`GET /api/auditoria`, lista completa del más nuevo al más viejo; 403 a otro rol). `BloqueoService` audita cada login fallido (sin actor), el bloqueo automático, el manual y el desbloqueo; `PasswordService` el reset; `RegistroRMService` y `ResultadoService` las altas de RM (detalle con ejercicio y peso). El evento va en la transacción de la acción; el del login fallido no se pierde porque `registrarFallo` hace commit antes del 401. Un email inexistente no se audita. Reglas en la decisión 66. 5 unitarios y 9 tests de API nuevos; 4 tests de services ajustados; `OpenApiTest` con 35 operaciones.

#### Cierre

- [x] **T22. Despliegue y merge a `main`** (B)
  - Documentar en el README las variables que necesita `actualizar.sh` del servidor: `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `JWT_SECRET` y `DB_*`.
  - Confirmar que no queda ningún bloqueante para publicar.
  - Mergear `desarrollo` a `main` con la aprobación del usuario (decisión 42).
  - Hecho: README con la sección "Despliegue" (`deploy.yml` y `actualizar.sh`, Java 21, PostgreSQL vacío con V1–V7, y una tabla con `JWT_SECRET`, `DB_*`, `ADMIN_*` y las variables que apagan Swagger, con lo que pasa si falta cada una). Se comprobó que `SPRINGDOC_API_DOCS_ENABLED=false` y `SPRINGDOC_SWAGGER_UI_ENABLED=false` apagan Swagger (404). Ningún bloqueante en el código. `desarrollo` mergeada a `main` por fast-forward, con la aprobación del usuario; el push queda para cuando se confirme `actualizar.sh` en el servidor.

#### Pasan al paso 5

Decisión 56. Desactivar y reactivar jugadores (10, 14); baja de entrenador y reasignación de jugadores (11, 12); borrado `@Scheduled` de cuentas al año y anonimización de la auditoría (17, sección 5); retención de 2 años de la auditoría; unificar ejercicios (19); edición y borrado de RM con su auditoría (37).

### Paso 5: tareas

Riesgo: B = bajo, M = medio, A = alto. Orden: primero el modelo nuevo de planes (núcleo de la v1) y después lo administrativo. El modelo nuevo va en tablas nuevas y convivió con el viejo hasta T33, que lo borró (decisiones 69 y 78). La web (paso 8) va después del paso 5 completo (decisión 67).

#### Base

- [x] **T23. `UNIQUE` en `usuario.email`** (B)
  - V8: `NOT NULL` y un índice único sobre `lower(email)`. Un alta que choca con el índice da 409, no 500.

- [x] **T24. Zona horaria (decisión 5)** (M)
  - `app.zona-horaria` (`ZONA_HORARIA`, por defecto Buenos Aires) y un bean `Clock` en `ZonaHorariaConfig`; los 10 `LocalDate.now()` pasan a `LocalDate.now(clock)`. Con una zona inválida la app no arranca.

#### Modelo nuevo de planes

- [x] **T25. Plantillas: esquema y lectura** (A)
  - Tablas de `Plantilla > Semana > Día > EjercicioDelDía > Serie`, con tipo de carga (`PORCENTAJE_RM`, `KILOS_FIJOS`, `SIN_CARGA`) y ejercicio base del % (27).
  - El entrenador crea y lee sus plantillas (privadas, 26); el ADMIN las lee.

- [x] **T26. Edición de plantillas** (M)
  - Agregar, quitar y mover semanas, días, ejercicios y series; borrar la plantilla sin afectar planes asignados (26).
  - Hecho: 17 operaciones bajo `/api/plantillas/{id}` en `EdicionPlantillaService` (además de agregar, quitar y mover: renombrar la plantilla y un día, cambiar la observación de un ejercicio y reemplazar una serie, aprobado al empezar). Semanas, ejercicios y series se renumeran sin huecos; los días conservan su número. V10 difiere los `UNIQUE` de orden de semana, ejercicio y serie. Reglas en la decisión 71. 21 unitarios, 23 tests de API y 4 de migración nuevos; `OpenApiTest` con 55 operaciones.

- [x] **T27. Asignar plantilla (`PlanAsignado`)** (A)
  - Copia independiente con `fechaInicio`, a uno o varios jugadores de una vez; un solo plan activo por jugador (25).
  - Hecho: `POST /api/plantillas/{id}/asignaciones` en `AsignacionPlanService`. Acordado al empezar: asignar reemplaza el plan activo anterior (queda inactivo), todo o nada, `fechaInicio` puede ser pasada y cada día ya guarda `fechaOriginal` y `fechaActual`. V11 con las tablas del plan asignado y un índice único parcial de plan activo; `plantilla_id` pasa a NULL al borrar la plantilla. Reglas en la decisión 72. 11 unitarios, 11 tests de API y 5 de migración nuevos; `OpenApiTest` con 56 operaciones.

- [x] **T28. Lectura y edición del plan asignado** (A)
  - Fecha de cada día (22), kilos según el tipo de carga y el ejercicio base, y RM según la fecha del día (29).
  - El entrenador edita el contenido del plan asignado (24).
  - Hecho: `PlanAsignadoService` (lectura: `GET /plan`, `/planes` y `/planes/{planId}` bajo `/api/jugadores/{id}`) y `EdicionPlanAsignadoService` (15 operaciones bajo `/planes/{planId}`, las de las plantillas salvo borrar el plan y mover un día) en `PlanAsignadoController`. Acordado al empezar: un plan inactivo se lee pero no se edita (409) y al renumerar semanas los días corren sus fechas. Kilos y RM según la fecha en `PlanAsignadoMapper`. Reglas en la decisión 73. 45 unitarios y 18 tests de API nuevos; `OpenApiTest` con 74 operaciones.

- [x] **T29. Mover días** (M)
  - `fechaOriginal` y `fechaActual`. El jugador mueve solo días sin resultados y nunca a una fecha pasada; si el entrenador cambia la fecha, vale la suya (23, 24).
  - Hecho: `POST /api/jugadores/{id}/planes/{planId}/dias/{diaId}/mover` con `{fecha}` en `MovimientoDiaService` (nuevo), con `PlanAsignadoDia.mover` y `MoverDiaPlanRequest`. Acordado al empezar: cambia solo `fechaActual`; cualquier fecha destino; el entrenador mueve a cualquier fecha y fija el día (V12, `movido_por_entrenador`), y el jugador recibe 409 si lo intenta mover; al renumerar una semana, un día movido se corre como los demás; plan inactivo 409. El chequeo de "sin resultados" queda listo para T30. Reglas en la decisión 74. 14 unitarios y 8 tests de API nuevos; `OpenApiTest` con 75 operaciones.

- [x] **T30. Resultados sobre el plan nuevo** (A)
  - Resultado por serie del plan asignado, con `duracionSegundos` (31); nada en días futuros; edición y borrado del jugador hasta 7 días (32).
  - "Serie ya registrada" como restricción en la base. El RM sube solo con una serie de 1 repetición (decisión 68).
  - Hecho: `POST`, `PUT` y `DELETE …/planes/{planId}/series/{serieId}/resultado` en `ResultadoPlanService` y `ResultadoPlanController` (nuevos), con `ResultadoSeriePlan` y su repositorio. Acordado al empezar: tabla nueva `resultado_serie_plan` (V13) con `UNIQUE` y `ON DELETE SET NULL` sobre la serie; "día futuro" según la `fechaActual` del día; los 7 días corren desde la carga; plan inactivo 409; borrar un resultado no toca el RM. `MovimientoDiaService` completa el chequeo de resultados y la lectura del plan lleva `hecha` y `resultado` por serie. Reglas en la decisión 75. 17 unitarios, 14 tests de API y 4 de migración nuevos, y 2 casos más en los tests existentes; `OpenApiTest` con 78 operaciones.

- [x] **T31. Progreso sobre el modelo nuevo** (M)
  - Volumen por semana ISO, cumplimiento (las series `SIN_CARGA` cuentan) y peso máximo (33, 34, 35). Elimina el resumen que mezcla semana activa y fecha de hoy.
  - Hecho: `GET …/planes/{planId}/progreso` y `GET …/progreso/ejercicios/{ejercicioId}` en `ProgresoPlanService`, `ProgresoPlanMapper` y `ProgresoPlanController` (nuevos), con una consulta más en `ResultadoSeriePlanRepository`. Acordado al empezar: el cumplimiento cuenta los días hasta hoy; la semana ISO del volumen sale de la `fecha` del resultado; los resultados sin serie quedan solo en el historial del ejercicio; los endpoints de progreso viejos siguen hasta T33, así que el resumen mixto no se eliminó acá. Reglas en la decisión 76. 11 unitarios y 8 tests de API nuevos; `OpenApiTest` con 80 operaciones.

- [x] **T32. Comentarios por día** (B)
  - Un comentario por día del plan; el jugador lo edita, con fecha de edición, y el entrenador lo lee (36).
  - Hecho: `POST`, `PUT` y `DELETE …/planes/{planId}/dias/{diaId}/comentario` en `ComentarioDiaService` y `ComentarioDiaController` (nuevos), con `ComentarioDia` y su repositorio. Acordado al empezar: tabla `comentario_dia` (V14) con `UNIQUE` del día y `ON DELETE CASCADE` (se borra con el día); texto de hasta 1000 caracteres; no en un día futuro; editar y borrar sin plazo; plan inactivo 409; la lectura del plan lleva el comentario de cada día. Reglas en la decisión 77. 12 unitarios, 11 tests de API y 4 de migración nuevos, y un caso más en `PlanAsignadoServiceTest`; `OpenApiTest` con 83 operaciones.

- [x] **T33. Retirar el modelo viejo** (M)
  - Borrar `Entrenamiento`, `EjercicioEntrenamiento`, `BloqueCarga`, `SemanaEntrenamiento`, sus tablas y endpoints, los 5 días sin jugador del constructor de `EntrenamientoService` y `entrenamientos.csv`, sin migrar datos (decisión 69).
  - Hecho (acordado con el usuario por pendiente): borradas 5 entidades (también `ResultadoSerie`), 3 repositorios, 7 services, 4 mappers, 4 controllers (13 operaciones), 16 DTO, `entrenamientos.csv` y `CalculadoraEntrenamiento.calcularPeso` y `formatearPorcentaje`; queda `redondearPeso`. V15 borra las 10 tablas de V1 y V2 en el orden de las FK. `UsuarioService` ya no crea días: el jugador nace sin plan. `AuditoriaControllerTest` (alta de RM por un resultado de 1 repetición), `AdminAccesoControllerTest` y `EliminarEjercicioConHistorialTest` pasaron al plan asignado; `MigracionFkResultadoSerieTest` y 9 tests más del modelo viejo se borraron. Reglas en la decisión 78. `MigracionBorrarModeloViejoTest` (2) nuevo; `OpenApiTest` con 70 operaciones.

#### RM y ejercicios

- [x] **T34. Edición y borrado de RM** (B)
  - El jugador edita y borra sus RM; cada edición y borrado queda en la auditoría (37, 58).
  - Hecho: `PUT` y `DELETE /api/jugadores/{id}/rm/{rmId}` en `RegistroRMService` y `RMController`, con `RegistroRM.editar`, `RegistroRMRepository.findByIdAndJugadorId` y el DTO `EditarRMRequest`. Acordado al empezar: peso y fecha obligatorios en el `PUT`, el ejercicio no cambia; reglas del alta (400); solo el propio jugador (403 al resto, también al ADMIN); 404 de un RM inexistente o ajeno; sin plazo; un RM que subió por un resultado se edita y se borra igual; `EDICION_RM` y `BORRADO_RM` con ejercicio, peso y fecha (V16 los suma al `CHECK`). Reglas en la decisión 79. 7 unitarios, 10 tests de API de RM, uno de auditoría, uno del ADMIN y 2 de migración nuevos (`MigracionAuditoriaRMTest`); `OpenApiTest` con 72 operaciones.

- [x] **T35. Ciclo de vida de los ejercicios** (M)
  - Editar (el creador o el ADMIN), borrar si no se usa y desactivar si se usa (sección 5, 20, 21).
  - Hecho: `PUT` y `DELETE /api/ejercicios/{id}` y `POST …/desactivar` y `…/reactivar` en `EjercicioService` y `EjercicioController`; `Ejercicio` con `creadoPor` y `activo`; `EjercicioRepository` con `estaUsado` (consulta nativa sobre las seis referencias), `findByActivoTrue` y `existsByNombreIgnoreCaseAndIdNot`; `EjercicioResponse` con `activo` y `creadoPorId`; `PlantillaService.activo`, que usan la creación y edición de plantillas, la edición del plan asignado (`EdicionPlanAsignadoService`) y la asignación (`AsignacionPlanService`, con permiso del usuario). Acordado al empezar: el ADMIN también crea; editan y borran su creador o el ADMIN (uno inicial, sin creador, solo el ADMIN); desactiva y reactiva solo el ADMIN, de forma idempotente; usado 409 al borrar; listado de activos con `incluirInactivos`; 409 al agregar un ejercicio o base desactivado o asignar una plantilla que lo tiene; el RM se sigue cargando; `BORRADO_EJERCICIO`, `DESACTIVACION_EJERCICIO` y `REACTIVACION_EJERCICIO` con el actor como afectado (V17, que también suma las columnas). Reglas en la decisión 80. Tests: 38 nuevos (unitarios de ejercicios, plantillas y asignación; de API de ejercicios, plantillas, edición de plantillas, asignación, plan asignado y auditoría; 4 de `MigracionEjercicioCreadorActivoTest`); `OpenApiTest` con 76 operaciones.

- [x] **T36. Unificar ejercicios** (A)
  - Solo ADMIN: RM, resultados y series del duplicado pasan al que queda; el duplicado se desactiva; queda en la auditoría (19).
  - Hecho: `POST /api/ejercicios/{id}/unificar` en `EjercicioController` y el service nuevo `UnificacionEjercicioService`; `UPDATE` nativos (`unificarEjercicio`, `unificarEjercicioBase`) en `PlantillaRepository`, `PlanAsignadoRepository`, `ResultadoSeriePlanRepository` y `RegistroRMRepository`; DTO `UnificarEjercicioRequest` y `UnificacionEjercicioResponse`. Acordado al empezar: `{id}` es el duplicado y `{ejercicioId}` el que queda; 200 con el que queda y las filas cambiadas en cada uno de los seis lugares; 403, 400 (falta o es el mismo), 404 y 409 (el que queda desactivado); el duplicado puede estar ya desactivado; los historiales de RM se juntan; el duplicado se desactiva y conserva su nombre; un solo evento `UNIFICACION_EJERCICIO` con el actor como afectado (V18). Reglas en la decisión 81. Tests: 14 nuevos (8 unitarios de `UnificacionEjercicioServiceTest`, 4 de API de ejercicios, uno de auditoría y uno de `MigracionAuditoriaUnificacionEjercicioTest`); `OpenApiTest` con 77 operaciones.

#### Usuarios y administración

- [x] **T37. Desactivar y reactivar jugadores** (M)
  - El entrenador o el ADMIN desactivan y reactivan (`activo`, `fechaDesactivacion`); el entrenador lee al desactivado en modo lectura; queda en la auditoría (10, 14).
  - Hecho: `POST /api/jugadores/{id}/desactivar` y `…/reactivar` en `UsuarioController` y el service nuevo `DesactivacionJugadorService`; `AccesoJugadorService.cargarParaGestion` (su entrenador o el ADMIN) y 409 en `verificarEscrituraPlan` y `verificarEscrituraPropia` sobre un desactivado; `Usuario` con `fechaDesactivacion`, `desactivar` y `reactivar`; `UsuarioResponse` con `activo`; V19 con la columna y `DESACTIVACION_JUGADOR` y `REACTIVACION_JUGADOR`. Acordado en el cierre de T36: idempotentes, 403 y 404 como los demás recursos del jugador, revocación de refresh tokens, modo lectura con 409 en plan, días, asignación, resultados, RM y comentarios, listado con los desactivados y auditoría sin detalle. Reglas en la decisión 82. Tests: 26 nuevos (unitarios de `DesactivacionJugadorServiceTest` y `AccesoJugadorServiceTest`; de API de usuarios, auth, auditoría, plan asignado, asignación, resultados, RM y comentarios; 2 de `MigracionDesactivacionJugadorTest`); `OpenApiTest` con 79 operaciones.

- [x] **T38. Baja de entrenador y reasignación de jugadores** (A)
  - El ADMIN reasigna jugadores con su historial; un entrenador con jugadores activos no se da de baja; sus códigos pendientes se revocan y sus plantillas quedan inactivas y se pueden pasar a otro (11, 12).
  - Hecho: `POST /api/jugadores/{id}/reasignar` y `POST /api/entrenadores/{id}/desactivar` y `…/reactivar` en `UsuarioController` y el service nuevo `BajaEntrenadorService`; `POST /api/plantillas/{id}/transferir` en `PlantillaController` y `PlantillaService.transferir`; `CodigoInvitacionService.revocarPendientes` (con `CodigoInvitacionRepository.revocarPendientes`), `UsuarioRepository.existsByRolAndEntrenadorIdAndActivoTrue`, `Plantilla.isActiva` y `transferir`; DTO nuevo `EntrenadorDestinoRequest`; `UsuarioResponse.entrenadorId` y `PlantillaResponse.activa`; V20 con `DESACTIVACION_ENTRENADOR`, `REACTIVACION_ENTRENADOR` y `REASIGNACION_JUGADOR` (17 tipos). Acordado en el cierre de T37: solo el ADMIN; 400, 404 y 409 como en la decisión; los desactivados no impiden la baja y quedan con él; plantilla inactiva sin columna; el pase no se audita; la reasignación con ids y nombres de los dos entrenadores en el detalle. Reglas en la decisión 83. Tests: 32 nuevos (unitarios de `BajaEntrenadorServiceTest` y `PlantillaServiceTest`; de API de usuarios, plantillas, códigos, auth y auditoría; `MigracionBajaEntrenadorTest`); `OpenApiTest` con 83 operaciones.

- [x] **T39. Borrado programado y retención de la auditoría** (A)
  - `@Scheduled` diario, con la zona de T24: borra las cuentas desactivadas hace más de un año con sus datos, tokens y códigos; anonimiza su auditoría y borra la de más de 2 años (sección 5, 17).
  - Hecho: service nuevo `BorradoProgramadoService` (una transacción por cuenta con `TransactionTemplate`; entrenadores antes que jugadores, así uno cuyos jugadores se borran en la corrida se borra en la siguiente) y `config/BorradoProgramadoConfig` (`@EnableScheduling`, `@Scheduled` con `app.borrado.cron`, por defecto `${BORRADO_CRON:0 0 4 * * *}`, en la zona de `app.zona-horaria`; `-` en los tests); `DELETE` y `UPDATE` JPQL nuevos en los repositorios de resultados, RM, refresh tokens, códigos y auditoría; `EventoAuditoria` con afectado nullable y `setDetalle`; `AuditoriaService.registrar` con `afectadoId` nullable; `EventoAuditoriaResponse.afectadoId` como `Integer`; V21 con `afectado_id` nullable y `BORRADO_CUENTA` (18 tipos). Acordado con /acordar: cron configurable sin endpoint, límites de 1 y 2 años con el `Clock`, sin fecha no se borra, entrenador con jugadores se saltea, borrados explícitos sin `ON DELETE CASCADE` nuevos, auditoría anonimizada, reasignaciones sin nombres y `BORRADO_CUENTA` con el rol ("Rol: JUGADOR"). Reglas en la decisión 84. Tests: 17 nuevos (unitarios de `BorradoProgramadoServiceTest` y `AuditoriaServiceTest`; integración de `BorradoProgramadoIntegracionTest`; `BorradoProgramadoConfigTest`; `MigracionBorradoProgramadoTest`; uno de API en `AuditoriaControllerTest`).

#### Cierre

- [x] **T40. Revisión de cobertura, Swagger y merge a `main`** (B)
  - Recorrer endpoints y Swagger como en T12; mergear `desarrollo` a `main` con la aprobación del usuario.
  - Hecho: los 83 endpoints de `api/` figuran en la tabla de `PROJECT_MAP.md`, todos con tests de API (tabla nueva "Tests de API de cada endpoint"). Swagger: los 409 de un ejercicio o una base desactivados (T35) y de un jugador desactivado (T37) donde faltaban, el ADMIN en la lectura de un jugador y del RM, el registro y el alta de jugador sin plan (decían "5 días"), los 404 de un id de otro rol, la auditoría con todos sus tipos de evento, 400 "Cuerpo inválido" en dos `PATCH` del plan y ejemplos en el resultado de una serie y en mover un día. Ningún endpoint cambió; `OpenApiTest` sigue con 83 operaciones. Con la aprobación del usuario, `desarrollo` se mergeó a `main` por fast-forward y se pushearon las dos ramas.

## Problemas resueltos

### Resueltos en el paso 8

- **La sección "Despliegue" del README está desactualizada:** dice que Flyway aplica V1–V15 (hoy son V1–V21) y no nombra `BORRADO_CRON` (visto en T40). Resuelto en T63: la sección dice V1–V21, suma `BORRADO_CRON`, la web en el jar, el HTTPS por Funnel y los backups.
- **`actualizar.sh` y los tests:** `./mvnw package` corre los tests (Testcontainers necesita Docker en el servidor), salvo que use `-DskipTests`; no se sabe cuál de las dos (visto en T41). Resuelto en T63: no los corre; `Dockerfile.servidor` (solo en el servidor) arma el jar con `-Dmaven.test.skip=true`.
- **"Hoy" en la zona de la API estaba dos veces en la web:** en `Plan.tsx` y en `formatoRM.ts`, con la zona escrita en los dos; cambiarla en uno solo dejaba al plan y a los RM con "hoy" distintos (visto en T51). Resuelto el 2026-11-29 después de T52: `web/src/fechas.ts` tiene `fechaEnLaApi` y `hoyEnLaApi`, y las dos pantallas lo importan.
- **`ResizeObserver` simulado solo en `rutas.test.tsx`:** jsdom no lo trae y lo usan el `SegmentedControl` y el `Select` de Mantine (visto en T48 y T51). Resuelto en T52: se simula en `web/src/test/setup.ts`, junto con `scrollIntoView`.
- **`PlantillaResumenResponse` (listado de `GET /api/plantillas`) no traía `activa`:** el ADMIN veía qué plantillas estaban inactivas recién al abrir cada una (visto en T38). Resuelto en T59: el resumen trae `activa`, con el mismo cálculo que `PlantillaResponse`.
- **`PlanAsignadoResponse` no exponía `movidoPorEntrenador`:** el jugador se enteraba de que no podía mover un día recién con el 409 (visto en T29). Resuelto en T47: cada `Dia` lo trae.

### Resueltos en el paso 5

- **La descripción OpenAPI de `GET /api/jugadores/{id}` no nombraba al ADMIN**, que lo lee desde T18 (visto en T37). Resuelto en T40.
- **Los kilos del modelo viejo perdían precisión.** `DiaMapper` multiplicaba el RM por el porcentaje como fracción (`CalculadoraEntrenamiento.calcularPeso`): 82,5 × 0,7 daba 57,7499… y redondeaba a 57,5 en lugar de 58. El plan asignado multiplica primero por el % (T28). Resuelto en T33: `DiaMapper` y `calcularPeso` se borraron.
- **El RM subía con cualquier serie.** `ResultadoService` creaba un `RegistroRM` si el peso de un resultado superaba el RM vigente, sin mirar las repeticiones. El plan asignado aplica la decisión 68 (T30). Resuelto en T33: `ResultadoService` se borró.
- **El resumen del día mezclaba dos criterios** (series por semana activa, volumen y peso máximo por fecha de hoy). El progreso del plan asignado no lo tiene (T31). Resuelto en T33: el endpoint viejo se borró.
- **El constructor de `EntrenamientoService` creaba 5 días sin jugador** si la tabla `entrenamiento` estaba vacía (primer arranque sobre un PostgreSQL vacío). Resuelto en T33: `EntrenamientoService` y la tabla se borraron.
- **Sin restricción en la base para "serie ya registrada esta semana".** Solo la controlaba el código. Resuelto en T30 para el plan asignado (`UNIQUE` de V13); el modelo viejo se borró en T33.
- **La decisión 29 (RM según la fecha del día) no se aplicaba.** Los días del modelo viejo no tienen fecha y la API usaba el RM vigente de hoy. Resuelto en T28 para el plan asignado; el modelo viejo se borró en T33.
- **La zona horaria configurable de la decisión 5 no existía.** Había 10 `LocalDate.now()` con la zona del servidor: si corría en UTC, un resultado cargado de noche en Argentina quedaba con la fecha del día siguiente. Resuelto en T24 (`ZonaHorariaConfig`).
- **`usuario.email` sin `UNIQUE` y nullable** (V1): dos altas simultáneas con el mismo email quedaban duplicadas y después ese usuario no podía loguearse. Resuelto en T23 (V8).

### Resueltos en el paso 4

- **Contraseñas fijas de `DatosUsuariosIniciales`** y **falta de la migración V3 para el rol ADMIN**: resueltos en T14.
- **El registro libre permitía crear cuentas ENTRENADOR** y **el registro no cumplía la decisión 7** (contraseña ≥ 10, apellido): resueltos en T17.
- **El login distinguía mayúsculas en el email.** El alta guarda el email en minúsculas, pero el login lo buscaba tal cual: con la primera letra en mayúscula daba 401 y el fallo no contaba para el bloqueo. Resuelto el 2026-11-27 (`d3bc6f0`): `LoginService` normaliza el email (trim y minúsculas).

### Obsoletos (desaparecieron con Thymeleaf en T13)

Quedan registrados para no volver a analizarlos.

- Los kilos de `dia.html` usan `Jugador.obtenerRM` y no el RM vigente de la decisión 28.
- `serieCompletadaHoy` siempre devuelve `false` para el entrenador porque `dia.html` la llama sin sesión.
- `POST /ejercicios/{id}/rm` no lo puede usar nadie: `SecurityConfig` exige ENTRENADOR y el controller exige JUGADOR. La API usa `POST /api/jugadores/{id}/rm`.
