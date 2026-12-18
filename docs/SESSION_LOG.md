# Registro de sesiones

Una entrada breve por sesión de trabajo, escrita con `/cierre`. La más nueva va primero.

## 2026-12-18 — Campana de avisos en el encabezado

- **Objetivo:** reemplazar "Novedades" de `/hoy`, tosca con muchos alumnos, por un botón de avisos arriba a la derecha (pedido del usuario, fuera de la hoja de ruta; T152 sigue pendiente).
- **Resultado:** `Campana.tsx` en el encabezado de `Marco` (entrenador y jugador): contador de sin leer, lista agrupada por jugador para el entrenador y plana para el jugador, tocar abre el caso y marca leído, "Marcar todos leídos" y "Ver todos"; refresco cada 60 s. `POST /api/yo/avisos/leidos` (204) en `AvisoController`/`AvisoService`. "Novedades" sale de `PanelEntrenador.tsx`. Decisión 164, que cambia la 159. Commit `feat: campana de avisos en el encabezado (decisión 164)`; merge de `desarrollo` a `main` y push con permiso del usuario.
- **Verificaciones:** `./mvnw clean verify` en verde: 1073 tests del backend y 583 de Vitest (37 archivos), con `-Duser.timezone=America/Argentina/Buenos_Aires` (sin eso falla `RMControllerTest` de madrugada en CET, problema conocido). Prueba a mano en local con base descartable: entrenador en escritorio y jugadora en vista de celular, todo bien.
- **Pendientes:** ver el deploy de este push y la campana en el celular real (en `NEXT_ACTION.md`).

## 2026-12-08 — Esfuerzo de la sesión de 1 a 5

- **Objetivo:** que el esfuerzo (RPE de la sesión) de "¿Cómo terminaste?" vaya de 1 a 5 y no de 1 a 10 (pedido del usuario).
- **Resultado:** V40 cambia el `CHECK` de `sensacion_dia.esfuerzo` y convierte lo cargado (la mitad redondeada hacia arriba); `SensacionDiaRequest` con `@Max(5)`, texto del 400 y `esquema.ts`; en `SensacionDia.tsx`, 5 botones, "1 muy fácil · 5 máximo" y "Esfuerzo N/5". El RPE por serie sigue de 1 a 10. Decisión 163, que cambia la 160. Merge de `desarrollo` a `main` y push con permiso del usuario.
- **Verificaciones:** `./mvnw clean verify` en verde: 1071 tests del backend (test nuevo de V40) y Vitest.
- **Pendientes:** ver el deploy en verde con V38, V39 y V40 en el servidor y probarlo en el celular (en `NEXT_ACTION.md`).

## 2026-12-08 — Peso propuesto en el cajón del resultado

- **Objetivo:** que, al cargar un peso en una serie, la siguiente proponga ese peso en lugar del planificado (pedido del usuario, fuera de la hoja de ruta).
- **Resultado:** `pesoDeLaSerieAnterior` en `Plan.tsx` busca la serie anterior más cercana del mismo ejercicio con resultado, mientras la carga planificada (tipo, kilos y %) no cambie, y `ResultadoSerie.tsx` lo usa en el alta (`SerieElegida.pesoAnterior`). "Hecho", "Ejercicio hecho" y "Bloque terminado" siguen mandando lo planificado (el usuario lo prefirió así). Decisión 162, que amplía la 97. Commit `feat: el cajón propone el peso de la serie anterior (decisión 162)`.
- **Verificaciones:** `./mvnw clean verify` en verde: 1070 tests del backend y 577 de Vitest (test nuevo en `rutas.test.tsx`). El lint sigue con los 3 errores que ya tenía (`Plan.tsx` del cronómetro y `SensacionDia.tsx`).
- **Pendientes:** probarlo en el celular (en "Verificación pendiente").

## 2026-12-08 — PDF del día con los colores de la app

- **Objetivo:** que el PDF del día ("Descargar PDF") se vea mejor y con los colores de la app (pedido del usuario, fuera de la hoja de ruta).
- **Resultado:** `pdfDia.ts` con un diseño nuevo: franja con el logo, ejercicios numerados, tablas en lima, combinados y circuitos en cian con barra, lo hecho en verde, pie con página, y sin cortar entre páginas lo que entra entero. Tiene paleta clara y oscura; `BotonPdf` en `Plan.tsx` elige según el tema de la app. Decisión 161; la 160 entró en el mismo commit.
- **Verificaciones:** `./mvnw clean verify` en verde con `TZ=America/Argentina/Buenos_Aires`: 1070 tests del backend y 576 de Vitest (test nuevo en `rutas.test.tsx` del tema del PDF). Sin esa zona falló solo `RMControllerTest.sinFechaUsaLaDeHoy` (problema conocido de T24, pasada la medianoche de la Mac). Se generaron y se miraron PDF de ejemplo claro y oscuro.
- **Pendientes:** probar el botón a mano en claro y oscuro (en "Verificación pendiente"); a "Sin paso asignado": lint de `SensacionDia.tsx`.

## 2026-12-08 — T151: "Dolor alto" en `/hoy` y aviso `DOLOR_ALTO`

- **Objetivo:** sumar al panel del entrenador los días con dolor alto, su "Leído" y el aviso push `DOLOR_ALTO` (tercera tarea del paso 20, decisión 160).
- **Resultado:** lista `dolorAlto` en `PanelEntrenadorResponse.Jugador` (dolor 4 o 5 sin leer de la semana, con zonas), `POST …/sensacion/leido` (solo su entrenador), `TipoAviso.DOLOR_ALTO` como sexto interruptor del entrenador, aviso una vez por día al alta o a la edición que sube a 4+ (que también vuelve `leido_en` a null), texto del push con el valor y las zonas (`AvisoGuardado.detalle`) y V39 (`CHECK` de los dos tipos e índice `uq_aviso_tipo_dia`). En la web, chip y sección "Dolor alto" en `PanelEntrenador.tsx`, interruptor en `Avisos.tsx`, ruta en `sw.js` y `push.ts`, y lo nuevo a mano en `esquema.ts`. Con permiso del usuario se tocaron archivos fuera de la lista (`SensacionDia`, `SensacionDiaRepository`, `AvisoGuardado`, `EnvioPushService`, `AvisoRepository`, `push.ts`, el `export` de `ZONAS` en `SensacionDia.tsx`), y `OpenApiTest` pasó a 151 operaciones. Commit `feat: dolor alto en /hoy y aviso DOLOR_ALTO (T151)`. `NEXT_ACTION.md` pasa a T152.
- **Verificaciones:** `./mvnw clean verify` en verde: 1070 tests del backend y 575 de Vitest. No se probó a mano.
- **Pendientes:** prueba a mano de "Dolor alto" y del aviso (en "Verificación pendiente", para T152).

## 2026-12-07 — T150: tarjeta "¿Cómo terminaste?" en la web

- **Objetivo:** hacer la web de la sensación al terminar el día (segunda tarea del paso 20, decisión 160).
- **Resultado:** `SensacionDia.tsx` (molde de `EstadoDia.tsx`) abajo de los ejercicios en `/plan`: cansancio y dolor 1–5, esfuerzo 1–10, zonas como chips solo con dolor > 1, "Guardar", "Cambiar" y "Borrar" con confirmación, link "Escribirle al entrenador"; destacada con el día completo o terminado, y "Día terminado" baja hasta ella. "Cómo terminó" en lectura en `/jugadores/:id/plan`. Los tests de `/plan` fueron a `rutas.test.tsx` (no existe `Plan.test.tsx`). Se arregló el test inestable del comentario del día (cuenta los pedidos desde "Guardar"). Commit `feat: tarjeta "¿Cómo terminaste?" en la web (T150)`. `NEXT_ACTION.md` pasa a T151 con su acuerdo (sacado de `ACUERDOS.md`).
- **Verificaciones:** `./mvnw clean verify` en verde: 1057 tests del backend y 572 de Vitest. No se probó a mano.
- **Pendientes:** prueba a mano de la tarjeta (en "Verificación pendiente"); a "Sin paso asignado": aserción floja del día futuro en el test de "Cómo terminó".

## 2026-12-07 — T149: API de la sensación al terminar el día

- **Objetivo:** hacer el backend de la sensación al terminar el día (primera tarea del paso 20, decisión 160).
- **Resultado:** V38 (`sensacion_dia` y `sensacion_dia_zona`), `SensacionDia` y `ZonaDolor`, repositorio, DTOs, `SensacionDiaService` y `SensacionDiaController` (`POST`/`PUT`/`DELETE …/dias/{diaId}/sensacion`) y `Dia.sensacion` en el plan; `OpenApiTest` en 150 operaciones. `npm run tipos` en local no reproduce el `esquema.ts` commiteado y rompe la web, así que, con el usuario, se le sumó solo lo de sensación tomado de una regeneración. Commit `feat: sensación al terminar el día en la API (T149)`. `NEXT_ACTION.md` pasa a T150 con su acuerdo (sacado de `ACUERDOS.md`).
- **Verificaciones:** `./mvnw clean verify` en verde: 1057 tests del backend y 555 de Vitest.
- **Pendientes:** a "Sin paso asignado": `npm run tipos` que no reproduce el esquema, el constructor posicional de `PlanAsignadoService` en 8 tests, el comentario de la clase `PlanAsignadoService` y un fallo suelto de `rutas.test.tsx`.

## 2026-12-07 — Cierre de T148 y paso 19; acuerdos de T149–T151

- **Objetivo:** planificar la próxima tarea y adelantar los acuerdos del paso 20.
- **Resultado:** el usuario confirmó que probó los avisos push en el celular y andan bien: T148 y el paso 19 quedan cerrados (lista de tareas a `HISTORIAL.md`). Plan de T149 en un doc compartido. Con `/acordar` se aprobaron T149, T150 y T151 y el texto de la decisión 160 (zonas en la tabla `sensacion_dia_zona`; "Día terminado" baja a la tarjeta; chip "Dolor alto" y aviso `DOLOR_ALTO` con V39). Commit `b8fcd4c` (acuerdos) y este cierre. `NEXT_ACTION.md` pasa a T149 con su acuerdo.
- **Verificaciones:** sin cambios de código; no se corrieron tests (siguen 1029 del backend y 555 de Vitest).
- **Pendientes:** ninguno.

## 2026-12-07 — T148 (avance): prueba local, decisión 159, merge y deploy del paso 19

- **Objetivo:** cerrar el paso 19: probar en local los avisos, pasar la decisión 159 a `DECISIONS.md`, mergear a `main`, desplegar y probar en el celular.
- **Resultado:** prueba local en base descartable (V1–V37, claves VAPID de prueba): los cuatro avisos del jugador aparecen en "Avisos" y en "Novedades" de `/hoy`. Encontró "Juan Jugador null" en los avisos de un jugador sin apellido; arreglado con `AvisoMapper.nombreCompleto` (lista y texto del push) y test. Decisión 159 en `DECISIONS.md`. Commit `5687726`, mergeado a `main` por fast-forward (push del usuario con su aprobación) y desplegado.
- **Verificaciones:** 1029 tests del backend en verde (`./mvnw clean test`). Deploy en verde en GitHub Actions; `/sw.js` por Funnel da 200 con `text/javascript` y `no-store`; arranque sin aviso de VAPID (las tres variables en el contenedor); `flyway_schema_history` con V34–V37. El push real no se probó (el panel del navegador de Claude bloquea las notificaciones y no registró `sw.js`).
- **Pendientes:** la prueba en el celular (Android e iPhone, los avisos, tocar cada uno, logout) y la decisión 118; T148 sigue abierta.

## 2026-12-07 — T147: claves VAPID en el servidor y `/sw.js` por Tailscale Funnel

- **Objetivo:** quinta tarea del paso 19: claves VAPID en el entorno del servidor y revisar que Funnel sirva `/sw.js`.
- **Resultado:** claves generadas en el servidor con `openssl` (base64url sin relleno; la privada no salió de ahí) y sumadas al `.env` con `VAPID_SUBJECT=https://erreme.tail7a67d4.ts.net`; `docker-compose.servidor.yml` ahora pasa las tres variables al contenedor (copias `.env.antes-vapid` y `docker-compose.servidor.antes-vapid.yml`). El contenedor no se reinició: toma el entorno en el deploy de T148. Sin cambios de código.
- **Verificaciones:** `docker compose config` muestra las tres variables (privada oculta); `ssh servidor` responde (el timeout era Tailscale apagado en la Mac); `/sw.js` por Funnel da 404 con `no-store`, porque `main` (`bf71b5e`) no tiene `sw.js`. No se corrieron tests (sin cambios de código).
- **Pendientes:** `/sw.js` con 200 y `Content-Type` de JavaScript, y el arranque sin aviso de claves faltantes, después del deploy de T148.

## 2026-12-07 — T146: "Novedades" en `/hoy` y botón "Día terminado" en `/plan`

- **Objetivo:** cuarta tarea del paso 19 (decisión 159 acordada): los avisos sin leer en `/hoy` del entrenador y el botón "Día terminado" del jugador, con `terminadoEn` en la lectura del plan (acordado en el cierre de T145).
- **Resultado:** `terminadoEn` en `PlanAsignadoResponse.Dia` y `PlanAsignadoMapper`; `textoDe` y `fechaDe` pasaron de `Avisos.tsx` a `sesion/push.ts`; sección "Novedades" en `PanelEntrenador.tsx` (misma query `['avisos','lista']` que `/avisos`, link con `rutaDelAviso` y "Leído"); `BotonDiaTerminado` en `Plan.tsx` (días de hoy o pasados, no en lectura; "Terminado" con "Deshacer"; error en un `Alert`); `esquema.ts` a mano.
- **Verificaciones:** `./mvnw clean verify`: 1028 del backend y 555 de Vitest (35 archivos) en verde; test de API `laLecturaTraeTerminadoEnNullYMarcado`, 4 tests de "Novedades" y 5 del botón. No se probó a mano.
- **Pendientes:** prueba a mano de "Novedades" y del botón (en "Verificación pendiente"); un test del comentario del día posiblemente inestable y tests de `/plan` sin handler de clips, en "Sin paso asignado".

## 2026-12-07 — T145: página "Avisos" y `sw.js`

- **Objetivo:** tercera tarea del paso 19 (decisión 159 acordada): service worker para recibir y abrir los avisos, página "Avisos" de los dos roles y logout que da de baja el celular.
- **Resultado:** `web/public/sw.js` (sin `fetch` ni caché) y su registro en `main.tsx`; `web/src/sesion/push.ts`; página `/avisos` (JUGADOR y ENTRENADOR) con "Activar avisos en este celular" y sus estados, "Mandar aviso de prueba", interruptores por tipo y lista con "Ver" y "Leído"; entrada "Avisos" en el menú; logout con `{endpointPush}` y baja de la suscripción del navegador. Acordado para T146: `terminadoEn` en la lectura del plan.
- **Verificaciones:** `./mvnw clean verify`: 1027 del backend y 546 de Vitest (35 archivos) en verde; `Avisos.test.tsx` (18) y `sw.test.ts` (5) con `Notification`, `serviceWorker` y `PushManager` simulados. No se probó a mano en un navegador ni en el celular.
- **Pendientes:** prueba a mano de los avisos en la web (en "Verificación pendiente"); errores de ESLint en `Plan.tsx` y mapeo de avisos duplicado entre `sw.js` y `push.ts`, en "Sin paso asignado".

## 2026-12-07 — T144: envío push

- **Objetivo:** segunda tarea del paso 19 (decisión 159 acordada): mandar los avisos al celular con Web Push, suscripciones y preferencias por tipo.
- **Resultado:** `app.push.*` desde `VAPID_*` (sin claves no manda nada; con claves inválidas no arranca), V37 (`suscripcion_push`, `aviso_apagado`), `CifradoPush` (RFC 8291 con el JDK), `EnvioPushService` (VAPID ES256 con Nimbus, 404/410 borran la suscripción) por `@Async` y `AFTER_COMMIT`, `AvisoService` publica un evento por aviso nuevo, `PushController` (clave pública, suscripciones, prueba, preferencias), logout con `{endpointPush}` opcional, README y `esquema.ts` a mano.
- **Verificaciones:** `./mvnw clean verify`: 1027 del backend y 520 de Vitest en verde; el cifrado coincide byte a byte con el vector del RFC 8291; envío contra un `HttpServer` del JDK. No se probó con un celular real.
- **Pendientes:** ids de operación de push en `esquema.ts` sin comparar con una regeneración, errata de largo del RFC, limpieza de `EnvioPushTrasCommitTest` y README desactualizado (V1–V21, `CLIPS_CARPETA`), en "Sin paso asignado".

## 2026-12-07 — T143: tabla de avisos y botón "Día terminado"

- **Objetivo:** primera tarea del paso 19 (decisión 159 acordada): avisos guardados en la misma transacción que la acción, botón "Día terminado" en la API y lectura de los avisos.
- **Resultado:** V36 (`aviso` con índice único parcial para empezado/terminado una vez por día, y `plan_asignado_dia.terminado_en`); `AvisoService` con los 7 tipos, llamado desde RM manual y automático, resultado de serie y de circuito (día completo con la consulta del panel), clips (subida y comentario, dentro y fuera del plan), comentario del día (alta y edición) y asignación; `DiaTerminadoService` y `POST`/`DELETE …/dias/{diaId}/terminado`; `GET /api/yo/avisos` y `POST …/{id}/leido`; borrado a 90 días y con la cuenta. `esquema.ts` con lo nuevo agregado a mano. Commit `feat: tabla de avisos y botón Día terminado (T143)`.
- **Verificaciones:** `./mvnw clean verify`: 976 del backend y Vitest en verde. Para los tipos se levantó la API con un PostgreSQL descartable y se corrió `npm run tipos`; el resultado completo rompía la web y no se usó.
- **Pendientes:** `esquema.ts` desactualizado respecto de la API, `Instant.now()` en `AsignacionPlanService`, `terminadoEn` fuera de la lectura del plan (para T146) y el borrado de avisos del entrenador al borrar un jugador, en "Sin paso asignado".

## 2026-12-07 — T142: cierre del paso 18 y acuerdo del paso 19

- **Objetivo:** cerrar el paso 18: decisión 158 a `DECISIONS.md`, merge, deploy con V35 y prueba en el celular.
- **Resultado:** decisión 158 al final de `DECISIONS.md`, con lo implementado en T139–T141 (borrar y comentar fuera del plan, "Mis videos" según `funciones.clips` o algún clip, filtro en `?ejercicioId=`, aviso a 7 días o menos). `desarrollo` y `main` en `bf71b5e` (fast-forward, push del usuario con su aprobación; el push desde Claude Code lo rechazaron los permisos de la app). El deploy terminó en verde en GitHub Actions.
- **Verificaciones:** `./mvnw clean verify`: 938 del backend y 520 de Vitest (33 archivos) en verde. Deploy de `bf71b5e` en verde en GitHub Actions; V35 no se vio en el servidor (`ssh` sin respuesta) y la prueba en el celular no se hizo.
- **Pendientes:** V35 sin ver en el servidor (`ssh` dio timeout; el deploy quedó en verde en GitHub Actions) y la prueba en el celular real, en "Verificación pendiente". Con el visto bueno del usuario, T142 se dio por hecha y el paso 18 pasó a `HISTORIAL.md`. Se acordaron las preguntas 8–13 y la decisión 159 ajustada (avisos también para el jugador, "empezó a entrenar" y botón "Día terminado") para T143.

## 2026-12-07 — T141: web de "Mis videos" y pestaña "Videos" del entrenador

- **Objetivo:** tercera tarea del paso 18 (decisión 158): ver los clips del jugador en un solo lugar, en la web del jugador y del entrenador.
- **Resultado:** página `/videos` (`Videos.tsx`, `ListaVideos`): portadas agrupadas por "Semana del d/m", `Select` de ejercicio en `?ejercicioId=` (filtro en el cliente), "Se borra el d/m" en rojo a 7 días o menos, `ModalClip` para ver y borrar con confirmación. `ModalClip` acepta `planId` opcional: sin él usa las rutas de clips del jugador de T140. "Mis videos" en el menú del jugador solo con `funciones.clips` o algún clip (`menuVisible` en `menu.ts`, consultas en `Marco.tsx`; la barra inferior del celular no cambia). Pestaña "Videos" en `/jugadores/:id/videos` (`VideosDeJugador`): lectura y comentario. Commit `feat: web de Mis videos y pestaña Videos del entrenador (T141)`.
- **Verificaciones:** `./mvnw clean verify`: 938 del backend y 520 de Vitest (33 archivos) en verde. No se probó a mano.
- **Pendientes:** "Mis videos" sin ícono en el menú; 2 errores de lint en `Plan.tsx` (anteriores), ambos en "Sin paso asignado".

## 2026-12-07 — T140: lista de clips del jugador y su enlace, fuera del plan

- **Objetivo:** segunda tarea del paso 18 (decisión 158): listar los clips del jugador de todos sus planes (también sin serie) y dar su enlace sin pasar por el plan.
- **Resultado:** `GET /api/jugadores/{jugadorId}/clips` (`?ejercicioId=` opcional, del más nuevo al más viejo, con `seBorraEl` en la zona de `app.zona-horaria`) y `GET …/clips/{clipId}/enlace`, con el DTO nuevo `ClipJugadorResponse`. Con acuerdo del usuario en la sesión, también `DELETE …/clips/{clipId}` (el propio jugador) y `PUT`/`DELETE …/clips/{clipId}/comentario` (su entrenador) fuera del plan, para que T141 pueda borrar y comentar clips sin serie. OpenAPI pasa de 132 a 137 operaciones; `esquema.ts` con las rutas nuevas. Entran en el mismo commit el plan del paso 20 en `CURRENT_STATE.md`, la skill `tarea` actualizada y los subagentes de `.claude/agents/`. Commit `feat: clips del jugador y su enlace, fuera del plan (T140)`.
- **Verificaciones:** `./mvnw clean verify`: 938 del backend y 507 de Vitest en verde. `esquema.ts` no se regeneró con `npm run tipos` en esta sesión (necesita la app levantada); se comprobó que tiene las 4 rutas y `ClipJugadorResponse`.
- **Pendientes:** ninguno.

## 2026-12-07 — T139: V35, clips que no se borran con la serie y duran 30 días

- **Objetivo:** primera tarea del paso 18 (decisión 158): que el clip sobreviva a que el entrenador quite la serie, guarde ejercicio, fecha y serie, y dure 30 días.
- **Resultado:** V35 (`ejercicio_id` FK, `fecha`, `serie_texto` rellenados desde la serie; `serie_id` nullable con `ON DELETE SET NULL`, sin perder el `UNIQUE`). `ClipTecnica` y `ClipTecnicaService` guardan los datos al subir (`textoSerie`, mismo formato en SQL y Java: "5 reps · 80 %", "1 min 30 s", "máx. reps · 75 %"); `DIAS_DE_VIDA` = 30; un clip sin serie da 404 por las rutas del plan. `ClipTecnicaRepository.unificarEjercicio` y `UnificacionEjercicioService` pasan los clips al ejercicio que queda (la respuesta no cambia). Tests nuevos `MigracionClipsV35Test` y `ClipTecnicaServiceTextoSerieTest`; `ClipTecnicaControllerTest` (quitar serie y ejercicio conserva el clip; 29/31 días) y `UnificacionEjercicioServiceTest` ajustados. Commit `feat: clips que no se borran con la serie y duran 30 días (T139)`.
- **Verificaciones:** `./mvnw clean test`: 932 en verde.
- **Pendientes:** borrar y comentar un clip sin serie no tienen ruta (anotado en `NEXT_ACTION.md` para acordar en T140); `estaUsado` no mira los clips (en "Sin paso asignado").

## 2026-12-07 — T138: cierre del paso 17 (RM con gráfico)

- **Objetivo:** cerrar el paso 17: decisión 157 a `DECISIONS.md`, merge a `main`, deploy y prueba a mano.
- **Resultado:** prueba a mano en local (PostgreSQL descartable, API y Vite, vista de celular) sin problemas: jugador (gráfico arriba del historial, "1 año" por defecto, rango en `?rango=` que sobrevive a la recarga, un solo RM con su texto) y entrenador (link de "RM nuevos" de `/hoy` a `/jugadores/3/rm`, pestaña "RM" en lectura sin "Cargar RM", "Editar" ni "Borrar"). Con aprobación, el usuario hizo push de `desarrollo` y `desarrollo:main` (`cb8d3b7`, fast-forward) y el deploy pasó en 1m46s. Decisión 157 en `DECISIONS.md`. Acuerdo adelantado de T139 (decisión 158 con cambios: todos los clips duran 30 días). Sin cambios de código; commit `docs: cierre de sesión 2026-12-07 (T138)`.
- **Verificaciones:** `./mvnw clean test`: 927 en verde. Producción: la web y `/rm` dan 200 y la API da 401 sin token.
- **Pendientes:** probar el paso 17 en el celular real; dos detalles vistos de paso (eje Y del gráfico desde 0 y la fila de "RM nuevos" que no es link entera), en "Sin paso asignado".

## 2026-12-07 — T137: pestaña "RM" del entrenador

- **Objetivo:** que el entrenador vea los RM del jugador con el gráfico en una pestaña "RM" de `/jugadores/:id`, en solo lectura (decisión 157), y que el link de "RM nuevos" de `/hoy` lleve ahí.
- **Resultado:** `ListaRM` extraída en `RM.tsx` (consulta, filas, gráfico lazy, `?rango=` e historial; los botones de edición solo con `edicion`), `RMDeJugador` y la pestaña "RM" en `JugadorEntrenador.tsx`, ruta `/jugadores/:id/rm` y link de `PanelEntrenador.tsx`. 4 tests nuevos en `JugadorEntrenador.test.tsx` y 1 ajustado en `PanelEntrenador.test.tsx`. Commit `feat: pestaña RM del entrenador (T137)`.
- **Verificaciones:** `./mvnw clean verify` en verde: 927 del backend y 507 de Vitest (32 archivos); la primera corrida falló por Docker Desktop cerrado. No probado a mano.
- **Pendientes:** ninguno.

## 2026-12-06 — T136: gráfico de RM en `/rm`

- **Objetivo:** el gráfico escalonado del RM con selector de rango dentro de cada fila de `/rm` (decisión 157).
- **Resultado:** `GraficoRM.tsx` nuevo (`LineChart` `stepAfter`, `SegmentedControl` "3 meses / 1 año / Todo", texto con un solo RM), cargado con `React.lazy` solo en la fila abierta de `RM.tsx`, con `?rango=` (por defecto `1a`); `cerrar()` ahora borra solo `?cargar=`. 3 tests nuevos en `rutas.test.tsx`. Además, los tests de la web que fallaban al azar: carrera en "duplica con descarga" de `EditorPlantilla.test.tsx` (esperaba `?semana=3` pero no que "Sem 3" quedara marcada), y Vitest con `maxWorkers: 4`, `testTimeout` 15 s y `asyncUtilTimeout` 5 s. Commit `feat: gráfico de RM en /rm (T136)`.
- **Verificaciones:** `./mvnw clean verify` en verde: 927 del backend y 503 de Vitest (32 archivos). Antes del arreglo fallaban 3–4 tests de otros archivos en cada corrida, también en `5920244`. No probado a mano.
- **Pendientes:** `web/node_modules` se vacía solo minutos después de instalar (probablemente por iCloud en Documentos); 2 errores de lint en `Plan.tsx`.

## 2026-12-06 — T135: funciones de rango del gráfico de RM

- **Objetivo:** las funciones puras del gráfico de RM (decisión 157): historial → puntos y recorte a 3 meses / 1 año / todo, arrancando con el RM vigente al inicio del rango.
- **Resultado:** `puntosEvolucion`, `inicioDelRango` y `recortarAlRango` en `web/src/paginas/formatoRM.ts`, con `formatoRM.test.ts` nuevo (19 tests). Commit `feat: funciones de rango del gráfico de RM (T135)`.
- **Verificaciones:** `./mvnw clean verify` en verde: 927 del backend y 500 de Vitest (32 archivos). Un primer `npx vitest` falló porque `web/node_modules` estaba incompleto (sin `.bin`); después de que el build reinstaló las dependencias anduvo.
- **Pendientes:** ninguno.

## 2026-12-05/06 — Plan de los pasos 17–19 y cierre de T134

- **Objetivo:** planificar tres pedidos del usuario (RM con gráfico de evolución, avisos push al entrenador, ver los videos viejos de hasta 3 meses), acordar el paso 17 y cerrar T134.
- **Resultado:** pasos 17 (T135–T138), 18 (T139–T142) y 19 (T143–T148) en `CURRENT_STATE.md`, con las decisiones 157–159 propuestas y 13 preguntas abiertas; paso 17 acordado (`cc24947`). T134 cerrada con la confirmación del usuario: `main` ya estaba en `a6763c3` con el paso 16, V32–V34 y la decisión 156, desplegado y probado en el celular. Paso 16 movido a `HISTORIAL.md`; quitado de `ACUERDOS.md` el acuerdo de la unificación de RM, que ya se implementó en `1040bc1`.
- **Verificaciones:** sin cambios de código; no se corrieron tests (el último verde es el de T133: 927 del backend y 480 de Vitest).
- **Pendientes:** acordar las preguntas 5–13 (pasos 18 y 19) antes de empezarlos.

## 2026-12-04 — T133: entrenador y PDF para circuitos

