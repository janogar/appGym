# Estado actual

En qué punto está el proyecto. Se actualiza al cerrar cada tarea, en el mismo commit.

**Última actualización:** 2026-11-28, al cerrar T39.

## Resumen

- **Paso actual:** 5, endpoints REST por recurso. Paso 4 terminado con T22. Tareas del paso 5 definidas (T23–T40).
- **Tarea actual:** T40, revisión de cobertura, Swagger y merge a `main` (ver `NEXT_ACTION.md`).
- **Rama de trabajo:** `desarrollo`. Al cerrar el paso 4 se mergeó a `main` por fast-forward (decisión 42). `origin/main` ya está en `f4cbf73` (push del 2026-11-27 a las 00:32), así que `deploy.yml` probablemente desplegó: falta confirmar cómo quedó el servidor (ver "Bloqueantes para publicar").
- **Tests:** 680 en verde con `./mvnw test` (Testcontainers, necesita Docker; ver en "Sin paso asignado" el test de zona horaria de T24).
- **La app hoy:** API REST sobre PostgreSQL, sin interfaz (decisión 48): access token JWT (`Bearer`, 15 minutos, `POST /api/auth/login`) y refresh token de 7 días con rotación (`POST /api/auth/refresh` y `/logout`, T16) en una cadena `STATELESS`, solo `/api/**` y Swagger; HTTP Basic se quitó en T15. Tiene `GET /api/yo`, el registro con código de invitación (T17: crea solo jugadores) y los códigos del entrenador, los jugadores (T4), el catálogo de ejercicios (T5) y los RM (T9); la lectura y edición del plan, la configuración de ejercicios, los resultados y el progreso del modelo viejo de días (T6–T9, T11) se borraron en T33. Thymeleaf se eliminó en T13. Desde T14, el rol ADMIN existe y el primer ADMIN se crea desde `ADMIN_EMAIL` y `ADMIN_PASSWORD`; no hay usuarios con contraseña fija. Desde T18, el ADMIN lee los datos de cualquier jugador (no los edita) y da de alta entrenadores (`POST /api/entrenadores`). Desde T19, cada usuario cambia su contraseña (`POST /api/yo/password`), el ADMIN la resetea (`POST /api/usuarios/{id}/reset-password`) y con `debeCambiarPassword=true` todo `/api/**` da 403 salvo el cambio y el logout. Desde T20, 5 logins fallidos seguidos bloquean 15 minutos y el ADMIN bloquea y desbloquea usuarios; un bloqueado no loguea ni renueva tokens. Desde T21, los logins fallidos, los bloqueos y desbloqueos, los resets de contraseña y las altas de RM quedan en la auditoría, que lee solo el ADMIN (`GET /api/auditoria`). Desde T23, la base rechaza un email repetido (sin distinguir mayúsculas) o nulo, y el alta que choca da 409. Desde T24, las fechas de "hoy" salen de `app.zona-horaria` (`ZONA_HORARIA`, por defecto `America/Argentina/Buenos_Aires`) y no de la zona del servidor. Desde T25, el entrenador crea y lee sus plantillas del modelo nuevo (`/api/plantillas`, tablas de V9), con series en % del RM, kilos fijos o sin carga; el ADMIN las lee todas. Desde T26, el entrenador edita sus plantillas (agregar, quitar, mover y modificar semanas, días, ejercicios y series) y las borra; V10 difiere los `UNIQUE` de orden para renumerar (decisión 71). Desde T27, el entrenador asigna una plantilla a uno o varios de sus jugadores (`POST /api/plantillas/{id}/asignaciones`): cada uno recibe una copia independiente (tablas de V11) y su plan activo anterior se desactiva (decisión 72). Desde T28, el jugador, su entrenador y el ADMIN leen el plan asignado (`/api/jugadores/{id}/plan`, `/planes` y `/planes/{planId}`) con la fecha de cada día y los kilos de cada serie según el RM de esa fecha, y el entrenador edita su contenido sin tocar la plantilla; un plan inactivo no se edita (decisión 73). Desde T29, el jugador y su entrenador mueven días del plan asignado (decisión 74). Desde T30, el jugador registra, edita y borra el resultado de cada serie del plan asignado (`…/planes/{planId}/series/{serieId}/resultado`, tabla de V13); el RM sube solo con una serie de 1 repetición, y la lectura del plan marca cada serie como hecha (decisión 75). Desde T31, el progreso de un plan (cumplimiento y volumen por semana ISO) y el historial con peso máximo de un ejercicio salen del plan asignado (decisión 76). Desde T32, el jugador comenta cada día del plan asignado (`…/planes/{planId}/dias/{diaId}/comentario`, tabla de V14) y su entrenador y el ADMIN lo leen con el plan (decisión 77). Desde T33, el modelo viejo de días no existe (entidades, endpoints y tablas, borradas por V15 sin migrar datos) y un jugador nuevo nace sin plan hasta que su entrenador le asigne uno (decisión 78). Desde T34, el jugador edita y borra sus RM (`PUT` y `DELETE /api/jugadores/{id}/rm/{rmId}`, sin plazo) y cada edición y borrado queda en la auditoría (`EDICION_RM` y `BORRADO_RM`, V16; decisión 79). Desde T35, cada ejercicio guarda su creador y si está activo (V17): crean el ENTRENADOR y el ADMIN, editan (`PUT /api/ejercicios/{id}`) y borran sin uso (`DELETE`) su creador o el ADMIN, y el ADMIN desactiva y reactiva (`POST …/desactivar` y `…/reactivar`); un ejercicio usado no se borra (409); el listado trae solo los activos salvo con `incluirInactivos`; uno desactivado no se agrega a plantillas ni planes ni se asigna dentro de una plantilla (409), y lo que ya existe lo sigue mostrando; el borrado, la desactivación y la reactivación quedan en la auditoría (decisión 80). Desde T36, el ADMIN unifica un ejercicio duplicado con el que queda (`POST /api/ejercicios/{id}/unificar`): plantillas, planes asignados, resultados y RM del duplicado pasan al que queda sin cambiar peso, repeticiones ni fechas, el duplicado queda desactivado y la unificación queda en la auditoría (`UNIFICACION_EJERCICIO`, V18; decisión 81). Desde T37, su entrenador o el ADMIN desactivan y reactivan a un jugador (`POST /api/jugadores/{id}/desactivar` y `…/reactivar`, idempotentes): queda con `activo` en false y `fechaDesactivacion` (V19), se revocan sus refresh tokens, no loguea ni renueva, su entrenador y el ADMIN lo siguen leyendo y toda escritura sobre él da 409 hasta reactivarlo; `UsuarioResponse` trae `activo`, el listado incluye a los desactivados y las dos acciones quedan en la auditoría (decisión 82). Desde T38, el ADMIN reasigna un jugador a otro entrenador (`POST /api/jugadores/{id}/reasignar`): su historial sigue con él, el nuevo lo lee y escribe y el anterior deja de verlo; da de baja y reactiva entrenadores (`POST /api/entrenadores/{id}/desactivar` y `…/reactivar`, idempotentes), solo sin jugadores activos (409): la baja revoca sus refresh tokens y sus códigos pendientes y deja sus plantillas inactivas (`activa` en `PlantillaResponse`), que el ADMIN pasa a otro entrenador activo (`POST /api/plantillas/{id}/transferir`); `UsuarioResponse` trae `entrenadorId`, y la baja, la reactivación y la reasignación quedan en la auditoría (V20; decisión 83).

