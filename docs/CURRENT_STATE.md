# Estado actual

En qué punto está el proyecto. Se actualiza al cerrar cada tarea, en el mismo commit.

**Última actualización:** 2026-11-28, al cerrar T40.

## Resumen

- **Paso actual:** 8, web con framework pensada para celular (decisiones 44 y 67). Paso 5 terminado con T40. Las tareas del paso 8 están por definir (T41).
- **Tarea actual:** T41, definir con el usuario las tareas del paso 8 (ver `NEXT_ACTION.md`).
- **Rama de trabajo:** `desarrollo`. Al cerrar los pasos 4 (T22) y 5 (T40) se mergeó a `main` por fast-forward (decisión 42). El push de T40 (2026-11-28) desplegó con `deploy.yml` lo del paso 5: falta confirmar en el servidor que la app arrancó con V8–V21 (ver "Verificación pendiente" en `NEXT_ACTION.md`).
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
| 5 | Endpoints REST por recurso para el resto del modelo de la v1 | ✅ Hecho (T23–T40) |
| 6 | ~~Eliminar Thymeleaf~~: absorbido por el paso 3. El número se conserva. | — |
| 7 | ~~Cliente de consola~~: descartado (decisión 67). El número se conserva. | — |
| 8 | Web con framework, pensada para celular (decisiones 44 y 67); único cliente de la v1, después del paso 5 | 🟡 En curso: tareas por definir (T41) |

## Pasos 3, 4 y 5: tareas

Terminados. Sus listas de tareas (T0–T40) y lo que pasó del paso 4 al 5 están en `HISTORIAL.md`.

## Paso 8: tareas

Sin definir: las define T41 con el usuario (framework de la web, dónde vive en el repo y la lista de tareas).

## Problemas conocidos

### Bloqueantes para publicar (paso 4)

- Ninguno en el código, revisado en T22: el registro crea solo jugadores (T17), no hay contraseñas fijas (T14) y V1–V7 aplican sobre un PostgreSQL vacío (los datos de SQLite no se migran: decisiones 2 y 48).
- Condición del servidor, no del código: `actualizar.sh` tiene que definir las variables de "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*` y Swagger apagado) y tiene que haber un PostgreSQL. El usuario dio el servidor por revisado al aprobar el merge de T40 (2026-11-28); falta confirmar que la app arrancó con V8–V21 (ver "Verificación pendiente" en `NEXT_ACTION.md`).

### Sin paso asignado

- **`DatosIniciales` carga los 530 ejercicios sin una transacción única.** Un `save` por fila: lento y, si falla a mitad de camino, deja la carga incompleta.
- **Comentario desactualizado en `ProgresoPlanService`** (línea 23): dice que `ProgresoService` sigue hasta T33, que ya lo borró (visto en T33).
- **Imports de paquetes enteros sin usar** en `AppEntrenamientoApplication` y `CalculadoraEntrenamiento` (`model.*`, `repository.*`, …) (visto en T33).
- **`PlanAsignadoResponse` no expone `movidoPorEntrenador`:** el jugador se entera de que no puede mover un día recién con el 409 (visto en T29).
- **Comentario cargado y día quitado en la misma transacción:** Hibernate fallaría al hacer `flush`, porque el borrado del comentario lo hace la base (`ON DELETE CASCADE`); hoy ningún flujo lo carga antes (visto en T32).
- **Borrado de un ejercicio que otro pedido empieza a usar** entre el chequeo y el `DELETE`: el service lo traduce a 409, pero no tiene test (visto en T35).
- **`RMControllerTest.sinFechaUsaLaDeHoy` falla también en la Mac de desarrollo** cuando está en CET, entre las 00:00 y las 04:00 (la app usa Buenos Aires, todavía el día anterior). Con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"` pasa; es el problema de zona horaria de T24 (visto en T37).
- **La sección "Despliegue" del README está desactualizada:** dice que Flyway aplica V1–V15 (hoy son V1–V21) y no nombra `BORRADO_CRON` (visto en T40).
- **Login, refresh y logout con un JSON mal formado dan 400**, que Swagger no documenta; el logout se describe como "siempre 204" (visto en T40).
- **Jugador reactivado con su entrenador dado de baja:** el ADMIN puede reactivar a un jugador desactivado que quedó con un entrenador dado de baja (T37 lo permite); queda activo con un entrenador inactivo hasta que lo reasigne (visto en T38).
- **`PlantillaResumenResponse` (listado de `GET /api/plantillas`) no trae `activa`:** el ADMIN ve qué plantillas están inactivas recién al abrir cada una (visto en T38).
- **Un entrenador dado de baja sigue escribiendo con su access token** hasta que vence (15 minutos como máximo), como el jugador desactivado de T37; sus escrituras no dan 409 (visto en T38).
- **`AuditoriaService.registrar` toma la fecha de `Instant.now()` y no del `Clock`:** los eventos (también `BORRADO_CUENTA`) llevan la hora real aunque el service que los produce use un `Clock` fijo (visto en T39).

Los problemas resueltos y obsoletos están en `HISTORIAL.md`.