- **Objetivo:** aplicar la parte del entrenador y del PDF de la decisión 154: mostrar en `/jugadores/:id/plan` (solo lectura) el circuito con `"5 vueltas en 18:32"` y tiempos por vuelta sin controles de edición/acción, y mostrar el circuito en el PDF del día (`web/src/pdfDia.ts`) con sus vueltas (fijas o libres) y lugar para anotar.
- **Resultado:** `etiquetaVueltasCircuito` en `web/src/paginas/formatoPlan.ts`; resguardo `!soloLectura` en la limpieza de `localStorage` en `TarjetaCircuito` de `web/src/paginas/Plan.tsx`; soporte de circuitos (`circuitoPdf` con vueltas fijas, vueltas libres y resultado cargado) en `web/src/pdfDia.ts`; y tests nuevos en `web/src/paginas/JugadorEntrenador.test.tsx` (2 tests) y `web/src/pdfDia.test.ts` (3 tests).
- **Verificaciones:** `./mvnw clean verify` (zona `America/Argentina/Buenos_Aires`) en verde (`BUILD SUCCESS`): 927 tests de backend y 480 tests de Vitest en 31 archivos (en una primera corrida hubo 1 timeout aislado en `Ejercicios.test.tsx` bajo carga paralela; corrió aparte 35/35 en verde y luego pasó la corrida completa).
- **Pendientes:** ninguno (la verificación manual del circuito en lectura y el PDF descargado se suma al cierre del paso 16 en T134).

## 2026-12-04 — T132: tarjeta del circuito en `/plan`

- **Objetivo:** aplicar la parte del jugador de la decisión 154 en `/plan` (tarjeta del circuito, cronómetro `mm:ss`, `+ Vuelta`, `Deshacer vuelta`, `Terminar` o fin automático, `localStorage`, Wake Lock, y alta/edición/borrado del resultado con la regla de 7 días de la decisión 75).
- **Resultado:** `formatoCronometro`, `resumenCircuito` y `parsearCronometro` en `web/src/paginas/formatoPlan.ts`; `TarjetaCircuito`, persistencia en `localStorage`, `useWakeLock`, `POST`/`PUT`/`DELETE …/circuito`, generalización de `sePuedeEditar`/`sePuedeMover` e integración en `ContenidoDelDia` en `web/src/paginas/Plan.tsx`; y 4 tests con `vi.useFakeTimers` en `web/src/rutas.test.tsx`.
- **Verificaciones:** `./mvnw clean verify` (zona `America/Argentina/Buenos_Aires`) en verde: 927 tests de backend y 475 tests de Vitest en 31 archivos (`BUILD SUCCESS`).
- **Pendientes:** ninguno (el comportamiento real de Wake Lock y el cronómetro en el celular se prueban a mano en el cierre del paso 16 en T134).

## 2026-12-04 — T131: circuitos en el editor

- **Objetivo:** aplicar la parte del editor de la decisión 153 en plantilla y plan asignado: botón `"+ Circuito"`, recuadro del circuito, `"+ Ejercicio al circuito"`, `"Cambiar vueltas"` y `"Deshacer circuito"`.
- **Resultado:** soporte de `circuito` en `RecuadroBloque.tsx` (reutilizado también en `DiaAsiQueda`), `"+ Circuito"` con elección de vueltas fijas o libres y una sola serie por ejercicio (`CamposSerie` en controles, validación de 1 serie en notación escrita y `"Editar series"`), `"+ Ejercicio al circuito"`, `"Cambiar vueltas"` (`PATCH …/circuito/vueltas`), `"Deshacer circuito"` (`POST …/circuito/deshacer`) en `EditorPlantilla.tsx` y `EditorPlanAsignado.tsx`, y tests en `EditorPlantilla.test.tsx` y `EditorPlanAsignado.test.tsx`.
- **Verificaciones:** `./mvnw clean verify` (zona `America/Argentina/Buenos_Aires`) en verde: 927 tests de backend y 471 tests de Vitest en 31 archivos (`BUILD SUCCESS`).
- **Pendientes:** `copiaDeSemana` en `EditorPlantilla.tsx` no copia `circuito` ni `vueltas` al duplicar una semana (anotado en "Sin paso asignado" de `CURRENT_STATE.md`).

## 2026-12-04 — T130: escritura `Circuito X5` y `Circuito`

- **Objetivo:** aplicar la parte de escritura de la decisión 153 (junto con 139 y 151): reconocer `Circuito X5` y `Circuito` (vueltas libres) en `web/src/escrituraDia.ts`, validar una sola serie por ejercicio, volver un día con circuitos a texto e integrarlo en el cajón `"Importar escritura"` (plantilla y plan asignado).
- **Resultado:** soporte en `web/src/escrituraDia.ts` (`Circuito XN`, `Circuito`, validación de 1 serie por renglón y `vueltas >= 1`, `escribirDia` con circuito de 1 o más ejercicios), mapeo de `circuito` y `vueltas` en `EditorPlantilla.tsx` y `EditorPlanAsignado.tsx`, reglas `"¿Cómo se escribe?"`, badges y vista `"Así queda"` en el cajón, y tests en `escrituraDia.test.ts`, `EditorPlantilla.test.tsx` y `EditorPlanAsignado.test.tsx`.
- **Verificaciones:** `./mvnw clean verify` (zona `America/Argentina/Buenos_Aires`) en verde: 927 tests de backend y 468 tests de Vitest en 31 archivos (`BUILD SUCCESS`).
- **Pendientes:** ninguno (se prueba a mano en producción con el cierre del paso 16 en T134).

## 2026-12-04 — T129: resultado del circuito

- **Objetivo:** aplicar la decisión 154 en el backend: migración V33 (`resultado_circuito` y `resultado_circuito_vuelta`), endpoints `POST`/`PUT`/`DELETE …/ejercicios/{ejercicioId}/circuito`, lectura embebida en el plan, estado del día, cumplimiento sin volumen, panel del entrenador, borrado programado, OpenAPI y tipos de la web.
- **Resultado:** V33, entidad `ResultadoCircuito`, `ResultadoCircuitoRepository`, DTOs, `ResultadoCircuitoService`, `ResultadoCircuitoController`, embebido en `PlanAsignadoResponse`/`PlanAsignadoMapper` marcando `hecha` en todas las series del circuito, cumplimiento sin volumen en `ProgresoPlanService`/`ProgresoPlanMapper`, conteo en `PlanAsignadoRepository.resumenDiasSemana` (`PanelEntrenadorService`), borrado en `BorradoProgramadoService`, `OpenApiTest` (132 operaciones), `web/src/api/esquema.ts` y `docs/PROJECT_MAP.md` (`f27f40e`).
- **Verificaciones:** `./mvnw clean verify` (zona `America/Argentina/Buenos_Aires`) en verde: 920 tests de backend y 459 tests de Vitest en 31 archivos (`tsc -b && vite build` sin errores).
- **Pendientes:** `MovimientoDiaService` y `EdicionPlanAsignadoService` (`reemplazarDia`, `reemplazarEjercicio`) todavía no consultan `ResultadoCircuitoRepository` (anotado en "Sin paso asignado" de `CURRENT_STATE.md`).

## 2026-12-04 — T128: modelo y API del circuito

- **Objetivo:** aplicar la decisión 153 en el backend: migración V32 (`circuito` y `vueltas`), operaciones para crear, cambiar vueltas y deshacer un circuito en plantilla y plan asignado, copia al asignar/duplicar semana/reemplazar día, DTOs, OpenAPI y tipos de la web.
- **Resultado:** V32 en `plantilla_ejercicio` y `plan_asignado_ejercicio`, `PlantillaEjercicio`/`PlanAsignadoEjercicio`/`PlanAsignado`, DTOs (`CircuitoVueltasRequest`, `CrearPlantillaRequest.Ejercicio`, `PlantillaResponse.Ejercicio`, `PlanAsignadoResponse.Ejercicio`) y mappers, reglas de 1 serie y preservación de cabeza en `PlantillaService`, `EdicionPlantillaService`, `EdicionPlanAsignadoService` y `AsignacionPlanService`, endpoints `PATCH …/circuito/vueltas` y `POST …/circuito/deshacer` en plantilla y plan asignado, `web/src/api/esquema.ts` y `docs/PROJECT_MAP.md`.
- **Verificaciones:** `./mvnw clean verify` (con zona `America/Argentina/Buenos_Aires`) en verde: 900 tests de backend (incluyendo `MigracionCircuitosTest`, `OpenApiTest` y tests de API/servicio de T128) y 459 tests de Vitest en 31 archivos (`tsc -b && vite build` sin errores).
- **Pendientes:** `npm run tipos` completo sobre `web/src/api/esquema.ts` regenera como opcionales campos de `ClipTecnicaResponse`, `ClipEnlaceResponse` y `VocabularioEntrenadorResponse` escritos a mano como obligatorios en T89/T99 (anotado en "Sin paso asignado" de `CURRENT_STATE.md`).

## 2026-12-03 — T127: cierre del paso 15

- **Objetivo:** verificar el paso 15 (T124–T126), mergear `desarrollo` a `main` con permiso, desplegar y probarlo en el celular sobre producción.
- **Resultado:** `main` pasó a `fcd1d2a` por fast-forward con aprobación del usuario (el usuario corrió el merge y `git push origin main desarrollo` porque el permiso de la app bloqueó el comando), y el push desplegó. Paso 15 cerrado: su lista de tareas pasó a `HISTORIAL.md`.
- **Verificaciones:** `./mvnw clean verify` en verde (892 tests de backend y 459 de Vitest en 31 archivos). El usuario probó el paso 15 en el celular sobre producción y lo dio por bueno.
- **Pendientes:** aviso de `npm` sobre scripts de instalación de `core-js` y `fsevents` (anotado en "Sin paso asignado").

## 2026-12-03 — T126: recordar ejercicios y bloques abiertos en `sessionStorage`

- **Objetivo:** persistir en `sessionStorage` por ruta y día los ejercicios sueltos y bloques abiertos de `VistaPlan` (`/plan` y `/jugadores/:id/plan`) para conservarlos al volver con `"Mi plan"` o recargar, y olvidarlos al cerrar el día (decisiones 142, 149 y 152).
- **Resultado:** `TarjetaEjercicio` y `TarjetaBloque` pasaron a controladas desde `ContenidoDelDia` en `web/src/paginas/Plan.tsx`, guardando los IDs abiertos bajo `abiertos:${pathname}:${jugadorId}:${plan.id ?? 0}:${diaId}` y borrándolos al cerrar el día; se agregaron tests en `web/src/rutas.test.tsx` y `web/src/paginas/JugadorEntrenador.test.tsx`, se limpió `sessionStorage` en `web/src/test/setup.ts` y se evitó la colisión de headings con el modal de video en `web/src/rutas.test.tsx`.
- **Verificaciones:** `./mvnw clean verify` en verde (892 tests de backend y 459 tests de Vitest en 31 archivos, `BUILD SUCCESS`). No probado a mano en navegador.
- **Pendientes:** ninguno.

## 2026-12-03 — T125: bloque cerrado en una sola tabla en `VistaPlan`

- **Objetivo:** mostrar cada bloque de 2 o más ejercicios cerrado por defecto en `VistaPlan` (`/plan` y `/jugadores/:id/plan`) con sus renglones y `"N vueltas"` si corresponde, abriendo/cerrando una sola tabla con todas sus series y `"Bloque terminado"` al pie (decisiones 151 y 152).
- **Resultado:** implementado en `web/src/paginas/RecuadroBloque.tsx` y `web/src/paginas/Plan.tsx` (`TarjetaBloque` y extracción de `FilaSerie`/`AvisosRm`), con tests ajustados y nuevos en `web/src/rutas.test.tsx` y `web/src/paginas/JugadorEntrenador.test.tsx`.
- **Verificaciones:** `./mvnw clean verify` en verde (892 tests de backend y 457 tests de Vitest en 31 archivos, `BUILD SUCCESS`). No probado a mano en navegador.
- **Pendientes:** ninguno.

## 2026-12-03 — T124: ejercicio suelto cerrado en `VistaPlan`

- **Objetivo:** mostrar cada ejercicio suelto cerrado por defecto en `VistaPlan` (`/plan` y `/jugadores/:id/plan`) con su resumen de series y estado, abriendo/cerrando su tabla al tocarlo (decisión 152).
- **Resultado:** implementado en `web/src/paginas/Plan.tsx` (`TarjetaEjercicio` y `ContenidoDelDia` cuando `bloque.length === 1`), con tests ajustados y nuevos en `web/src/rutas.test.tsx`, `web/src/paginas/JugadorEntrenador.test.tsx` y `web/src/paginas/ClipSerie.test.tsx`.
- **Verificaciones:** `./mvnw clean verify` en verde (892 tests de backend y 455 tests de Vitest en 31 archivos, `BUILD SUCCESS`). No probado a mano en navegador.
- **Pendientes:** ninguno.

## 2026-12-03 — T123: cierre del paso 14

- **Objetivo:** probar a mano el paso 14 (T119–T122), mergear `desarrollo` a `main` con aprobación (decisión 130) para desplegar y cerrar el paso 14 en los documentos.
- **Resultado:** prueba manual en entorno local descartable aprobada por el usuario, merge fast-forward de `desarrollo` (`6fdc433`) a `main`, `git push origin main` para desplegar, y cierre del paso 14 moviendo T119–T123 a `docs/HISTORIAL.md` y dejando T124 en `docs/NEXT_ACTION.md`.
- **Verificaciones:** `./mvnw clean verify` en verde (892 tests de backend y 452 tests de Vitest en 31 archivos, `BUILD SUCCESS`) y prueba manual en local aprobada por el usuario.
- **Pendientes:** verificar en producción y celular real (`https://erreme.tail7a67d4.ts.net`) lo del paso 14 una vez completado el despliegue.

## 2026-12-03 — T122: "3 vueltas" en RecuadroBloque

- **Objetivo:** mostrar `"N vueltas"` (decisión 151) en el recuadro del bloque del editor (`RecuadroBloque`) cuando todos sus ejercicios tienen N (2 o más) series iguales.
- **Resultado:** se exportó `vueltasDeBloque` en `web/src/escrituraDia.ts`, se agregó la prop `vueltas` y el badge `"N vueltas"` en `web/src/paginas/RecuadroBloque.tsx`, se pasó desde `DiaAsiQueda` y `TarjetaDia` en `web/src/paginas/EditorPlantilla.tsx`, y se sumaron tests en `web/src/paginas/EditorPlantilla.test.tsx`.
- **Verificaciones:** `./mvnw clean verify` en verde: 892 tests de backend y 452 tests de Vitest (31 archivos), `BUILD SUCCESS`.
- **Pendientes:** verificación manual en navegador (anotada en `NEXT_ACTION.md`).

## 2026-12-03 — T121: bloques con vueltas en la escritura

- **Objetivo:** implementar `Bloque XN` (decisión 151) en `escrituraDia.ts` y en el cajón "Importar escritura" de `EditorPlantilla.tsx`.
- **Resultado:** implementado `Bloque XN` en `web/src/escrituraDia.ts` (`leerEscritura`, `separarRenglon`, `conNombre`, `escribirDia`, `EJEMPLO_DIA`), badge `"N vueltas"` en Revisar y ayuda en `web/src/paginas/EditorPlantilla.tsx`, más tests en `escrituraDia.test.ts` y `EditorPlantilla.test.tsx`.
- **Verificaciones:** `./mvnw clean verify` en verde: 892 tests de backend y 451 tests de Vitest (31 archivos), `BUILD SUCCESS`.
- **Pendientes:** prueba manual en navegador (anotada en `NEXT_ACTION.md`).

## 2026-12-03 — T120: minutos en las series

- **Objetivo:** implementar minutos en las series según la decisión 150 (`5m`, `5min`, `1m30s` guardados en segundos; `"5 min"` y `"1 min 30 s"` en editor, plan, cajón del resultado y PDF; `5m` al pasar un día a texto).
- **Resultado:** implementado en `web/src/notacionSeries.ts`, `web/src/seriesVolumen.ts`, `web/src/paginas/formatoPlan.ts`, `web/src/paginas/EditorPlantilla.tsx` y `web/src/paginas/ResultadoSerie.tsx` (junto con `pdfDia.ts` vía `formatoPlan.ts`), más tests en Vitest.
- **Verificaciones:** `./mvnw clean verify`: 892/892 tests de Java y `npm run build` (`tsc -b && vite build`) en verde (en esa corrida `npm-test` dio 10 timeouts de 5000 ms); `npm test` directo en `web/`: 31/31 archivos y 441/441 tests en verde; `npm run lint` en verde.
- **Pendientes:** prueba manual en navegador (anotada en `NEXT_ACTION.md`).

## 2026-12-03 — T119: asignar una plantilla copia los bloques

- **Objetivo:** copiar `combinadoConAnterior` al asignar una plantilla en `PlanAsignado.desde` y verificarlo con un test de API.
- **Resultado:** en `PlanAsignado.desde` (`model/PlanAsignado.java`) se agregó `delDia.combinarConAnterior(ejercicioOrigen.isCombinadoConAnterior())`, y se verificó en `AsignacionPlanControllerTest` (y que `AsignacionPlanService` ya lo copia al duplicar una semana).
- **Verificaciones:** `./mvnw clean test`: 892 tests del backend en verde.
- **Pendientes:** ninguno.

## 2026-12-03 — Plan de los pasos 14 a 16 y cierre de T118

- **Objetivo:** planificar el pedido nuevo del usuario (minutos en las series, `Bloque X3` con una serie por renglón, plan cerrado por ejercicio y circuitos con cronómetro y "+ Vuelta") en pasos y tareas, y cerrar T118.
- **Resultado:** decisiones 150–154 en `DECISIONS.md`, pasos 14–16 (T119–T134) en `CURRENT_STATE.md` y el bug de `PlanAsignado.desde` (no copia los bloques) pasado a T119 (`158366b`). T118 hecha según el usuario: `main` en `3e85704` con el paso 13, desplegado y probado; la lista del paso 13 pasó a `HISTORIAL.md` y `NEXT_ACTION.md` quedó en T119.
- **Verificaciones:** `./mvnw clean test`: 892 tests del backend, todos en verde. Sin cambios de código en la sesión.
- **Pendientes:** ninguno.

## 2026-12-02 — T117: "Corregir el texto" pone el cursor en el primer renglón con error

- **Objetivo:** en "Importar escritura" (`EditorPlantilla.tsx`), al tocar `"Corregir el texto"`, volver al paso de escribir con foco en el `Textarea` y el cursor al principio del primer renglón con error.
- **Resultado:** en `FormularioImportarEscritura` (`EditorPlantilla.tsx`) se agregó `inicioDeLinea`, `textoRef`, `cursorPendiente`, `corregir()` y un `useEffect` al pasar a `'escribir'` para enfocar y ubicar la selección al inicio del primer renglón con error; tests en `EditorPlantilla.test.tsx`.
- **Verificaciones:** `./mvnw clean verify`: 892 tests del backend y 430 de Vitest (30 archivos), todos en verde. No probado a mano.
- **Pendientes:** ver a mano en el navegador y el celular que `"Corregir el texto"` deje el foco en el `Textarea` y el cursor al principio del primer renglón con error (en "Verificación pendiente" de `NEXT_ACTION.md`).

## 2026-12-02 — T116: "Mi plan" vuelve a la semana y al día

- **Objetivo:** aplicar la decisión 149 en `/plan` (`Plan.tsx`) para que al volver a `/plan` sin `?semana=` ni `?dia=` (por ejemplo, desde el menú `"Mi plan"`) se recuperen los últimos de esa pestaña guardados en `sessionStorage`, y cerrar el día tocándolo (decisión 141) borre el día guardado.
- **Resultado:** en `VistaPlan` (`Plan.tsx`, `!soloLectura`) se guarda en `sessionStorage` (`plan:${jugadorId}:${plan.id}`) la semana/día y se recupera al entrar sin parámetros antes del montaje para respetar el scroll guardado; tests agregados en `rutas.test.tsx`. Commit `feat(web): T116 volver a la semana y al día en Mi plan`.
- **Verificaciones:** `./mvnw clean verify`: 892 tests del backend y 429 de Vitest (30 archivos), todos en verde. No probado a mano.
- **Pendientes:** ver a mano en el navegador y el celular que volver desde `"Mi plan"` tras abrir un día o cambiar de semana mantenga el lugar, y que cerrar el día no lo vuelva a abrir (en "Verificación pendiente" de `NEXT_ACTION.md`).

## 2026-12-02 — T115: día empezado en el botón del plan

- **Objetivo:** aplicar la decisión 148 en `BotonDia` (`Plan.tsx`, compartido por `/plan` y `/jugadores/:id/plan`) para mostrar `"<hechas>/<total>"` en días con algunas series hechas, `"Pendiente"` sin hechas y `"Completo"` con todas hechas.
- **Resultado:** se reemplazó `estaCompleto` por `estadoDia` en `Plan.tsx` y se actualizaron/agregaron tests en `rutas.test.tsx` y `JugadorEntrenador.test.tsx`. Commit `T115: día empezado en el botón del plan`.
- **Verificaciones:** `./mvnw clean verify`: 892 tests del backend y 424 de Vitest (30 archivos), todos en verde. No probado a mano.
- **Pendientes:** ver a mano en el navegador y el celular el badge de día empezado (`"<hechas>/<total>"`), `"Pendiente"` y `"Completo"` en `/plan` y `/jugadores/:id/plan` (en "Verificación pendiente" de `NEXT_ACTION.md`).

## 2026-12-02 — T114: día sin nombre sin "·" colgado

- **Objetivo:** evitar el `" · "` colgado cuando un día del plan no tiene nombre en `BotonDia`, el título del día, el cajón de mover día (`Plan.tsx`) y el título del PDF (`pdfDia.ts`), compartiendo el formato desde `formatoPlan.ts`.
- **Resultado:** se agregó `tituloDia` en `formatoPlan.ts` y se usó en los 3 lugares de `Plan.tsx` y en `contenidoPdfDia` (`pdfDia.ts`), con tests en `pdfDia.test.ts` y `rutas.test.tsx`. Commit `web: evitar "·" colgado en días sin nombre (T114)`.
- **Verificaciones:** `./mvnw clean verify`: 892 tests del backend y 424 de Vitest (30 archivos), todos en verde. No probado a mano.
- **Pendientes:** ver a mano en el navegador y el celular un día sin nombre en `/plan`, el cajón de mover día y el PDF (en "Verificación pendiente" de `NEXT_ACTION.md`).

## 2026-12-02 — T113: "rep" / "reps" y "1 serie" en el plan

- **Objetivo:** mostrar `"rep"` en singular (1) y `"reps"` en plural (resto) en `Plan.tsx`, `formatoPlan.ts` y `pdfDia.ts`, y corregir `"1 series"` por `"1 serie"` (`"¿Marcar hecha 1 serie…"`) en la confirmación del marcado rápido de `Plan.tsx`.
- **Resultado:** se agregaron `conUnidadRep` y `volumenConUnidad` en `formatoPlan.ts` y se usaron en `hecho`, `Planificado` (`Plan.tsx`) y `pdfDia.ts`; en `Plan.tsx` la confirmación con 1 serie pasó a `"¿Marcar hecha 1 serie con lo planificado?"` y botón `"Marcar hecha"`. Se actualizaron y agregaron tests en `pdfDia.test.ts`, `rutas.test.tsx` y `JugadorEntrenador.test.tsx`. Commit `fix(web): singular y plural de rep/reps y 1 serie en el plan`.
- **Verificaciones:** `./mvnw clean verify`: 892 tests del backend y 422 de Vitest (30 archivos), todos en verde. No probado a mano.
- **Pendientes:** ver a mano en el navegador y el celular `"1 rep"` / `"reps"` y `"¿Marcar hecha 1 serie…"` (en "Verificación pendiente" de `NEXT_ACTION.md`).

## 2026-12-02 — T110: el cajón "+ Ejercicio" recuerda el modo

- **Objetivo:** aplicar la decisión 146 (amplía la 138): que el cajón "+ Ejercicio" (`FormularioEjercicio`) abra en el último modo usado ("Escribir las series" o "Usar los controles"), guardado en `localStorage`, abriendo en escrito la primera vez o ante error/valor desconocido.
- **Resultado:** en `EditorPlantilla.tsx` se agregaron `leerModoEscrito` y `guardarModoEscrito` (clave `'editor:modo-ejercicio'`, con `try/catch`) para inicializar `escrito` y persistirlo al cambiar de modo. Se agregaron 3 tests en `EditorPlantilla.test.tsx`, se limpió `localStorage` en `afterEach` y se quitaron clics repetidos a `"Usar los controles"` en `EditorPlantilla.test.tsx` y `EditorPlanAsignado.test.tsx` (con permiso del usuario). Commit `T110: recordar el modo del cajón "+ Ejercicio" (decisión 146)`, pusheado a `desarrollo` y mergeado a `main` por fast-forward con aprobación del usuario.
- **Verificaciones:** `./mvnw clean verify`: 892 tests del backend y 419 de Vitest (30 archivos), todos en verde. No probado a mano.
- **Pendientes:** ver a mano en el navegador y el celular que "+ Ejercicio" recuerda el modo al reabrir y recargar (en "Verificación pendiente" de `NEXT_ACTION.md`).

## 2026-12-02 — T112: Enter desde las series va a la carga elegida

- **Objetivo:** aplicar la decisión 147 (corrige la 134): sacar el selector de carga de la cadena de Enter para que desde las series pase directo a "Porcentaje" o "Kilos", y con "Sin carga" guarde, en "+ Ejercicio" (controles), "+ Varias" y editar serie.
- **Resultado:** en `EditorPlantilla.tsx` se eliminó `enfocarRadio` y el `ref`/`onKeyDown` del `SegmentedControl` de `CamposCarga`, pasando una única `valorRef` compartida entre "Porcentaje" y "Kilos"; en `CamposSerie`, `FormularioEjercicio` y `FormularioVarias`, Enter desde las series enfoca `valorRef` o guarda si la carga es `SIN_CARGA`, y `enterKeyHint` pasa a `"done"` con `SIN_CARGA`. Se ajustaron los tests de teclado en `EditorPlantilla.test.tsx` (incluidos los 4 de T111, `+ Varias`, editar serie y `Máximas`, más guardado directo con `Sin carga`) y en `EditorPlanAsignado.test.tsx` (con permiso del usuario). Commit `T112: Enter desde las series va a la carga elegida (decisión 147)`.
- **Verificaciones:** `./mvnw clean verify`: 892 tests del backend y 416 de Vitest (30 archivos), todos en verde. No probado a mano.
- **Pendientes:** ver a mano en el navegador y el celular la nueva cadena de Enter y el "3x280" (en "Verificación pendiente" de `NEXT_ACTION.md`).

## 2026-12-02 — T111: diagnóstico del "3x280"

- **Objetivo:** reproducir con un test que Enter en "Series × repeticiones" del cajón "+ Ejercicio" no mueva el foco y el % se escriba en las series (problema 4 del paso 13).
- **Resultado:** no se reproduce. 4 tests nuevos en `EditorPlantilla.test.tsx` escriben "3x2", Enter, Enter y "80" en cuatro casos: lo escrito válido; inválido y sin ejercicio; el desplegable de "Ejercicio" abierto al pasar con el mouse; y abierto con un ejercicio elegido y Enter sin opción resaltada. En todos, el 80 queda en "Porcentaje". Sin cambios en `EditorPlantilla.tsx`. `manejarEnter` solo deja el foco en el campo si el Enter llega con `isComposing` (teclado del celular) o si el navegador no enfoca el radio oculto de "% del RM"; T112 lleva el Enter directo a "Porcentaje". Commit `T111: diagnóstico del 3x280 (no se reproduce)`.
- **Verificaciones:** `./mvnw clean verify`: 892 tests del backend y 415 de Vitest, todos en verde. No probado a mano.
- **Pendientes:** ver a mano en el celular el "3x280" después de T112 (en "Verificación pendiente" de `NEXT_ACTION.md`).

## 2026-12-02 — T109: orden del buscador de ejercicios

- **Objetivo:** que el buscador de ejercicios ponga primero el nombre igual a lo escrito (decisión 145, problema 2 del paso 13).
- **Resultado:** `busqueda.ts` tiene `normalizarNombre`, copia de `NombresEjercicio.normalizar` del backend (decisión 124), y `filtroEjercicios` ordena por igual / empieza con / resto, cada grupo alfabético, antes de cortar en 20; también entran los iguales o que empiezan con lo escrito ya normalizado ("cargada de potencia" encuentra "CARGADA DE POT"). Con la búsqueda vacía queda el orden de siempre. Tests nuevos en `busqueda.test.ts` y uno de "+ Ejercicio" en `EditorPlantilla.test.tsx` (falla con el filtro anterior). Commit `T109: orden del buscador de ejercicios (decisión 145)`.
- **Verificaciones:** `./mvnw clean verify`: 892 tests del backend y 411 de Vitest, todos en verde en la segunda corrida. En la primera fallaron `CargaWebTest` (5) y `ManifestPwaTest` (1) con 401 en lugar de 200; solos pasan. No probado a mano.
- **Pendientes:** Enter elige el primero solo en "+ Ejercicio" (los otros buscadores no tienen `selectFirstOptionOnChange`) y el 401 intermitente de `CargaWebTest` / `ManifestPwaTest`; los dos en "Sin paso asignado".

## 2026-12-02 — T108: login después de "Salir"