## Hoja de ruta

Antes era la sección 7 de `ARQUITECTURA.md` (hoy `DECISIONS.md`). Los números de paso son estables.

| Paso | Contenido | Estado |
|---|---|---|
| 1 | Documento de arquitectura (`DECISIONS.md`) | ✅ Hecho |
| 2 | PostgreSQL + Flyway | ✅ Hecho (`503cadc`) |
| 3 | API REST (`/api/**`) sobre el modelo actual: lógica de los controllers a services, con tests, y eliminar Thymeleaf cuando la API la cubra | ✅ Hecho (T0–T13) |
| 4 | Seguridad: JWT, refresh, roles (ADMIN), invitaciones, contraseñas temporales, auditoría | ✅ Hecho (T14–T22) |
| 5 | Endpoints REST por recurso para el resto del modelo de la v1 | 🟡 En curso (T23–T40) |
| 6 | ~~Eliminar Thymeleaf~~: absorbido por el paso 3. El número se conserva. | — |
| 7 | ~~Cliente de consola~~: descartado (decisión 67). El número se conserva. | — |
| 8 | Web con framework, pensada para celular (decisiones 44 y 67); único cliente de la v1, después del paso 5 | ⏳ |

## Pasos 3 y 4: tareas

Terminados. Sus listas de tareas (T0–T22) y lo que pasó al paso 5 están en `HISTORIAL.md`.

## Paso 5: tareas

