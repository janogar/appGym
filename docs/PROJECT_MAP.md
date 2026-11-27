# Mapa del proyecto

Dónde está cada cosa y cómo se conecta. Describe el código; las reglas que lo gobiernan están en `DECISIONS.md`. Se actualiza en el mismo commit que mueve, crea o borra paquetes, endpoints o migraciones.

## Stack

- Java 21, Spring Boot 4, Maven (wrapper `./mvnw`).
- PostgreSQL 18 (Docker Compose, puerto 5433 del host) + Flyway. Hibernate solo valida (`ddl-auto=validate`).
- Tests: JUnit 5, Mockito, Testcontainers (PostgreSQL), JaCoCo.
- API REST sin interfaz web (Thymeleaf y `formLogin` eliminados en T13). Seguridad: una sola cadena `STATELESS` con access token JWT (`Bearer`), sin CSRF (decisiones 1 y 57; HTTP Basic eliminado en T15).
- Ya agregados en el paso 3: springdoc-openapi 3.2.1 (Swagger UI), Bean Validation y ArchUnit 1.4.1 (tests).
- Paso 4: `spring-boot-starter-oauth2-resource-server` (T15): firma y validación del access token con Nimbus (HS256). Sin jjwt ni filtro propio.

## Estructura del repo

| Ruta | Qué es |
|---|---|
| `docs/` | `DECISIONS.md`, `PROJECT_MAP.md`, `CURRENT_STATE.md`, `NEXT_ACTION.md` |
| `src/main/java/com/entrenamiento/app_entrenamiento/` | Código de la aplicación (paquetes abajo) |
| `src/main/resources/application.properties` | Conexión a la base por variables `DB_URL`, `DB_USER`, `DB_PASSWORD`; primer ADMIN por `ADMIN_EMAIL`, `ADMIN_PASSWORD` (`app.admin.*`); secreto JWT por `JWT_SECRET` (`app.jwt.secret`, obligatorio); zona de las fechas de "hoy" por `ZONA_HORARIA` (`app.zona-horaria`, por defecto `America/Argentina/Buenos_Aires`) |
| `src/test/resources/config/application.properties` | Secreto JWT de los tests (`app.jwt.secret`); se carga además del principal |
| `src/main/resources/db/migration/` | Migraciones Flyway (`V1__esquema_inicial.sql`, `V2__fk_resultado_serie_ejercicio_entrenamiento.sql`, `V3__rol_admin.sql`, `V4__refresh_token.sql`, `V5__codigo_invitacion.sql`, `V6__bloqueos.sql`, `V7__auditoria.sql`, `V8__email_unico.sql`, `V9__plantillas.sql`, `V10__plantillas_orden_diferido.sql`) |
| `src/main/resources/ejercicios.csv`, `entrenamientos.csv` | Datos que carga `DatosIniciales` |
| `src/test/java/.../` | Tests (ver abajo) |
| `docker-compose.yml` | PostgreSQL local |
| `.github/workflows/deploy.yml` | Deploy automático al hacer push a `main` |
| `importador_dias.txt` | Notas viejas de importación (sin uso en el código) |

No versionados (ignorados por `.gitignore`): los `.db` de SQLite de la raíz y la carpeta `_viejos/`. No se usan desde la migración a PostgreSQL (decisión 2).

## Paquetes

Base: `com.entrenamiento.app_entrenamiento`.