- **Objetivo:** que, tras "Salir", el siguiente usuario entre a su inicio y no a la página del anterior (problema 1 del paso 13).
- **Resultado:** causa confirmada con tests: `salir` ponía `sin-sesion` y `RequiereSesion` mandaba al login con `desde` igual a la página abierta. Ahora `salir` deja `salio: true` (campo opcional nuevo en `EstadoSesion`, `contexto.ts`, aprobado por el usuario aunque no estaba en la lista) y la guardia no pone `desde` en ese caso. 3 tests nuevos en `rutas.test.tsx`. Commit `T108: login después de 'Salir' va al inicio del que entra`.
- **Verificaciones:** `./mvnw clean verify`: 892 tests del backend y 406 de Vitest, todos en verde. Los dos tests de "Salir" fallaban antes del arreglo. No probado a mano.
- **Pendientes:** ninguno.

## 2026-12-02 — T106: cierre del paso 12

- **Objetivo:** cerrar el paso 12: merge a `main` con permiso, deploy y prueba en el celular de los cuatro arreglos.
- **Resultado:** `main` ya estaba en `cb6b045` con T101–T105 y el deploy de ese día salió bien (sin migraciones; la base sigue en V31). El usuario confirmó en el celular cerrar el día tocándolo, "Unir con el de arriba", las series salteadas nombradas y volver al mismo lugar del plan. No se mergeó nada: el commit de docs del paso 13 (`11d643e`) va con el próximo merge, por pedido del usuario. La lista del paso 12 pasó a `HISTORIAL.md` y el paso 13 quedó en curso. Commit `docs: cierre del paso 12 (T106)`.
- **Verificaciones:** el código no cambió desde T104 (892 tests del backend y 403 de Vitest en verde con `./mvnw clean verify`); deploy `Deploy appGym` de `cb6b045` en verde.
- **Pendientes:** ninguno.

## 2026-12-02 — T104: volver al mismo lugar del plan

- **Objetivo:** aplicar la decisión 142: al recargar o volver a la app en `/plan` o `/jugadores/:id/plan`, ver la misma semana, el mismo día y la misma posición de la pantalla.
- **Resultado:** en `Plan.tsx`, la semana elegida sin día abierto va en `?semana=` (sale `semanaManual`; `conSemana` reemplaza a `sinDia` y abrir un día saca `?semana=`), y `usePosicionGuardada` guarda la posición en `sessionStorage` por ruta y la recupera al montarse `VistaPlan`, cuando el plan ya cargó. En `rutas.test.tsx` hay 5 tests nuevos y 2 ajustados. Con permiso del usuario se arreglaron 4 tests que fallaban por tiempo con la suite entera, en `EditorPlantilla.test.tsx` (espera del chunk, espera de `?semana=3` en "duplica con descarga" y 15 s para el de bloques) y en `Ejercicios.test.tsx` (menú con `hidden: true`). Commit `T104: volver al mismo lugar del plan (decisión 142)`.
- **Verificaciones:** `./mvnw clean verify`: 892 tests del backend y 403 de Vitest, todos en verde (en las dos corridas anteriores fallaron 3 y 2 tests por tiempo, que se arreglaron). No probado a mano en el celular (queda para T106).
- **Pendientes:** el pedido de clips sin handler en los tests del plan del entrenador (a "Sin paso asignado").

## 2026-12-02 — T103: avisar qué series saltea "Bloque terminado"

- **Objetivo:** aplicar la decisión 144: que "Ejercicio hecho" y "Bloque terminado" nombren, en la confirmación y en el aviso final, cada serie que queda sin marcar, con el ejercicio, su número y el motivo.
- **Resultado:** `paraMarcar` (`Plan.tsx`) devuelve las salteadas (al máximo o en % sin RM) con el número de la tabla, y `faltaCargar` (`HechoRapido.ts`) arma "Falta cargar: Plancha serie 1 (al máximo)". La confirmación muestra esa línea y `useMarcarHecho` la suma al aviso final, también tras un error y aunque se haya marcado una sola serie. Siguen salteándose y cortando en el primer error. Los tests de hecho rápido de `rutas.test.tsx` esperan los textos nuevos; el de T102 ahora afirma que el aviso final nombra la serie al máximo. Commit `T103: avisar qué series saltea 'Bloque terminado' (decisión 144)`.
- **Verificaciones:** `./mvnw clean verify`: 892 tests del backend en verde; Vitest 397 de 398: falló por tiempo "duplica con descarga (negativos) y con 0 copia igual" de `EditorPlantilla.test.tsx` (no tocado), que pasa con el archivo solo (49 de 49). eslint en verde en los archivos tocados. No probado a mano.
- **Pendientes:** ninguno nuevo (el test por tiempo se sumó a "Sin paso asignado").

## 2026-12-02 — T102: diagnóstico de "Bloque terminado"

- **Objetivo:** saber por qué "Bloque terminado" en `/plan` no marcó todo el bloque (caso que reportó el usuario el 2026-12-02) y dejarlo reproducido con un test.
- **Resultado:** el usuario confirmó que las series que quedaron eran al máximo, que "Bloque terminado" saltea a propósito (decisión 136): no hubo error a mitad ni series en % sin kilos. El salteo solo se avisa en la confirmación; después el botón desaparece aunque el bloque no esté completo y el aviso final ("Se marcaron N series") no las nombra. Un test nuevo en `rutas.test.tsx` lo documenta (en verde, sin cambios de código). El usuario aprobó la decisión 144 (nombrar las series salteadas en la confirmación y en el aviso final), que se aplica en T103. Commit `T102: diagnóstico de 'Bloque terminado' (series al máximo, decisión 136)`.
- **Verificaciones:** `./mvnw clean verify` en verde (892 tests del backend y 398 de Vitest en 30 archivos).
- **Pendientes:** la confirmación dice "1 series" con una sola serie (anotado en "Sin paso asignado").

## 2026-12-02 — T105: "Unir con el de arriba" en el editor

- **Objetivo:** volver a poner "Unir con el de arriba" en el menú ⋯ de un ejercicio suelto del editor, en la plantilla y en el plan asignado (decisión 143), sin perder "Sacar del bloque" ni "Deshacer bloque".
- **Resultado:** `Operaciones` suma `unirConElDeArriba`, que llama a `…/ejercicios/{ejercicioId}/unir` en `EditorPlantilla.tsx` y en `EditorPlanAsignado.tsx`; la opción aparece en un ejercicio suelto que no es el primero del día. La API no cambió: `unir` marca `combinadoConAnterior`, así que con un bloque arriba el ejercicio entra a su final. Un test nuevo en cada archivo de tests del editor (el de la plantilla también saca del bloque después de unir). Commit `T105: "Unir con el de arriba" en el editor (decisión 143)`.
- **Verificaciones:** `./mvnw clean verify` en verde (892 tests del backend y 397 de Vitest en 30 archivos). No se probó a mano.
- **Pendientes:** probar a mano unir en la plantilla y en el plan (queda para la prueba en el celular de T106).

## 2026-12-02 — T101: tocar el día abierto lo cierra

- **Objetivo:** que en `/plan` y en `/jugadores/:id/plan` tocar el día abierto lo cierre, quedando en la misma semana (decisión 141).
- **Resultado:** `elegirDia` (`web/src/paginas/Plan.tsx`) cierra el día abierto: saca `?dia=` con `sinDia` (conserva `?plan=`), cierra los cajones del resultado y de mover y deja `semanaManual` en la semana del día. Dos tests nuevos en `rutas.test.tsx` (jugador, y entrenador con `?plan=1`). Además, a pedido del usuario, se sumó T107: prueba manual de toda la app cuando terminen todos los pasos (último paso de la hoja de ruta). Commit `T101: tocar el día abierto lo cierra (decisión 141)`.
- **Verificaciones:** `./mvnw clean verify` en verde (892 tests del backend y 395 de Vitest en 30 archivos). No se probó a mano.
- **Pendientes:** T107 (prueba manual de toda la app, al final de la hoja de ruta).

## 2026-12-01 — T99: vocabulario aprendido por entrenador

- **Objetivo:** implementar el vocabulario aprendido por entrenador (decisión 140) para recordar errores de tipeo y abreviaturas al importar escritura o buscar en `+ Ejercicio`.
- **Resultado:**
  - Base y API: migración `V31__vocabulario_entrenador.sql` (con `ON DELETE CASCADE` al borrar el ejercicio o la cuenta del entrenador), entidad/repositorio/servicio `VocabularioEntrenador*`, `GET` y `DELETE /api/entrenador/vocabulario` (solo `ENTRENADOR`), `textoConfirmado` en `CrearPlantillaRequest.Ejercicio` integrado en `EdicionPlantillaService` y `EdicionPlanAsignadoService`, y transferencia/suma en `UnificacionEjercicioService`. `OpenApiTest` pasó a 125 operaciones.
  - Web: `resolverNombres.ts` (1 confirmación `?` con elegido arriba, 2+ claras `✓` con `aprendido`, correcciones o empates vuelven a preguntar, desactivados excluidos), integración en `EditorPlantilla.tsx` (revisión con `"Cambiar"` y buscador de `+ Ejercicio` / `+ Bloque`), y sección `"Mi vocabulario"` en `Ejercicios.tsx` con borrado.
  - Arreglos tras la primera prueba manual: `transitionDuration={0}` en `"Mi vocabulario"`, `maxDropdownHeight={200}` y `comboboxProps` en `SelectorEjercicio` y `ResolverRenglon` para evitar superposiciones en cajones inferiores, más `findByText` en `PesoCorporal.test.tsx` y `env="test"` en `EditorPlantilla.test.tsx`.
- **Verificaciones:** `./mvnw clean verify` en verde (892 tests del backend y 393 de Vitest en 30 archivos) y ESLint sin errores. Probado a mano dos veces sobre base descartable en plantilla y `/ejercicios` (ciclo de `Sentadila 3x5` de 0 a 2 confirmaciones, `Cambiar`, `+ Ejercicio` con `arr`, y `"Mi vocabulario"` con borrado y toast).
- **Pendientes:** la prueba a mano restante (plan asignado, unificación/borrado de ejercicio con vocabulario y celular) en `NEXT_ACTION.md`, y el cierre del paso 11 (T100).

## 2026-12-01 — T98: "Importar escritura" de un día

- **Objetivo:** reemplazar el contenido de un día pegando texto, con revisión de nombres y vista previa (decisión 139).
- **Resultado:**
  - API: `PUT …/dias/{diaId}/ejercicios` en plantilla y plan asignado (mínimo 1 ejercicio, todo o nada, reglas de la 70 y la 80; 409 en el plan con alguna serie hecha en el día). DTO `ReemplazarDiaRequest`, `reemplazarDia` en los dos services.
  - Web: `escrituraDia.ts` (renglones, bloques, nombre y series, día a texto), `resolverNombres.ts` (igual, palabras de la 116 y parecidos con 1–2 letras) y el cajón de tres pasos (Escribir, Revisar, Así queda) con el botón "Importar escritura" en cada día, oculto en el plan con series hechas.
  - Sin el vocabulario aprendido (T99). `OpenApiTest` pasó a 123 operaciones.
- **Verificaciones:** `./mvnw clean verify` en verde (879 del backend, 382 de Vitest en 30 archivos). Probado a mano con una base descartable en la plantilla: ejemplo, parecidos, "Buscar otro", "Así queda", guardado y reapertura con el día pasado a texto y el aviso de reemplazo; no en el plan asignado, ni "Crear" de un ✗, ni el celular.
- **Pendientes:** la prueba a mano que falta, anotada en `NEXT_ACTION.md`, y tres cosas vistas de paso en `CURRENT_STATE.md`.

## 2026-12-01 — T97: notación escrita de un ejercicio al agregar y al editar sus series

- **Objetivo:** escribir las series de un ejercicio en una línea (`4x50% 3x60% 2x70% 2x2 80% "pausa"`), en `+ Ejercicio` y al editar sus series, en plantillas y planes asignados (decisión 138).
- **Resultado:**
  - API: `PUT …/ejercicios/{ejercicioId}/series` en plantilla y plan asignado, que reemplaza todas las series (de 1 a 20) todo o nada y la observación si viene; 409 en el plan con alguna serie hecha. DTO `ReemplazarSeriesRequest`.
  - Web: `notacionSeries.ts` (leer, describir y escribir la línea, con errores específicos); campo escrito en `+ Ejercicio` con los controles a un clic; botón "Editar series" (desactivado con series hechas) y cajón con la línea ya escrita, con aviso si alguna serie tomaba otro RM base.
  - Tests nuevos de servicio, API y Vitest; `OpenApiTest` pasó a 121 operaciones y 17 tests de `+ Ejercicio` ganaron el paso "Usar los controles".
- **Verificaciones:** `./mvnw clean verify` en verde (873 del backend, 362 de Vitest en 28 archivos). Probado a mano con una base descartable: agregar y editar en plantilla y plan, error de `3x2 80` y el botón desactivado con series hechas; no en el celular.
- **Pendientes:** la prueba en el celular, anotada en `NEXT_ACTION.md`.

## 2026-12-01 — T96: RM base y RM estimado en el catálogo, V30

- **Objetivo:** permitir configurar en cada ejercicio del catálogo un RM base por defecto (`rm_base_id`) y un RM estimado desde otro ejercicio (`rm_estimado_de_id` + `rm_estimado_porcentaje`), usarlos al planificar y calcular kilos estimados en un salto mostrando `"estimado"` en el plan y en el PDF (decisión 137).
- **Resultado:**
  - Migración `V30__rm_base_y_estimado.sql`: agrega `rm_base_id`, `rm_estimado_de_id` y `rm_estimado_porcentaje` a `ejercicio` con sus restricciones `CHECK` e índices.
  - Backend: `Ejercicio`, `CrearEjercicioRequest`, `EjercicioResponse`, `EjercicioMapper`, `EjercicioRepository` (`estaUsado` y unificación de referencias), `EjercicioService` (validaciones 400/404/409, conservación de desactivado al editar), `UnificacionEjercicioService` (traspaso sin auto-referencia), default de `rmBase` y `reemplazarEjercicio` en `PlantillaService`, `EdicionPlantillaService` y `EdicionPlanAsignadoService`, y cálculo en 1 salto con `kilosEstimados` en `PlanAsignadoResponse.Serie` y `PlanAsignadoMapper`.
  - Web: `esquema.ts`, campos de RM base y RM estimado en `Ejercicios.tsx` con vista compacta en la lista, prellenado y override al propio en `EditorPlantilla.tsx`, y visualización de `"estimado"`, aviso para cargar RM propio y `"Hecho"` rápido habilitado en `formatoPlan.ts`, `Plan.tsx` y `pdfDia.ts`.
  - Tests: `MigracionRmBaseYEstimadoTest` (V30), unitarios, de API, `Ejercicios.test.tsx`, `EditorPlantilla.test.tsx`, `pdfDia.test.ts`, `JugadorEntrenador.test.tsx` y `rutas.test.tsx`.
- **Verificaciones:** `npm run lint`, `npx tsc -b` y `./mvnw clean verify` en verde (865 tests de backend, 346 de Vitest en 27 archivos). No probado a mano en navegador.
- **Pendientes:** ninguno (verificación manual en navegador anotada en `NEXT_ACTION.md`).

## 2026-12-01 — T95: Series a repeticiones máximas ("calidad"), V29

- **Objetivo:** permitir planificar series al máximo de repeticiones ("Máximas") en plantillas y planes asignados, mostrarlas como `"máx. reps"` en el plan del jugador y el PDF, y abrir el cajón del resultado al tocar `"Hecho"` en lugar de guardar directo (decisión 136).
- **Resultado:**
  - Migración `V29__series_al_maximo.sql`: agrega `al_maximo` (`boolean NOT NULL DEFAULT false`) a `plantilla_serie` y `plan_asignado_serie` y reemplaza los `CHECK` de volumen por los tres modos mutuamente excluyentes.
  - Backend: `alMaximo` en `PlantillaSerie`, `PlanAsignadoSerie`, `PlanAsignado.desde`, DTOs (`CrearPlantillaRequest.Serie`, `PlantillaResponse.Serie`, `PlanAsignadoResponse.Serie`), mappers y validación en `PlantillaService`, `EdicionPlantillaService` y `EdicionPlanAsignadoService`.
  - Web: `esquema.ts`, `"Máximas"` con `"Cantidad de series"` (1–20) en `EditorPlantilla.tsx` y `EditorPlanAsignado.tsx`, `"máx. reps"` en `formatoPlan.ts`, `Plan.tsx` y `pdfDia.ts`, `cuerpoPlanificado` devolviendo `null` en `HechoRapido.ts`, `"Hecho"` abriendo el cajón con peso precargado y repeticiones vacías, y aviso separado en `"Ejercicio hecho"` / `"Bloque terminado"`.
  - Tests: `MigracionSeriesAlMaximoTest` (V29), unitarios, de API, `pdfDia.test.ts`, `EditorPlantilla.test.tsx`, `EditorPlanAsignado.test.tsx` y `rutas.test.tsx`.
- **Verificaciones:** `npm run lint`, `npx tsc --noEmit` y `./mvnw clean verify` en verde (851 tests de backend, 340 de Vitest en 27 archivos). No probado a mano en navegador.
- **Pendientes:** ninguno (verificación manual en navegador anotada en `NEXT_ACTION.md`).

## 2026-12-01 — T94: Bloques como recuadro (`+ Bloque`, `+ Ejercicio al bloque`, mover/deshacer bloque, `Sacar del bloque`)

- **Objetivo:** armar bloques sin "Unir con el anterior" / "Separar" en el editor de plantillas y planes asignados: `+ Bloque`, `+ Ejercicio al bloque`, acciones del bloque (`Subir`, `Bajar`, `Deshacer bloque`), `Sacar del bloque`, mover un ejercicio suelto salteando bloques enteros y conservar unido el bloque al quitar o mover un ejercicio dentro de él (decisión 135).
- **Resultado:**
  - Backend: agregados `agregarEjercicioAlBloque`, `moverBloque`, `deshacerBloque` y `sacarDelBloque` en `EdicionPlantillaService` y `EdicionPlanAsignadoService` (compartiendo helpers genéricos), sus 4 endpoints por recurso en `PlantillaController` y `PlanAsignadoController` (conservando `unir`/`separar` por compatibilidad), `insertarEjercicio`/`reordenarEjercicios` en `PlantillaDia` y `PlanAsignadoDia`, y la conservación del bloque al quitar o mover ejercicios. Actualizado `OpenApiTest` de 111 a 119 operaciones (+8 endpoints).
  - Web: actualizados `web/src/api/esquema.ts`, `web/src/bloques.ts` (`destinosAlMover`), `web/src/paginas/RecuadroBloque.tsx` (slot `acciones`), `web/src/paginas/EditorPlantilla.tsx` y `web/src/paginas/EditorPlanAsignado.tsx` con `+ Bloque` ("Nuevo bloque", `"Agregar y seguir"`, `"Terminar bloque"`), `+ Ejercicio al bloque`, menú `"Acciones del bloque"` y `"Sacar del bloque"`; tests nuevos en servicios, controllers, `EditorPlantilla.test.tsx` y `EditorPlanAsignado.test.tsx`.
- **Verificaciones:** `npm run lint`, `npm run build` (`tsc -b && vite build`) y `./mvnw clean verify` en verde (845 tests de backend, 335 de Vitest en 27 archivos). No probado a mano en navegador.
- **Pendientes:** ninguno (verificación manual en navegador anotada en `NEXT_ACTION.md`).

## 2026-12-01 — T93: Enter al campo siguiente y "Agregar y seguir" en los cajones del editor

- **Objetivo:** permitir recorrer con `Enter` los campos principales de los cajones del editor (`+ Ejercicio`, `+ Varias` y editar serie), agregar `enterKeyHint` para el celular y sumar "Agregar y seguir" en `+ Ejercicio` (decisión 134).
- **Resultado:** implementado en `web/src/paginas/EditorPlantilla.tsx` (compartido con `EditorPlanAsignado`) con foco automático, cadena `Ejercicio → Series × volumen → Carga → % o kilos → guardar` salteando los opcionales (`Observación`, `Parte 2`, `Ejercicio base`), `enterKeyHint="next"` / `"done"` y botón `"Agregar y seguir"` que limpia el cajón dejando el foco en `Ejercicio` y conservando volumen y carga; 4 tests nuevos en `EditorPlantilla.test.tsx` y `EditorPlanAsignado.test.tsx`. Commit `feat(web): T93 Enter al campo siguiente y "Agregar y seguir" en los cajones del editor`.
- **Verificaciones:** `npm run lint` limpio y `./mvnw clean verify` en verde (840 tests de backend, 334 de Vitest en 27 archivos). No probado a mano en navegador ni celular.
- **Pendientes:** ninguno (verificación manual de teclado móvil anotada en `NEXT_ACTION.md`).

## 2026-12-01 — T92: El servidor responde más rápido a cada cambio del editor

- **Objetivo:** bajar la cantidad de consultas a la base al leer una plantilla y un plan asignado grandes (4 semanas × 4 días × 6 ejercicios × 4 series), sin cambiar la API.
- **Resultado:** agregado `spring.jpa.properties.hibernate.default_batch_fetch_size=100` en `application.properties` y `LecturaPlanConsultasTest` (con estadísticas de Hibernate). Consultas medidas en 4 × 4 × 6 × 4: plantilla **118 → 5**, plan asignado **123 → 10**. Commit `perf: carga en lote de plantillas y planes (T92)`.
- **Verificaciones:** `./mvnw clean test` en verde (840 tests, 0 fallos, 0 errores, 0 saltados); `esquema.ts` sin cambios.
- **Pendientes:** ninguno.

## 2026-12-01 — T90: Cierre del paso 10

- **Objetivo:** mergear el paso 10 a `main`, desplegar y probarlo a mano.
- **Resultado:** el volumen de clips, `CLIPS_CARPETA` y `ffmpeg` ya estaban en el servidor (T88), y V28 se había aplicado con el deploy de T89. Con permiso del usuario, `main` pasó a `9a1c108` (fast-forward, push hecho por el usuario porque los permisos de Claude bloquean `git push`). Lista del paso 10 movida a `HISTORIAL.md`; `NEXT_ACTION.md` pasa a T92 (paso 11).
- **Verificaciones:** deploy `Deploy appGym` en verde (21m52s, la mayor parte reinstalando los paquetes de `ffmpeg`): backup `antes-deploy-20261130-201519`, 28 migraciones validadas, app arriba (`/api/yo` 401, `/` 200), `ffmpeg` 8.0.1 en el contenedor. El usuario probó en iPhone y Android los clips (subida, progreso, reproducción, comentario y borrado) y T91.
- **Pendientes:** ninguno.

## 2026-12-01 — Definición del paso 11: armado rápido de planes

- **Objetivo:** pedido del usuario: que armar planes lleve menos toques (cargas distintas por serie, combinadas, series "en calidad", bloques), sin dejar la forma de cargar de siempre.
- **Resultado:** acordadas con el usuario y escritas como aprobadas las decisiones 133–140 (paso 11; Enter y "Agregar y seguir"; bloques como recuadro; series a repeticiones máximas; RM base y RM estimado en el catálogo; notación escrita `4x50% 3x2 80% 3+1 50% max 70% 4x40kg "obs"`; "Importar escritura" de un día con revisión y "Así queda"; vocabulario aprendido por entrenador) y las tareas T92–T100 en `CURRENT_STATE.md` (`dc53547`). Sin código. `NEXT_ACTION.md` sigue en T90, con lo que falta del merge y un puntero a T92.
- **Verificaciones:** sin cambios de código desde `9a1c108` (838 del backend y 330 de Vitest en verde con `./mvnw clean verify`); no se volvió a correr la suite.
- **Pendientes:** confirmar con `git fetch` el estado del deploy en curso antes del merge de T90.

## 2026-12-01 — Tests intermitentes de Vitest (menús de Mantine)

- **Objetivo:** pedido del usuario: arreglar los 2 tests de Vitest que fallan de vez en cuando, antes de T90.
- **Resultado:** la causa es el `hideDetached` del Popover de Mantine: en jsdom todo mide 0, floating-ui da el botón por fuera de la vista y el menú ya abierto pasa a `display: none` según cuándo termine de calcular la posición. `<MantineProvider env="test">` (apaga transiciones y ese chequeo) en el `renderizar` de `Jugadores.test.tsx` y `Usuarios.test.tsx`. `NEXT_ACTION.md` sigue en T90.
- **Verificaciones:** los dos archivos pasaron 5 de 5 veces; `./mvnw clean verify` en verde (838 del backend y 330 de Vitest).
- **Pendientes:** los otros 16 archivos de test con `MantineProvider` sin `env="test"` pueden fallar igual (anotado en "Sin paso asignado").

## 2026-12-01 — T91: Plan sin día abierto, "Hecho" rápido y PDF del día

- **Objetivo:** pedido del usuario: que el plan no abra un día por defecto al entrar, botones para marcar lo hecho sin entrar a la serie y un PDF para entrenar fuera de la app.
- **Resultado:** `VistaPlan` sin día abierto sin `?dia=` (jugador y entrenador; cambiar de semana tampoco abre); "Hecho" por serie, "Ejercicio hecho" y "Bloque terminado" con lo planificado (`HechoRapido.ts`, un `POST …/resultado` por serie, con confirmación en los de varias); "Descargar PDF" del día (`pdfDia.ts`, `jspdf` 4.2.1 y `jspdf-autotable` 5.0.9 en chunks aparte); formatos compartidos en `formatoPlan.ts`; decisión 132 (tacha en la 96 la apertura del día de hoy). T91 sumada al paso 10 antes de T90; `NEXT_ACTION.md` sigue en T90.
- **Verificaciones:** `./mvnw clean verify` en verde (838 del backend y 330 de Vitest, con los tests nuevos de `rutas.test.tsx`, `JugadorEntrenador.test.tsx` y `pdfDia.test.ts`); lint y build de la web en verde. En una corrida suelta de Vitest fallaron por tiempo `Ejercicios.test.tsx` › "cancelar no borra" y `Usuarios.test.tsx` › "desactiva y reactiva con confirmación" (no tocados por T91), que pasaron solos (50/50). No se probó a mano en el navegador ni en el celular.
- **Pendientes:** ver a mano en iPhone y Android el plan sin día abierto, los botones de "Hecho" y el PDF (anotado en `NEXT_ACTION.md` para T90); los 2 tests de Vitest que fallan por tiempo con carga, sumados al problema conocido de "Sin paso asignado".

## 2026-11-30 — T89: Clips de técnica

- **Objetivo:** implementar clips de técnica por serie (hasta 30 s y 100 MB, conversión con `ffmpeg`, enlaces firmados de 5 min con `Range`, comentario del entrenador, borrado a los 90 días y subida con progreso en la web).
- **Resultado:** V28 (`clip_tecnica`), entidad/repositorio/servicio/controlador de clips, `ConversorFfmpeg` (MP4 720p `+faststart` sin audio ni metadatos y portada JPEG), `EnlacesClip` (HMAC-SHA256) con soporte `206 Partial Content` para iPhone, `SecurityConfig`, `BorradoProgramadoService` (90 días, huérfanos y cuentas), subida con `XMLHttpRequest` (`subidaClip.ts`), `ClipSerie.tsx` (`ModalClip` con `playsInline` y comentario del entrenador) integrado en `Plan.tsx` y `ResultadoSerie.tsx`, y decisión 131. `NEXT_ACTION.md` pasa a T90.
- **Verificaciones:** `./mvnw clean verify` corrió los 838 tests de backend en verde (incluyendo `MigracionClipsTecnicaTest`, `ConversorFfmpegTest`, `ClipTecnicaControllerTest` y `OpenApiTest`); en `web/`, `npm run lint`, `npm run build` y `ClipSerie.test.tsx` (4/4) en verde, y en la suite paralela de Vitest hubo 1 flake de tiempo previo en `Usuarios.test.tsx` (pasó 19/19 por separado).
- **Pendientes:** montar `/DATA/AppData/app-entrenamiento-videos` en el servidor y probar el flujo real en iPhone y Android tras el deploy (T90).

## 2026-11-30 — T88: Preparar los clips de técnica (hecha)

- **Objetivo:** cerrar T88: medir la subida de un clip por Tailscale Funnel desde el celular (`ffmpeg` ya estaba en el servidor).
- **Resultado:** receptor temporal en el servidor (puerto 8443 de Funnel, token al azar, descartaba los bytes, ya apagado y borrado; el Funnel de la app no se tocó). Subida desde el celular con datos móviles: 6,4 MB en ~30,5 s (1,5–1,7 Mbit/s); extrapolado, 30 MB ≈ 3 min y 100 MB ≈ 9 min. `NEXT_ACTION.md` pasa a T89 con esa condición. Commit solo de documentos.
- **Verificaciones:** `tailscale funnel status` muestra solo el Funnel de la app; sin cambios de código en el repo, no se corrió la suite.
- **Pendientes:** la medición fue con 6,4 MB, no con 30 MB; confirmarlo al probar T89.

## 2026-11-30 — Deploy de T82–T87 a main y revisión de la web (T88 abierta)

- **Objetivo:** probar lo hecho en el paso 10, desplegándolo en el servidor.
- **Resultado:** `desarrollo` mergeado a `main` por fast-forward (`0cadd61` a `4fe8c03`) y desplegado con aprobación del usuario; V25–V27 aplicadas con backup previo. Decisión 130: se levanta la 42. Revisión de solo lectura en la web como ENTRENADOR (`/ejercicios`, `/hoy`, `/jugadores` > "Funciones") sin errores.
- **Verificaciones:** la app responde (401 en `/api/yo` sin token), `ffmpeg` 8.0.1 en el contenedor, migraciones en el log. Sin tests: no cambió código del repo.
- **Pendientes:** que el video de YouTube reproduzca y respete `start`/`end` no se vio; medir la subida de ~30 MB (T88) con el receptor temporal propuesto o el celular.