Riesgo: B = bajo, M = medio, A = alto. Orden: primero el modelo nuevo de planes (núcleo de la v1) y después lo administrativo. El modelo nuevo va en tablas nuevas y convivió con el viejo hasta T33, que lo borró (decisiones 69 y 78). La web (paso 8) va después del paso 5 completo (decisión 67).

### Base

- [x] **T23. `UNIQUE` en `usuario.email`** (B)
  - V8: `NOT NULL` y un índice único sobre `lower(email)`. Un alta que choca con el índice da 409, no 500.

- [x] **T24. Zona horaria (decisión 5)** (M)
  - `app.zona-horaria` (`ZONA_HORARIA`, por defecto Buenos Aires) y un bean `Clock` en `ZonaHorariaConfig`; los 10 `LocalDate.now()` pasan a `LocalDate.now(clock)`. Con una zona inválida la app no arranca.

### Modelo nuevo de planes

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

### RM y ejercicios

- [x] **T34. Edición y borrado de RM** (B)
  - El jugador edita y borra sus RM; cada edición y borrado queda en la auditoría (37, 58).
  - Hecho: `PUT` y `DELETE /api/jugadores/{id}/rm/{rmId}` en `RegistroRMService` y `RMController`, con `RegistroRM.editar`, `RegistroRMRepository.findByIdAndJugadorId` y el DTO `EditarRMRequest`. Acordado al empezar: peso y fecha obligatorios en el `PUT`, el ejercicio no cambia; reglas del alta (400); solo el propio jugador (403 al resto, también al ADMIN); 404 de un RM inexistente o ajeno; sin plazo; un RM que subió por un resultado se edita y se borra igual; `EDICION_RM` y `BORRADO_RM` con ejercicio, peso y fecha (V16 los suma al `CHECK`). Reglas en la decisión 79. 7 unitarios, 10 tests de API de RM, uno de auditoría, uno del ADMIN y 2 de migración nuevos (`MigracionAuditoriaRMTest`); `OpenApiTest` con 72 operaciones.

- [x] **T35. Ciclo de vida de los ejercicios** (M)
  - Editar (el creador o el ADMIN), borrar si no se usa y desactivar si se usa (sección 5, 20, 21).
  - Hecho: `PUT` y `DELETE /api/ejercicios/{id}` y `POST …/desactivar` y `…/reactivar` en `EjercicioService` y `EjercicioController`; `Ejercicio` con `creadoPor` y `activo`; `EjercicioRepository` con `estaUsado` (consulta nativa sobre las seis referencias), `findByActivoTrue` y `existsByNombreIgnoreCaseAndIdNot`; `EjercicioResponse` con `activo` y `creadoPorId`; `PlantillaService.activo`, que usan la creación y edición de plantillas, la edición del plan asignado (`EdicionPlanAsignadoService`) y la asignación (`AsignacionPlanService`, con permiso del usuario). Acordado al empezar: el ADMIN también crea; editan y borran su creador o el ADMIN (uno inicial, sin creador, solo el ADMIN); desactiva y reactiva solo el ADMIN, de forma idempotente; usado 409 al borrar; listado de activos con `incluirInactivos`; 409 al agregar un ejercicio o base desactivado o asignar una plantilla que lo tiene; el RM se sigue cargando; `BORRADO_EJERCICIO`, `DESACTIVACION_EJERCICIO` y `REACTIVACION_EJERCICIO` con el actor como afectado (V17, que también suma las columnas). Reglas en la decisión 80. Tests: 38 nuevos (unitarios de ejercicios, plantillas y asignación; de API de ejercicios, plantillas, edición de plantillas, asignación, plan asignado y auditoría; 4 de `MigracionEjercicioCreadorActivoTest`); `OpenApiTest` con 76 operaciones.

- [x] **T36. Unificar ejercicios** (A)
  - Solo ADMIN: RM, resultados y series del duplicado pasan al que queda; el duplicado se desactiva; queda en la auditoría (19).
  - Hecho: `POST /api/ejercicios/{id}/unificar` en `EjercicioController` y el service nuevo `UnificacionEjercicioService`; `UPDATE` nativos (`unificarEjercicio`, `unificarEjercicioBase`) en `PlantillaRepository`, `PlanAsignadoRepository`, `ResultadoSeriePlanRepository` y `RegistroRMRepository`; DTO `UnificarEjercicioRequest` y `UnificacionEjercicioResponse`. Acordado al empezar: `{id}` es el duplicado y `{ejercicioId}` el que queda; 200 con el que queda y las filas cambiadas en cada uno de los seis lugares; 403, 400 (falta o es el mismo), 404 y 409 (el que queda desactivado); el duplicado puede estar ya desactivado; los historiales de RM se juntan; el duplicado se desactiva y conserva su nombre; un solo evento `UNIFICACION_EJERCICIO` con el actor como afectado (V18). Reglas en la decisión 81. Tests: 14 nuevos (8 unitarios de `UnificacionEjercicioServiceTest`, 4 de API de ejercicios, uno de auditoría y uno de `MigracionAuditoriaUnificacionEjercicioTest`); `OpenApiTest` con 77 operaciones.