| Paquete | Contenido | Estado |
|---|---|---|
| `config` | `SecurityConfig` (una cadena `STATELESS` con `oauth2ResourceServer().jwt()`; solo `/api/**` y Swagger; con la authority `PASSWORD_PENDIENTE` todo da 403 salvo `POST /api/yo/password`; `JwtEncoder`/`JwtDecoder` HS256 desde `JWT_SECRET`, sin él no arranca; `AuthenticationManager` del login), `OpenApiConfig` (esquema `bearer` JWT; la descripción documenta el 403 por `debeCambiarPassword`), `ZonaHorariaConfig` (bean `Clock` en la zona de `app.zona-horaria`; los servicios toman "hoy" con `LocalDate.now(clock)`; con una zona inválida no arranca) | Existe |
| `model` | Entidades JPA (ver abajo) | Existe |
| `repository` | Repositorios Spring Data | Existe |
| `service` | `EntrenamientoService`, `ResultadoSerieService`, `SemanaEntrenamientoService`, `UsuarioDetailsService` (devuelve `UsuarioPrincipal`, con `accountNonLocked` falso si el usuario está bloqueado; lo usa el login), `LoginService` (login, renovación, logout y sesión nueva tras el cambio de contraseña; emite el access token de 15 min con `sub` = id, `rol` y, si corresponde, `debeCambiarPassword`), `RefreshTokenService` (refresh tokens de 7 días: emisión, rotación atómica, revocación de todos al reutilizar uno, al cambiar o resetear la contraseña, y revocación en el logout; guarda solo el SHA-256), `PasswordService` (cambio de la contraseña propia y reset del ADMIN, que se audita), `BloqueoService` (intentos fallidos y bloqueo automático de 15 min tras 5; bloqueo y desbloqueo manual del ADMIN; audita fallos, bloqueos y desbloqueos), `AuditoriaService` (registra eventos en la transacción de la acción; lectura solo del ADMIN, decisiones 17 y 58), `UsuarioService` (registro con código de invitación, jugadores, alta de entrenadores por el ADMIN con `debeCambiarPassword`; contraseña de 10 como mínimo), `CodigoInvitacionService` (generar, listar y revocar los códigos del entrenador; validar y marcar como usado en el registro), `EjercicioService` (catálogo), `AccesoJugadorService` (propiedad, decisión 41; el ADMIN lee sin verificarla y no escribe, decisión 13), `PlanService` (lectura del plan), `EdicionPlanService` (edición del plan, configuración de ejercicios y semanas), `ResultadoService` (registro de resultados; audita el alta de RM cuando sube), `RegistroRMService` (lectura y carga de RM; audita cada alta), `ProgresoService` (resumen del día, historial y estadísticas), `PlantillaService` (crear, listar y leer plantillas: las crea su entrenador; lista las propias y el ADMIN todas; lee su entrenador o el ADMIN; reglas de campos por tipo de carga y ejercicio base por defecto), `EdicionPlantillaService` (edición de plantillas, solo su entrenador: borrar, renombrar; agregar, quitar y mover semanas, días, ejercicios y series; renombrar un día, cambiar la observación de un ejercicio y reemplazar una serie; renumera sin huecos semanas, ejercicios y series; los días conservan su número de 1 a 7), `AsignacionPlanService` (asigna una plantilla a uno o varios jugadores del entrenador dueño: verifica todos antes de escribir, desactiva el plan activo anterior y hace `flush` antes de insertar la copia; decisión 72), `PlanAsignadoService` (lectura del plan activo, la lista y un plan por id: el jugador, su entrenador y el ADMIN; kilos con el RM según la fecha y "hoy" del `Clock`), `EdicionPlanAsignadoService` (edición del plan asignado, solo su entrenador: las operaciones de las plantillas salvo borrar el plan y mover un día; plan inactivo 409; reutiliza `PlantillaService.validar` y `limpiar`; decisión 73), `MovimientoDiaService` (mover un día del plan asignado, T29: cambia solo `fechaActual`; el propio jugador, nunca a una fecha pasada ni desde un día pasado (400) ni un día que movió el entrenador (409), ni un día con resultados (400, T30); su entrenador, a cualquier fecha, y el día queda fijado; "hoy" del `Clock`; plan inactivo 409), `ResultadoPlanService` (resultado de una serie del plan asignado, T30, decisión 75: lo escribe solo el propio jugador; alta en un día de hoy o pasado según su `fechaActual` (futuro 400), una vez por serie (409, también si lo frena el `UNIQUE`); edición y borrado hasta 7 días después de la carga (400 después); plan inactivo 409; el RM sube solo con 1 repetición sin parte 2 y más peso que el vigente, con fecha de hoy y `ALTA_RM` en la auditoría; borrar o editar no lo baja) | Existe; crece en el paso 3 |
| `util` | `CalculadoraEntrenamiento` (kilos, redondeo) | Existe |
| `init` | `DatosIniciales` (ejercicios del CSV), `PrimerAdmin` (primer ADMIN desde `ADMIN_EMAIL` y `ADMIN_PASSWORD`, con `debeCambiarPassword`; sin ellas no lo crea; decisión 6) | Existe (T14) |
| `api` | `@RestController` nuevos (`AuthController`, `YoController`, `UsuarioController`, `CodigoInvitacionController`, `EjercicioController`, `DiaController`, `SemanaController`, `ResultadoController`, `RMController`, `ProgresoController`, `AuditoriaController`, `PlantillaController`, `PlanAsignadoController`, `ResultadoPlanController`) y `ApiExceptionHandler` (solo para este paquete) | Existe (T2) |
| `dto` | Records de request y response (`LoginRequest`, `LoginResponse` (con `refreshToken`), `RefreshTokenRequest`, `UsuarioResponse` (con `apellido`), `RegistroRequest` (con `apellido` y `codigo`, sin `rol`), `CodigoInvitacionResponse` (con el enum `Estado`), `CrearJugadorRequest`, `CrearEntrenadorRequest`, `CambiarPasswordRequest`, `ResetPasswordRequest`, `EjercicioResponse`, `CrearEjercicioRequest`, `DiaResumenResponse`, `DiaDetalleResponse`, `EjercicioDelDiaResponse`, `BloqueResponse`, `SerieResponse`, `RenombrarDiaRequest`, `AgregarEjercicioRequest`, `MoverEjercicioRequest`, `SemanaResponse`, `ConfiguracionEjercicioRequest`, `ResultadoSerieRequest`, `ResultadoSerieResponse`, `CargarRMRequest`, `RegistroRMResponse`, `RMEjercicioResponse`, `ResumenDiaResponse`, `EstadisticasJugadorResponse`, `ResultadoHistorialResponse`, `HistorialEjercicioResponse`, `EventoAuditoriaResponse`, `CrearPlantillaRequest` y `PlantillaResponse` (con records anidados `Semana`, `Dia`, `Ejercicio`, `Serie`), `PlantillaResumenResponse`, `RenombrarPlantillaRequest`, `RenombrarDiaPlantillaRequest`, `ObservacionEjercicioPlantillaRequest`, `MoverPosicionRequest`, `MoverDiaPlantillaRequest`; la edición reutiliza los records anidados de `CrearPlantillaRequest`; `AsignarPlantillaRequest`, `PlanAsignadoResumenResponse`, `PlanAsignadoResponse` (con records anidados `Semana`, `Dia` con `fechaOriginal` y `fechaActual`, `Ejercicio` y `Serie` con `kilos`), `PlanAsignadoListaResponse`; la edición del plan asignado reutiliza los requests de plantillas; `MoverDiaPlanRequest` (`{fecha}`); `PlanAsignadoResponse.Serie` lleva `hecha` y `resultado` (record anidado `Resultado`, null sin resultado); `ResultadoPlanRequest` (`{peso, repeticiones, repeticionesParte2?, duracionSegundos?, alturaSaltoCm?}`), `ResultadoPlanResponse` (con `fecha`, `registradoEn` y `rmActualizado`)) | Existe (T2, T4, T5, T6, T7, T8, T9, T11, T15, T16, T17, T18, T19, T21, T25, T26, T27, T28, T29, T30) |
| `service.mapper` | Mappers manuales entidad → DTO (decisión 39): `UsuarioMapper`, `CodigoInvitacionMapper` (estado del código), `EjercicioMapper`, `DiaMapper` (kilos con RM vigente), `SemanaMapper`, `ResultadoMapper`, `RegistroRMMapper` (RM vigente e historial por ejercicio), `ProgresoMapper` (resultados del historial, con el ejercicio del día en NULL), `AuditoriaMapper`, `PlantillaMapper` (detalle completo y resumen), `PlanAsignadoMapper` (resumen, lista y plan completo; kilos según el tipo de carga, con el % en % y el redondeo de la decisión 30; RM según la fecha del día, decisión 29; serie hecha con su resultado, decisión 33, y el `ResultadoPlanResponse`, T30) | Existe (T2, T5, T6, T7, T9, T11, T17, T21, T25, T27, T28, T30) |
| `service.excepcion` | Excepciones de dominio (decisión 40): `DatosInvalidos`, `AccesoDenegado`, `RecursoNoEncontrado`, `Conflicto` | Existe (T2) |
| `security` | `UsuarioAutenticado`, `UsuarioPrincipal` (principal con id), `JwtAUsuarioPrincipal` (convierte el `Jwt` validado en `UsuarioPrincipal`, sin ir a la base), `RespuestaProblemaJson` (401/403 de `/api/**` en `ProblemDetail`) | Existe (T2, T15) |

Dependencias permitidas: `api → service → repository`. `api` no depende de `repository` ni de clases `@Entity` (lo verifica ArchUnit desde T2).

## Modelo actual

`Usuario` (con `apellido`, `Rol`: `JUGADOR`, `ENTRENADOR`, `ADMIN`, y `debeCambiarPassword`), `Ejercicio`, `Entrenamiento` (día), `EjercicioEntrenamiento` (ejercicio del día), `BloqueCarga`, `SemanaEntrenamiento`, `ResultadoSerie`, `RegistroRM`, `RefreshToken` (hash del token, vencimiento y revocación), `CodigoInvitacion` (código en claro, entrenador, vencimiento, uso y revocación), `EventoAuditoria` (tipo `TipoEventoAuditoria`, actor nullable, afectado, fecha y detalle).

Modelo nuevo de planes (T25; convive con el viejo hasta T33, decisión 69): `Plantilla` (entrenador, nombre, `creadaEn`) > `PlantillaSemana` (número desde 1) > `PlantillaDia` (número de 1 a 7, nombre opcional) > `PlantillaEjercicio` (ejercicio, orden, observación) > `PlantillaSerie` (orden, `TipoCarga`: `PORCENTAJE_RM`, `KILOS_FIJOS` o `SIN_CARGA`; repeticiones, con `repeticionesParte2` opcional, o segundos; `porcentajeRm` en % y `ejercicioBase` en `PORCENTAJE_RM`; `kilos` en `KILOS_FIJOS`). Las partes se guardan en cascada desde `Plantilla` (`PlantillaRepository`). Los métodos de quitar y mover (T26) renumeran semanas, ejercicios y series 1, 2, … y `orphanRemoval` borra lo quitado.