## 2026-11-30 — T88: Preparar los clips de técnica (a medias)

- **Objetivo:** medir la subida de un clip de ~30 MB por Tailscale Funnel desde el celular e instalar `ffmpeg` en `Dockerfile.servidor` (T88).
- **Resultado:** `ffmpeg` agregado a la etapa final de `Dockerfile.servidor` (solo en el servidor; copia en `Dockerfile.servidor.antes-ffmpeg`), imagen reconstruida y contenedor recreado; sin cambios de código en el repo. La medición de la subida quedó sin hacer (hace falta el celular del usuario).
- **Verificaciones:** `docker exec app-entrenamiento ffmpeg -version` da 8.0.1-3ubuntu2; la app responde tras el reinicio (HTTP 401 en `/api/yo` sin token). Sin tests: no cambió código del repo.
- **Pendientes:** medir y anotar la subida de ~30 MB desde el celular por Funnel (T88 sigue abierta, ver "Avance" en `NEXT_ACTION.md`).

## 2026-11-30 — T87: Videos del catálogo en YouTube

- **Objetivo:** exponer `ejercicio.video` para cargar un link de YouTube no listado con tramo opcional (`start`/`end`) por el creador o el ADMIN, y reproducirlo bajo demanda en un modal con botón ▶ desde catálogo, editores y planes (T87).
- **Resultado:** `video` en `EjercicioResponse` y `CrearEjercicioRequest` (`POST`/`PUT /api/ejercicios` con validación y normalización en `EjercicioService`), `ejercicioVideo` en `PlantillaResponse.Ejercicio` y `PlanAsignadoResponse.Ejercicio`; `esquema.ts` regenerado; `youtube.ts` y `ModalVideo.tsx` (`BotonVideo` + `ModalVideo` con `<iframe>` de `youtube-nocookie.com` montado solo al abrir); campos de link + inicio/fin en `/ejercicios` y botón ▶ en `/ejercicios`, `/plantillas/:id`, `/jugadores/:id/planes/:planId/editar`, `/plan` y `/jugadores/:id/plan`. Decisión 129.
- **Verificaciones:** 832/832 tests Java en verde (`./mvnw clean verify`, con `npm-build`), 317/317 tests Vitest en verde (`npm test`, 25 archivos) y `npm run lint` limpio (en dos corridas de `npm-test` dentro de Maven hubo timeouts intermitentes de 1 s en menús de Mantine de tests existentes bajo carga paralela, problema ya listado en `CURRENT_STATE.md`).
- **Pendientes:** probar a mano en el navegador la carga/edición/borrado del link y la reproducción en el modal desde catálogo, editores y planes.

## 2026-11-30 — T86: RPE opcional y "cómo llega" antes del día

- **Objetivo:** agregar el RPE opcional (1 a 10) en resultados de series y el estado previo del día (sueño, fatiga y dolor de 1 a 5) condicionados por la bandera `rpe` de T85, con su UI en `/plan` y `/jugadores/:id/plan` (T86).
- **Resultado:** migración `V27__rpe_y_estado_dia.sql` (`resultado_serie_plan.rpe` y tabla `estado_dia` con `UNIQUE (dia_id)` y `ON DELETE CASCADE`); `rpe` opcional en `ResultadoPlanRequest`/`Response` y `PlanAsignadoResponse.Resultado` (409 si se envía con `rpe` apagada; al editar sin `rpe` con la función apagada se conserva el previo); entidad `EstadoDia`, repositorio, servicio y endpoints `POST`/`PUT`/`DELETE /api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/estado` y exposición embebida en `PlanAsignadoResponse.Dia.estado`. En `web/`: `esquema.ts` regenerado, nuevo `EstadoDia.tsx` arriba de los ejercicios en `/plan` y en lectura en `/jugadores/:id/plan`, RPE opcional en `ResultadoSerie.tsx` y `· RPE N` en `Plan.tsx`. Decisión 128.
- **Verificaciones:** 828/828 tests Java en verde (`./mvnw clean verify`, con `CargaWebTest` y `npm-build`), 306/306 tests Vitest en verde (`npm test`, 24 archivos) y `npm run lint` limpio (dos corridas de `npm-test` dentro de Maven tuvieron timeout intermitente de 1 s en menús de Mantine de `Usuarios.test.tsx` y `Ejercicios.test.tsx`, problema ya listado en `CURRENT_STATE.md`).
- **Pendientes:** probar a mano en el navegador "¿Cómo llegás hoy?" y el RPE opcional en `/plan` y `/jugadores/:id/plan`.

## 2026-11-30 — T85: funciones por jugador y peso corporal con fuerza relativa

- **Objetivo:** agregar las banderas de funciones por jugador (peso corporal, RPE, clips) y el registro de peso corporal con historial y fuerza relativa (`× PC`) en `/progreso` (T85).
- **Resultado:** migración `V26__funciones_y_peso_corporal.sql` con las 3 columnas en `usuario` (`DEFAULT false`) y `registro_peso_corporal` (`ON DELETE CASCADE`); `UsuarioResponse.funciones` y `PATCH /api/jugadores/{id}/funciones` (solo su entrenador, 409 desactivado); CRUD `/api/jugadores/{jugadorId}/peso-corporal` (`GET`, `POST`, `PUT /{pesoId}`, `DELETE /{pesoId}`, 409 con función apagada o desactivado). En `web/`: `esquema.ts` regenerado, `ModalFuncionesJugador.tsx` desde `/jugadores` y `/jugadores/:id`, `SeccionPesoCorporal` en `/progreso` y `/jugadores/:id/progreso` (gráfico, historial, carga/edición/borrado y fuerza relativa en RM vigentes y en `HistorialEjercicio`). Decisión 127.
- **Verificaciones:** `./mvnw clean verify` en verde, 800 del backend y 300 de Vitest (24 archivos); `npm run lint` limpio.
- **Pendientes:** probar a mano en el navegador el modal "Funciones", la sección "Peso corporal" (incluido sin plan asignado) y la fuerza relativa (`× PC`).

## 2026-11-30 — T84: duplicar una semana con progresión

- **Objetivo:** permitir duplicar una semana ajustando opcionalmente las cargas en `%` del RM y kilos fijos, en plantillas y planes asignados (T84).
- **Resultado:** en `EditorPlantilla.tsx`, "Duplicar" en el menú de la semana abre el modal `FormularioDuplicarSemana` con dos campos opcionales (`Ajuste en % del RM` y `Ajuste en kilos fijos`, acepta negativos para descarga; vacío/0 copia igual). `copiaDeSemana` aplica la progresión con redondeo a 2 decimales dejando `SIN_CARGA`, volumen, bloques y observaciones sin cambios; si alguna serie quedaría fuera de `(0, 115]` % o `≤ 0` kg, avisa cuántas quedan fuera y bloquea el alta. Tests en `EditorPlantilla.test.tsx` y `EditorPlanAsignado.test.tsx`. Decisión 126. Acuerdo adelantado de T85 (decisión 127 en `NEXT_ACTION.md`).
- **Verificaciones:** `./mvnw clean verify` en verde, 779 del backend y 292 de Vitest; `npm run lint` limpio.
- **Pendientes:** probar a mano en el navegador y el celular el modal de duplicar con progresión y el ingreso de negativos en Safari de iPhone.

## 2026-11-30 — T83: panel del entrenador "Hoy / esta semana"

- **Objetivo:** armar el panel del entrenador con sus jugadores activos de hoy y la semana, cumplimiento bajo, RM nuevos y comentarios sin leer (T83).
- **Resultado:** V25 suma `leido_en` a `comentario_dia` (editarlo lo vuelve a null). `GET /api/entrenador/panel` (solo `ENTRENADOR`) devuelve todos los jugadores activos en un pedido con hoy, días y cumplimiento de la semana ISO hasta hoy (< 70 % bajo), RM nuevos y comentarios sin leer; `POST …/comentario/leido` marca leído de forma idempotente. En la web, `/hoy` pasa a ser la página de inicio del entrenador y primera del menú, con botón "Leído"; `esquema.ts` regenerado. Decisión 125. Acuerdo adelantado de T84 (decisión 126 en `NEXT_ACTION.md`).
- **Verificaciones:** `./mvnw clean verify` en verde, 779 del backend y 287 de Vitest; `npm run lint` limpio.
- **Pendientes:** probar `/hoy` a mano en el navegador y el celular (no probado a mano).

## 2026-11-30 — T82: detectar ejercicios duplicados

- **Objetivo:** que la app detecte ejercicios que son el mismo escrito de otra forma, también al crear uno (T82).
- **Resultado:** `NombresEjercicio` normaliza los nombres (tildes, mayúsculas, signos salvo `+`, abreviaturas, plurales y palabras de unión) y calcula la similitud en memoria. Crear o editar con el nombre normalizado de otro da 409 con el nombre del que existe. `GET /api/ejercicios/similares` y `GET /api/ejercicios/duplicados` (ADMIN). En la web, "¿Es alguno de estos?" en el alta y "Posibles duplicados" con Unificar para el ADMIN. Umbrales medidos con `ejercicios.csv`: 60 para avisar y 85 para duplicados (31 grupos hoy). Decisión 124. Acuerdo adelantado de T83 (decisión 125 en `NEXT_ACTION.md`).
- **Verificaciones:** `./mvnw clean verify` en verde, 767 del backend y 282 de Vitest; `npm run lint` limpio. `esquema.ts` regenerado con la API levantada contra la base de desarrollo.
- **Pendientes:** ver a mano en el navegador "¿Es alguno de estos?" y "Posibles duplicados" (no probado a mano).

## 2026-11-29 — T81: lista de los buscadores alineada con el campo

- **Objetivo:** que la lista de los `Select` no se salga de la pantalla en Android (T81).
- **Resultado:** tema de Mantine en `web/src/tema.ts` con `position: 'bottom-start'` por defecto en `Select`, pasado a `MantineProvider`; test en `tema.test.tsx`. Probado en la web local a 375 px: lista alineada con el campo y página en 375. Sin merge a `main`: T81 sigue abierta.
- **Verificaciones:** `./mvnw clean verify` en verde, 753 del backend y 277 de Vitest; la prueba a 375 px en el navegador con una base descartable.
- **Pendientes:** merge a `main` y deploy con permiso del usuario (¿con `a72a44e`?) y su prueba en Android con el teclado abierto.

## 2026-11-29 — Buscador de ejercicios corrido en Android (T81 propuesta)

- **Objetivo:** entender por qué, en Android, el cajón "Agregar ejercicio" se corta a la derecha y la lista de ejercicios no se ve (captura y video del usuario).
- **Resultado:** reproducido con la app local a 375 px (PostgreSQL descartable). El `Select` de Mantine ubica la lista centrada con 0 de ancho antes de darle el ancho del campo (`left: 187.5px`), se sale de la pantalla, Android ensancha la página (530 px) y el cajón se ensancha con ella; con el teclado la lista queda fuera de la pantalla. Sin cambios de código. T81 (`position: 'bottom-start'` en un tema de Mantine) pasa a `NEXT_ACTION.md`, antes de T80.
- **Verificaciones:** `./mvnw clean test`, 753 en verde (Vitest no se corrió: no cambió la web).
- **Pendientes:** T81 y su prueba en el Android del usuario.

## 2026-11-29 — T74: cierre del paso 9

- **Objetivo:** publicar el paso 9 en el servidor, probar lo cambiado y cerrar el paso.
- **Resultado:** `./mvnw clean verify` falló en `Usuarios.test.tsx` (abría el menú del jugador siguiente con el modal todavía cerrándose); arreglado esperando que se cierre (`9828d4a`). Con permiso del usuario, `main` pasó a `9828d4a` por fast-forward y se desplegó. El paso 9 pasó a `HISTORIAL.md`; la próxima tarea es definir el paso 10 (T80).
- **Verificaciones:** `./mvnw clean verify` en verde: Java 746 y Vitest 271 de 271. Deploy `46311039606` bien: Flyway aplicó V22 y V23 y la app arrancó. En el servidor: JS con `gzip` y caché de un año, `index.html` con `no-store`, 404 de un asset inexistente, los ejercicios de T68 corregidos sin duplicados e `index.html` sin `graficos`.
- **Pendientes:** la prueba en el celular de T73 y T76–T79; `HEAD /` sin `Cache-Control` y la comilla de `ACT ESCAPULAR C/T PARED"` quedaron en "Sin paso asignado".

## 2026-11-29 — T79: bloques de ejercicios combinados

- **Objetivo:** agrupar los ejercicios de un día en bloques que se hacen combinados (A1, A2, B1…), guardados en la plantilla y en el plan asignado (acordado en el cierre de T78, decisión 121).
- **Resultado:** `V23__bloques_combinados.sql`; `combinadoConAnterior` en `PlantillaEjercicio` y `PlanAsignadoEjercicio` (solo el dato) y en las respuestas; `POST …/ejercicios/{ejercicioId}/unir` y `…/separar` en la plantilla y en el plan asignado; las reglas (unir el primero da 400, mover saca del bloque, el primero del día queda en false, copia al asignar en `AsignacionPlanService`) en los services, porque el usuario pidió que la lógica vaya siempre en el service y no en `PlanAsignado.desde`; `CrearPlantillaRequest.Ejercicio` acepta el dato (crear y "Duplicar" semana conservan los bloques); en la web, A1, A2, B1… en los dos editores y en el plan del jugador y el menú "Unir con el anterior" / "Separar"; `esquema.ts` regenerado sobre un PostgreSQL descartable; `OpenApiTest` pasa a 90 endpoints. Decisión 121.
- **Verificaciones:** `./mvnw clean verify` en verde: Java 746 y Vitest 271 de 271.
- **Pendientes:** las etiquetas y el menú de bloques no se probaron a mano en el celular.

## 2026-11-29 — T78: varias series de una vez

- **Objetivo:** un campo "series × volumen" (`3x6`, `3x30s`, `4x3+1`) para cargar series iguales al agregar un ejercicio y en uno existente, en la plantilla y en el plan asignado (acordado con `/acordar`, decisión 120).
- **Resultado:** `AgregarSeriesRequest` y `POST …/ejercicios/{ejercicioId}/series/varias` en `PlantillaController` y `PlanAsignadoController`, con `agregarSeries` en los dos servicios (valida cantidad, series y bases antes de agregar: todas o ninguna); `web/src/seriesVolumen.ts`; en el editor, el campo reemplaza a la cantidad y al volumen en "+ Ejercicio", "+ Varias" abre un cajón precargado con la última serie y "+ Serie" sin series abre ese cajón; `esquema.ts` regenerado sobre un PostgreSQL descartable; `OpenApiTest` pasa a 86 endpoints (con permiso del usuario). Decisión 120.
- **Verificaciones:** `./mvnw clean verify` (zona de Buenos Aires): Java 731 en verde; Vitest 266 de 267, con `Usuarios.test.tsx` ("desactiva y reactiva con confirmación") en rojo por tiempo, que pasa solo (19 de 19). El usuario aprobó el commit así.
- **Pendientes:** la rama de alta de `FormularioSerie` (`serie === null`) ya no se usa (en "Sin paso asignado"); el campo y el cajón no se probaron a mano en el celular.

## 2026-11-29 — T77: buscador de ejercicios por palabras

- **Objetivo:** un filtro compartido para los buscadores de ejercicios que busque sin tildes ni mayúsculas, por palabras en cualquier orden, con hasta 20 resultados y el tipo al lado (acordado con `/acordar`; sesión de `/encadenar` noche).
- **Resultado:** `web/src/busqueda.ts` (`normalizar`, `coincide`, `filtroEjercicios`, `opcionConTipo`) en el alta de RM, el historial, el ejercicio y el ejercicio base del editor (plantilla y plan asignado) y "Ejercicio que queda" de Unificar; `/ejercicios` busca con `coincide` y sigue con 50 por vez y "Ver más". El acuerdo pedía el límite de 20 también en `/ejercicios` y no nombraba Unificar: el usuario eligió dejar los 50 y sumar Unificar. Un test por lugar y `busqueda.test.ts`; 7 tests viejos ajustados porque el nombre de cada opción incluye el tipo. `NEXT_ACTION.md` pasa a T78, con el acuerdo de `ACUERDOS.md`.
- **Verificaciones:** tres `./mvnw clean verify` con la máquina muy cargada (Shortcuts.app al 131 % de CPU): Java 723 en verde las tres; Vitest con 1, 7 y 1 de 253 en rojo por tiempo, distintos cada vez. Los archivos de T77 pasan solos (142 tests). El usuario aprobó commitear así.
- **Pendientes:** correr `./mvnw clean verify` en verde con la máquina liviana; tests de la web que fallan por tiempo con carga (en "Sin paso asignado"); ver en el celular el tipo al lado del nombre.

## 2026-11-29 — T73: bundle dividido por páginas

- **Objetivo:** sacar el aviso de 500 kB de `vite build` cargando cada página por separado, con recharts solo en el progreso (acordado con `/acordar`; sesión de `/encadenar` noche).
- **Resultado:** `lazy` de React Router en cada página de `rutas.tsx`; chunks `react`, `mantine` y `graficos` en `vite.config.ts`; `recargaDeChunk.ts` (recarga una vez ante `vite:preloadError`) con su test; tres tests de `JugadorEntrenador.test.tsx` y `EditorPlanAsignado.test.tsx` esperan la página antes de mirar la ruta, y esos dos archivos cargan el módulo del jugador en un `beforeAll` (si no, con la máquina cargada, el primer test se quedaba sin tiempo esperando recharts). Con React y Mantine aparte, el progreso seguía en 503 kB: el usuario aprobó sacar las dependencias de recharts a `graficos` y que el plan de un jugador del entrenador también baje los gráficos; decisión 119.
- **Verificaciones:** `./mvnw clean verify` en verde a la tercera: 723 tests de Java y 236 de Vitest, sin el aviso de 500 kB. Las dos primeras fallaron por tests que miraban la ruta antes de que bajara la página. Principal 142,9 kB y progreso 367,4 kB. No probado a mano: el usuario pidió no seguir con pruebas.
- **Pendientes:** probar a mano con la app compilada el login, el plan, el progreso con gráficos y el editor (en `NEXT_ACTION.md`).

## 2026-11-29 — T72: 404 para los archivos estáticos que no existen

- **Objetivo:** que un archivo estático que no existe fuera de `/assets/` (`/favicon.ico`, `/icono-viejo.png`) dé 404 en lugar de `index.html`, sin cambiar el fallback de las rutas de la SPA.
- **Resultado:** en `SpaConfig.tieneFallback`, una ruta cuyo último tramo tiene extensión no tiene fallback (ninguna ruta de la SPA tiene puntos). Dos tests nuevos en `SpaFallbackTest`. `NEXT_ACTION.md` pasa a T73, con el acuerdo de `ACUERDOS.md`. Sesión en modo noche de `/encadenar`.
- **Verificaciones:** `./mvnw clean test` en verde: 723 tests (`SpaFallbackTest` 11, `CargaWebTest` 5). No probado a mano en el navegador ni en el servidor.
- **Pendientes:** ninguno.

## 2026-11-29 — T71: menú marcado en las páginas de un jugador

- **Objetivo:** que "Jugadores" quede marcada en el plan, el progreso y el editor del plan de un jugador (`/jugadores/:id/...`), sin marcar dos entradas ni una por un prefijo ajeno.
- **Resultado:** `rutaActiva(entradas, pathname)` en `web/src/sesion/menu.ts` (coincide la ruta o la URL cuelga de ella con `/`; si hay varias, la más larga), usada por `Marco`. De paso, `/plantillas/:id` marca "Plantillas". `NEXT_ACTION.md` pasa a T72.
- **Verificaciones:** `./mvnw clean verify` en verde: 721 tests de Maven y 232 de Vitest (4 nuevos en `menu.test.ts` y uno de render en `rutas.test.tsx`). No probado a mano en el navegador.
- **Pendientes:** ninguno.

## 2026-11-29 — T70: no reintentar los 4xx

- **Objetivo:** que un 403 o un 404 se muestre sin esperar los reintentos de TanStack Query (modo noche de `/encadenar`, con el acuerdo de `/acordar`).
- **Resultado:** `reintentar(fallos, error)` en `web/src/api/errores.ts` y `crearQueryClient()` en `web/src/api/consultas.ts`, que usa `main.tsx`; las mutaciones y los tests con `retry: false` quedan como estaban. `NEXT_ACTION.md` pasa a T71.
- **Verificaciones:** `./mvnw clean verify` en verde: 721 tests de Maven y 227 de Vitest (11 nuevos en `errores.test.ts` y `consultas.test.tsx`: 403 y 404 con un solo pedido, 503 que vuelve a pedir). No probado a mano en el navegador.
- **Pendientes:** ninguno.

## 2026-11-29 — T68: ejercicios iniciales con nombre y tipo rotos