### Usuarios y administración

- [x] **T37. Desactivar y reactivar jugadores** (M)
  - El entrenador o el ADMIN desactivan y reactivan (`activo`, `fechaDesactivacion`); el entrenador lee al desactivado en modo lectura; queda en la auditoría (10, 14).
  - Hecho: `POST /api/jugadores/{id}/desactivar` y `…/reactivar` en `UsuarioController` y el service nuevo `DesactivacionJugadorService`; `AccesoJugadorService.cargarParaGestion` (su entrenador o el ADMIN) y 409 en `verificarEscrituraPlan` y `verificarEscrituraPropia` sobre un desactivado; `Usuario` con `fechaDesactivacion`, `desactivar` y `reactivar`; `UsuarioResponse` con `activo`; V19 con la columna y `DESACTIVACION_JUGADOR` y `REACTIVACION_JUGADOR`. Acordado en el cierre de T36: idempotentes, 403 y 404 como los demás recursos del jugador, revocación de refresh tokens, modo lectura con 409 en plan, días, asignación, resultados, RM y comentarios, listado con los desactivados y auditoría sin detalle. Reglas en la decisión 82. Tests: 26 nuevos (unitarios de `DesactivacionJugadorServiceTest` y `AccesoJugadorServiceTest`; de API de usuarios, auth, auditoría, plan asignado, asignación, resultados, RM y comentarios; 2 de `MigracionDesactivacionJugadorTest`); `OpenApiTest` con 79 operaciones.

- [x] **T38. Baja de entrenador y reasignación de jugadores** (A)
  - El ADMIN reasigna jugadores con su historial; un entrenador con jugadores activos no se da de baja; sus códigos pendientes se revocan y sus plantillas quedan inactivas y se pueden pasar a otro (11, 12).
  - Hecho: `POST /api/jugadores/{id}/reasignar` y `POST /api/entrenadores/{id}/desactivar` y `…/reactivar` en `UsuarioController` y el service nuevo `BajaEntrenadorService`; `POST /api/plantillas/{id}/transferir` en `PlantillaController` y `PlantillaService.transferir`; `CodigoInvitacionService.revocarPendientes` (con `CodigoInvitacionRepository.revocarPendientes`), `UsuarioRepository.existsByRolAndEntrenadorIdAndActivoTrue`, `Plantilla.isActiva` y `transferir`; DTO nuevo `EntrenadorDestinoRequest`; `UsuarioResponse.entrenadorId` y `PlantillaResponse.activa`; V20 con `DESACTIVACION_ENTRENADOR`, `REACTIVACION_ENTRENADOR` y `REASIGNACION_JUGADOR` (17 tipos). Acordado en el cierre de T37: solo el ADMIN; 400, 404 y 409 como en la decisión; los desactivados no impiden la baja y quedan con él; plantilla inactiva sin columna; el pase no se audita; la reasignación con ids y nombres de los dos entrenadores en el detalle. Reglas en la decisión 83. Tests: 32 nuevos (unitarios de `BajaEntrenadorServiceTest` y `PlantillaServiceTest`; de API de usuarios, plantillas, códigos, auth y auditoría; `MigracionBajaEntrenadorTest`); `OpenApiTest` con 83 operaciones.