Plan asignado (T27, decisión 72): `PlanAsignado` (jugador, `plantillaId` de origen como columna simple, nombre, `fechaInicio`, `activo`, `asignadoEn`) > `PlanAsignadoSemana` > `PlanAsignadoDia` (número de 1 a 7, nombre, `fechaOriginal` y `fechaActual`) > `PlanAsignadoEjercicio` > `PlanAsignadoSerie`, con los mismos campos que la plantilla. `PlanAsignado.desde(...)` copia la plantilla completa y calcula la fecha de cada día (decisión 22); se guarda en cascada (`PlanAsignadoRepository`). Los métodos de edición (T28) son los de las plantillas salvo mover un día: renumeran semanas, ejercicios y series sin huecos; un día nuevo toma la fecha de la fórmula, y al renumerar una semana sus días recalculan `fechaOriginal` y corren `fechaActual` los mismos días (decisión 73), también la de un día movido. `PlanAsignadoDia.mover(fecha, porEntrenador)` cambia solo `fechaActual` (T29); si lo mueve el entrenador, marca `movidoPorEntrenador` y el jugador ya no lo mueve (decisión 24).

Resultados del plan asignado (T30, decisión 75): `ResultadoSeriePlan` (serie, jugador, ejercicio, `fecha` = la `fechaActual` del día, `registradoEn` = instante de la carga, peso, repeticiones, `repeticionesParte2`, `duracionSegundos`, `alturaSaltoCm`; `cargar(...)` reemplaza los valores). Uno por serie. Si el entrenador quita la serie, la base deja `serie` en NULL y el resultado queda como historial del jugador y el ejercicio (`ResultadoSeriePlanRepository`: por serie, por plan y si un día tiene resultados).

El resto del modelo objetivo de la v1 (retención y anonimización de la auditoría) se construye en el paso 5 (sección 5 de `DECISIONS.md`).

## Migraciones

| Versión | Contenido | Estado |
|---|---|---|
| V1 | Esquema inicial | Hecha |
| V2 | FK `resultado_serie.ejercicio_entrenamiento_id` con `ON DELETE SET NULL`, índice sobre la columna | Hecha (T10) |
| V3 | Rol `ADMIN` en el `CHECK` `ck_usuario_rol`; columna `usuario.debe_cambiar_password` (`NOT NULL DEFAULT false`) | Hecha (T14) |
| V4 | Tabla `refresh_token` (`usuario_id` FK, `token_hash` `UNIQUE`, `creado_en`, `vence_en`, `revocado_en`), índice por `usuario_id` | Hecha (T16) |
| V5 | Columna `usuario.apellido` (nullable); tabla `codigo_invitacion` (`codigo` `UNIQUE`, `entrenador_id` FK, `creado_en`, `vence_en`, `usado_por_id` FK, `usado_en`, `revocado_en`), índice por `entrenador_id` | Hecha (T17) |
| V6 | Columnas `usuario.intentos_fallidos` (`NOT NULL DEFAULT 0`), `usuario.bloqueado_hasta` (nullable) y `usuario.bloqueo_manual` (`NOT NULL DEFAULT false`) | Hecha (T20) |
| V7 | Tabla `evento_auditoria` (`tipo` con `CHECK` `ck_evento_auditoria_tipo`, `actor_id` FK nullable, `afectado_id` FK, `fecha`, `detalle` nullable), índice por `fecha` | Hecha (T21) |
| V8 | `usuario.email` `NOT NULL` e índice único `ux_usuario_email` sobre `lower(email)` | Hecha (T23) |
| V9 | Tablas `plantilla` (`entrenador_id` FK, índice), `plantilla_semana` (`numero` ≥ 1, único en la plantilla), `plantilla_dia` (`numero` de 1 a 7, único en la semana), `plantilla_ejercicio` (`ejercicio_id` FK, `orden` único en el día) y `plantilla_serie` (`orden` único en el ejercicio; `CHECK` del tipo de carga y de sus campos, de repeticiones o segundos uno solo y de `repeticiones_parte2` solo con repeticiones; `ejercicio_base_id` FK) | Hecha (T25) |
| V10 | `uq_plantilla_semana_numero`, `uq_plantilla_ejercicio_orden` y `uq_plantilla_serie_orden` pasan a `DEFERRABLE INITIALLY DEFERRED` (se comprueban al confirmar, para renumerar); `uq_plantilla_dia_numero` queda inmediata | Hecha (T26) |
| V11 | Tablas `plan_asignado` (`jugador_id` FK, `plantilla_id` FK `ON DELETE SET NULL`, `fecha_inicio`, `activo`, `asignado_en`; índices por jugador y plantilla e índice único parcial `ux_plan_asignado_activo` sobre `jugador_id` `WHERE activo`), `plan_asignado_semana`, `plan_asignado_dia` (con `fecha_original` y `fecha_actual`), `plan_asignado_ejercicio` y `plan_asignado_serie`, con los `CHECK` de V9; `UNIQUE` de número de semana y de orden de ejercicio y serie diferidos como en V10, el del día inmediato | Hecha (T27) |
| V12 | Columna `plan_asignado_dia.movido_por_entrenador` (`boolean NOT NULL DEFAULT false`): un día cuya fecha cambió el entrenador ya no lo mueve el jugador | Hecha (T29) |
| V13 | Tabla `resultado_serie_plan` (`serie_id` FK a `plan_asignado_serie` con `ON DELETE SET NULL` y `UNIQUE`, `jugador_id` y `ejercicio_id` FK con índice, `fecha`, `registrado_en`, `peso`, `repeticiones`, `repeticiones_parte2`, `duracion_segundos`, `altura_salto_cm`; `CHECK` de valores ≥ 0) | Hecha (T30) |

## Endpoints de la API (paso 3)

Roles de acceso según la decisión 41: "Lectura" = el jugador, su entrenador o el ADMIN (decisión 13, desde T18); "Escritura del plan" = su entrenador; "Escritura propia" = el propio jugador.

La columna "Reemplaza a" es histórica: nombra la ruta web (borrada en T13) que cada endpoint reemplazó.