- **Objetivo:** leer bien `ejercicios.csv` (comas y comillas dentro de los campos), cargarlo en una sola transacción y corregir con una migración los ejercicios ya cargados en el servidor (decisión 115, con el acuerdo de /acordar).
- **Resultado:** lector propio `init/LectorCsv` (comillas, `""`, comas dentro, BOM, CRLF; una comilla sin cerrar es un error); `DatosIniciales` arma la lista entera y la guarda con `saveAll` dentro de `@Transactional` (si algo falla, marca rollback y lo deja en el log). `V22__corregir_ejercicios_iniciales.sql`: 27 `UPDATE` generados una vez desde el CSV, con el filtro `creado_por_id IS NULL AND nombre = <roto> AND tipo = <roto>`. Tests nuevos `LectorCsvTest` y `MigracionCorregirEjerciciosInicialesTest`, y `DatosInicialesTest` ampliado. El acuerdo pedía "ningún nombre con `"`", pero 22 nombres correctos llevan `"` (segundos, "T", "W"): el test comprueba que no queden comillas sobrantes (ninguno empieza con `"` ni tiene `""`), como dice "Terminado cuando". Sesión de `/encadenar` noche; la tarea siguiente es T70, con su acuerdo.
- **Verificaciones:** 721 tests en verde (`./mvnw clean test`). Sin comprobar en el servidor.
- **Pendientes:** comprobar V22 en el servidor después del próximo merge; README con V1–V21 (a "Sin paso asignado").

## 2026-11-29 — T76: sin zoom al tocar un campo en el celular

- **Objetivo:** que Safari del iPhone no haga zoom al tocar un campo, sin bloquear el zoom con dos dedos (decisión 116, punto 2).
- **Resultado:** `web/src/tema.css` da 16 px a `.mantine-Input-input` debajo de `48em` (el `sm` de Mantine) y `main.tsx` lo importa después de los estilos de Mantine; no hizo falta un `theme` en JS, porque no admite media queries. El viewport de `index.html` ya estaba sin `maximum-scale` ni `user-scalable`. Test nuevo `tema.test.tsx`: la regla está solo dentro de la media query y alcanza a TextInput, PasswordInput (su `<input>` hereda del recuadro), NumberInput, Select y Textarea. En el cierre, T67 salió del paso 9 y entró la decisión 118 (acordadas con /acordar); la tarea siguiente es T68, con su acuerdo.
- **Verificaciones:** 709 tests y 216 de Vitest en verde (`./mvnw clean verify`). La primera corrida tuvo dos fallos de `Jugadores.test.tsx`, que pasaron solos y en la corrida siguiente. Sin probar en el iPhone.
- **Pendientes:** probar en el iPhone después del próximo merge.

## 2026-11-29 — T75: carga más rápida de la web

- **Objetivo:** comprimir las respuestas y guardar en el navegador los archivos con hash de `/assets/` (decisión 116, punto 1).
- **Resultado:** `server.compression.enabled=true`; `SpaConfig` sirve `/assets/**` con `Cache-Control: max-age=31536000, public, immutable` y sin fallback (un asset que no existe da 404). `SecurityConfig` no cambió: el `no-store` sale de Spring Security, que no pisa el `Cache-Control` del handler. Test nuevo `CargaWebTest` con el servidor real.
- **Verificaciones:** 709 tests en verde (`./mvnw clean test`).
- **Pendientes:** medir en el servidor, después del merge, que el JS llegue comprimido y con caché.

## 2026-11-29 — T66: backups

- **Objetivo:** copia de los backups fuera del servidor con prueba de restauración.
- **Resultado:** el usuario eligió dejarlos solo en el servidor (decisión 117). `backup.sh` pasa a semanal (cron `30 3 * * 0`) con los 5 más nuevos; `actualizar.sh` guarda aparte solo el último `antes-deploy-*`. Copias previas `*.antes-semanal` y `crontab.antes-semanal` en el servidor. Los dumps viejos de deploys se renombraron y quedó el último. README "Despliegue" con la restauración.
- **Verificaciones:** 704 tests en verde. Corrida forzada de `backup.sh`, borrado a 5 probado con archivos de prueba, y el dump más nuevo restaurado en un PostgreSQL descartable (Flyway V1–V21, usuarios, plantillas y planes con filas).
- **Pendientes:** ver el domingo que la corrida del cron quede en `backups/backup.log`.

## 2026-11-29 — Deploy del arreglo de la decisión 103 y prueba de la v1

- **Objetivo:** publicar `687803c` y probar a mano los tres roles en el servidor para cerrar la v1.
- **Resultado:** el usuario hizo el push a `main`. El deploy falló dos veces en `npm ci` por la red lenta del servidor hacia npm (ETIMEDOUT); se sumó a `Dockerfile.servidor` (solo en el servidor, copia previa en `Dockerfile.servidor.antes-cache-npm`) una caché de npm de BuildKit con más reintentos y tiempo, y el tercer intento pasó. El usuario probó ADMIN, ENTRENADOR y JUGADOR en el servidor y todo anduvo, incluido el cambio obligatorio del alta directa, "Compartir" y el desplegable del cajón en el celular; desactivó las cuentas de prueba. La v1 queda cerrada.
- **Verificaciones:** 704 tests en verde (sin cambios de código desde `687803c`). En el servidor, `687803c` corriendo, `/` 200 y `/api/yo` 401.
- **Pendientes:** ninguno nuevo (Android sigue sin probar).

## 2026-11-29 — Revisión para cerrar la v1 y arreglo de la decisión 103

- **Objetivo:** ver si la v1 se puede cerrar o hay bugs que arreglar antes.
- **Resultado:** los problemas conocidos no tienen bloqueantes salvo uno: el alta directa de un jugador (`POST /api/jugadores`) no dejaba el cambio obligatorio de contraseña que pide la decisión 103. Arreglado en `UsuarioService.crearJugador`, con la comprobación en `UsuarioControllerTest`. Publicado con otro merge a `main` (decisión 114, con permiso del usuario).
- **Verificaciones:** 704 tests en verde con `./mvnw clean test` (zona de Buenos Aires). El servidor respondía 200 antes del merge.
- **Pendientes:** ninguno nuevo; la prueba de los tres roles en el servidor sigue antes de dar la v1 por cerrada.

## 2026-11-29 — T63: merge, deploy y cierre del paso 8

- **Objetivo:** publicar el paso 8 según lo acordado (decisión 114): merge a `main`, deploy, HTTPS con la web, prueba en un celular real y cierre.
- **Resultado:** el usuario hizo `git push origin desarrollo:main` (`e581d6b..d71b659`; el permiso de la sesión bloqueó el push desde Claude). El primer deploy falló en `npm ci`: el Node de `frontend-maven-plugin` necesita `libatomic1`, que la imagen de Maven no trae; con el ok del usuario se sumó a `Dockerfile.servidor` (solo en el servidor, después de `dependency:go-offline`; copia previa en `Dockerfile.servidor.antes-libatomic`) y la corrida relanzada pasó. T63 y el paso 8 cerrados; la lista del paso 8 pasó a `HISTORIAL.md`. `NEXT_ACTION.md` queda sin tarea: la hoja de ruta no tiene otro paso.
- **Verificaciones:** desde afuera, `/` y `/login` dan 200 con `index.html`, el manifest 200 con `application/manifest+json`, los íconos 200, `/api/yo` 401 y Swagger 404, con el certificado válido. El usuario instaló la app en un iPhone con Safari y la sesión se recupera al reabrirla. Tests sin cambios desde `d71b659` (704 de Java y 214 de Vitest).
- **Pendientes:** los tres roles en el servidor, Android, "Compartir" y el `Select` en el cajón quedaron sin probar: el usuario cerró igual (en "Verificación pendiente" de `NEXT_ACTION.md`).

## 2026-11-29 — T63: PWA y acuerdo del cierre del paso 8

- **Objetivo:** la PWA según lo acordado con /acordar (decisión 113) y acordar el cierre del paso 8. Sesión abierta por `/encadenar` en modo noche; el cierre del paso se propuso y el usuario aprobó las opciones recomendadas al día siguiente.
- **Resultado:** `web/public/` (manifest e íconos, generados con `sips` desde `web/iconos/erreme.svg`), `web/index.html`, `web/src/manifest.test.ts`, `ManifestPwaTest` (servidor real) con su manifest de prueba, `server.mime-mappings.webmanifest` en `application.properties` (Spring y Tomcat no conocían el tipo) y README ("Instalarla como app" y "Despliegue" al día). Decisiones 113 y 114 en `DECISIONS.md`. T63 sigue abierta: faltan el merge, la prueba real y el commit `docs: cierre del paso 8` (acuerdo en `NEXT_ACTION.md`). Dos problemas de "Sin paso asignado" pasan a `HISTORIAL.md`.
- **Verificaciones:** `./mvnw clean verify`: 704 tests de Java y 214 de Vitest en verde. Build de producción en el panel del navegador: manifest con su tipo, íconos con su tamaño y sin avisos (sin Lighthouse: el panel no tiene DevTools). HTTPS del servidor confirmado desde afuera (certificado de Let's Encrypt hasta el 27/02/2027, Funnel activo, Swagger apagado).
- **Pendientes:** la instalabilidad con Lighthouse queda para la prueba real en Android.

## 2026-11-29 — T62: auditoría del ADMIN en la web

- **Objetivo:** la auditoría del ADMIN en una lista legible sobre `GET /api/auditoria`, según lo acordado con /acordar (decisión 112). Sesión abierta por `/encadenar` en modo noche.
- **Resultado:** `Auditoria.tsx` y `Auditoria.test.tsx` (nuevos), en `/auditoria`: agrupada por día con la hora en Buenos Aires, el tipo en palabras con el badge de su grupo, actor y afectado con sus nombres ("Sistema" y "Cuenta borrada"), el detalle de los RM con el nombre del ejercicio, el filtro por grupo en `?grupo=`, el buscador por persona, 50 por vez, el error con "Reintentar" y los ids si fallan los nombres. `rutas.tsx`, `menu.ts` ("Auditoría" después de "Ejercicios") y `rutas.test.tsx`. La API no cambió. Decisión 112 en `DECISIONS.md`; el acuerdo de T63 pasó de `ACUERDOS.md` a `NEXT_ACTION.md`.
- **Verificaciones:** `./mvnw clean verify` (zona de Buenos Aires): 703 tests de Java y 210 de Vitest (11 nuevos) en verde; ESLint y `tsc -b` sin errores. Probado a mano con el jar sobre un PostgreSQL descartable en 375 px: eventos de los cuatro grupos, los RM traducidos (también el de un ejercicio desactivado), el filtro por grupo, el buscador sin tildes, "No hay eventos con ese filtro", el menú y sin scroll horizontal. El `SegmentedControl` de cinco opciones entra en 375 px.
- **Pendientes:** ninguno.

## 2026-11-29 — T61: plantillas y catálogo del ADMIN en la web

- **Objetivo:** las pantallas del ADMIN para las plantillas (lectura y pase de una inactiva) y el catálogo (editar, desactivar, reactivar, unificar y borrar) sobre los endpoints existentes, según lo acordado con /acordar (decisión 111). Sesión en modo noche de `/encadenar`.
- **Resultado:** `PlantillasAdmin.tsx`, `PasarPlantilla.tsx`, `entrenadores.ts` y `formatoPlantillas.ts` (nuevos); `EditorPlantilla.tsx` (`soloLectura` y la lectura del ADMIN), `Ejercicios.tsx` (opciones del ADMIN y cajón de unificar con el resumen), `Plantillas.tsx`, `Usuarios.tsx` ("Ver plantillas"), `rutas.tsx` y `menu.ts`; tests en `PlantillasAdmin.test.tsx` (nuevo), `Ejercicios.test.tsx` y `rutas.test.tsx`. Decisión 111 en `DECISIONS.md`; `PROJECT_MAP.md` y `CURRENT_STATE.md` actualizados; `NEXT_ACTION.md` pasa a T62 con su acuerdo, movido desde `ACUERDOS.md`.
- **Verificaciones:** `./mvnw clean test` y `./mvnw verify`: 703 tests de Java y 199 de Vitest (19 nuevos) en verde; ESLint y `tsc -b` sin errores. Probado a mano con el jar sobre un PostgreSQL descartable en 375 px: la lista con la inactiva primero, la lectura sin botones y con el desactivado, el pase desde la lectura, "Ver plantillas" desde `/usuarios`, unificar (con el resumen), reactivar y desactivar. Ahí se vio que el botón "Unificar X en Y" se cortaba y pasó a su propio renglón. Los menús "⋯" de Mantine a veces no son accesibles a tiempo en jsdom: los tests nuevos usan `hidden: true`, como `EditorPlantilla.test.tsx`.
- **Pendientes:** visto de paso (en "Sin paso asignado"): "series" en el resumen de unificar cuenta solo las series cuya base cambió.

## 2026-11-29 — T60: usuarios del ADMIN en la web

- **Objetivo:** la pantalla de usuarios del ADMIN (entrenadores, jugadores y administradores, con sus acciones) sobre el `GET /api/usuarios` de T59, según lo acordado con /acordar (decisión 110). Sesión en modo noche de `/encadenar`.
- **Resultado:** `Usuarios.tsx` y `Usuarios.test.tsx` (nuevos), en `/usuarios`: pestañas en `?vista=`, buscador, filtro por entrenador en `?entrenador=`, badges, y desde el menú "⋯" baja y reactivación de entrenadores (la baja con jugadores activos no se confirma), desactivar, reactivar y reasignar jugadores, y resetear, bloquear y desbloquear a todos; "Nuevo entrenador" y el reset con "Generar" y la contraseña a la vista con "Copiar". `/` lleva al ADMIN a `/usuarios` (`InicioSegunRol` en `Plan.tsx`), el menú dice "Usuarios" y se borró `Inicio.tsx`; `rutas.tsx`, `menu.ts` y `rutas.test.tsx` (los tests del `Inicio` llegan a `/usuarios`, más dos del inicio del ADMIN). Decisión 110 en `DECISIONS.md`; `PROJECT_MAP.md` y `CURRENT_STATE.md` actualizados; `NEXT_ACTION.md` pasa a T61, sin acuerdo adelantado (modo noche).
- **Verificaciones:** `./mvnw clean test` y `./mvnw verify` (zona de Buenos Aires): 703 tests de Java y 180 de Vitest (21 nuevos) en verde; ESLint y `tsc -b` sin errores. Probado a mano con el jar sobre un PostgreSQL descartable en 375 px: redirección de `/`, la baja de un entrenador con jugadores activos (no se confirma), "Ver jugadores", reasignar, el alta con "Generar" y "Copiar", bloquear, desbloquear y "Bloqueado hasta 08:29" tras 5 logins fallidos. Ahí se vio que las tres pestañas no entraban en un renglón y se les achicó el relleno.
- **Pendientes:** dos cosas vistas de paso (en "Sin paso asignado"): el alta directa de un jugador no deja el cambio obligatorio de contraseña, y la zona de la API y `normalizar` repetidos en la web.

## 2026-11-29 — T59: listados del ADMIN y `activa` en el listado de plantillas

- **Objetivo:** el `GET /api/usuarios` del ADMIN que usan las pantallas de T60 a T62 y `activa` en el resumen de las plantillas, según lo acordado con /acordar (decisión 109). Sesión en modo noche de `/encadenar`.
- **Resultado:** `GET /api/usuarios` (solo ADMIN) en `UsuarioController` y `UsuarioService.listarParaAdmin` (con el `Clock`), con los filtros `?rol=` y `?entrenadorId=`, el DTO nuevo `UsuarioAdminResponse` y `UsuarioMapper.aAdminResponse`; `PlantillaResumenResponse.activa` en `PlantillaMapper`. Swagger con los filtros y los códigos; `web/src/api/esquema.ts` regenerado con `npm run tipos`. `OpenApiTest` (fuera de la lista de archivos, por consecuencia directa) pasa a 84 operaciones y deja el 400 en este GET. `DECISIONS.md` (109), `PROJECT_MAP.md`, `CURRENT_STATE.md` y `HISTORIAL.md` (problema resuelto) actualizados. `NEXT_ACTION.md` describe T60 con su acuerdo, movido desde `ACUERDOS.md`.
- **Verificaciones:** `./mvnw clean verify` (zona de Buenos Aires): 703 tests de Java (8 nuevos) y 159 de Vitest en verde. `esquema.ts` generado desde la API levantada sobre un PostgreSQL descartable; solo suma `/api/usuarios`, `UsuarioAdminResponse` y `activa`.
- **Pendientes:** ninguno.

## 2026-11-29 — T58: el entrenador edita el plan asignado

- **Objetivo:** que el entrenador edite el plan activo de un jugador activo reusando el editor de T55, incluido mover días, según lo acordado con /acordar (decisión 108). Sesión en modo noche de `/encadenar`.
- **Resultado:** `EditorPlanAsignado.tsx` y su test (nuevos), en `/jugadores/:id/planes/:planId/editar`; "Editar plan" en `JugadorEntrenador.tsx`; el `Editor` de `EditorPlantilla.tsx` suma lo opcional del plan (fechas, "Movido por vos", "Mover a otra fecha…", ✓ y los avisos al quitar algo con series hechas o con comentario), y `moverDia` pasa a `{porNumero}` o `{porFecha}`; `MoverDia.tsx` exporta `FormularioMoverDia`. `rutas.tsx` y `PROJECT_MAP.md`. Decisión 108 en `DECISIONS.md`; `NEXT_ACTION.md` pasa a T59 con su acuerdo de `ACUERDOS.md`. Un agregado fuera del texto acordado: un día que movió el jugador dice "Movido por el jugador" en lugar de "Movido por vos".
- **Verificaciones:** `./mvnw clean verify` (zona de Buenos Aires): 695 tests de Java y 159 de Vitest (14 nuevos) en verde; ESLint y `tsc -b` sin errores. Probado a mano con el jar sobre un PostgreSQL descartable en 375 y 1440 px: "Editar plan", el ✓, mover el día 3 a una fecha pasada con "Movido por vos" y "Volver al mié 18/11", el aviso al quitar un día con una serie hecha y comentario, el 409 real (otra asignación con el editor abierto) que vuelve a la vista con la notificación, y el plan inactivo por URL.
- **Pendientes:** `fechaCorta` repetida (en "Sin paso asignado").

## 2026-11-29 — T57: plan, planes y progreso de un jugador para el entrenador

- **Objetivo:** que el entrenador vea el plan de un jugador (con resultados y comentarios), su lista de planes y su progreso, reusando las vistas del jugador en lectura.
- **Resultado:** acordado con el usuario antes de codificar (decisión 107, aprobada): `/jugadores/:id/plan` y `/jugadores/:id/progreso` desde la tarjeta del jugador, con pestañas, el plan elegido en `?plan=`, lectura sin cajón ni mover ni comentar, la etiqueta "Desactivado" y los mensajes sin planes y sin plan activo. `JugadorEntrenador.tsx` y su test (nuevos); `Plan.tsx` (`VistaPlan` con `soloLectura`), `Progreso.tsx` (`ConPlanElegido` y `SeccionesDeProgreso`), `Jugadores.tsx` (la tarjeta lleva al plan), `rutas.tsx` y `PROJECT_MAP.md`. En el cierre se pasó a `NEXT_ACTION.md` el acuerdo de T58 que había guardado `/acordar` en `ACUERDOS.md`, con el aviso del comentario que se borra sumado por el usuario.
- **Verificaciones:** `./mvnw test`: 695 en verde; `./mvnw verify`: 695 de Java y 145 de Vitest (9 nuevos) en verde; `tsc -b` y ESLint sin errores. Prueba a mano en 375 px con la API sobre un PostgreSQL descartable: la tarjeta lleva al plan, el resultado y el comentario se ven, tocar una serie no abre nada, el plan anterior con `?plan=` abre su último día, la pestaña Progreso conserva el plan, un jugador sin planes muestra el link y uno desactivado la etiqueta. Un `prettier` corrido por error reformateó cuatro archivos; se restauraron desde `HEAD` con el OK del usuario y se reaplicaron solo los cambios.
- **Pendientes:** dos cosas vistas de paso (en "Sin paso asignado").

## 2026-11-29 — T56: asignar una plantilla en la web

- **Objetivo:** que el entrenador asigne una plantilla a uno o varios de sus jugadores activos, con fecha de inicio, según lo acordado con /acordar (decisión 106). Sesión en modo noche de `/encadenar`.
- **Resultado:** `AsignarPlantilla.tsx` y su test (nuevos): el cajón con los activos, "Todos", el buscador con más de 10, la fecha nativa con el próximo lunes por defecto, el aviso de fecha pasada, el rango, el aviso del reemplazo y los errores en el cajón. Se abre con "Asignar" en la cabecera de `EditorPlantilla` y en el menú "⋯" nuevo de las tarjetas de `Plantillas` (el link quedó dentro de la tarjeta; `Plantillas.test.tsx` se ajustó a eso). `MenuAcciones` se exporta. Decisión 106 en `DECISIONS.md`.
- **Verificaciones:** `./mvnw clean test`: 695 en verde; `./mvnw verify`: 695 de Java y 136 de Vitest (9 nuevos) en verde (una corrida tuvo 4 timeouts en `rutas.test.tsx`, que pasaron solos y en la siguiente, y otra no encontró a tiempo el "Asignar" del menú "⋯" en un test nuevo, que pasó a buscarlo con `hidden: true` como los de T55); ESLint y `tsc -b` sin errores. Probado a mano con la API sobre un PostgreSQL descartable en 375 px: ahí se vio que "Asignar a 0 jugadores" no entraba en la mitad del ancho y el botón pasó a tomar el ancho que sobra.
- **Pendientes:** los timeouts de los tests de la web dentro de `verify` (en "Sin paso asignado").

## 2026-11-29 — T55: plantillas del entrenador en la web

- **Objetivo:** que el entrenador vea sus plantillas, cree una y la edite entera (semanas, días, ejercicios y series), según lo acordado con /acordar (decisión 105). Sesión en modo noche de `/encadenar`.
- **Resultado:** `Plantillas.tsx`, `EditorPlantilla.tsx` y sus tests (nuevos); `/plantillas` y `/plantillas/:id` solo para el ENTRENADOR y "Plantillas" en su menú, entre "Invitaciones" y "Ejercicios". El editor (`Editor`, exportado) recibe las semanas en una forma común y un objeto `Operaciones`, para que T58 lo reuse; cada cambio va a su endpoint y la respuesta reemplaza la caché. Decisión 105 en `DECISIONS.md`; `NEXT_ACTION.md` pasa a T56 con su acuerdo de `ACUERDOS.md`.
- **Verificaciones:** `./mvnw test` (zona de Buenos Aires): 695 en verde; `./mvnw clean verify`: 695 tests de Java y 127 de Vitest (22 nuevos) en verde; ESLint y `tsc -b` sin errores. Probado a mano con la API sobre un PostgreSQL descartable, en 375 px y en 1440 px.
- **Pendientes:** el `Select` con búsqueda de ejercicios distingue tildes (en "Sin paso asignado"); el desplegable dentro del cajón en la emulación de celular, como en T51 (sumado a "Verificación pendiente").

## 2026-11-29 — T54: catálogo de ejercicios del entrenador

- **Objetivo:** que el entrenador busque en el catálogo de ejercicios, cree ejercicios y edite y borre los suyos, según lo acordado con /acordar (decisión 104). Sesión en modo noche de `/encadenar`.
- **Resultado:** `Ejercicios.tsx` y `Ejercicios.test.tsx` (nuevos), `/ejercicios` solo para el ENTRENADOR y "Ejercicios" en su menú, después de "Invitaciones". Un solo `GET /api/ejercicios` filtrado en el cliente (búsqueda sin mayúsculas ni tildes, tipo y "Solo los míos", 50 por vez); alta y edición en un cajón con el 409 en el nombre; borrado con el 409 de uno usado en el modal. Decisión 104 en `DECISIONS.md`. `NEXT_ACTION.md` pasa a T55 con su acuerdo de `ACUERDOS.md`. Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean verify` (zona de Buenos Aires): 695 tests de Java y 105 de Vitest (12 nuevos) en verde; ESLint y `tsc -b` sin errores. Probado a mano en 375 px con el jar sobre un PostgreSQL descartable: búsqueda sin tildes, "Solo los míos", "Mostrando 50 de 533", borrado de uno con un RM (409 en el modal), alta con nombre repetido (409 en el campo) y correcta, edición del tipo y borrado.
- **Pendientes:** ejercicios iniciales con nombre y tipo rotos por el CSV (en "Sin paso asignado").

## 2026-11-29 — T64: nombre de la app Erreme

- **Objetivo:** que la app se llame "Erreme" en la pestaña, el encabezado, el login, el registro, Swagger, el README y el `pom.xml`, según lo acordado con /acordar (decisión 102). Sesión en modo noche de `/encadenar`.
- **Resultado:** "Erreme" en `web/index.html`, `Marco`, `Login` y `Registro` (texto chico en negrita y azul arriba del título), `OpenApiConfig` (título y descripción), el README (`# Erreme` con la línea descriptiva) y el `pom.xml` (`<description>`). Tests nuevos en `rutas.test.tsx` y `OpenApiTest`. `NEXT_ACTION.md` pasa a T54 con su acuerdo de `ACUERDOS.md`. Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean verify` (zona de Buenos Aires): 695 tests de Java (1 nuevo) y 93 de Vitest (2 nuevos) en verde; ESLint y `tsc -b` sin errores. `git grep -i "app de entrenamiento"` sobre `web/`, `README.md`, `src/main` y `pom.xml` solo encuentra la línea descriptiva del README.
- **Pendientes:** ninguno.

## 2026-11-29 — T53: jugadores y códigos de invitación del entrenador

- **Objetivo:** la primera pantalla del entrenador en la web: sus jugadores (alta directa, desactivar y reactivar) y los códigos de invitación (generar, compartir el link y revocar), según lo acordado con /acordar (decisión 103). Sesión en modo noche de `/encadenar`.
- **Resultado:** `Jugadores.tsx` y `Codigos.tsx` (nuevos, con sus tests), `/jugadores` y `/codigos` solo para el ENTRENADOR, su menú ("Jugadores", "Invitaciones" y "Cambiar contraseña") y `/` que lo lleva a `/jugadores`; el `Inicio` queda para el ADMIN y sus tests en `rutas.test.tsx` pasaron a un ADMIN. Decisión 103 en `DECISIONS.md`. `NEXT_ACTION.md` pasa a T64 con su acuerdo de `ACUERDOS.md`. Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean verify` (zona de Buenos Aires): 694 tests de Java y 91 de Vitest (20 nuevos) en verde; ESLint y `tsc -b` sin errores. Probado a mano en 375 px con la API sobre un PostgreSQL descartable: redirección, lista con desactivados, alta con 409 y correcta, desactivar con confirmación, generar, copiar el link y revocar.
- **Pendientes:** probar "Compartir" con `navigator.share` en un celular de verdad (en "Verificación pendiente" de `NEXT_ACTION.md`); helpers de los tests de la web repetidos en tres archivos (en "Sin paso asignado").

## 2026-11-29 — HTTPS y puesta a punto del servidor

- **Objetivo:** revisar si el servidor estaba listo para publicar la app y dejarle HTTPS gratis, que piden la cookie `Secure` y la PWA (decisión 91).
- **Resultado:** sin cambios de código. En el servidor: Tailscale Funnel publica `https://erreme.tail7a67d4.ts.net` hacia `127.0.0.1:8081` (certificado de Let's Encrypt; `jano` es operador de Tailscale); el 8081 escucha solo en `127.0.0.1` (copia previa en `docker-compose.servidor.antes-funnel.yml`); el primer ADMIN cambió su contraseña y `ADMIN_PASSWORD` quedó vacío en el `.env`; `backup.sh` (nuevo, solo en el servidor) hace un `pg_dump` diario a las 03:30 por cron. Decisión 101. Un commit solo de documentos.
- **Verificaciones:** `./mvnw clean test` (zona de Buenos Aires): 694 tests en verde. Desde afuera del tailnet (DNS de 1.1.1.1), `/api/yo` responde 401 por HTTPS con el certificado válido, y el 8081 directo ya no conecta. En la base: V1–V21 aplicadas y el ADMIN con `debe_cambiar_password` en false. El primer `backup.sh` trae las 19 tablas. El servidor llega a nodejs.org y a npm.
- **Pendientes:** copia de los backups fuera del servidor (quedó para más adelante).

## 2026-11-29 — "Hoy" de la API en un solo módulo de la web

- **Objetivo:** resolver el problema de "Sin paso asignado" visto en T51: la función de "hoy" en la zona de la API estaba repetida en `Plan.tsx` y `formatoRM.ts`.
- **Resultado:** `web/src/fechas.ts` (nuevo: `fechaEnLaApi` y `hoyEnLaApi`, con la zona en un solo lugar); `Plan.tsx`, `formatoRM.ts` y `RM.tsx` lo usan. Sin cambio de comportamiento. `PROJECT_MAP.md`, `CURRENT_STATE.md` y `HISTORIAL.md`. Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean verify` (zona de Buenos Aires): 694 tests de Java y 71 de Vitest en verde; ESLint y `tsc` sin errores. No hace falta prueba a mano: la función es la misma y los tests del plan y de los RM fijan "hoy" con `vi.setSystemTime`.
- **Pendientes:** ninguno.

## 2026-11-29 — T52. El progreso del jugador en la web

- **Objetivo:** que el jugador vea en `/progreso` el cumplimiento y el volumen por semana de sus planes y el historial por ejercicio con su peso máximo, con gráficos y tablas, según lo acordado con `/acordar` (modo noche de `/encadenar`).
- **Resultado:** `web/src/paginas/Progreso.tsx` (nuevo: la página con el selector de planes), `ProgresoPlan.tsx` (nuevo: cumplimiento total y barras con su tabla por semana), `HistorialEjercicio.tsx` (nuevo: selector agrupado, peso máximo, línea y resultados) y `formatoProgreso.ts`; `rutas.tsx`, `menu.ts`, `main.tsx` (estilos de `@mantine/charts`), `package.json` y `package-lock.json` (`@mantine/charts` 9.8.2 y `recharts` 3.11.2), `setup.ts` (`ResizeObserver` y `scrollIntoView`) y `rutas.test.tsx` (6 tests nuevos, sin las simulaciones de `ResizeObserver` de T48 y T51); `PROJECT_MAP.md`, `CURRENT_STATE.md`, `HISTORIAL.md` y la decisión 100. El grupo "De este plan" sale de `GET …/planes/{planId}`, porque el progreso no trae los ejercicios del plan. Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean verify` (zona de Buenos Aires): 694 tests de Java y 71 de Vitest en verde; ESLint y `tsc` sin errores. Prueba a mano en 375 px con la API sobre un PostgreSQL descartable (dos planes, resultados y una serie quitada por la entrenadora): plan activo por defecto, cumplimiento y volumen con sus tablas, cambio al plan viejo, historial agrupado con peso máximo, línea y las notas "De otro plan" y "De una serie quitada", y un ejercicio sin resultados. En esa prueba se ensanchó el eje del volumen, que partía "1.800 kg" en dos líneas. El desplegable del `Select` se manejó con el teclado, por lo visto en T51 con la emulación de celular.
- **Pendientes:** el aviso de `vite build` por el bundle de 1,18 MB (en "Sin paso asignado").

## 2026-11-29 — T51. Los RM del jugador en la web

- **Objetivo:** que el jugador cargue, edite y borre sus RM y vea el historial por ejercicio en `/rm`, y que el aviso "cargá tu RM" del plan lleve ahí, según lo acordado con `/acordar` (modo noche de `/encadenar`).
- **Resultado:** `web/src/paginas/RM.tsx` (nuevo: la lista por ejercicio con el vigente y el historial en un `Accordion`), `CajonRM.tsx` (nuevo: el cajón del alta, la edición y el borrado con confirmación), `formatoRM.ts` (nuevo: formatos y "hoy" en Buenos Aires), `rutas.tsx` (`/rm`), `menu.ts` ("Mis RM"), `Plan.tsx` (el aviso sin RM es un link a `/rm?cargar=<ejercicioBaseId>`) y `rutas.test.tsx` (8 tests nuevos); `PROJECT_MAP.md`; decisión 99 en `DECISIONS.md`; el acuerdo de T52 pasó de `ACUERDOS.md` a `NEXT_ACTION.md`. Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean verify` en verde (con `-Duser.timezone=America/Argentina/Buenos_Aires`, por el test de zona horaria de T24): 694 tests de Java y 65 de Vitest (8 nuevos); tipos y ESLint en verde. Probado a mano en 375 px con la API sobre un PostgreSQL descartable: link desde el aviso del plan con el ejercicio elegido, peso inválido, alta, alta con fecha pasada, historial con el vigente, edición, borrado con confirmación y los kilos del plan con el RM que quedó. Se corrigió en esa prueba el badge "Vigente", que se cortaba en 375 px.
- **Pendientes:** el desplegable del `Select` con búsqueda en un celular real (ver "Verificación pendiente" en `NEXT_ACTION.md`); dos puntos nuevos en "Sin paso asignado" ("hoy" duplicado y el aviso con un ejercicio base desactivado).

## 2026-11-29 — T50. Mover un día y el comentario del día en la web

- **Objetivo:** que el jugador mueva un día y escriba, edite y borre el comentario del día desde la pantalla del plan, según lo acordado con `/acordar` (modo noche de `/encadenar`).
- **Resultado:** `web/src/paginas/MoverDia.tsx` (nuevo: el cajón de mover con el selector de fecha nativo y el atajo a la fecha original), `ComentarioDia.tsx` (nuevo: la sección del comentario), `Plan.tsx` (botón "Mover día" según las reglas acordadas, `?dia=` fijado después de mover para quedarse en el mismo día aunque se hubiera abierto sin él, y la sección al final del día) y `rutas.test.tsx` (11 tests nuevos); `PROJECT_MAP.md`; decisión 98 en `DECISIONS.md`; el acuerdo de T51 pasó de `ACUERDOS.md` a `NEXT_ACTION.md`. Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean test` y `./mvnw verify` (zona de Buenos Aires): 694 tests de Java y 57 de Vitest en verde; ESLint y `tsc` sin errores. Prueba a mano en 375 px con la API sobre un PostgreSQL descartable y `vite`: mover el día de hoy al 1/12 (se reordena en su semana y queda en `?dia=`), el atajo "Volver al sáb 28/11", sin botón en un día pasado, alta, edición ("Editado el 28/11") y borrado del comentario, y el aviso de un día futuro. El `autosize` del `Textarea` de Mantine falla en jsdom, así que el campo tiene 4 filas fijas.
- **Pendientes:** ninguno.

## 2026-11-29 — T49. Resultados de las series del jugador en la web

- **Objetivo:** que el jugador registre, edite y borre el resultado de cada serie desde la pantalla del plan, según lo acordado con `/acordar` (modo noche de `/encadenar`).
- **Resultado:** `web/src/paginas/ResultadoSerie.tsx` (nuevo: el cajón del resultado), `Plan.tsx` (filas tocables, día futuro y plazo de 7 días en la zona de Buenos Aires, como la API), `main.tsx` (`<Notifications />`), `@mantine/notifications` 9.8.2 en `package.json` y `package-lock.json` (fijado a la versión de `@mantine/core`: el primer `npm install` traía la 9.8.3 y subía core y hooks), `rutas.test.tsx` (9 tests nuevos y `PLAN` con `registradoEn`); `PROJECT_MAP.md`; decisión 97 en `DECISIONS.md`; el acuerdo de T50 pasó de `ACUERDOS.md` a `NEXT_ACTION.md`. Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean verify` (zona de Buenos Aires): 694 tests de Java y 46 de Vitest en verde; ESLint y `tsc` sin errores. Prueba a mano en 375 px con el jar sobre un PostgreSQL descartable y `npm run dev`: alta precargada con validación y peso con coma, "Más datos", edición, borrado con confirmación, aviso "¡Nuevo RM en PESO MUERTO: 100 kg!", serie por tiempo guardada con `repeticiones = 0`, plazo vencido en lectura (resultado envejecido 10 días en la base), 409 en el cajón con el plan recargado y día futuro sin formulario. El `size="auto"` del `Drawer` lo dejaba a pantalla completa (Mantine lo toma como token); el cajón mide lo que su contenido con `styles`.
- **Pendientes:** ninguno.

## 2026-11-29 — T48. Plan activo del jugador en la web

- **Objetivo:** la primera pantalla del jugador, su plan activo por semanas con el día de hoy, según lo acordado con `/acordar` (modo noche de `/encadenar`).
- **Resultado:** `web/src/paginas/Plan.tsx` (nuevo: la página y `InicioSegunRol`), `rutas.tsx` (`/plan` solo JUGADOR y `/` que lo redirige), `menu.ts` ("Mi plan" para el JUGADOR, "Inicio" para los otros roles) y `rutas.test.tsx` (11 tests nuevos; los del Inicio pasan a un token de ENTRENADOR y el registro llega a `/plan`); `PROJECT_MAP.md`; decisión 96 en `DECISIONS.md`. Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean test` y `./mvnw verify` (zona de Buenos Aires): 694 tests de Java y 37 de Vitest en verde; ESLint y `tsc` sin errores. Prueba a mano en 375 px con el jar sobre un PostgreSQL descartable: login del jugador a `/plan`, hoy según Buenos Aires (sábado 28/11 con la Mac ya en el domingo), kilos en %, de otro ejercicio, fijos y sin carga, aviso sin RM, serie hecha, día movido por el entrenador, día sin ejercicios, `?dia=` al recargar y "Mi plan" sin "Inicio" en el menú.
- **Pendientes:** `ResizeObserver` simulado solo en `rutas.test.tsx` (a "Sin paso asignado").

## 2026-11-29 — T47. `movidoPorEntrenador` en el plan asignado

- **Objetivo:** exponer `movidoPorEntrenador` en cada día de `PlanAsignadoResponse` y regenerar los tipos de la web (modo noche de `/encadenar`).
- **Resultado:** el campo en `PlanAsignadoResponse.Dia` y `PlanAsignadoMapper`, con un test de API en `PlanAsignadoControllerTest`. Al regenerar los tipos, `esquema.ts` no cambiaba: springdoc juntaba en un solo schema los records anidados con el mismo nombre simple (`Dia`, `Semana`, `Ejercicio`, `Serie`, `Resultado`, `Item`). Con la opción A aprobada por el usuario, un `ModelConverter` de `OpenApiConfig` los nombra con su clase de afuera (`PlanAsignadoResponseDia`, decisión 95), con un test en `OpenApiTest`; `esquema.ts` regenerado. `config/OpenApiConfig.java` y `OpenApiTest` no estaban en la lista de archivos (aprobado con la opción A). Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean verify` (zona de Buenos Aires): 694 tests de Java y 26 de Vitest en verde. `npm run tipos` con la API sobre un PostgreSQL descartable: `esquema.ts` trae `movidoPorEntrenador`.
- **Pendientes:** ninguno.

## 2026-11-28 — T46. Registro con código

- **Objetivo:** la página `/registro` con el código del link precargado, según lo acordado con `/acordar` (modo noche de `/encadenar`).
- **Resultado:** `web/src/paginas/Registro.tsx` (nuevo), `Login.tsx` (link "Registrate" y aviso de cuenta creada, con el tipo `AvisoLogin`), `rutas.tsx` (`/registro` pública) y 9 tests en `rutas.test.tsx`; `PROJECT_MAP.md`. Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean verify` (con la zona de Buenos Aires): 692 tests de Java y 26 de Vitest en verde; `tsc -b` y ESLint sin errores. Prueba a mano en 375 px con el jar sobre un PostgreSQL descartable y un código real (`POST /api/codigos-invitacion` con `curl`, el mismo endpoint de Swagger, de una entrenadora dada de alta por el ADMIN): `?codigo=9y5x 8t5zz3` se precarga como `9Y5X8T5ZZ3`; un email repetido muestra el aviso en el campo con el link "Entrar"; el registro correcto entra solo y muestra "Hola, Juan"; después de "Salir", el link "Registrate" del login lleva a `/registro`, y el mismo código ya usado muestra "El código de invitación no es válido." arriba del formulario.
- **Pendientes:** ninguno.

## 2026-11-28 — T45. Login, sesión, contraseña, menú por rol, tema, 401 y 403

- **Objetivo:** las primeras pantallas reales de la web sobre el cliente de T44, según lo acordado con `/acordar` (modo noche de `/encadenar`).
- **Resultado:** `web/src/sesion/` (`token.ts`, `contexto.ts`, `ProveedorSesion`, `RequiereSesion`, `menu.ts`, `Marco`) y `web/src/paginas/` (`Login`, `CambiarPassword`, `Inicio`, `SinPermiso`, `NoEncontrada`); `rutas.tsx` con la sesión como raíz y la guardia; se borraron `Prueba` y el `Inicio` de T42; `cliente.ts` exporta `renovar()`. `rutas.test.tsx` reescrito (9 tests). `PROJECT_MAP.md` y decisión 94. Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean verify` (con la zona de Buenos Aires): 692 tests de Java y 17 de Vitest en verde; `tsc -b` y ESLint sin errores. Prueba a mano en 375 px con la API (sobre un PostgreSQL descartable) y `npm run dev` en el navegador del app: recargar sin cookie lleva al login; login con 401 muestra "Email o contraseña incorrectos"; el primer ADMIN cae en `/cambiar-password`, recargar ahí recupera la sesión y el menú solo ofrece "Salir"; la nueva corta da el error sin llamar a la API y la actual equivocada muestra el `detalle` del 400; después del cambio, "Hola, Administrador"; recargar en `/` sigue con la sesión; el tema alterna y queda guardado; `/no-existe` muestra la 404; "Salir" lleva al login y recargar después también (la cookie quedó revocada); un entrenador con la contraseña reseteada por el ADMIN (`curl`) pasa por el cambio obligatorio y llega a "Hola, Eva". Con esto quedan probados a mano el cliente de T44 y la cookie de T43.
- **Pendientes:** TanStack Query reintenta 3 veces los pedidos que fallan (anotado en "Sin paso asignado").

## 2026-11-28 — T44. Tipos generados y cliente HTTP de la web

- **Objetivo:** generar los tipos de la API y escribir el cliente HTTP de la web (token, renovación compartida y `ErrorApi`), según lo acordado con `/acordar` (modo noche de `/encadenar`).
- **Resultado:** `web/src/api/` con `esquema.ts` (generado con `npm run tipos` desde la API levantada), `sesion.ts`, `errores.ts`, `cliente.ts` y `cliente.test.ts`; MSW en `src/test/setup.ts`; ESLint ignora `esquema.ts`; README ("Web") y `PROJECT_MAP.md`; decisión 93. Dos desvíos aprobados por el usuario en la sesión: `openapi-typescript` 7.13.0 pide TypeScript 5 como peer, así que va con un `overrides` que le da la 6 (genera bien), y MSW es la 3.0.8 (estable actual) en lugar de la 2.x, con `onUnhandledFrame: 'error'` en lugar de `onUnhandledRequest`.
- **Verificaciones:** `./mvnw clean test`: 692 en verde. `./mvnw verify`: 692 y 11 de Vitest en verde. `npm run lint` y `npm run build` sin errores. Se comprobó que el test del refresh compartido falla si se quita la promesa común, y que un pedido sin handler de MSW falla.
- **Pendientes:** el cliente no se probó contra la API real (solo MSW); lo cubre la prueba a mano de T45. El refresh compartido (`renovar()`) no se exporta: T45 lo necesita para recuperar la sesión al recargar.

## 2026-11-28 — T43. Refresh token en cookie

- **Objetivo:** pasar el refresh token del cuerpo a una cookie `HttpOnly` en login, refresh, `yo/password` y logout (decisión 88), según lo acordado con `/acordar`.
- **Resultado:** `controller/RefreshTokenCookie` nueva (cookie `refresh_token`: `HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/auth`, `Max-Age` 7 días, y la borrada con `Max-Age=0`). `LoginService` devuelve el record `Sesion(LoginResponse respuesta, String refreshToken)`; `LoginResponse` queda `{accessToken, tipo, expiraEn}` y se borró `RefreshTokenRequest`. Refresh y logout leen la cookie (`@CookieValue` oculto en Swagger) e ignoran el cuerpo; el refresh fallido da el mismo 401 con la cookie borrada (`ErrorResponseException`) y el logout siempre da 204 y la borra. Swagger documenta `Set-Cookie` en login, refresh, logout y `yo/password`. Tests adaptados (`AuthControllerTest`, `PasswordControllerTest`, `BloqueoControllerTest`, helpers en `ApiTest`) y 5 nuevos; README y `PROJECT_MAP.md`. Decisión 92. Se hizo en modo noche de `/encadenar`, con el acuerdo de `NEXT_ACTION.md`. Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean test -DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`: 692 en verde. Con un test temporal (borrado) se miró `/v3/api-docs`: `Set-Cookie` en las cuatro operaciones, sin parámetro de cookie y `LoginResponse` sin `refreshToken`.
- **Pendientes:** probar la cookie a mano (Swagger UI o `curl` con `-c`/`-b` en `http://localhost`). `UsuarioControllerTest` no cambió: ningún caso leía `refreshToken` del cuerpo.

## 2026-11-28 — T42. Base del proyecto web

- **Objetivo:** armar `web/` y su integración con Maven y Spring (decisiones 86, 87 y 89), con una página de prueba.
- **Resultado:** `web/` con Vite 8, React 19, TypeScript 6.0, Mantine 9 (tema según el sistema), React Router 8, TanStack Query 5, ESLint y Vitest + Testing Library (3 tests), con páginas `/` y `/prueba` y el proxy de `/api` a `localhost:8080`. En `pom.xml`: `frontend-maven-plugin` 2.0.2 con Node v26.13.1 (`npm ci` y `npm run build` en `prepare-package`, `npm test` en `verify`) y la copia de `web/dist` a `target/classes/static`. `SpaConfig` (nuevo) devuelve `index.html` para las rutas que no son archivos ni de `/api/**`, `/actuator/**` o Swagger; `SecurityConfig` deja públicos los GET y HEAD fuera de `/api/**` y `/actuator/**`. `SpaFallbackTest` nuevo y `SeguridadRutasTest` reducido, aprobado por el usuario porque sus tests de 401 y 404 fuera de `/api` contradecían la tarea. `.gitignore` y README (sección "Web"). Se hizo en modo noche de `/encadenar`, con las tres opciones recomendadas aprobadas (tocar `SeguridadRutasTest`, `/actuator/**` protegido, Node 26.13.1). Un commit con código y documentos.
- **Verificaciones:** `./mvnw clean test`: 687 corridos, 1 en rojo, `RMControllerTest.sinFechaUsaLaDeHoy` (zona horaria, a las 02:00 CET), y sin tocar la web. `./mvnw clean verify -DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`: 687 en verde, build de la web y 3 tests de Vitest en verde. El jar (`java -jar`, puerto 8097) sirve `index.html` en `/`, `/prueba` y `/jugadores/7/plan`, el JS de `/assets`, y deja 401 en `/api/no-existe`, `/api/yo` y `/actuator/health` sin token y en `POST /prueba`; Swagger UI sigue en 200. `npm run lint` sin errores.
- **Pendientes:** abrir la web en un navegador y probar `npm run dev` con la API; instalar Node 26.13.1 en la Mac. Vistos de paso: un asset que no existe devuelve `index.html` con 200, y TypeScript queda en 6.0 porque `typescript-eslint` no soporta la 7.

## 2026-11-28 — T41. Definir las tareas del paso 8

- **Objetivo:** acordar con el usuario el framework de la web, dónde vive y cómo se despliega, el manejo de los tokens y la lista de tareas del paso 8.
- **Resultado:** decisiones 86 a 91 (React + Vite + TS con Mantine; `web/` construida por Maven en `prepare-package` y servida por Spring desde el mismo origen, sin CORS; refresh token solo en una cookie `HttpOnly`; Vitest en `./mvnw verify` y tipos generados del OpenAPI; listados del ADMIN; merge a `main` al cerrar el paso). Tareas T42–T63 en `CURRENT_STATE.md` y `web/` en `PROJECT_MAP.md`. Commit `docs: tareas y decisiones del paso 8 (T41)`.
- **Verificaciones:** `./mvnw clean test` con 680 en verde. Sin `clean` falló `api.RMControllerTest`, una clase vieja que quedó en `target/` desde antes de la decisión 85.
- **Pendientes:** confirmar en el servidor el HTTPS y la salida a internet para el build de la web (antes de T63), y si `actualizar.sh` corre los tests.

## 2026-11-28 — T40. Revisión de cobertura, Swagger y merge a `main`

- **Objetivo:** cerrar el paso 5: confirmar que cada endpoint está en `PROJECT_MAP.md` con tests, poner Swagger al día y mergear `desarrollo` a `main` (decisión 42).
- **Resultado:** los 83 endpoints de `api/` figuran en la tabla, todos con tests de API (tabla nueva "Tests de API de cada endpoint"). Swagger, en 7 controllers y solo con anotaciones: los 409 de ejercicio o base desactivados (T35) y de jugador desactivado (T37), el ADMIN en la lectura de un jugador y del RM, el registro y el alta de jugador sin plan, los 404 de un id de otro rol, la auditoría con todos sus tipos y ejemplos en el resultado de una serie y en mover un día. Se hizo en modo noche de `/encadenar`. Con la aprobación del usuario: un commit, el merge a `main` por fast-forward y el push de `main` y `desarrollo`, que despliega. Paso 5 cerrado; `NEXT_ACTION.md` describe T41 (definir las tareas del paso 8).
- **Verificaciones:** `./mvnw clean test` con 680 en verde, con `-Duser.timezone=America/Argentina/Buenos_Aires` (la Mac en CET después de las 00:00). Después de reacomodar dos líneas, `OpenApiTest` y `UsuarioControllerTest` en verde (43). Se cumple cada criterio de "Terminado cuando".
- **Pendientes:** confirmar en el servidor que la app arrancó con V8–V21 (en "Verificación pendiente"). El README de "Despliegue" está desactualizado y los 400 de un JSON mal formado en login, refresh y logout no están documentados (los dos en "Sin paso asignado").

## 2026-11-28 — T39. Borrado programado y retención de la auditoría

- **Objetivo:** borrar las cuentas desactivadas hace más de un año con sus datos, anonimizar su auditoría y purgar los eventos de más de 2 años (sección 5, decisión 17).
- **Resultado:** implementado lo acordado con /acordar (decisión 84, ya aprobada), en modo noche de `/encadenar`: `BorradoProgramadoService` (una transacción por cuenta, entrenadores antes que jugadores) y `config/BorradoProgramadoConfig` (`@Scheduled` con `app.borrado.cron`, por defecto a las 04:00 en `app.zona-horaria`; apagado en los tests); borrados JPQL nuevos en los repositorios; auditoría con afectado nullable, `BORRADO_CUENTA` y reasignaciones sin nombres; V21. Decisión 84 en `DECISIONS.md`.
- **Verificaciones:** `./mvnw clean test` con 680 en verde (663 + 17), con `-Duser.timezone=America/Argentina/Buenos_Aires` (la Mac en CET después de las 00:00; zona horaria de T24). Cada criterio de "Terminado cuando" cubierto por tests con un `Clock` fijo (unitarios e integración contra PostgreSQL).
- **Pendientes:** `AuditoriaService.registrar` usa `Instant.now()` en lugar del `Clock` (en "Sin paso asignado"); probar el borrado con la app levantada (en "Verificación pendiente").

## 2026-11-28 — T38. Baja de entrenador y reasignación de jugadores

- **Objetivo:** que el ADMIN reasigne jugadores con su historial, dé de baja entrenadores sin jugadores activos y pase sus plantillas a otro (decisiones 11 y 12).
- **Resultado:** implementado lo acordado en el cierre de T37 (decisión 83, ya aprobada), en modo noche de `/encadenar`: `POST /api/jugadores/{id}/reasignar`, `POST /api/entrenadores/{id}/desactivar` y `…/reactivar` en `UsuarioController` y el service nuevo `BajaEntrenadorService`; `POST /api/plantillas/{id}/transferir` en `PlantillaService`; revocación de códigos pendientes en `CodigoInvitacionService`; `UsuarioResponse.entrenadorId`, `PlantillaResponse.activa` y el DTO `EntrenadorDestinoRequest`; `V20__baja_entrenador.sql` con los 3 tipos de auditoría. Tests: `BajaEntrenadorServiceTest` y `MigracionBajaEntrenadorTest` (nuevos), `PlantillaServiceTest`, `UsuarioControllerTest`, `PlantillaControllerTest`, `CodigoInvitacionControllerTest`, `AuthControllerTest` y `AuditoriaControllerTest`; `OpenApiTest` pasa a 83 operaciones. `PROJECT_MAP.md`, `CURRENT_STATE.md` y `DECISIONS.md` (83) actualizados. `NEXT_ACTION.md` describe T39, con el acuerdo de `ACUERDOS.md`.
- **Verificaciones:** `./mvnw clean test` con 663 en verde (631 + 32), con `-Duser.timezone=America/Argentina/Buenos_Aires` (la Mac en CET después de las 00:00; zona horaria de T24). Cada criterio de "Terminado cuando" cubierto por tests de API.
- **Pendientes:** jugador reactivado con su entrenador dado de baja; el listado de plantillas sin `activa`; el entrenador dado de baja escribe hasta que vence su access token (los tres en "Sin paso asignado").

## 2026-11-28 — T37. Desactivar y reactivar jugadores

- **Objetivo:** que su entrenador o el ADMIN desactiven y reactiven a un jugador, que queda en modo lectura (decisiones 10 y 14).
- **Resultado:** implementado lo acordado en el cierre de T36 (decisión 82, ya aprobada): `POST /api/jugadores/{id}/desactivar` y `…/reactivar` (idempotentes) en `UsuarioController` y el service nuevo `DesactivacionJugadorService`; `AccesoJugadorService.cargarParaGestion` y 409 sobre un desactivado en `verificarEscrituraPlan` y `verificarEscrituraPropia`; `Usuario.fechaDesactivacion`; `UsuarioResponse.activo`; `V19__desactivacion_jugador.sql` con la columna y `DESACTIVACION_JUGADOR` y `REACTIVACION_JUGADOR`. Al desactivar se revocan los refresh tokens. Tests: `DesactivacionJugadorServiceTest` y `MigracionDesactivacionJugadorTest` (nuevos), `AccesoJugadorServiceTest`, `UsuarioControllerTest`, `AuthControllerTest`, `AuditoriaControllerTest` y los 409 en `PlanAsignadoControllerTest`, `AsignacionPlanControllerTest`, `ResultadoPlanControllerTest`, `RMControllerTest` y `ComentarioDiaControllerTest`; `OpenApiTest` pasa a 79 operaciones. `PROJECT_MAP.md`, `CURRENT_STATE.md` y `DECISIONS.md` (82) actualizados. `NEXT_ACTION.md` describe T38, con su acuerdo adelantado en el cierre (decisión 83 aprobada, entra al cerrar T38).
- **Verificaciones:** `./mvnw test` con 631 en verde (605 + 26) con `-Duser.timezone=America/Argentina/Buenos_Aires`; sin esa opción falla solo `RMControllerTest.sinFechaUsaLaDeHoy` (zona horaria de T24, la Mac en CET después de las 00:00).
- **Pendientes:** el test de zona horaria de T24 también falla en la Mac de madrugada (CET); la descripción OpenAPI de `GET /api/jugadores/{id}` no nombra al ADMIN (los dos en "Sin paso asignado").

## 2026-11-27 — T36. Unificar ejercicios

- **Objetivo:** que el ADMIN unifique un ejercicio duplicado con el que queda (decisión 19).
- **Resultado:** acordado con el usuario antes de codificar (decisión 81, aprobada): `POST /api/ejercicios/{id}/unificar` con `{ejercicioId}` del que queda; 200 con el que queda y las filas cambiadas; 403, 400, 404 y 409 si el que queda está desactivado. `UnificacionEjercicioService` (nuevo) desactiva el duplicado y pasa las seis referencias con `UPDATE` nativos de `PlantillaRepository`, `PlanAsignadoRepository`, `ResultadoSeriePlanRepository` y `RegistroRMRepository`; registra `UNIFICACION_EJERCICIO` (V18). Tests: `UnificacionEjercicioServiceTest` y `MigracionAuditoriaUnificacionEjercicioTest` (nuevos), `EjercicioControllerTest` (+4, con los kilos del plan y el progreso del que queda), `AuditoriaControllerTest` (+1); `OpenApiTest` pasa a 77 operaciones. `PROJECT_MAP.md`, `CURRENT_STATE.md` y `DECISIONS.md` (81) actualizados. `NEXT_ACTION.md` describe T37, con su acuerdo adelantado en el cierre (decisión 82 aprobada, entra al cerrar T37).
- **Verificaciones:** `./mvnw test` con 605 en verde (591 + 14).
- **Pendientes:** ninguno.

## 2026-11-27 — T35. Ciclo de vida de los ejercicios

- **Objetivo:** Sesión en modo noche. Editar, borrar sin uso, desactivar y reactivar ejercicios del catálogo (sección 5, decisiones 18, 20 y 21).
- **Resultado:** acordado con el usuario antes de codificar (todas las opciones recomendadas, decisión 80 aprobada): `V17__ejercicio_creador_activo.sql` suma a `ejercicio` `creado_por_id` (FK a `usuario`, `ON DELETE SET NULL`) y `activo`, y los tipos `BORRADO_EJERCICIO`, `DESACTIVACION_EJERCICIO` y `REACTIVACION_EJERCICIO` al `CHECK` de la auditoría. Crean el ENTRENADOR y el ADMIN; `PUT /api/ejercicios/{id}` (creador o ADMIN; nombre único sin contar el propio), `DELETE` (creador o ADMIN; usado 409) y `POST …/desactivar` y `…/reactivar` (solo ADMIN, idempotentes); el listado trae solo los activos salvo con `?incluirInactivos=true`; `EjercicioResponse` con `activo` y `creadoPorId`. "Usado" es una consulta nativa en `EjercicioRepository.estaUsado` sobre plantillas, planes (ejercicio y base), resultados del plan y RM. Un ejercicio desactivado da 409 en `PlantillaService.ejercicio` (crear y editar plantillas), en `EdicionPlanAsignadoService` y en `AsignacionPlanService` (estos dos, fuera de la lista de archivos, con permiso del usuario). Tests: `EjercicioServiceTest`, `EjercicioControllerTest`, `PlantillaServiceTest`, `PlantillaControllerTest`, `EdicionPlantillaControllerTest`, `AsignacionPlanServiceTest`, `AsignacionPlanControllerTest`, `PlanAsignadoControllerTest`, `AuditoriaControllerTest` y `MigracionEjercicioCreadorActivoTest` (nuevo); `OpenApiTest` pasa a 76 operaciones. `PROJECT_MAP.md`, `CURRENT_STATE.md` y `DECISIONS.md` (80) actualizados. `NEXT_ACTION.md` describe T36 (el acuerdo adelantado se saltó por el modo noche).
- **Verificaciones:** `./mvnw clean test` con 591 en verde (553 + 38). El primer intento falló en dos tests nuevos (un `em.clear()` descartaba la desactivación sin bajarla a la base, y el resultado quedaba en la sesión de Hibernate al quitar su ejercicio del plan); se corrigieron los tests, no el código.
- **Pendientes:** T36. Sigue pendiente revisar el servidor después del push a `main`. Visto de paso: `DatosIniciales` crea los ejercicios sin creador (quedan solo para el ADMIN, como se acordó); el borrado de un ejercicio que otro pedido empieza a usar entre el chequeo y el `DELETE` se traduce a 409 en el service, pero no tiene test.

## 2026-11-27 — T34. Edición y borrado de RM

- **Objetivo:** que el jugador edite y borre sus RM y que cada edición y borrado quede en la auditoría (decisiones 37 y 58).
- **Resultado:** acordado con el usuario antes de codificar: `PUT /api/jugadores/{id}/rm/{rmId}` con `{peso, fecha}` obligatorios (200 con el registro; el ejercicio no cambia) y `DELETE` (204); 400 con las reglas del alta; solo el propio jugador (403 a su entrenador, al ADMIN y a otro jugador); 404 de un RM inexistente o de otro jugador; sin plazo; un RM que subió por un resultado se edita y se borra igual; `EDICION_RM` y `BORRADO_RM` con ejercicio, peso y fecha (decisión 79, aprobada). `RegistroRMService` y `RMController` con editar y borrar; `RegistroRM.editar`; `RegistroRMRepository.findByIdAndJugadorId`; DTO `EditarRMRequest`; `TipoEventoAuditoria` con los dos tipos; `V16__auditoria_edicion_borrado_rm.sql` rehace el `CHECK` `ck_evento_auditoria_tipo`. Tests: `RegistroRMServiceTest` (+7), `RMControllerTest` (+10, incluidos los kilos del plan con el RM editado o borrado y un RM subido por un resultado), `AuditoriaControllerTest` (+1), `AdminAccesoControllerTest` (+1) y `MigracionAuditoriaRMTest` (2, nuevo); `OpenApiTest` pasa a 72 operaciones. `PROJECT_MAP.md`, `CURRENT_STATE.md` y `DECISIONS.md` (79) actualizados. `NEXT_ACTION.md` describe T35.
- **Verificaciones:** `./mvnw clean test` con 553 en verde (532 + 21).
- **Pendientes:** T35. Sigue pendiente revisar el servidor después del push a `main`. Visto de paso: `.claude/settings.json` (una lista `allow` de permisos) y `.claude/skills/encadenar/SKILL.md` tenían cambios ajenos a la tarea que no entraron en el commit.

## 2026-11-27 — T33. Retirar el modelo viejo

- **Objetivo:** Sesión autónoma. Borrar el modelo viejo de días (entidades, tablas, endpoints y tests), sin migrar datos (decisiones 48, 49 y 69).
- **Resultado:** acordado con el usuario por pendiente (todo lo recomendado, decisión 78 aprobada). Borrados: `Entrenamiento`, `EjercicioEntrenamiento`, `BloqueCarga`, `SemanaEntrenamiento`, `ResultadoSerie`, sus 3 repositorios, `EntrenamientoService`, `SemanaEntrenamientoService`, `ResultadoSerieService`, `PlanService`, `EdicionPlanService`, `ResultadoService`, `ProgresoService`, `DiaMapper`, `SemanaMapper`, `ResultadoMapper`, `ProgresoMapper`, `DiaController`, `SemanaController`, `ResultadoController`, `ProgresoController` (13 operaciones), 16 DTO, `entrenamientos.csv`, y `calcularPeso` y `formatearPorcentaje` de `CalculadoraEntrenamiento`. `V15__borrar_modelo_viejo.sql` borra las 10 tablas de V1 y V2 en el orden de las FK. `UsuarioService` ya no crea días: el jugador nace sin plan. Tests: borrados los 10 que solo probaban el modelo viejo (incluido `MigracionFkResultadoSerieTest`); `AuditoriaControllerTest` (alta de RM por un resultado de 1 repetición sobre el plan asignado), `AdminAccesoControllerTest` (lectura y 403 sobre el plan asignado, también comentar) y `EliminarEjercicioConHistorialTest` (quitar un ejercicio del plan deja su resultado en el historial) reescritos; `UsuarioControllerTest` comprueba que el jugador nace sin plan; `UsuarioServiceTest`, `DatosDePrueba`, `ApiTestInfraestructuraTest` y `CalculadoraEntrenamientoTest` sin lo viejo; `MigracionBorrarModeloViejoTest` (2) nuevo; `OpenApiTest` pasa a 70 operaciones. Con el permiso del pendiente: comentario de `EjercicioService`. `PROJECT_MAP.md`, `CURRENT_STATE.md` (4 problemas conocidos pasan a resueltos), `README.md` y `DECISIONS.md` (78) actualizados. `NEXT_ACTION.md` describe T34.
- **Verificaciones:** `./mvnw clean test` con 532 en verde (658 antes; la baja son los tests del modelo viejo). `grep` del criterio acordado sobre `src/` vacío.
- **Pendientes:** T34. Sigue pendiente revisar el servidor después del push a `main`. Visto de paso: el comentario de cabecera de `ProgresoPlanService` todavía dice que `ProgresoService` sigue hasta T33; `AppEntrenamientoApplication` y `CalculadoraEntrenamiento` importan paquetes enteros sin usarlos (`model.*`, `repository.*`, …).

## 2026-11-27 — T32. Comentarios por día

- **Objetivo:** que el jugador escriba un comentario por día de su plan asignado, lo edite con fecha de edición y que su entrenador lo lea (decisión 36).
- **Resultado:** acordado con el usuario antes de codificar: tabla `comentario_dia` con `UNIQUE` del día y `ON DELETE CASCADE` (se borra con el día); texto de 1 a 1000 caracteres; `POST` (201/409), `PUT` (200, guarda `editadoEn`) y `DELETE` (204) bajo `…/planes/{planId}/dias/{diaId}/comentario`; no en un día futuro; sin plazo para editar o borrar; plan inactivo 409; el comentario va en la lectura del plan, sin `GET` propio (decisión 77, aprobada). `V14__comentarios_dia.sql`; `ComentarioDia` y `ComentarioDiaRepository`; `ComentarioDiaService` y `ComentarioDiaController` (nuevos); `PlanAsignadoService`, `PlanAsignadoMapper` y `PlanAsignadoResponse` con el comentario de cada día; DTO `ComentarioDiaRequest` y `ComentarioDiaResponse`. Tests: `ComentarioDiaServiceTest` (12), `ComentarioDiaControllerTest` (11), `MigracionComentariosDiaTest` (4) y un caso más en `PlanAsignadoServiceTest`; `OpenApiTest` pasa a 83 operaciones. Con permiso del usuario, cuatro tests que construyen `PlanAsignadoService` a mano (`MovimientoDiaServiceTest`, `ProgresoPlanServiceTest`, `EdicionPlanAsignadoServiceTest`, `ResultadoPlanServiceTest`) suman un mock del repositorio nuevo. `PROJECT_MAP.md`, `CURRENT_STATE.md` y `DECISIONS.md` (77) actualizados. `NEXT_ACTION.md` describe T33.
- **Verificaciones:** `./mvnw clean test` y `./mvnw test` con 658 en verde (630 + 28). El primer intento falló en dos tests nuevos (días sin id en un unitario y el comentario en la sesión de Hibernate al quitar el día en la misma transacción del test); se corrigieron los tests, no el código.
- **Pendientes:** T33. Sigue pendiente revisar el servidor después del push a `main`. Visto de paso: si un comentario estuviera cargado en la misma transacción en la que el entrenador quita su día, Hibernate fallaría al hacer `flush` (el borrado lo hace la base); hoy ningún flujo lo carga antes.

## 2026-11-27 — T31. Progreso sobre el modelo nuevo

- **Objetivo:** calcular el progreso (cumplimiento, volumen por semana ISO y peso máximo) sobre el plan asignado y sus resultados.
- **Resultado:** acordado con el usuario antes de codificar: `GET …/planes/{planId}/progreso` (también de un plan inactivo) con el cumplimiento de los días hasta hoy, con las `SIN_CARGA`, y por semana ISO el cumplimiento y el volumen sin las `SIN_CARGA`, con la semana según la `fecha` del resultado; `GET …/progreso/ejercicios/{ejercicioId}` con todos los resultados del jugador en el ejercicio (también los que quedaron sin serie) y el peso máximo; los resultados sin serie no cuentan en el plan; los endpoints de progreso viejos siguen hasta T33 (decisión 76, aprobada). `ProgresoPlanService`, `ProgresoPlanMapper` y `ProgresoPlanController` (nuevos); consulta por jugador y ejercicio en `ResultadoSeriePlanRepository`; DTO `ProgresoPlanResponse` y `HistorialEjercicioPlanResponse`. Tests: `ProgresoPlanMapperTest` (7), `ProgresoPlanServiceTest` (4) y `ProgresoPlanControllerTest` (8); `OpenApiTest` pasa a 80 operaciones. `PROJECT_MAP.md`, `CURRENT_STATE.md` (el resumen mixto viejo pasa a desaparecer en T33) y `DECISIONS.md` (76) actualizados. `NEXT_ACTION.md` describe T32.
- **Verificaciones:** `./mvnw test` con 630 en verde (611 + 19).
- **Pendientes:** T32. Sigue pendiente revisar el servidor después del push a `main`. Visto de paso: el comentario de `PlanAsignadoService.delJugador` no nombra a `ProgresoPlanService` entre quienes lo usan.

## 2026-11-27 — T30. Resultados sobre el plan nuevo

- **Objetivo:** que el jugador registre el resultado de cada serie del plan asignado, con las reglas de las decisiones 32 y 68, y que un día con resultados ya no lo mueva.
- **Resultado:** acordado con el usuario antes de codificar: tabla nueva `resultado_serie_plan` con `UNIQUE` y `ON DELETE SET NULL` sobre la serie, y jugador y ejercicio guardados; `POST`, `PUT` y `DELETE …/planes/{planId}/series/{serieId}/resultado` con el resultado y `rmActualizado`; día futuro según la `fechaActual`; 7 días desde la carga (400 después); plan inactivo 409; el RM sube solo con 1 repetición sin parte 2 y nunca baja; la lectura del plan lleva `hecha` y `resultado` (decisión 75, aprobada). `V13__resultados_plan.sql`; `ResultadoSeriePlan` y `ResultadoSeriePlanRepository`; `ResultadoPlanService` y `ResultadoPlanController` (nuevos); `MovimientoDiaService` con el chequeo de resultados; `PlanAsignadoService`, `PlanAsignadoMapper` y `PlanAsignadoResponse` con la serie hecha; DTO `ResultadoPlanRequest` y `ResultadoPlanResponse`. Tests: `ResultadoPlanServiceTest` (17), `ResultadoPlanControllerTest` (14), `MigracionResultadosPlanTest` (4) y un caso más en `MovimientoDiaServiceTest` y `PlanAsignadoMapperTest`; `OpenApiTest` pasa a 78 operaciones. `PROJECT_MAP.md`, `CURRENT_STATE.md` y `DECISIONS.md` (75) actualizados. `NEXT_ACTION.md` describe T31.
- **Verificaciones:** `./mvnw test` con 611 en verde (574 + 37). El primer intento falló un test de API propio (el resultado quedaba en la sesión de Hibernate al quitar la serie en la misma transacción del test); se corrigió el test, no el código.
- **Pendientes:** T31. Sigue pendiente revisar el servidor después del push a `main`. Visto de paso: la tabla "Estructura del repo" de `PROJECT_MAP.md` lista las migraciones solo hasta V10; el comentario de `PlanAsignadoMapper.rmSegunFecha` dice que todavía no hay resultados, y la decisión 29 no dice qué RM usa un día pasado con resultados; el entrenador puede mover un día con resultados, también a una fecha futura (74), y el resultado conserva la fecha original; `ApiExceptionHandler` no traduce `DataIntegrityViolationException` (fuera del caso de T30, daría 500).

## 2026-11-27 — T29. Mover días

- **Objetivo:** que el jugador y su entrenador cambien la `fechaActual` de un día del plan asignado, con las reglas de las decisiones 23 y 24.
- **Resultado:** acordado con el usuario antes de codificar: `POST /api/jugadores/{id}/planes/{planId}/dias/{diaId}/mover` con `{fecha}` y 200 con el plan completo; solo cambia la fecha (no el número); cualquier fecha destino; el entrenador fija el día y el jugador recibe 409 si lo intenta mover; al renumerar una semana, un día movido se corre como en T28; plan inactivo 409 (decisión 74, aprobada). `V12__plan_asignado_dia_movido.sql`; `PlanAsignadoDia.mover` y `movidoPorEntrenador`; `MovimientoDiaService` (nuevo; el jugador pasa por `verificarEscrituraPropia` y el resto por `verificarEscrituraPlan`, sin cambiar `AccesoJugadorService`; "hoy" del `Clock`; chequeo de "sin resultados" listo para T30); DTO `MoverDiaPlanRequest`; endpoint en `PlanAsignadoController`. Tests: `MovimientoDiaServiceTest` (14) y 8 nuevos en `PlanAsignadoControllerTest`; `OpenApiTest` pasa a 75 operaciones. `PROJECT_MAP.md` y `CURRENT_STATE.md` actualizados. `NEXT_ACTION.md` describe T30.
- **Verificaciones:** `./mvnw test` con 574 en verde (552 + 22).
- **Pendientes:** T30. Sigue pendiente revisar el servidor después del push a `main`. Visto de paso: `PlanAsignadoResponse` no expone `movidoPorEntrenador` (el jugador se entera del bloqueo recién con el 409); el comentario de `PlanAsignadoService.delJugador` no menciona que ahora también lo usa `MovimientoDiaService`; los comentarios de clase de `PlanAsignadoController` y `PlanAsignadoControllerTest` describen solo T28.

## 2026-11-27 — T28. Lectura y edición del plan asignado

- **Objetivo:** que el jugador, su entrenador y el ADMIN lean el plan asignado con la fecha de cada día y los kilos de cada serie según el RM de esa fecha, y que el entrenador edite su contenido sin tocar la plantilla.
- **Resultado:** acordado con el usuario antes de codificar: `GET /plan` (activo), `GET /planes` (lista) y `GET /planes/{planId}` bajo `/api/jugadores/{id}`; edición con las operaciones de las plantillas salvo borrar el plan y mover un día (queda para T29); al quitar o mover una semana, los días corren sus fechas; un plan inactivo no se edita (409) (decisión 73, aprobada). Métodos de edición en `PlanAsignado*`; consulta de la lista en `PlanAsignadoRepository`; `PlanAsignadoService` y `EdicionPlanAsignadoService` (nuevos); `PlanAsignadoMapper` con el plan completo, kilos según el tipo de carga (multiplicando primero por el %, para no perder precisión en el redondeo) y RM según la fecha (en memoria, sin consulta nueva en `RegistroRMRepository`); DTO `PlanAsignadoResponse` y `PlanAsignadoListaResponse`; `PlanAsignadoController` con 18 endpoints. Tests: `PlanAsignadoMapperTest`, `PlanAsignadoServiceTest`, `EdicionPlanAsignadoServiceTest` y `PlanAsignadoControllerTest`; `OpenApiTest` pasa a 74 operaciones. `PROJECT_MAP.md` y `CURRENT_STATE.md` actualizados. `NEXT_ACTION.md` describe T29.
- **Verificaciones:** `./mvnw test` con 552 en verde (489 + 63).
- **Pendientes:** T29. Sigue pendiente revisar el servidor después del push a `main`. Visto de paso: los kilos del modelo viejo pierden precisión al multiplicar por la fracción (anotado en problemas conocidos; desaparece en T33).

## 2026-11-27 — T27. Asignar plantilla (`PlanAsignado`)

- **Objetivo:** que el entrenador asigne una plantilla a uno o varios de sus jugadores con una fecha de inicio, con una copia independiente para cada uno.
- **Resultado:** acordado con el usuario antes de codificar: `POST /api/plantillas/{id}/asignaciones` con `{jugadorIds, fechaInicio}` y 201 con un resumen por plan; asignar reemplaza el plan activo anterior (queda inactivo); todo o nada; `fechaInicio` puede ser pasada; cada día ya guarda `fechaOriginal` y `fechaActual` (decisión 72, aprobada). `V11__planes_asignados.sql` (tablas paralelas a V9, `UNIQUE` diferidos como V10, índice único parcial `ux_plan_asignado_activo`, `plantilla_id` con `ON DELETE SET NULL`); entidades `PlanAsignado*` con `PlanAsignado.desde(...)`; `PlanAsignadoRepository`; `AsignacionPlanService` (verifica todos los jugadores antes de escribir y hace `flush` de la baja del plan anterior antes de insertar, porque el índice parcial no se puede diferir); `PlanAsignadoMapper`; DTO `AsignarPlantillaRequest` y `PlanAsignadoResumenResponse`; endpoint en `PlantillaController`. Tests: `AsignacionPlanServiceTest`, `AsignacionPlanControllerTest` y `MigracionPlanesAsignadosTest`; `OpenApiTest` pasa a 56 operaciones. `PROJECT_MAP.md` actualizado. `NEXT_ACTION.md` describe T28.
- **Verificaciones:** `./mvnw test` con 489 en verde (462 + 27).
- **Pendientes:** T28. Sigue pendiente revisar el servidor después del push a `main`. Visto de paso: nada.

## 2026-11-27 — T26. Edición de plantillas

- **Objetivo:** que el entrenador agregue, quite y mueva semanas, días, ejercicios y series de su plantilla, y la borre.
- **Resultado:** acordado con el usuario antes de codificar: rutas por id directo de cada parte bajo `/api/plantillas/{id}`, respuesta con la plantilla completa, sumar modificaciones (renombrar la plantilla y un día, observación de un ejercicio, `PUT` de una serie) y `V10` con los `UNIQUE` de orden `DEFERRABLE INITIALLY DEFERRED` (decisión 71, aprobada). `V10__plantillas_orden_diferido.sql`; métodos de quitar, mover y renumerar en `Plantilla*`; DTO `RenombrarPlantillaRequest`, `RenombrarDiaPlantillaRequest`, `ObservacionEjercicioPlantillaRequest`, `MoverPosicionRequest` y `MoverDiaPlantillaRequest`; `EdicionPlantillaService` (nuevo) reutiliza los helpers de `PlantillaService`, que pasan a ser del paquete; 17 endpoints en `PlantillaController`. Tests: `EdicionPlantillaServiceTest`, `EdicionPlantillaControllerTest` (con `SET CONSTRAINTS ALL IMMEDIATE` para comprobar los diferidos dentro de la transacción del test) y `MigracionPlantillasOrdenDiferidoTest`; `OpenApiTest` pasa a 55 operaciones. `PROJECT_MAP.md` actualizado. `NEXT_ACTION.md` describe T27.
- **Verificaciones:** `./mvnw test` con 462 en verde (414 + 48).
- **Pendientes:** T27. Sigue pendiente revisar el servidor después del push a `main`. Visto de paso: una edición que falla a mitad de camino puede dejar cambios en la entidad en memoria (en la app los revierte el rollback del request; en los tests de API se limpia el contexto); con los `UNIQUE` diferidos, un duplicado por un bug saltaría recién al confirmar, y no se revisó qué código HTTP da `ApiExceptionHandler` en ese caso.

## 2026-11-27 — T25. Plantillas: esquema y lectura

- **Objetivo:** crear las tablas y entidades del modelo nuevo de planes (`Plantilla > Semana > Día > EjercicioDelDía > Serie`) y los endpoints para que el entrenador cree y lea sus plantillas.
- **Resultado:** acordado con el usuario antes de codificar: el ADMIN lista todas las plantillas; las series admiten `repeticionesParte2` opcional; un ejercicio o ejercicio base inexistente en el cuerpo da 404 (como RM); sin límite de series ni de ejercicios. `V9__plantillas.sql` (`plantilla`, `plantilla_semana`, `plantilla_dia`, `plantilla_ejercicio`, `plantilla_serie`, con `CHECK` del tipo de carga y sus campos, de repeticiones o segundos uno solo y de días de 1 a 7); entidades `Plantilla*` y `TipoCarga`; `PlantillaRepository`; DTO `CrearPlantillaRequest`, `PlantillaResponse` y `PlantillaResumenResponse`; `PlantillaMapper`; `PlantillaService`; `PlantillaController` con `POST` y `GET /api/plantillas` y `GET /api/plantillas/{id}`. La serie en % sin base guarda el mismo ejercicio (decisión 27). Tests: `MigracionPlantillasTest`, `PlantillaServiceTest`, `PlantillaControllerTest`; `OpenApiTest` pasa a 38 operaciones. `PROJECT_MAP.md` actualizado. `NEXT_ACTION.md` describe T26.
- **Verificaciones:** `./mvnw test` (con `clean`) con 414 en verde (384 + 30).
- **Pendientes:** T26. Sigue pendiente revisar el servidor después del push a `main`. Visto de paso: el porcentaje del modelo nuevo se guarda en % (75 = 75 %), no como fracción como en el modelo viejo; tenerlo en cuenta en T28. Una primera corrida falló por clases compiladas por el editor en `target/` (anotado en "Verificación pendiente").

## 2026-11-27 — T24. Zona horaria (decisión 5)

- **Objetivo:** que las fechas de "hoy" salgan de una zona configurable (`app.zona-horaria`) y no de la zona del servidor.
- **Resultado:** `app.zona-horaria=${ZONA_HORARIA:America/Argentina/Buenos_Aires}` (el usuario eligió Buenos Aires por defecto); `config/ZonaHorariaConfig` con un bean `Clock` (con una zona inválida la app no arranca); los 10 `LocalDate.now()` de `ProgresoService`, `ResultadoService`, `RegistroRMService`, `EntrenamientoService` y `SemanaEntrenamientoService` pasan a `LocalDate.now(clock)`. Tests: reloj fijo en los unitarios de resultados, RM y progreso; caso nuevo en `RegistroRMServiceTest` (`02:00Z` da el día anterior en Argentina); `config/ZonaHorariaConfigTest` nuevo (zona por defecto, de la propiedad y zona inválida). README ("Despliegue") y `PROJECT_MAP.md` documentan la variable. `NEXT_ACTION.md` describe T25.
- **Verificaciones:** `./mvnw test` con 384 en verde (380 + 4).
- **Pendientes:** T25. Sigue pendiente revisar el servidor después del push a `main`. Visto de paso: los tests de API comparan con `LocalDate.now()` de la máquina y pueden fallar fuera de Argentina entre las 21:00 y las 24:00 (anotado en "Verificación pendiente" de `NEXT_ACTION.md`).

## 2026-11-27 — T23. `UNIQUE` en `usuario.email`

- **Objetivo:** que la base rechace emails repetidos (sin distinguir mayúsculas) y nulos, y que un alta que choca con esa restricción dé 409 y no 500.
- **Resultado:** `V8__email_unico.sql` (`email` `NOT NULL` e índice único `ux_usuario_email` sobre `lower(email)`, sin limpiar datos: decisión 48); `@Column(nullable = false)` en `Usuario.email`; `UsuarioService` guarda las tres altas con `saveAndFlush` y traduce la `DataIntegrityViolationException` al mismo `Conflicto` del email repetido. Tests: `MigracionEmailUnicoTest` (nuevo) y 3 casos en `UsuarioServiceTest`, que pasó de `save` a `saveAndFlush`. `NEXT_ACTION.md` describe T24; antes de empezarla hay que elegir la zona por defecto.
- **Verificaciones:** `./mvnw test` con 380 en verde (375 + 5).
- **Pendientes:** T24. Sigue pendiente revisar el servidor después del push a `main`. Visto de paso: el `catch` de `UsuarioService` trata cualquier violación de integridad del alta como email repetido; hoy solo puede saltar el índice.

## 2026-11-27 — Planificación del paso 5

- **Objetivo:** dividir el paso 5 (endpoints REST por recurso) en tareas numeradas con su riesgo.
- **Resultado:** 18 tareas aprobadas, T23–T40, en `CURRENT_STATE.md` ("Paso 5: tareas"). Van en este orden: base (email único y zona horaria), núcleo de planes (plantillas, `PlanAsignado`, fechas, mover días, resultados, progreso, comentarios y retiro del modelo viejo), RM y ejercicios (edición de RM, ciclo de vida, unificar), administración (desactivar jugadores, baja de entrenador, borrado programado) y cierre. Decisiones del usuario: la web sigue después del paso 5 completo (se mantiene la 67); nueva 68 (el RM automático sube solo con series de 1 repetición, en T30); nueva 69 (el modelo nuevo va en tablas nuevas y T33 borra el viejo sin migrar datos). Los problemas conocidos que ya tienen tarea pasaron a "Asignados al paso 5". `NEXT_ACTION.md` describe T23.
- **Verificaciones:** `./mvnw test` con 375 en verde, los mismos que antes. Solo cambiaron documentos.
- **Pendientes:** T23. Sigue pendiente revisar el servidor después del push a `main` (ver "Verificación pendiente" en `NEXT_ACTION.md`).

## 2026-11-27 — Revisión general, arreglo del login y sin consola

- **Objetivo:** revisar toda la app (docs, código, tests e historial) para ver si el proyecto va bien encaminado.
- **Resultado:**
  - Revisión: proceso, tests y seguridad en buen estado; el núcleo de la v1 (modelo nuevo de planes) todavía no existe y llega en el paso 5. Riesgos nuevos anotados en "Problemas conocidos" de `CURRENT_STATE.md`: `usuario.email` sin `UNIQUE`, zona horaria de la decisión 5 sin aplicar y el RM que sube con cualquier serie.
  - `d3bc6f0`: el login normaliza el email (trim y minúsculas) antes de autenticar y de contar el fallo; antes, un email con mayúscula daba 401 con la contraseña correcta. Tests nuevos en `AuthControllerTest` y `BloqueoControllerTest`.
  - Decisión 67, aprobada por el usuario: se descarta el cliente de consola (paso 7); la web es el único cliente de la v1 y va después del paso 5. Tacha el punto 4, la línea de la sección 2 y la última oración del 44. Hoja de ruta y `PROJECT_MAP.md` actualizados.
- **Verificaciones:** `./mvnw test` con 375 en verde (373 anteriores + 2).
- **Pendientes:** `origin/main` ya está en `f4cbf73` (push de las 00:32), aunque el registro de T22 decía que el push seguía pendiente: revisar el servidor. Siguiente: planificar el paso 5, con los insumos de esta revisión en `NEXT_ACTION.md`.

## 2026-11-27 — T22. Despliegue y merge a `main`

- **Objetivo:** documentar lo que necesita el servidor para arrancar la versión nueva, confirmar que no queda ningún bloqueante y mergear `desarrollo` a `main` (decisión 42). Cierra el paso 4.
- **Resultado:**
  - README: sección "Despliegue" con `deploy.yml` y `actualizar.sh`, Java 21, PostgreSQL vacío (V1–V7 con Flyway, `ddl-auto=validate`, sin migrar los datos de SQLite: decisiones 2 y 48) y una tabla con `JWT_SECRET`, `DB_*`, `ADMIN_*` y `SPRINGDOC_API_DOCS_ENABLED`/`SPRINGDOC_SWAGGER_UI_ENABLED`, con lo que pasa si falta cada una.
  - `CURRENT_STATE.md`: ningún bloqueante en el código; la configuración del servidor queda como condición antes del push. T22 y el paso 4 marcados como hechos; paso 5 siguiente, por planificar.
  - Elegido por el usuario al empezar: merge fast-forward; el push lo hace Claude con confirmación; no se sabe si `actualizar.sh` ya define las variables, así que se revisa en el servidor antes del push.
  - `desarrollo` mergeada a `main` por fast-forward en local, con la aprobación del usuario. Sin push todavía.
- **Verificaciones:** `./mvnw test` con 373 en verde (Testcontainers aplica V1–V7 sobre un PostgreSQL vacío con `validate`, como en producción). Con `SPRINGDOC_API_DOCS_ENABLED=false` y `SPRINGDOC_SWAGGER_UI_ENABLED=false`, `OpenApiTest` falla con 404: las variables apagan Swagger.
- **Pendientes:** el push a `main`, después de revisar `actualizar.sh` y el PostgreSQL del servidor (en "Verificación pendiente" de `NEXT_ACTION.md`). Visto de paso: `main` desplegaba SQLite + Thymeleaf, así que el primer despliegue de la versión nueva arranca sin datos y sin interfaz. `origin/desarrollo` estaba 6 commits atrás de la local (hasta T15). Siguiente: planificar el paso 5.

## 2026-11-27 — T21. Auditoría

- **Objetivo:** tabla de auditoría y registro de los eventos de las funciones que ya existen (decisión 58), con lectura solo del ADMIN (decisión 17).
- **Resultado:**
  - `V7__auditoria.sql` (`evento_auditoria`: `tipo` con `CHECK`, `actor_id` FK nullable, `afectado_id` FK, `fecha`, `detalle`; índice por `fecha`), `EventoAuditoria`, `TipoEventoAuditoria` y `EventoAuditoriaRepository`.
  - `service/AuditoriaService` (`registrar` y `listar`, solo ADMIN), `AuditoriaMapper`, `EventoAuditoriaResponse` y `api/AuditoriaController` (`GET /api/auditoria`, 200, 401, 403).
  - Eventos: `BloqueoService` (`LOGIN_FALLIDO` sin actor, `BLOQUEO_AUTOMATICO` al 5.º, `BLOQUEO_MANUAL`, `DESBLOQUEO`), `PasswordService` (`RESET_PASSWORD`), `RegistroRMService` y `ResultadoService` (`ALTA_RM` con ejercicio y peso; en el resultado, solo si el RM sube). `LoginService` no cambió.
  - Elegido por el usuario al empezar: actor y afectado como FK a `usuario`, el email inexistente no se audita, lista completa sin paginación. En el plan: tipo con `CHECK` + enum, el evento en la transacción de la acción.
  - README (auditoría) y `PROJECT_MAP.md` actualizados.
- **Verificaciones:** `./mvnw test` con 373 en verde (359 + 4 de `AuditoriaServiceTest` + 9 de `AuditoriaControllerTest` + 1 en `RegistroRMServiceTest`; `OpenApiTest` con 35 operaciones). Flyway aplicó V7 y `ddl-auto=validate` aceptó el mapeo. No se probó a mano con la app levantada.
- **Decisiones:** 66 (auditoría), aprobada por el usuario.
- **Pendientes:** ninguno de T21. Visto de paso: un login con contraseña incorrecta sobre un usuario ya bloqueado no se audita (falla con `LockedException` antes de comparar la contraseña, igual que no cuenta para el bloqueo). Con FK a `usuario`, el borrado de cuentas del paso 5 tendrá que resolver las referencias de la auditoría al anonimizarla. Siguiente: T22.

## 2026-11-27 — T20. Bloqueos

- **Objetivo:** bloqueo automático por logins fallidos y bloqueo manual del ADMIN (decisión 9); un usuario bloqueado no loguea ni renueva tokens (sección 3).
- **Resultado:**
  - `V6__bloqueos.sql` (`usuario.intentos_fallidos`, `bloqueado_hasta`, `bloqueo_manual`) y `Usuario.estaBloqueado(ahora)`.
  - `UsuarioPrincipal` recibe `bloqueado` (`accountNonLocked`) y `UsuarioDetailsService` lo calcula: el login de un bloqueado falla con `LockedException` sin comparar la contraseña, con el mismo 401. `RefreshTokenService.rotar` da 401 a un bloqueado.
  - `service/BloqueoService`: `registrarFallo` (solo contraseña incorrecta de un usuario existente; al 5.º fallo bloquea 15 min y el contador vuelve a 0), `registrarExito`, `bloquear` (revoca los refresh tokens; 400 sobre sí mismo) y `desbloquear` (levanta el manual y el automático). `LoginService` los llama. `POST /api/usuarios/{id}/bloquear` y `/desbloquear` en `UsuarioController` (solo ADMIN, 204, 403, 404).
  - Elegido por el usuario al empezar: desbloquear levanta ambos bloqueos y reinicia el contador; el ADMIN no puede bloquearse a sí mismo; el access token vigente sigue hasta vencer; tres columnas en V6.
  - Fuera de la lista, aprobado en el plan: la descripción del 401 de login y refresh en `AuthController`. README (bloqueos) y `PROJECT_MAP.md` actualizados.
- **Verificaciones:** `./mvnw test` con 359 en verde (335 + 12 de `BloqueoServiceTest` + 12 de `BloqueoControllerTest`; `OpenApiTest` con 34 operaciones). Flyway aplicó V6 y `ddl-auto=validate` aceptó el mapeo. El vencimiento se probó poniendo `bloqueadoHasta` en el pasado. No se probó a mano con la app levantada.
- **Decisiones:** 65 (rutas y reglas del bloqueo), aprobada por el usuario.
- **Pendientes:** ninguno de T20. Visto de paso: `registrarFallo` lee y escribe el contador sin bloqueo de fila (logins fallidos concurrentes pueden perder algún incremento); el login busca el email tal cual llega (sin minúsculas), así que otras mayúsculas fallan como email inexistente y no cuentan; un login correcto hace dos consultas extra por id (flag de contraseña y reinicio del contador). Siguiente: T21.

## 2026-11-27 — T19. Contraseñas

- **Objetivo:** cambio de contraseña propio, hacer cumplir `debeCambiarPassword` (decisión 15) y reset de contraseña del ADMIN (decisión 56, sección 5).
- **Resultado:**
  - `debeCambiarPassword` va como claim del access token: `LoginService` lo emite en el login y en el refresh (`RefreshTokenService.Rotacion` lleva el flag), `JwtAUsuarioPrincipal` lo convierte en la authority `PASSWORD_PENDIENTE` y `SecurityConfig` da 403 a todo `/api/**` con ella salvo `POST /api/yo/password`; el logout ya era público.
  - `service/PasswordService` (`cambiar` y `resetear`), `dto/CambiarPasswordRequest` y `dto/ResetPasswordRequest`. `POST /api/yo/password` en `YoController`: actual más nueva ≥ 10, revoca todos los refresh tokens y devuelve 200 con un par nuevo sin el claim (`LoginService.nuevaSesion`); 400 si la actual no coincide o la nueva es corta. `POST /api/usuarios/{id}/reset-password` en `UsuarioController`: solo ADMIN, temporal elegida por el ADMIN (≥ 10), `debeCambiarPassword=true`, revoca los refresh tokens (`RefreshTokenService.revocarTodos`); 204, 400, 403 y 404.
  - Elegido por el usuario al empezar: claim en el token, el cambio devuelve un par nuevo y revoca los demás refresh tokens, la temporal del reset la elige el ADMIN.
  - Fuera de la lista, aprobado en el plan: `config/OpenApiConfig` documenta el 403 por `debeCambiarPassword` en la descripción de la API. `UsuarioService.validarPassword` pasó a package-private para reusarlo.
  - `UsuarioControllerTest`: el entrenador creado ahora recibe 403 al generar un código hasta cambiar la contraseña. README (cambio, primer login, reset) y `PROJECT_MAP.md` actualizados.
- **Verificaciones:** `./mvnw test` con 335 en verde (317 + 8 de `PasswordServiceTest` + 9 de `PasswordControllerTest` + 1 de `OpenApiTest`, que pasa a 32 operaciones). No se probó a mano con la app levantada.
- **Decisiones:** 64 (claim de `debeCambiarPassword`, rutas y respuestas del cambio y del reset), aprobada por el usuario.
- **Pendientes:** ninguno de T19. Visto de paso: el 403 por `debeCambiarPassword` usa el `detail` genérico de `RespuestaProblemaJson` y no dice que falta cambiar la contraseña; el ADMIN puede resetear su propia contraseña o la de otro ADMIN; el login hace un `findById` extra para leer el flag porque `UsuarioPrincipal` no lo trae. Siguiente: T20.

## 2026-11-26 — T18. ADMIN: lectura y alta de entrenadores

- **Objetivo:** que el ADMIN lea los datos de cualquier jugador sin verificar propiedad y sin escribir (decisión 13), y que dé de alta entrenadores con contraseña temporal (decisión 56, sección 5).
- **Resultado:**
  - `AccesoJugadorService.verificarLectura` deja pasar al ADMIN después de cargar al jugador (el 404 se mantiene); las verificaciones de escritura no cambian y le dan 403.
  - `UsuarioService.crearEntrenador`, `dto/CrearEntrenadorRequest` y `POST /api/entrenadores` en `UsuarioController`: ENTRENADOR activo con nombre, apellido, email y contraseña temporal (≥ 10) con `debeCambiarPassword=true`; 201 con `UsuarioResponse`, 400, 409 y 403 de otro rol. Documentado en Swagger.
  - Elegido por el usuario al empezar: ruta `POST /api/entrenadores` con el `UsuarioResponse` actual; la contraseña temporal la elige el ADMIN en el request; sin listados nuevos para el ADMIN.
  - README (alta de entrenadores y lectura del ADMIN) y `PROJECT_MAP.md` actualizados.
- **Verificaciones:** `./mvnw test` con 317 en verde (294 + 6 de `AccesoJugadorServiceTest` + 6 de `UsuarioServiceTest` + 6 de `UsuarioControllerTest` + 5 de `AdminAccesoControllerTest`). El entrenador creado hace login y genera un código en un test de API. No se probó a mano con la app levantada.
- **Decisiones:** 63 (ruta y respuesta del alta de entrenadores, contraseña temporal elegida por el ADMIN, sin listados nuevos), aprobada por el usuario.
- **Pendientes:** ninguno de T18. Visto de paso: las descripciones de Swagger de los endpoints de lectura siguen diciendo "el propio jugador o su entrenador" (no mencionan al ADMIN); `DatosDePrueba` crea emails sin punto en el dominio (`…@test`), que la validación de email rechaza. Siguiente: T19.

## 2026-11-26 — T17. Códigos de invitación y registro

- **Objetivo:** cerrar el registro libre: código de invitación de un entrenador, siempre JUGADOR, apellido y contraseña ≥ 10 (decisiones 7 y 16).
- **Resultado:**
  - `V5__codigo_invitacion.sql` (`usuario.apellido` y tabla `codigo_invitacion` con `codigo` `UNIQUE`, entrenador, vencimiento, uso y revocación), `model/CodigoInvitacion` y `repository/CodigoInvitacionRepository` (`marcarUsadoSiVigente` como `UPDATE` condicional).
  - `service/CodigoInvitacionService` y `api/CodigoInvitacionController`: `POST /api/codigos-invitacion` (201), `GET` (los propios, del más nuevo al más viejo) y `POST …/{id}/revocar` (200; ajeno o inexistente 404, usado 409; revocado o vencido queda igual). Solo ENTRENADOR (403 al resto). `CodigoInvitacionMapper` calcula el estado (fuera de la lista, aprobado en el plan).
  - `UsuarioService.registrar`: nombre, apellido, email, contraseña y código; crea un JUGADOR del entrenador del código con sus 5 días y marca el código en la misma transacción. `RegistroRequest` sin `rol` (uno enviado se ignora); `UsuarioResponse` con `apellido`.
  - Elegido por el usuario al empezar: mínimo 10 también en `POST /api/jugadores`; código de 10 caracteres en claro sin ambiguos; revocar con `POST …/revocar`; código inválido = 400 con un solo mensaje.
  - README (registro con código) y `PROJECT_MAP.md` actualizados; `CURRENT_STATE.md` sin bloqueantes del registro.
- **Verificaciones:** `./mvnw test` con 294 en verde (274 + 14 de `CodigoInvitacionServiceTest` + 7 de `CodigoInvitacionControllerTest` − 3 de `UsuarioServiceTest` + 2 de `UsuarioControllerTest`). Flyway aplicó V5 en Testcontainers y `ddl-auto=validate` aceptó el mapeo. No se probó a mano con la app levantada.
- **Decisiones:** 62 (formato y rutas de los códigos, 400 único en el registro, mínimo 10 también en el alta de jugador; reemplaza a la 59), aprobada por el usuario.
- **Pendientes:** ninguno de T17. Visto de paso: `Usuario.java` y `UsuarioRepository.java` importan con comodín paquetes sin uso; `POST /api/jugadores` no pide apellido (queda en null); `POST /api/registro` no limita intentos (T20 bloquea solo el login). Siguiente: T18.

## 2026-11-26 — T16. Refresh token y logout

- **Objetivo:** sumar el refresh token guardado en la base, con rotación y revocación (sección 3, decisión 8), sobre el login de T15.
- **Resultado:**
  - `V4__refresh_token.sql` (tabla `refresh_token`: usuario, `token_hash` `UNIQUE`, `creado_en`, `vence_en`, `revocado_en`; índice por `usuario_id`), `model/RefreshToken` y `repository/RefreshTokenRepository` (`revocarSiActivo` y `revocarTodosDelUsuario` como `UPDATE`).
  - `service/RefreshTokenService`: emite un token opaco de 32 bytes (Base64URL) de 7 días y guarda solo su SHA-256; rota con un `UPDATE` condicional; un token revocado, o uno que otro pedido rotó primero, revoca todos los del usuario. Devuelve `Optional` en vez de lanzar, para que esa revocación no se deshaga con un rollback.
  - `LoginService` suma `renovar` y `logout`; `LoginResponse` suma `refreshToken`; `RefreshTokenRequest` nuevo. `AuthController`: `POST /api/auth/refresh` (200 o 401 `ProblemDetail`) y `POST /api/auth/logout` (siempre 204), públicos en `SecurityConfig` y en Swagger.
  - Elegido por el usuario al empezar: logout público solo con el refresh token, 204 siempre, y cualquier token revocado presentado en `/refresh` cuenta como reutilización.
  - README (renovar y cerrar sesión con `curl`) y `PROJECT_MAP.md` actualizados.
- **Verificaciones:** `./mvnw test` con 274 en verde (261 + 10 de `AuthControllerTest` + 3 de `RefreshTokenServiceTest`). Flyway aplicó V4 en Testcontainers y `ddl-auto=validate` aceptó el mapeo. Refresh y logout no se probaron a mano con la app levantada.
- **Decisiones:** 61 (logout público con 204 siempre y reutilización de cualquier token revocado), aprobada por el usuario.
- **Pendientes:** ninguno de T16. Visto de paso: un header `Authorization` con un access token vencido hace que `/login`, `/refresh` y `/logout` den 401 aunque sean públicos (lo hace el filtro Bearer de Spring); los refresh tokens vencidos o revocados se acumulan sin limpieza; `RefreshTokenRepository.findByUsuarioId` solo lo usan los tests. Siguiente: T17.

## 2026-11-26 — T15. Login con JWT de acceso

- **Objetivo:** reemplazar HTTP Basic por un access token JWT de 15 minutos (decisiones 1 y 57, sección 3).
- **Resultado (`d002c52`):**
  - `spring-boot-starter-oauth2-resource-server`. `SecurityConfig` con `JwtEncoder`/`JwtDecoder` HS256 desde `JWT_SECRET` (`app.jwt.secret`; sin él, o con menos de 32 bytes, la app no arranca), un `AuthenticationManager` sobre `UsuarioDetailsService` para el login y `oauth2ResourceServer().jwt()` en lugar de `httpBasic`.
  - `POST /api/auth/login` (`AuthController`, `LoginService`, `LoginRequest`, `LoginResponse`) devuelve `{accessToken, tipo: "Bearer", expiraEn: 900}`, con `expiraEn` en segundos (elegido por el usuario). El token lleva `sub` = id y `rol`. Contraseña incorrecta, email inexistente o usuario inactivo dan el mismo 401 ("Email o contraseña incorrectos").
  - `security/JwtAUsuarioPrincipal` arma el `UsuarioPrincipal` desde el token sin ir a la base (`UsuarioPrincipal.desdeToken`); los controllers no cambiaron.
  - Swagger pasa al esquema `bearer` (JWT) y el login figura como público.
  - Tests: `ApiTest.conCredenciales` emite un token real (Bearer) y suma `conToken`. `AuthControllerTest` nuevo (9 tests). `YoControllerTest` pierde los casos de Basic y `OpenApiTest` pasa a `bearer` con 24 operaciones. Fuera de la lista, aprobado: `src/test/resources/config/application.properties` con el secreto de los tests, que se carga además del principal.
  - README (`JWT_SECRET`, cómo pedir el token y "Authorize") y `PROJECT_MAP.md` actualizados.
- **Verificaciones:** `./mvnw test` con 261 en verde (254 + 9 de `AuthControllerTest` − 2 de `YoControllerTest`). `./mvnw spring-boot:run` sin `JWT_SECRET` no arranca ("JWT_SECRET falta o es demasiado corto…"). "Authorize" de Swagger no se probó a mano en el navegador.
- **Decisiones:** 60 (respuesta del login y principal desde el token), aprobada por el usuario.
- **Pendientes:** ninguno de T15. Visto de paso: `ApiTest.como(...)` sin uso; la descripción del 401 de `YoController` todavía menciona "usuario inactivo"; el ejemplo de `DB_PORT=5434` del README arranca sin `JWT_SECRET`. Siguiente: T16.

## 2026-11-26 — T14. Rol ADMIN y primer ADMIN

- **Objetivo:** sacar las contraseñas fijas y crear el primer ADMIN desde variables de entorno (decisión 6), con la migración V3 para el rol.
- **Resultado:**
  - `V3__rol_admin.sql`: el `CHECK` `ck_usuario_rol` admite `ADMIN` y se agrega `debe_cambiar_password` (`NOT NULL DEFAULT false`). `Rol.ADMIN` y `Usuario.debeCambiarPassword`.
  - `DatosUsuariosIniciales` pasó a `init/PrimerAdmin` (`git mv`). Crea el ADMIN desde `ADMIN_EMAIL` y `ADMIN_PASSWORD` (propiedades `app.admin.*`), activo, con BCrypt y `debeCambiarPassword=true`. Si ya hay un ADMIN no toca nada; sin las variables no lo crea y deja un aviso en el log; si el email ya existe, tampoco lo crea. Se quitó la asociación de datos huérfanos (decisión 2).
  - Fuera de la lista, aprobado en la sesión: `UsuarioRepository.existsByRol`, y `UsuarioService.parsearRol` rechaza `ADMIN` con 400 para que nadie se registre como ADMIN (lo cubre `registroConRolInvalidoDa400`).
  - `DatosInicialesTest` reescrito (sin usuarios fijos ni ADMIN) y `PrimerAdminTest` nuevo (crea uno solo con la contraseña cifrada, no duplica, sin variables no crea nada). README ("Usuarios iniciales" y variables) y `PROJECT_MAP.md` actualizados.
- **Verificaciones:** `./mvnw test` con 254 en verde (251 + 3 de `PrimerAdminTest`). `grep` de `entrenador123` y `jugador123` en `src/` sin resultados. Flyway aplicó V3 en Testcontainers y `ddl-auto=validate` aceptó el mapeo.
- **Pendientes:** ninguno de T14. Visto de paso: `PASSWORD_MINIMA` del registro sigue en 8 (la decisión 7 pide 10, lo resuelve T17); `PrimerAdmin` no exige un largo mínimo para `ADMIN_PASSWORD`. Siguiente: T15.

## 2026-11-26 — Planificar el paso 4 (seguridad)

- **Objetivo:** dividir el paso 4 en tareas con riesgo y dejar lista la primera.
- **Resultado:** `CURRENT_STATE.md` tiene "Paso 4: tareas" con T14 a T22 y la lista de lo que pasa al paso 5; cada bloqueante cita la tarea que lo resuelve. Decisiones nuevas, aprobadas por el usuario: 56 (del rol ADMIN entra solo lo de seguridad), 57 (JWT con `spring-boot-starter-oauth2-resource-server`, HS256, `JWT_SECRET`) y 58 (auditoría de los eventos que ya existen). El paso 4 termina con una tarea de despliegue y merge a `main` (T22). `NEXT_ACTION.md` describe T14. Sin cambios de código.
- **Verificaciones:** `./mvnw test`: 251 en verde.
- **Pendientes:** ninguno.

## 2026-11-26 — T13. Eliminar Thymeleaf

- **Objetivo:** dejar la app solo como API: borrar la interfaz Thymeleaf y pasar la seguridad a una cadena `STATELESS` con HTTP Basic (decisión 38).
- **Resultado:** borrados `controller/*`, `templates/`, `WebModelAdvice`, `Jugador`, `spring-boot-starter-thymeleaf` y `HistorialEjercicioSeguridadTest`. Se quitaron los métodos que solo usaba la web de `EntrenamientoService` y `ResultadoSerieService`, comprobados con grep. Se quitó el `import ...controller.*` sin uso de 18 archivos fuera de la lista (aprobado en la sesión). `SecurityConfig`: sin CSRF, `formLogin` ni logout, 401/403 en JSON. `ApiTestInfraestructuraTest` pasa a `GET /api/jugadores`; nuevo `config/SeguridadRutasTest`. `README.md` y `PROJECT_MAP.md` describen la API. Paso 3 terminado.
- **Verificaciones:** `./mvnw clean test` con 251 en verde (257 − 10 de `HistorialEjercicioSeguridadTest` + 4 de `SeguridadRutasTest`), incluido `ArquitecturaTest`. Fuera de `/api/**` y Swagger: 401 sin `Location` sin credenciales y 404 con credenciales; Swagger UI responde 200. La app no se levantó a mano; el arranque lo cubren los tests de contexto.
- **Pendientes:** definir las tareas del paso 4. Visto de paso:
  - Quedaron sin uso `UsuarioRepository.findByIdAndRolAndEntrenadorId` y `findByRolAndEntrenadorIdOrderByNombreAsc`, y `RegistroRMRepository.findByJugadorIdOrderByFechaAscIdAsc` y `findByJugadorIdOrderByFechaDescIdDesc`.
  - El campo `ResultadoSerieService.registroRMRepository` no se usa (sigue en el constructor que usa `ProgresoServiceTest`).
  - `SemanaEntrenamientoService` tiene `obtenerSemanas`, `obtenerSemanaActiva` y `cerrarSemana` sin uso.
  - `ApiTest.como()` quedó sin uso y su comentario sigue hablando de la web.
  - El constructor de `EntrenamientoService` crea 5 días sin jugador (`crearEntrenamientos()`).
  - Hay imports con comodín sin uso en muchos archivos.

## 2026-11-26 — T12. Revisión de cobertura

- **Objetivo:** confirmar que cada ruta web tiene su endpoint en `/api/**` y que Swagger documenta cada endpoint con descripción, códigos reales y los ejemplos necesarios.
- **Resultado:** todas las rutas web que hacen algo ya tenían endpoint; las 7 que no lo necesitan (login, pantallas de formulario y la selección de jugador en sesión) quedan en `PROJECT_MAP.md` como "sin equivalente" con su motivo. Anotaciones de springdoc en los 8 controllers de `api/` (sin cambios de lógica), `OpenApiConfig.erroresComoProblemDetail` para los 4xx, ejemplos en configuración, resultado y mover, y el registro sin requisito de seguridad en el documento. No hizo falta tocar `application.properties`: springdoc no copiaba los códigos del `ApiExceptionHandler` a todos los endpoints.
- **Verificaciones:** `./mvnw test` con 257 en verde (255 anteriores + 2 en `OpenApiTest`: cada operación de `/api/**` con resumen, código de éxito, 401 salvo el registro, errores como `ProblemDetail` y GET sin 400 ni 409; el DELETE con 204). Revisión manual del `/v3/api-docs` generado: 23 operaciones.
- **Pendientes:** ninguno de T12. Visto de paso: las respuestas de éxito salen con tipo de contenido `*/*` (lo que pone springdoc por defecto); los 400 genéricos (JSON mal formado, id no numérico) no se documentan endpoint por endpoint; `support/ApiTestInfraestructuraTest` usa `GET /jugadores` (web) y hay que ajustarlo en T13. Siguiente: T13.

## 2026-11-26 — T11. Progreso

- **Objetivo:** leer el progreso del jugador por la API (resumen del día, historial, estadísticas e historial por ejercicio) con acceso de "Lectura", y pasar a tests de API los escenarios de `HistorialEjercicioSeguridadTest`.
- **Resultado:** `service/ProgresoService`, `api/ProgresoController` con los 4 endpoints, `service/mapper/ProgresoMapper` (archivo fuera de la lista, aprobado; admite el ejercicio del día en NULL) y 4 records en `dto/`. Reusa `ResultadoSerieService` y `EntrenamientoService` sin modificarlos; se conserva el criterio mixto del resumen. Día, jugador o ejercicio inexistente dan 404. Formas de respuesta aprobadas en la sesión (decisión 55): el historial por ejercicio no repite los RM y las estadísticas no traen la lista de resultados. Solo archivos nuevos; la web no se tocó.
- **Verificaciones:** `./mvnw test` con 255 en verde (230 anteriores + 12 en `ProgresoServiceTest` + 13 en `ProgresoControllerTest`), incluido `ArquitecturaTest`. El test del ejercicio quitado vacía la caché de Hibernate entre requests porque todo el test corre en una transacción.
- **Pendientes:** ninguno de T11. Visto de paso: el historial se ordena solo por fecha, sin desempate (los resultados del mismo día salen en orden no garantizado); `GET …/dias` crea los 5 días si el jugador no tiene ninguno, pero el resumen da 404 en ese caso. Siguiente: T12.

## 2026-11-26 — T10. FK de `resultado_serie`

- **Objetivo:** que la base controle la referencia de `resultado_serie` al ejercicio del día: sin huérfanos y sin perder resultados al quitar un ejercicio.
- **Resultado:** `V2__fk_resultado_serie_ejercicio_entrenamiento.sql`: pone en NULL las referencias huérfanas, crea la FK `fk_resultado_serie_ejercicio_entrenamiento` con `ON DELETE SET NULL` y el índice `ix_resultado_serie_ejercicio_entrenamiento`. `EliminarEjercicioConHistorialTest` comprueba la referencia en NULL y las repeticiones, y suma un test de que un id inexistente se rechaza (insert directo, porque el servicio lo rechaza antes). `MigracionFkResultadoSerieTest` (nuevo, aprobado en la sesión) aplica V1 en un esquema aparte, carga un huérfano y aplica V2. Entidades sin cambios. El rol ADMIN ya figuraba como V3 en los documentos.
- **Verificaciones:** `./mvnw test` con 230 en verde (228 anteriores + 2 nuevos). Flyway aplica V2 sobre la base vacía de los tests y sobre una con huérfanos; Hibernate valida el esquema.
- **Pendientes:** ninguno de T10. Al cerrar, el código y los documentos de T9 seguían sin commitear (el último commit era T8). Siguiente: T11.

## 2026-11-26 — T9. Resultados y RM

- **Objetivo:** registrar resultados de series y cargar o leer RM por la API, con acceso "Escritura propia" y "Lectura" y errores en vez de ignorar.
- **Resultado:** `service/ResultadoService` y `api/ResultadoController` (`POST /api/jugadores/{id}/dias/{dia}/resultados`, 201 con el resultado y `rmActualizado`); `service/RegistroRMService` y `api/RMController` (`GET` y `POST /api/jugadores/{id}/rm`); `ResultadoMapper` y `RegistroRMMapper`, y 5 DTOs. Serie repetida en la semana 409, negativos 400, bloque o serie inexistentes 400, RM con peso ≤ 0 o fecha futura 400, entrenador o jugador ajeno 403. El RM sube si el peso supera el vigente, como en la web. Forma de los endpoints aprobada en la sesión (decisión 54). Solo archivos nuevos; la web, `EntrenamientoService` y `ResultadoSerieService` no se tocaron.
- **Verificaciones:** `./mvnw test` con 228 en verde (178 anteriores + 15 en `ResultadoServiceTest`, 12 en `RegistroRMServiceTest`, 11 en `ResultadoControllerTest` y 12 en `RMControllerTest`), incluido `ArquitecturaTest`.
- **Pendientes:** ninguno de T9. Visto de paso: la regla del RM vigente está en tres lugares (`DiaMapper.VIGENCIA` privada, `RegistroRMMapper.VIGENCIA` y `EntrenamientoService.obtenerRM`); el modelo usa `segundos` y la decisión 31 habla de `duracionSegundos`; "hoy" sale de `LocalDate.now()` sin la zona configurable de la decisión 5. Siguiente: T10.

## 2026-11-26 — T8. Configuración de ejercicio

- **Objetivo:** configurar los bloques y series de un ejercicio del día por la API, en JSON estructurado y con 400 en vez de convertir valores inválidos en 0.
- **Resultado:** `dto/ConfiguracionEjercicioRequest` (Bean Validation), `EdicionPlanService.configurarEjercicio` y `PUT /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}/configuracion` en `api/DiaController`, con 200 y el `DiaDetalleResponse` (decisión 52). Valida todo antes de modificar. Reglas aprobadas en la sesión (decisión 53): campos de serie por modo y 400 por un campo de otro modo, serie en 0 dentro de un bloque con datos 400, % de 0 a 115 (`null` = 0), bloques numerados seguido. La web y `EntrenamientoService` no se tocaron.
- **Verificaciones:** `./mvnw test` con 178 en verde (159 anteriores + 13 en `EdicionPlanServiceTest` + 6 en `ConfiguracionEjercicioControllerTest`), incluido `ArquitecturaTest`.
- **Pendientes:** ninguno de T8. Visto de paso: `BloqueCarga` importa con comodín los paquetes `controller`, `service`, `repository`, `config` e `init`; `EjercicioEntrenamiento.agregarBloque` y los `BloqueCarga.agregar*` descartan en silencio lo que pasa de 5 (la API ya lo rechaza antes). Siguiente: T9.

## 2026-11-26 — T7. Edición del plan

- **Objetivo:** editar el plan del jugador por la API (renombrar día, agregar, quitar y mover ejercicios, nueva semana) con acceso de su entrenador y errores en vez de ignorar.
- **Resultado:** `service/EdicionPlanService`, 4 endpoints nuevos en `api/DiaController` y `api/SemanaController` con `POST /api/jugadores/{id}/semanas`. Requests con Bean Validation (`RenombrarDiaRequest`, `AgregarEjercicioRequest`, `MoverEjercicioRequest`), `SemanaResponse` y `service/mapper/SemanaMapper` (archivo fuera de la lista, aprobado). Día, ejercicio del catálogo o ejercicio del día inexistente o de otro jugador da 404; nombre en blanco 400, guardado con trim; mover en los bordes da 200 sin cambios. Editar no crea días. Formatos de respuesta aprobados en la sesión (decisión 52).
- **Verificaciones:** `./mvnw test` con 159 en verde (131 anteriores + 13 en `EdicionPlanServiceTest` + 15 en `EdicionPlanControllerTest`), incluido `ArquitecturaTest`.
- **Pendientes:** ninguno de T7. Visto de paso: el constructor de `EntrenamientoService` crea 5 días sin jugador si la tabla está vacía (ya anotado en T6); `SemanaEntrenamientoService.iniciarNuevaSemana` usa `LocalDate.now()` sin la zona configurable de la decisión 5. Siguiente: T8.

## 2026-11-26 — T6. Lectura del plan

- **Objetivo:** leer los días del plan por la API, con los kilos del RM vigente y las series completadas, sin escribir en el GET.
- **Resultado:** `service/PlanService` (`listarDias`, `obtenerDia`), `service/mapper/DiaMapper` y `api/DiaController` con `GET /api/jugadores/{id}/dias` y `GET /api/jugadores/{id}/dias/{dia}`. Agrega 5 responses en `dto/`. RM vigente por id de ejercicio: fecha más reciente y desempate por id (decisión 28), calculado en Java, con el redondeo de la decisión 30. `completada` se calcula para el jugador de la URL en su semana activa, que no se crea al leer. Los 5 días se crean de forma idempotente solo si el jugador no tiene ninguno. Aprobado en la sesión: `kilos` es `null` en una serie por tiempo y en un bloque sin porcentaje (`dia.html` mostraba 0 kg), y el response no trae un campo `rm`.
- **Verificaciones:** `./mvnw test` con 131 en verde (116 anteriores + 8 en `DiaMapperTest` + 7 en `DiaControllerTest`), incluido `ArquitecturaTest`.
- **Pendientes:** ninguno de T6. Visto de paso: la decisión 29 (RM según la fecha del día) no se puede aplicar hasta que los días tengan fecha; el constructor de `EntrenamientoService` crea 5 días sin jugador si la tabla está vacía; `serieCompletadaHoy` mira la semana activa, no el día de hoy; el registro como JUGADOR sigue sin crear días (lo cubre la creación idempotente del GET). Siguiente: T7.

## 2026-11-26 — T5. Catálogo de ejercicios

- **Objetivo:** listar, obtener y crear ejercicios por la API, con la validación en el service.
- **Resultado:** `EjercicioService` (`listar`, `obtener`, `crear`) sacado de `EntrenamientoService`; `api/EjercicioController` con `GET /api/ejercicios`, `GET /api/ejercicios/{id}` y `POST /api/ejercicios`; `EjercicioMapper`, `CrearEjercicioRequest` y `EjercicioResponse`, sin `foto` ni `video` (decisión 46). El rol ENTRENADOR se comprueba en el service (403). Nombre y tipo obligatorios con trim (400); el tipo sigue siendo texto libre. Nombre repetido sin distinguir mayúsculas da 409: es una regla nueva, que la web no tiene (aprobada en la sesión, decisión 50). Para eso se agregó `existsByNombreIgnoreCase` a `EjercicioRepository`, que no estaba en la lista de archivos (aprobado).
- **Verificaciones:** `./mvnw test` con 116 en verde (100 anteriores + 8 en `EjercicioServiceTest` + 8 en `EjercicioControllerTest`), incluido `ArquitecturaTest`.
- **Pendientes:** ninguno de T5. Visto de paso: `EntrenamientoService.obtenerEjercicio` devuelve `null` en vez de lanzar; algunas filas de `ejercicios.csv` tienen comas en el nombre y cargan mal el `tipo`; el nombre único solo lo controla la API (sin `UNIQUE` en la tabla; la web y `DatosIniciales` aceptan duplicados). Siguiente: T6.

## 2026-11-25 — T4. Usuarios

- **Objetivo:** registro, alta y consulta de jugadores por la API, con la validación en el service.
- **Resultado:** `UsuarioService` con `registrar`, `crearJugador` (alta y 5 días en una transacción), `listarJugadores` y `buscarJugador` (vía `AccesoJugadorService`); `api/UsuarioController` con `POST /api/registro` (público), `GET` y `POST /api/jugadores` y `GET /api/jugadores/{id}`; `RegistroRequest` y `CrearJugadorRequest`; `/api/registro` público en `SecurityConfig`. El rol ENTRENADOR de `GET` y `POST /api/jugadores` se comprueba en el service (403), no en `SecurityConfig`. El registro sigue aceptando ENTRENADOR, con un test que lo documenta.
- **Verificaciones:** `./mvnw test` con 100 en verde (60 anteriores + 22 en `UsuarioServiceTest` + 18 en `UsuarioControllerTest`).
- **Pendientes:** ninguno de T4. Visto de paso: no hay test del rollback del alta si falla la creación de días (`ApiTest` es `@Transactional`); un alta concurrente con el mismo email podría dar 500 si no hay índice único sobre `email` (sin verificar); los emails de `DatosDePrueba` (`entrenador1@test`) no pasan la regex de email. Siguiente: T5.

## 2026-11-25 — T3. `AccesoJugadorService` (propiedad)

- **Objetivo:** decidir sin sesión quién lee, escribe el plan o escribe resultados y RM de un jugador (decisión 41).
- **Resultado:** `service/AccesoJugadorService` con `verificarLectura`, `verificarEscrituraPlan` y `verificarEscrituraPropia`; id ajeno da 403 e id inexistente 404. Un id que existe pero no es de un JUGADOR también da 404 (criterio no escrito en NEXT_ACTION; aprobado al cerrar). Unitarios en `service/AccesoJugadorServiceTest`.
- **Verificaciones:** `./mvnw test` con 60 en verde (41 anteriores + 19 nuevos), incluido `ArquitecturaTest`.
- **Pendientes:** ninguno de T3. Siguiente: T4.

## 2026-11-25 — T2. Seguridad, errores, ArchUnit y `GET /api/yo`

- **Objetivo:** HTTP Basic y errores JSON en `/api/**`, principal con id, `ProblemDetail`, primer endpoint y regla ArchUnit.
- **Resultado:** `SecurityConfig` con Basic, CSRF ignorado y 401/403 en JSON solo en `/api/**`; paquetes `security`, `api`, `dto`, `service.mapper`, `service.excepcion`; `UsuarioService` (agregado con aprobación, no estaba en la lista de archivos); `GET /api/yo`; ArchUnit 1.4.1; helper `conCredenciales` en `ApiTest`.
- **Verificaciones:** base antes de empezar: 35 tests. Al cerrar: `./mvnw test` con 41 en verde (+4 `YoControllerTest`, +2 `ArquitecturaTest`). Los tests web, incluida la redirección a `/login`, siguen pasando.
- **Pendientes:** ninguno de T2. Visto de paso: imports comodín sin uso en `Usuario`, `Rol`, `UsuarioDetailsService` y `SecurityConfig`. Siguiente: T3.

## 2026-11-25 — T1. Dependencias y Swagger

- **Objetivo:** agregar springdoc y Bean Validation, el esquema `basic` de OpenAPI y las rutas de documentación públicas.
- **Resultado:** `pom.xml` con `springdoc-openapi-starter-webmvc-ui` 3.2.1 y `spring-boot-starter-validation`; `config/OpenApiConfig.java`; `/v3/api-docs/**`, `/swagger-ui/**` y `/swagger-ui.html` públicas en `SecurityConfig`; propiedades para apagar Swagger documentadas en `application.properties`; `config/OpenApiTest`.
- **Verificaciones:** `./mvnw test` con 35 tests en verde (se esperaban 32: el 31 anterior no coincidía con el conteo real). `GET /v3/api-docs` sin credenciales responde 200 y declara el esquema `basic`.
- **Pendientes:** ninguno de T1. Siguiente: T2.

## 2026-11-25 — Reorganización de la documentación

- **Objetivo:** ordenar `docs/` en archivos con un rol claro cada uno.
- **Resultado:** `ARQUITECTURA.md` pasó a `DECISIONS.md` (con los puntos 38–43 nuevos), y se crearon `PROJECT_MAP.md`, `CURRENT_STATE.md` y `NEXT_ACTION.md`. Se borraron `PENDIENTES.md` y `PLAN-PASO-3.md` (commit `2eb3502`). Se agregó la skill `/cierre` y este registro.
- **Verificaciones:** sin referencias rotas a los nombres viejos. Solo cambiaron documentos, así que no se corrieron tests.
- **Pendientes:** T1 (dependencias y Swagger).