- [x] **T39. Borrado programado y retención de la auditoría** (A)
  - `@Scheduled` diario, con la zona de T24: borra las cuentas desactivadas hace más de un año con sus datos, tokens y códigos; anonimiza su auditoría y borra la de más de 2 años (sección 5, 17).
  - Hecho: service nuevo `BorradoProgramadoService` (una transacción por cuenta con `TransactionTemplate`; entrenadores antes que jugadores, así uno cuyos jugadores se borran en la corrida se borra en la siguiente) y `config/BorradoProgramadoConfig` (`@EnableScheduling`, `@Scheduled` con `app.borrado.cron`, por defecto `${BORRADO_CRON:0 0 4 * * *}`, en la zona de `app.zona-horaria`; `-` en los tests); `DELETE` y `UPDATE` JPQL nuevos en los repositorios de resultados, RM, refresh tokens, códigos y auditoría; `EventoAuditoria` con afectado nullable y `setDetalle`; `AuditoriaService.registrar` con `afectadoId` nullable; `EventoAuditoriaResponse.afectadoId` como `Integer`; V21 con `afectado_id` nullable y `BORRADO_CUENTA` (18 tipos). Acordado con /acordar: cron configurable sin endpoint, límites de 1 y 2 años con el `Clock`, sin fecha no se borra, entrenador con jugadores se saltea, borrados explícitos sin `ON DELETE CASCADE` nuevos, auditoría anonimizada, reasignaciones sin nombres y `BORRADO_CUENTA` con el rol ("Rol: JUGADOR"). Reglas en la decisión 84. Tests: 17 nuevos (unitarios de `BorradoProgramadoServiceTest` y `AuditoriaServiceTest`; integración de `BorradoProgramadoIntegracionTest`; `BorradoProgramadoConfigTest`; `MigracionBorradoProgramadoTest`; uno de API en `AuditoriaControllerTest`).

### Cierre

- [ ] **T40. Revisión de cobertura, Swagger y merge a `main`** (B)
  - Recorrer endpoints y Swagger como en T12; mergear `desarrollo` a `main` con la aprobación del usuario.

## Problemas conocidos

### Bloqueantes para publicar (paso 4)

- Ninguno en el código, revisado en T22: el registro crea solo jugadores (T17), no hay contraseñas fijas (T14) y V1–V7 aplican sobre un PostgreSQL vacío (los datos de SQLite no se migran: decisiones 2 y 48).
- Condición del servidor, no del código: `actualizar.sh` tiene que definir las variables de "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*` y Swagger apagado) y tiene que haber un PostgreSQL. El push a `main` ya se hizo (2026-11-27, 00:32) sin esa confirmación: sin `JWT_SECRET` la app no arranca. Hay que revisar el servidor.

### Sin paso asignado

- **`DatosIniciales` carga los 530 ejercicios sin una transacción única.** Un `save` por fila: lento y, si falla a mitad de camino, deja la carga incompleta.
- **Comentario desactualizado en `ProgresoPlanService`** (línea 23): dice que `ProgresoService` sigue hasta T33, que ya lo borró (visto en T33).
- **Imports de paquetes enteros sin usar** en `AppEntrenamientoApplication` y `CalculadoraEntrenamiento` (`model.*`, `repository.*`, …) (visto en T33).
- **`PlanAsignadoResponse` no expone `movidoPorEntrenador`:** el jugador se entera de que no puede mover un día recién con el 409 (visto en T29).
- **Comentario cargado y día quitado en la misma transacción:** Hibernate fallaría al hacer `flush`, porque el borrado del comentario lo hace la base (`ON DELETE CASCADE`); hoy ningún flujo lo carga antes (visto en T32).
- **Borrado de un ejercicio que otro pedido empieza a usar** entre el chequeo y el `DELETE`: el service lo traduce a 409, pero no tiene test (visto en T35).
- **`RMControllerTest.sinFechaUsaLaDeHoy` falla también en la Mac de desarrollo** cuando está en CET, entre las 00:00 y las 04:00 (la app usa Buenos Aires, todavía el día anterior). Con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"` pasa; es el problema de zona horaria de T24 (visto en T37).
- **La descripción OpenAPI de `GET /api/jugadores/{id}`** dice "Lo ven el propio jugador y su entrenador", pero el ADMIN también lo lee desde T18 (visto en T37).
- **Jugador reactivado con su entrenador dado de baja:** el ADMIN puede reactivar a un jugador desactivado que quedó con un entrenador dado de baja (T37 lo permite); queda activo con un entrenador inactivo hasta que lo reasigne (visto en T38).
- **`PlantillaResumenResponse` (listado de `GET /api/plantillas`) no trae `activa`:** el ADMIN ve qué plantillas están inactivas recién al abrir cada una (visto en T38).
- **Un entrenador dado de baja sigue escribiendo con su access token** hasta que vence (15 minutos como máximo), como el jugador desactivado de T37; sus escrituras no dan 409 (visto en T38).
- **`AuditoriaService.registrar` toma la fecha de `Instant.now()` y no del `Clock`:** los eventos (también `BORRADO_CUENTA`) llevan la hora real aunque el service que los produce use un `Clock` fijo (visto en T39).

Los problemas resueltos y obsoletos están en `HISTORIAL.md`.