| Método y ruta | Acceso | Reemplaza a | Tarea |
|---|---|---|---|
| `POST /api/auth/login` | Público | `formLogin` (borrado en T13) | T15 ✅ |
| `POST /api/auth/refresh` | Público (con refresh token) | — | T16 ✅ |
| `POST /api/auth/logout` | Público (con refresh token), siempre 204 | — | T16 ✅ |
| `GET /api/yo` | Autenticado | Datos de `WebModelAdvice` | T2 ✅ |
| `POST /api/yo/password` | Autenticado (también con `debeCambiarPassword`); 200 con par nuevo, 400 actual incorrecta o nueva corta | — | T19 ✅ |
| `POST /api/registro` | Público (con código de invitación; crea siempre un JUGADOR) | `POST /registro` | T4 ✅, T17 ✅ |
| `POST /api/codigos-invitacion` | ENTRENADOR | — | T17 ✅ |
| `GET /api/codigos-invitacion` | ENTRENADOR (los propios) | — | T17 ✅ |
| `POST /api/codigos-invitacion/{id}/revocar` | ENTRENADOR (los propios; ajeno o inexistente 404, usado 409) | — | T17 ✅ |
| `POST /api/entrenadores` | ADMIN (contraseña temporal, `debeCambiarPassword`; 409 email repetido) | — | T18 ✅ |
| `POST /api/usuarios/{id}/reset-password` | ADMIN (contraseña temporal, `debeCambiarPassword`, revoca sus refresh tokens; 204, 400, 404) | — | T19 ✅ |
| `POST /api/usuarios/{id}/bloquear` | ADMIN (bloqueo manual, revoca sus refresh tokens; 204, 400 a sí mismo, 404) | — | T20 ✅ |
| `POST /api/usuarios/{id}/desbloquear` | ADMIN (levanta el bloqueo manual y el automático; 204, 404) | — | T20 ✅ |
| `GET /api/auditoria` | ADMIN (lista completa, del evento más nuevo al más viejo) | — | T21 ✅ |
| `GET /api/jugadores` | ENTRENADOR | `GET /jugadores` | T4 ✅ |
| `POST /api/jugadores` | ENTRENADOR | `POST /jugadores/nuevo` | T4 ✅ |
| `GET /api/jugadores/{id}` | Lectura | `GET /jugadores/{id}` | T4 ✅ |
| `GET /api/ejercicios`, `GET /api/ejercicios/{id}` | Autenticado | `GET /ejercicios` | T5 ✅ |
| `POST /api/ejercicios` | ENTRENADOR | `POST /ejercicios/nuevo` | T5 ✅ |
| `GET /api/jugadores/{id}/dias` | Lectura | `GET /` | T6 ✅ |
| `GET /api/jugadores/{id}/dias/{dia}` | Lectura | `GET /dia/{n}` (y los cálculos de `dia.html`) | T6 ✅ |
| `PATCH /api/jugadores/{id}/dias/{dia}` | Escritura del plan | `POST /dia/{dia}/editar` | T7 ✅ |
| `POST /api/jugadores/{id}/dias/{dia}/ejercicios` | Escritura del plan | `POST /dia/{dia}/ejercicios/agregar` | T7 ✅ |
| `DELETE /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}` | Escritura del plan | `POST …/eliminar` | T7 ✅ |
| `POST /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}/mover` | Escritura del plan | `POST …/subir` y `…/bajar` | T7 ✅ |
| `PUT /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}/configuracion` | Escritura del plan | `GET` y `POST …/configurar` | T8 ✅ |
| `POST /api/jugadores/{id}/semanas` | Escritura del plan | `POST /semana/nueva` | T7 ✅ |
| `POST /api/jugadores/{id}/dias/{dia}/resultados` | Escritura propia | `POST …/resultado` | T9 ✅ |
| `GET /api/jugadores/{id}/rm` | Lectura | `GET /jugadores/{id}/rm`, `GET /perfil`, `GET /ejercicios/{id}/rm` | T9 ✅ |
| `POST /api/jugadores/{id}/rm` | Escritura propia | `POST /perfil/rm`, `POST /ejercicios/{id}/rm` | T9 ✅ |
| `GET /api/jugadores/{id}/dias/{dia}/resumen` | Lectura | `GET /dia/{dia}/resumen` | T11 ✅ |
| `GET /api/jugadores/{id}/resultados` | Lectura | `GET /historial` | T11 ✅ |
| `GET /api/jugadores/{id}/estadisticas` | Lectura | `GET /jugadores/{id}/estadisticas` | T11 ✅ |
| `GET /api/jugadores/{id}/ejercicios/{ejercicioId}/historial` | Lectura | `GET /ejercicios/{id}/historial` | T11 ✅ |
| `POST /api/plantillas` | ENTRENADOR (201 con la plantilla completa; 400, 404 de ejercicio o base inexistente, 403 de ADMIN y JUGADOR) | — | T25 ✅ |
| `GET /api/plantillas` | ENTRENADOR (las propias) y ADMIN (todas), de la más nueva a la más vieja; 403 JUGADOR | — | T25 ✅ |
| `GET /api/plantillas/{id}` | Su entrenador o ADMIN; 403 otro entrenador y JUGADOR; 404 | — | T25 ✅ |
| `DELETE /api/plantillas/{id}` | Su entrenador (204, con todas sus partes); 403 otro entrenador, ADMIN y JUGADOR; 404 | — | T26 ✅ |
| `PATCH /api/plantillas/{id}` | Renombrar; su entrenador (200 con la plantilla completa; 400 nombre vacío) | — | T26 ✅ |
| `POST /api/plantillas/{id}/semanas` | Agregar una semana al final con sus partes (201) | — | T26 ✅ |
| `DELETE /api/plantillas/{id}/semanas/{semanaId}` | Quitar; las demás se renumeran | — | T26 ✅ |
| `POST /api/plantillas/{id}/semanas/{semanaId}/mover` | `{posicion}` de 1 a n; renumera | — | T26 ✅ |
| `POST /api/plantillas/{id}/semanas/{semanaId}/dias` | Agregar un día (201); número de 1 a 7 libre en la semana | — | T26 ✅ |
| `DELETE /api/plantillas/{id}/dias/{diaId}` | Quitar; los demás días conservan su número | — | T26 ✅ |
| `POST /api/plantillas/{id}/dias/{diaId}/mover` | `{numero}` de 1 a 7, libre (400 si está ocupado) | — | T26 ✅ |
| `PATCH /api/plantillas/{id}/dias/{diaId}` | Renombrar el día; vacío o null borra el nombre | — | T26 ✅ |
| `POST /api/plantillas/{id}/dias/{diaId}/ejercicios` | Agregar un ejercicio al final con sus series (201) | — | T26 ✅ |
| `DELETE /api/plantillas/{id}/ejercicios/{ejercicioId}` | Quitar; renumera | — | T26 ✅ |
| `POST /api/plantillas/{id}/ejercicios/{ejercicioId}/mover` | `{posicion}` de 1 a n; renumera | — | T26 ✅ |
| `PATCH /api/plantillas/{id}/ejercicios/{ejercicioId}` | `{observacion}`; vacía o null la borra | — | T26 ✅ |
| `POST /api/plantillas/{id}/ejercicios/{ejercicioId}/series` | Agregar una serie al final (201), con las reglas de la decisión 70 | — | T26 ✅ |
| `DELETE /api/plantillas/{id}/series/{serieId}` | Quitar; renumera | — | T26 ✅ |
| `POST /api/plantillas/{id}/series/{serieId}/mover` | `{posicion}` de 1 a n; renumera | — | T26 ✅ |
| `PUT /api/plantillas/{id}/series/{serieId}` | Reemplazar carga y volumen; conserva el orden | — | T26 ✅ |
| `POST /api/plantillas/{id}/asignaciones` | Su entrenador, a sus jugadores (201 con un resumen por plan; 400 lista vacía, repetido o sin fecha; 403 otro entrenador, ADMIN, JUGADOR y jugador ajeno; 404 plantilla o jugador). Todo o nada; desactiva el plan activo anterior (decisión 72) | — | T27 ✅ |
| `GET /api/jugadores/{id}/plan` | Lectura. El plan activo completo: fechas de cada día y kilos de cada serie con el RM según la fecha; 404 sin plan activo (decisión 73) | — | T28 ✅ |
| `GET /api/jugadores/{id}/planes` | Lectura. Todos sus planes, del más nuevo al más viejo, sin sus partes y con `activo` | — | T28 ✅ |
| `GET /api/jugadores/{id}/planes/{planId}` | Lectura. Un plan completo, también inactivo; 404 de un plan de otro jugador | — | T28 ✅ |
| `PATCH /api/jugadores/{id}/planes/{planId}` | Escritura del plan. Renombrar (400 nombre vacío) | — | T28 ✅ |
| `POST /api/jugadores/{id}/planes/{planId}/semanas` | Agregar una semana al final con sus partes (201); sus días toman la fecha de su número | — | T28 ✅ |
| `DELETE /api/jugadores/{id}/planes/{planId}/semanas/{semanaId}` | Quitar; renumera y corre las fechas de los días | — | T28 ✅ |
| `POST /api/jugadores/{id}/planes/{planId}/semanas/{semanaId}/mover` | `{posicion}` de 1 a n; renumera y corre las fechas | — | T28 ✅ |
| `POST /api/jugadores/{id}/planes/{planId}/semanas/{semanaId}/dias` | Agregar un día (201); número de 1 a 7 libre, con la fecha de la fórmula | — | T28 ✅ |
| `DELETE /api/jugadores/{id}/planes/{planId}/dias/{diaId}` | Quitar; los demás días conservan su número y su fecha | — | T28 ✅ |
| `PATCH /api/jugadores/{id}/planes/{planId}/dias/{diaId}` | Renombrar el día; vacío o null borra el nombre | — | T28 ✅ |
| `POST /api/jugadores/{id}/planes/{planId}/dias/{diaId}/mover` | Mover un día: `{fecha}` cambia `fechaActual` (`fechaOriginal` y el número no cambian) y responde 200 con el plan completo. Lo mueven el propio jugador (a una fecha pasada o desde un día pasado, 400; un día que movió el entrenador, 409) o su entrenador (a cualquier fecha; vale la suya). El ADMIN, otro jugador y un entrenador ajeno reciben 403; un plan inactivo da 409. Un día con resultados ya no lo mueve el jugador (400, T30) | — | T29 ✅ |
| `POST /api/jugadores/{id}/planes/{planId}/dias/{diaId}/ejercicios` | Agregar un ejercicio al final con sus series (201) | — | T28 ✅ |
| `DELETE /api/jugadores/{id}/planes/{planId}/ejercicios/{ejercicioId}` | Quitar; renumera | — | T28 ✅ |
| `POST /api/jugadores/{id}/planes/{planId}/ejercicios/{ejercicioId}/mover` | `{posicion}` de 1 a n; renumera | — | T28 ✅ |
| `PATCH /api/jugadores/{id}/planes/{planId}/ejercicios/{ejercicioId}` | `{observacion}`; vacía o null la borra | — | T28 ✅ |
| `POST /api/jugadores/{id}/planes/{planId}/ejercicios/{ejercicioId}/series` | Agregar una serie al final (201), con las reglas de la decisión 70 | — | T28 ✅ |
| `DELETE /api/jugadores/{id}/planes/{planId}/series/{serieId}` | Quitar; renumera | — | T28 ✅ |
| `POST /api/jugadores/{id}/planes/{planId}/series/{serieId}/mover` | `{posicion}` de 1 a n; renumera | — | T28 ✅ |
| `PUT /api/jugadores/{id}/planes/{planId}/series/{serieId}` | Reemplazar carga y volumen; conserva el orden | — | T28 ✅ |
| `POST /api/jugadores/{id}/planes/{planId}/series/{serieId}/resultado` | Escritura propia. Registrar el resultado de la serie (201 con `rmActualizado`); día futuro o datos inválidos 400; serie ya registrada 409 (decisión 75) | `POST …/dias/{dia}/resultados` (modelo viejo) | T30 ✅ |
| `PUT /api/jugadores/{id}/planes/{planId}/series/{serieId}/resultado` | Escritura propia. Editar (200 con `rmActualizado`) hasta 7 días después de la carga; después 400; sin resultado 404 | — | T30 ✅ |
| `DELETE /api/jugadores/{id}/planes/{planId}/series/{serieId}/resultado` | Escritura propia. Borrar (204) hasta 7 días después de la carga; el RM que subió se queda | — | T30 ✅ |

Edición de plantillas (T26): escribe solo su entrenador; otro entrenador, el ADMIN y un jugador reciben 403; plantilla o parte inexistente (o de otra plantilla), 404. Salvo el DELETE de la plantilla, responden con la plantilla completa.

Edición del plan asignado (T28, decisión 73): escribe solo el entrenador del jugador; el ADMIN, el jugador y otro entrenador reciben 403; un plan inactivo, 409; jugador, plan o parte inexistente (o de otro plan o de otro jugador), 404. Responden con el plan completo, con fechas y kilos. No se borra el plan ni se mueve un día (T29). Editar el plan no cambia la plantilla de origen.

Resultados del plan asignado (T30, decisión 75): los escribe solo el propio jugador; su entrenador, el ADMIN y otro jugador reciben 403; un plan inactivo, 409; jugador, plan o serie inexistente (o de otro plan o de otro jugador), 404. La lectura va con el plan: cada serie lleva `hecha` y su `resultado`.

Rutas públicas además de `/api/registro`, `/api/auth/login`, `/api/auth/refresh` y `/api/auth/logout`: `/v3/api-docs/**` y `/swagger-ui/**`. Cualquier otra ruta fuera de `/api/**` da 401 sin credenciales y 404 con credenciales, sin redirect. Con `debeCambiarPassword=true` en el access token, todo `/api/**` autenticado da 403 salvo `POST /api/yo/password` (decisión 15). En producción Swagger se apaga por propiedad (`springdoc.api-docs.enabled=false`, `springdoc.swagger-ui.enabled=false`).

En Swagger cada endpoint tiene resumen, sus códigos de respuesta y los errores como `ProblemDetail` (`OpenApiConfig.erroresComoProblemDetail`). Los requests de configuración, resultado y mover llevan un ejemplo (T12).

## Tests

| Ruta | Qué es |
|---|---|
| `support/PostgresTestcontainersConfig` | PostgreSQL temporal para los tests de integración |
| `support/ApiTest` | Base para tests de API: MockMvc, Testcontainers, `@Transactional`; helpers `como(usuario)` (era para la web; hoy sin uso) y `conCredenciales(usuario)` (access token real emitido por `LoginService`, `Authorization: Bearer`) y `conToken(token)` |
| `support/DatosDePrueba` | Crea entrenador, jugador, ejercicio y día con ejercicio |
| `config/SeguridadRutasTest` | Sin interfaz web: rutas fuera de `/api/**` dan 401 sin `Location` (sin redirect a `/login`), 404 con token, `POST /logout` no existe y Swagger UI es público |
| `config/OpenApiTest` | `GET /v3/api-docs` público y con el esquema `bearer` (JWT), sin `basic`; cada operación de `/api/**` con resumen, código de éxito, 401 (salvo el registro y el logout), login, refresh y logout públicos (sin requisito de seguridad) y errores como `ProblemDetail`; los GET sin 400 ni 409; 78 operaciones; la descripción documenta el 403 por `debeCambiarPassword` |
| `config/ZonaHorariaConfigTest` | El bean `Clock` usa `America/Argentina/Buenos_Aires` por defecto, toma la zona de `app.zona-horaria` y con una zona inválida el contexto no arranca |
| `ArquitecturaTest` | ArchUnit: `api` no depende de `repository` ni de clases `@Entity` |
| `api/UsuarioControllerTest` | Registro con código: 201 crea un JUGADOR del entrenador del código, con apellido y sus 5 días, y el código queda usado; un `rol` en el request se ignora; código reusado, vencido, revocado o inexistente, contraseña de 9 y sin apellido dan 400 sin crear el usuario; 409 sin usar el código. Listado por nombre, alta de jugador con sus 5 días (contraseña de 10) y lectura con 403 y 404. Alta de entrenador: 201 con `debeCambiarPassword` y sin días, 400, 409, 403 de ENTRENADOR y JUGADOR, 401; el entrenador creado hace login, recibe 403 al generar un código, cambia la contraseña y con el token nuevo lo genera |
| `api/PasswordControllerTest` | Cambio de contraseña: 200 con par nuevo que sirve, login con la nueva y no con la vieja, el refresh token anterior da 401; actual incorrecta y nueva corta dan 400 sin cambiar; 401 sin token. Con `debeCambiarPassword=true`: claim en el token, 403 en `/api/yo`, `/api/jugadores` y códigos; el refresh funciona y conserva la restricción; logout 204; el cambio vuelve a dar acceso y el flag queda en `false`. Reset: 204, flag en `true`, hash de la temporal, el refresh token anterior da 401 y el login con la temporal queda limitado; 403 de ENTRENADOR y JUGADOR, 404, 400 con temporal corta, 401 |
| `api/BloqueoControllerTest` | Bloqueo automático: 5 fallos bloquean 15 min y el login correcto da 401 sin sumar intentos; al vencer vuelve a entrar; un login correcto reinicia el contador; un email inexistente da 401 sin errores; el refresh de un bloqueado da 401. Bloqueo manual: 204, después login y refresh dan 401; idempotente; desbloquear devuelve el acceso y levanta un automático vigente; 403 de ENTRENADOR y JUGADOR, 404, 400 al bloquearse a sí mismo, 401 |
| `service/BloqueoServiceTest` | Unitarios Mockito: `Usuario.estaBloqueado`; `registrarFallo` (suma, el 5.º bloquea 15 min y reinicia, email inexistente no cuenta); `registrarExito` (reinicia; sin fallos no guarda); `bloquear` (marca y revoca; 403, 404, 400 a sí mismo); `desbloquear` (limpia todo; 403, 404); cada fallo, bloqueo y desbloqueo se audita y los caminos de error no |
| `api/AuditoriaControllerTest` | Login fallido (sin actor), 5 fallos con el bloqueo automático, bloqueo manual, desbloqueo, reset y altas de RM (carga y resultado que supera el RM, con detalle) quedan con actor, tipo, afectado y fecha; un email inexistente y una acción rechazada no dejan evento; el ADMIN lee del más nuevo al más viejo; 403 de ENTRENADOR y JUGADOR; 401 |
| `service/AuditoriaServiceTest` | Unitarios Mockito: `registrar` (tipo, actor o sin actor, afectado, fecha, detalle); `listar` del ADMIN en orden y 403 de ENTRENADOR y JUGADOR |
| `service/PasswordServiceTest` | Unitarios Mockito: `cambiar` (guarda la nueva, flag en `false`, revoca los refresh tokens; actual incorrecta o ausente y nueva corta dan 400 sin cambios) y `resetear` (temporal, flag en `true`, revoca; 403 de ENTRENADOR y JUGADOR, 404, 400 sin cambios); el reset se audita y el cambio y los errores no |
| `service/UsuarioServiceTest` | Unitarios Mockito de cada rama de validación de `registrar` (con el código vigente, el jugador del entrenador del código y el código marcado) y `crearJugador`, de `crearEntrenador` (403 de ENTRENADOR y JUGADOR, 400, 409, `debeCambiarPassword`) y del 403 de `listarJugadores`; si el índice único rechaza el `saveAndFlush`, las tres altas dan 409 (sin crear días ni usar el código) |
| `api/AdminAccesoControllerTest` | El ADMIN lee `GET /api/jugadores/{id}`, el plan, el RM, los resultados y el progreso de cualquier jugador; 404 de uno inexistente; 403 sin cambios al editar el plan o cargar un resultado o un RM |
| `api/CodigoInvitacionControllerTest` | Códigos: generar 201 (10 caracteres, vence a los 7 días), listar solo los propios del más nuevo al más viejo, revocar 200 (y de nuevo 200), 403 de JUGADOR y ADMIN en los tres, 404 de uno ajeno o inexistente, 409 de uno usado, 401 sin token |
| `service/CodigoInvitacionServiceTest` | Unitarios Mockito: generar (403, alfabeto y largo, 7 días, reintento ante colisión), listar con estados, revocar (404, 409, idempotente con revocado o vencido), `vigente` (normaliza; inexistente, vencido, usado y revocado con el mismo 400) y `marcarUsado` con 0 filas da 400 |
| `api/EjercicioControllerTest` | Catálogo: listado y detalle sin `foto` ni `video`, 401, 404; alta con 201, 400, 409 sin distinguir mayúsculas y 403 de un jugador |
| `service/EjercicioServiceTest` | Unitarios Mockito de listar, obtener (404) y cada rama de `crear` (trim, 400, 409, 403) |
| `api/AuthControllerTest` | Login: 200 con token de 15 min (`sub` = id, `rol`, `expiraEn` 900) que sirve en `/api/yo`; 401 con el mismo `detail` para contraseña incorrecta, email inexistente y usuario inactivo. `/api/yo` da 401 `ProblemDetail` con token vencido, mal firmado, sin prefijo `Bearer` y con HTTP Basic válido. Refresh token: el login lo devuelve y en la base queda solo su hash, con vencimiento a 7 días; el refresh devuelve un par nuevo que sirve, rota (el nuevo sirve, el viejo no) y reutilizar uno usado revoca todos los del usuario; vencido, inexistente, sin token y de usuario inactivo dan 401; el logout da 204, revoca el token y da 204 con uno inexistente |
| `service/RefreshTokenServiceTest` | Unitarios Mockito de la rotación: emite uno nuevo y guarda su hash; si otro pedido lo rotó primero o ya estaba revocado, revoca todos y no emite |
| `api/YoControllerTest` | `GET /api/yo`: 401 sin credenciales; 200 con Bearer |
| `api/DiaControllerTest` | Lectura del plan: jugador propio y su entrenador 200 con kilos y `completada`, 403 de entrenador ajeno y de otro jugador, 404 de día inexistente, lista ordenada y creación idempotente de los 5 días |
| `api/EdicionPlanControllerTest` | Edición del plan: renombrar con trim y 400, agregar 201 y 404, quitar 204 y 404 de un ejercicio de otro jugador, mover con bordes y 400, nueva semana 201 numerada, 403 del JUGADOR y de un entrenador ajeno |
| `api/ConfiguracionEjercicioControllerTest` | Configuración de ejercicio: 200 con el día actualizado y persistido, 400 (más de 5 bloques o series, modo desconocido, % fuera de 0–115, negativos, serie en 0, campo de otro modo), 403 del JUGADOR y de un entrenador ajeno, 404 de día inexistente y de un ejercicio de otro jugador |
| `service/EdicionPlanServiceTest` | Unitarios Mockito de renombrar, agregar, quitar, mover (bordes), configurar (parametrizado por modo, % en tipo distinto de `P`, bloque sin datos, 400 sin cambios) y nueva semana, y de que sin acceso no se toca nada |
| `service/mapper/DiaMapperTest` | Unitarios de kilos (RM faltante, tipo distinto de `P`, serie por tiempo, bloque sin %, redondeo), desempate del RM vigente y conteo de series |
| `api/ResultadoControllerTest` | Resultados: 201 con la serie `completada` en el día, el RM sube si el peso lo supera, 400 (negativos, sin peso o repeticiones, bloque o serie inexistentes), 403 de su entrenador y de otro jugador, 404 (día, ejercicio del día de otro jugador, jugador) y 409 de la misma serie en la semana |
| `api/RMControllerTest` | RM: POST 201 (fecha pasada o de hoy), 400 (peso ≤ 0, sin peso, fecha futura), 403 de un entrenador y de otro jugador, 404 de ejercicio inexistente; GET 200 del jugador y su entrenador con vigente e historial ordenado, desempate por id, 403 y 404 |
| `service/ResultadoServiceTest` | Unitarios Mockito: 409 sin guardar, 400 de bloque o serie inexistentes (también por tiempo), validación de negativos del request, 404, el RM sube solo si el peso supera al vigente (y con repeticiones y peso > 0), RM anterior en el resultado y desempate por id; el alta de RM se audita solo cuando sube |
| `service/RegistroRMServiceTest` | Unitarios Mockito: peso ≤ 0 y fecha futura dan 400 sin guardar, fecha null = hoy, 404 de ejercicio, listado por ejercicio y por nombre, vigente con desempate por id, y sin acceso no se toca nada; cada alta se audita con ejercicio y peso, los errores no |
| `api/ProgresoControllerTest` | Progreso: los 4 endpoints con 200 del jugador y su entrenador, 403 de un entrenador ajeno y de otro jugador, 404 (jugador, ejercicio, día) y 401; escenarios del viejo `HistorialEjercicioSeguridadTest` (sin mezclar jugadores); resumen con una serie registrada; un resultado de un ejercicio quitado del día sigue en el historial |
| `service/ProgresoServiceTest` | Unitarios Mockito con un `ResultadoSerieService` real: 0 series da 0 %, pendientes con mínimo 0, el volumen incluye la parte 2, estadísticas, historial con el ejercicio del día en NULL, 404 y que sin acceso no se consulta nada |
| `service/AccesoJugadorServiceTest` | Unitarios Mockito de la matriz de propiedad: lectura, escritura del plan, escritura propia, 403 y 404; el ADMIN lee (404 igual) y no escribe |
| `api/PlantillaControllerTest` | Plantillas: el entrenador crea una con los tres tipos de carga y la lee completa desde la base (base por defecto, combinadas, segundos); lista solo las suyas de la más nueva a la más vieja; el ADMIN lee cualquiera y lista todas pero no crea (403); 403 de otro entrenador y de un jugador en las tres operaciones; 404 de plantilla, ejercicio y base inexistentes; 400 (nombre, día fuera de 1–7 o repetido, tipo de carga, % fuera de rango, campos de otro tipo, repeticiones y segundos) sin crear nada; 401 |
| `service/PlantillaServiceTest` | Unitarios Mockito: crear el árbol completo (numeración, orden, trim, base por defecto); 403 de ADMIN y JUGADOR; 400 de nombre, día repetido y cada combinación inválida de campos por tipo de carga; 404 de ejercicio y base; sin guardar en los errores; listar (propias, el ADMIN todas, 403 JUGADOR) y obtener (dueño, ADMIN, 403, 404) |
| `api/EdicionPlantillaControllerTest` | Edición de plantillas: cada una de las 17 operaciones con su éxito leído desde la base y los UNIQUE diferidos comprobados (`SET CONSTRAINTS ALL IMMEDIATE`); numeración sin huecos al quitar y mover; los días conservan su número; borrar deja la base sin semanas, días, ejercicios ni series huérfanos; 400 sin cambios; 403 de otro entrenador, del ADMIN y de un jugador en las 17 sin cambios; 404 de plantilla, de parte inexistente o de otra plantilla, de ejercicio y de base; 401 |
| `service/EdicionPlantillaServiceTest` | Unitarios Mockito con un `PlantillaService` real: cada operación con su renumeración; día en su lugar, ocupado o repetido (400); posición fuera de rango (400); trim y borrado de nombre y observación; serie reemplazada con su orden y base por defecto; series inválidas (400); 403 de otro entrenador, ADMIN y JUGADOR sin cambios; 404 de plantilla, parte ajena o inexistente, ejercicio y base |
| `api/AsignacionPlanControllerTest` | Asignación: copia completa leída desde la base (fechas de cada día, tipos de carga, base, orden) con los `UNIQUE` diferidos comprobados; a varios jugadores, una copia para cada uno; editar o borrar la plantilla después no cambia el plan y borrarla deja `plantillaId` en NULL; asignar otro desactiva el anterior y queda uno solo activo; fecha pasada aceptada; 400 (lista vacía, sin lista, sin fecha, null, repetido) sin asignar; 403 de ADMIN, jugador y otro entrenador; jugador ajeno 403 sin asignar a ninguno; 404 de plantilla, jugador inexistente y usuario que no es jugador; 401 |
| `service/AsignacionPlanServiceTest` | Unitarios Mockito: copia completa con fechas de cada día; la copia no comparte objetos con la plantilla; varios jugadores en orden; el plan activo anterior se desactiva y hay `flush` antes de guardar; 403 de ADMIN, JUGADOR, plantilla ajena y jugador ajeno; 404 de plantilla y jugador; 400 de repetido; sin guardar ni desactivar en los errores |
| `api/PlanAsignadoControllerTest` | Plan asignado: el jugador, su entrenador y el ADMIN leen el activo con fechas y kilos (día pasado con el RM de entonces, hoy con el actual, kilos fijos, sin carga y sin RM null); la lista con activo e inactivo y un inactivo por id; 403 de otro entrenador y de otro jugador al leer; 404 sin plan activo, de jugador inexistente y de plan de otro jugador; las 15 operaciones de edición con su éxito leído desde la base y los `UNIQUE` diferidos comprobados (fechas de semanas y días nuevos, renumeración y fechas corridas al quitar y mover semanas, días que conservan número y fecha); editar no cambia la plantilla; 400, 403 (ADMIN, jugador y otro entrenador) y 409 (plan inactivo) sin cambios en las 15; 404 de parte de otro plan, plan, ejercicio y jugador inexistentes; 401. Mover días (T29): el jugador mueve a hoy y a una fecha futura, leído desde la base (`fechaOriginal` sin cambios, `fechaActual` nueva); el entrenador mueve un día y la lectura usa el RM de la fecha nueva; vale la fecha del entrenador y después el jugador recibe 409; 400 (fecha pasada, desde un día pasado, sin fecha), 403 (ADMIN, otro jugador, jugador ajeno, otro entrenador), 409 (plan inactivo) y 404 (día de otro plan, día, plan y jugador inexistentes), sin cambios; 401 |
| `api/ResultadoPlanControllerTest` | Resultados del plan (T30): el jugador registra una serie de hoy, leída desde la base, y el jugador, su entrenador y el ADMIN la ven hecha en el plan; en un día pasado la fecha es la del día; 400 (día futuro, peso negativo o faltante, sin repeticiones, duración negativa) y 409 (serie repetida) sin cambios; el RM sube solo con 1 repetición que supera el vigente, con fecha de hoy y `ALTA_RM` del jugador en la auditoría (8 repeticiones o un peso igual no lo tocan); editar y borrar dentro de los 7 días, y el RM que subió se queda; después de 7 días (con `registrado_en` corrido en la base), 400 sin cambios; sin resultado 404; 403 (entrenador, ADMIN, otro jugador) sin cambios en las tres; 409 de plan inactivo; 404 (serie de otro plan, serie, plan y jugador inexistentes, plan de otro jugador); 401; un día con resultados ya no lo mueve el jugador (400); si el entrenador quita la serie, el resultado queda con la serie en NULL |
| `service/ResultadoPlanServiceTest` | Unitarios Mockito con un `PlanAsignadoService` real y un `Clock` fijo: alta de hoy y de un día pasado (fecha del día); día futuro 400 y vale la `fechaActual`; serie repetida 409 y también si el `UNIQUE` frena el insert; RM que sube con 1 repetición y su auditoría, sin RM previo, y que no sube con 2 repeticiones, combinada, peso igual o 0; edición dentro de los 7 días (último día, en la zona configurada) y que sube el RM; borrado sin tocar el RM; después de 7 días 400 en editar y borrar; sin resultado 404; 403 de entrenador, ADMIN y otro jugador en las tres; 409 de plan inactivo; 404 de serie de otro plan o inexistente, plan ajeno o inexistente y jugador inexistente |
| `service/PlanAsignadoServiceTest` | Unitarios Mockito: activo con kilos según la fecha de cada día; "hoy" del `Clock` en la zona configurada; sin plan activo 404; lista con su estado; un inactivo por id; plan de otro jugador o inexistente 404; sin acceso 403 sin leer planes |
| `service/MovimientoDiaServiceTest` | Unitarios Mockito con un `PlanAsignadoService` real y un `Clock` fijo: el jugador mueve a hoy, a una fecha futura fuera de la semana, a la misma fecha que otro día y de vuelta a la original; a una fecha pasada o desde un día pasado, 400; el entrenador mueve a cualquier fecha y fija el día; el jugador no mueve un día fijado (409) y el entrenador pisa la fecha del jugador; 403 del ADMIN (por la verificación del entrenador), otro jugador y otro entrenador, sin cambios; 409 de plan inactivo; 404 de un día de otro plan o inexistente, un plan inexistente o de otro jugador y un jugador inexistente; un día con resultados no lo mueve el jugador (400) y sí el entrenador |
| `service/EdicionPlanAsignadoServiceTest` | Unitarios Mockito con un `PlanAsignadoService` real: cada operación con su renumeración y sus fechas (semana nueva, día nuevo, quitar y mover semanas); día ocupado o repetido, posición fuera de rango, nombre vacío y serie inválida (400); 403 de ADMIN, JUGADOR y otro entrenador en las 15 sin cambios; 409 de plan inactivo sin cambios; 404 de parte de otro plan o inexistente, plan inexistente o de otro jugador, jugador, ejercicio y base |
| `service/mapper/PlanAsignadoMapperTest` | Unitarios sin base: kilos de cada tipo de carga, redondeo (incluido un caso que pierde precisión con la fracción) y sin RM; RM según la fecha (día pasado con un RM posterior, anterior a todos, hoy, futuro, desempate por id); plan completo con el RM del ejercicio base; una serie con resultado está hecha y lleva su resultado, una sin resultado no |
| `util/CalculadoraEntrenamientoTest` | Unitarios de kilos y redondeo |
| `EliminarEjercicioConHistorialTest` | Integración: quitar un ejercicio del día deja en NULL la referencia de sus resultados y el historial se lee; la FK rechaza un ejercicio del día inexistente |
| `MigracionFkResultadoSerieTest` | Flyway en un esquema aparte: V2 limpia resultados huérfanos y crea la FK |
| `MigracionEmailUnicoTest` | Flyway en un esquema aparte: después de V8, la base rechaza un email repetido en otras mayúsculas y un usuario sin email |
| `MigracionPlantillasTest` | Flyway en un esquema aparte: V9 acepta una serie de cada tipo de carga y rechaza un día fuera de 1–7 o repetido, campos de otro tipo de carga, un tipo desconocido, ninguno o ambos de repeticiones y segundos, y `repeticiones_parte2` sin repeticiones |
| `MigracionPlantillasOrdenDiferidoTest` | Flyway en un esquema aparte: con V9, intercambiar el número de dos semanas choca; con V10, semanas, ejercicios y series lo intercambian en una sentencia, un duplicado sigue rechazado al confirmar y el día sigue inmediato |
| `MigracionPlanesAsignadosTest` | Flyway en un esquema aparte: V11 acepta una serie de cada tipo de carga y rechaza un día fuera de 1–7, campos de otro tipo de carga, repeticiones y segundos juntos, y dos planes activos del mismo jugador; borrar la plantilla deja `plantilla_id` en NULL y conserva el plan |
| `MigracionResultadosPlanTest` | Flyway en un esquema aparte: V13 acepta un solo resultado por serie (`UNIQUE`), la FK rechaza una serie inexistente, el `CHECK` rechaza valores negativos y quitar la serie deja el resultado con `serie_id` en NULL |
| `DatosInicialesTest` | Integración: sin `ADMIN_*` el arranque no crea usuarios fijos ni ADMIN |
| `PrimerAdminTest` | Integración: con las variables crea un único ADMIN activo, con `debeCambiarPassword` y la contraseña en BCrypt; no duplica si ya hay uno; sin variables no crea nada |

Comando: `./mvnw test` (necesita Docker en ejecución).

## Módulos previstos

Sin cliente de consola (decisión 67): el backend sigue siendo un solo módulo Maven. La web del paso 8 consume esta API; dónde vive en el repo se decide junto con su framework.
