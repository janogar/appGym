# Próxima acción

La próxima sesión empieza acá.

## Siguiente tarea: T151 — "Dolor alto" en `/hoy` y aviso `DOLOR_ALTO`

Tercera tarea del paso 20 (T149–T152, decisión 160). T149 dejó la API de la sensación (`…/dias/{diaId}/sensacion`, V38, `SensacionDiaService`) y T150 la tarjeta "¿Cómo terminaste?" en la web (`SensacionDia.tsx`). Esta tarea suma la lista "Dolor alto" en `/hoy`, el "Leído" y el aviso push `DOLOR_ALTO`.

- **Qué hacer:** ver lo acordado abajo.
- **Archivos:** backend: `PanelEntrenadorResponse` y su service (lista nueva por jugador), `SensacionDiaService` y `SensacionDiaController` (`POST …/sensacion/leido` y el aviso), `AvisoService` y el tipo de aviso, las preferencias de avisos (sexto interruptor), migración V39 y sus tests; web: `PanelEntrenador.tsx`, `Avisos.tsx`, `web/public/sw.js` (ruta del aviso), `web/src/api/esquema.ts` (solo lo nuevo, sin regenerarlo entero) y sus tests (`PanelEntrenador.test.tsx`, `Avisos.test.tsx`).
- **Terminado cuando:** lo de "Terminado cuando" del acuerdo; commit `feat: dolor alto en /hoy y aviso DOLOR_ALTO (T151)`.
- **Fuera de alcance:** el gráfico en el progreso; cambios a la tarjeta "¿Cómo terminaste?" de T150; regenerar `esquema.ts` entero (ver "Sin paso asignado" en `CURRENT_STATE.md`); el cierre del paso (T152).

## Acordado con el usuario (2026-12-07, con /acordar)

Depende de T149 y del paso 19 (ya en `main`).

- **En `/hoy` (19):** chip "Dolor alto" en la tarjeta de cada jugador, como "RM nuevos" y "comentarios sin leer", con una fila por día (día, valor y zonas, "Mar 8/12 · dolor 4 · rodilla"), "Leído" y link a `/jugadores/:id/plan?plan=…&dia=…`. Lista nueva en `PanelEntrenadorResponse.Jugador`.
- **Umbral (19):** dolor 4 o 5. Entran los días de la semana actual sin leer.
- **Leído:** `POST /api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/sensacion/leido`, solo su entrenador (403; 404 si no hay sensación).
- **Aviso push (19):** tipo `DOLOR_ALTO` para el entrenador, apagable en "Avisos" (seis interruptores). Sale al guardar con dolor ≥ 4 en el alta o en una edición que lo sube desde menos de 4, una vez por día como máximo, en la misma transacción (`AvisoService`). Texto: "<nombre y apellido> terminó con dolor 4 (rodilla)". Tocarlo abre el día, como `DIA_TERMINADO` (ruta en `sw.js`).
- **Edición:** si sube de menos de 4 a 4 o más, `leido_en` vuelve a null y reaparece; si baja de 4, sale de la lista.
- **Migración V39:** suma `DOLOR_ALTO` a los `CHECK` de `aviso.tipo` y `aviso_apagado.tipo`.
- **Terminado cuando:** tests de service y API del panel, de "leído" (permisos), de que el aviso se registra una sola vez por día y de que no se manda con el tipo apagado; Vitest de `PanelEntrenador.test.tsx` y `Avisos.test.tsx` con el interruptor nuevo; `./mvnw verify` en verde.
- Sin decisión nueva: entra en la 160 (el tipo `DOLOR_ALTO` amplía la 159).

### Decisión nueva (entra a `DECISIONS.md` al cerrar el paso, en T152)

160. **Sensación al terminar el día.** Amplía la 128 y la 159. Tabla `sensacion_dia` (V38: `dia_id` FK a `plan_asignado_dia` con `ON DELETE CASCADE` y `UNIQUE`; `cansancio` de 1 a 5; `esfuerzo` de 1 a 10, el RPE de la sesión entera; `dolor` de 1 a 5; `creado_en`, `editado_en`, `leido_en`) y `sensacion_dia_zona` con las zonas de una lista fija (cuello, hombro, codo, muñeca, espalda alta, espalda baja, cadera, rodilla, tobillo, otra), vacía si `dolor` es 1. La escribe, edita y borra solo el propio jugador con `POST`/`PUT`/`DELETE /api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/sensacion` (alta solo en días de hoy o pasados; edición y borrado sin plazo; plan inactivo, jugador desactivado o función `usa_rpe` apagada dan 409; zonas con `dolor` 1 da 400). Sin nota propia: el texto va al comentario del día. La lectura va embebida en el plan (`PlanAsignadoResponse.Dia.sensacion`) y se conserva con la función apagada. En la web, "¿Cómo terminaste?" va abajo de los ejercicios del día en `/plan` (hoy o pasados; destacada cuando el día queda completo o se tocó "Día terminado", y tocar "Día terminado" baja hasta ella abierta) y en lectura ("Cómo terminó") en `/jugadores/:id/plan`. En `/hoy`, cada jugador muestra "Dolor alto" (dolor 4 o 5, sin leer, de la semana) con día, valor y zonas, link al día y "Leído" con `POST …/sensacion/leido` (solo su entrenador). Aviso push `DOLOR_ALTO` para el entrenador (sexto tipo, apagable), al guardar con dolor ≥ 4 en el alta o en una edición que lo sube desde menos de 4, una vez por día como máximo; esa edición también vuelve `leido_en` a null. Sin gráfico en el progreso por ahora. Se borra con el día y con la cuenta (84). Acordada el 2026-12-07 con /acordar.

## Verificación pendiente

- **Tarjeta "¿Cómo terminaste?" (T150).** No se vio a mano: cargar, cambiar y borrar la sensación en `/plan` (zonas solo con dolor > 1), la tarjeta destacada con el día completo o terminado, "Día terminado" bajando hasta ella, "Escribirle al entrenador" y "Cómo terminó" en `/jugadores/:id/plan`. Se prueba en el celular en T152.

- **Paso 18 en producción y celular real (T142).** `main` en `bf71b5e`, deploy en verde en GitHub Actions; V35 no se vio en el servidor (el `ssh servidor` del 2026-12-07 dio timeout porque Tailscale estaba apagado en la Mac; V35 se vio en el servidor en T148). Falta la prueba en el celular sobre `https://erreme.tail7a67d4.ts.net`: subir un clip y verlo en "Mis videos" (portada, semana, "Se borra el d/m", filtro por ejercicio); quitar la serie desde el editor y ver que el clip sigue; borrar un clip con confirmación; como entrenador, la pestaña "Videos" y comentar; con la función apagada y sin clips, que "Mis videos" no aparezca en el menú. Si "Mis videos" aparece, la app nueva arrancó y Flyway aplicó V35.

- **Paso 17 en el celular real (T138).** Desplegado en `cb8d3b7` y probado a mano solo en local con vista de celular (jugador: gráfico, rango en `?rango=`, un solo RM; entrenador: pestaña "RM" en lectura y link de "RM nuevos" de `/hoy`). Falta repetirlo en el celular sobre `https://erreme.tail7a67d4.ts.net`.

- **Paso 14 en producción y celular real (T119–T123).** Probado a mano en entorno local descartable (`localhost:5173`, escritorio y vista móvil); falta verificar sobre `main` desplegado en `https://erreme.tail7a67d4.ts.net` y en el celular real (asignar plantilla con bloques, minutos `5m` / `1m30s` en editor/plan/resultado/PDF, `Bloque X3` en "Importar escritura" con error y `"¿Cómo se escribe?"`, y `"N vueltas"` en `RecuadroBloque`).

- **Vocabulario aprendido (T99).** Se probó a mano sobre una base descartable en la plantilla (`Sentadila 3x5` 3 veces: `?` → `?` destacado → `✓` con `aprendido` y `Cambiar`, `+ Ejercicio` con `arr`, y `"Mi vocabulario"` en `/ejercicios` oculto vacío, con 2 entradas sin recorte y borrado con toast y persistencia tras recargar). No se vio a mano: el plan asignado, la unificación de ejercicios con vocabulario, el borrado de un ejercicio con vocabulario y el celular.

- **"Importar escritura" (T98).** Se probó a mano en la plantilla (ejemplo, parecidos, "Buscar otro", "Así queda", guardado, reapertura con el día pasado a texto y aviso de reemplazo). No se vio a mano: el plan asignado (botón oculto con series hechas, 409 desde la interfaz), "Crear" de un renglón ✗ con el alta rápida, el celular (cajón en pantalla angosta, botón debajo del título) y el aviso de que una serie en % toma el RM del catálogo.

- **Notación escrita en el celular (T97).** Se probó a mano en la web de escritorio (plantilla y plan asignado: agregar con `+ Ejercicio`, errores, "Editar series" y el botón desactivado con series hechas). No se vio a mano: el celular (campo "Series" con `enterKeyHint` "Listo", cajón en pantalla angosta), "Usar los controles" / "Escribir las series" y el 409 desde la interfaz.

- **RM base y RM estimado en la web (T96).** No se vio a mano: configurar `"Su % sale del RM de (opcional)"` y `"RM estimado (opcional)"` en `/ejercicios` (y conservar uno desactivado al editar), el prellenado de `"Ejercicio base"` y volver al propio ejercicio en `+ Ejercicio`, y ver `"estimado"` con el aviso `"Kilos estimados: cargá tu RM de …"` y el botón `"Hecho"` rápido en `/plan`, `/jugadores/:id/plan` y el PDF.

- **Series al máximo ("Máximas") en la web (T95).** No se vio a mano: elegir "Máximas" en `+ Ejercicio`, `+ Varias` y al editar una serie (solo carga), ver `"máx. reps"` en el editor, en `/plan` y en el PDF, que `"Hecho"` abra el cajón con el peso precargado y repeticiones vacías, y que `"Ejercicio hecho"` / `"Bloque terminado"` las salteen con el aviso separado.

- **Bloques como recuadro en el editor (T94).** No se vio a mano: armar dos bloques con `+ Bloque`, usar `+ Ejercicio al bloque`, subir y bajar bloques y ejercicios sueltos salteando bloques, `Sacar del bloque` y `Deshacer bloque` tanto en plantillas como en planes asignados.

- **Enter y "Agregar y seguir" en el editor (T93).** No se vio a mano: recorrer los cajones (`+ Ejercicio`, `+ Varias`, editar serie) solo con el teclado, `enterKeyHint` (`Siguiente` / `Listo`) en el celular y "Agregar y seguir" conservando el volumen y la carga elegidos.

- **Videos del catálogo en la web (T87).** No se vio a mano: carga, edición y borrado de "Link de YouTube (opcional)" con "Inicio (seg)" y "Fin (seg)" en `/ejercicios`, botón `▶` junto a los ejercicios con video en `/ejercicios`, `/plantillas/:id`, `/jugadores/:id/planes/:planId/editar`, `/plan` y `/jugadores/:id/plan`, y apertura del modal con el reproductor `youtube-nocookie.com` respetando el tramo `start`/`end`.
- **RPE opcional y "cómo llega" en la web (T86).** No se vio a mano: tarjeta "¿Cómo llegás hoy?" (sueño, fatiga y dolor 1–5) arriba de los ejercicios en `/plan` y en lectura ("Cómo llegó") en `/jugadores/:id/plan`, campo opcional de RPE (1–10) en el cajón del resultado y `· RPE N` junto a lo hecho de cada serie, tanto con la función `rpe` activa como apagada conservando lo previo.
- **Funciones por jugador y peso corporal en la web (T85).** No se vio a mano: modal "Funciones" con los 3 switches en `/jugadores` y en el encabezado de `/jugadores/:id`, sección "Peso corporal" en `/progreso` y `/jugadores/:id/progreso` (visible cuando está activa o con historial, incluso sin plan asignado), carga/edición/borrado, gráfico y fuerza relativa (`× PC`).
- **Duplicar semana con progresión en la web (T84).** No se vio a mano: modal "Duplicar semana N" desde el menú de la semana con +% y +kg, descarga con negativos (incluido escribir '-' en Safari de iPhone) y aviso bloqueante fuera de rango, tanto en plantillas como en planes asignados.
- **Panel del entrenador en la web (T83).** No se vio a mano: `/hoy` como inicio del entrenador y primera entrada del menú, estado de hoy y semana, cumplimiento bajo, RM nuevos y comentarios sin leer con el botón "Leído" (también en el celular).
- **Duplicados en la web (T82).** No se vio a mano: "¿Es alguno de estos?" mientras se escribe en el alta de `/ejercicios` (también en el celular), "Usar este", y "Posibles duplicados" del ADMIN con Unificar.
- **Bloques en el celular (T79).** No se vio a mano: las etiquetas A1, A2, B1… y el menú "Unir con el anterior" / "Separar" en el editor de la plantilla y del plan, y las etiquetas en el plan del jugador.
- **Varias series en el celular (T78).** No se vio a mano: el campo "Series × volumen" con lo que entendió debajo, en "+ Ejercicio" y en el cajón "+ Varias", en el editor de la plantilla y del plan.
- **Tipo al lado en los buscadores (T77).** No se vio a mano: en el celular, que el tipo atenuado entre a la derecha del nombre en las opciones de los `Select` de ejercicios (alta de RM, historial, editor) sin cortar los nombres largos.

- **Bundle dividido (T73).** En el servidor (desplegado en T74), ver que el login, el plan, el progreso con gráficos y el editor cargan, y en la pestaña de red que `graficos` y el chunk del progreso solo bajan en el progreso y en el plan de un jugador del entrenador. Con `curl` se vio que `index.html` no carga `graficos`.
- **Sin zoom en el iPhone (T76).** Desplegado en T74: tocar un campo del login y del editor en Safari del iPhone y ver que no haga zoom, y que el zoom con dos dedos siga funcionando.
- **Backup semanal (T66).** El cron pasó a los domingos a las 03:30 (decisión 117). La primera corrida semanal es el domingo 2026-12-06 (la del 2026-11-29 a las 03:30 fue del cron diario anterior): ver que quede en `backups/backup.log` del servidor y que no haya más de 5 `entrenamiento-*.sql.gz`. En el deploy de T74 quedó un solo `antes-deploy-*`.
- **Deploy y red del servidor hacia npm.** El 2026-11-29, `npm ci` cortó por tiempo dos veces en el deploy de `687803c`. `Dockerfile.servidor` (solo en el servidor; copia previa en `Dockerfile.servidor.antes-cache-npm`) ahora guarda la caché de npm entre deploys (BuildKit) y le da a npm más reintentos y tiempo; con eso pasó, y también el deploy de T74 (`9828d4a`). Si vuelve a fallar, ver la conexión del servidor a `registry.npmjs.org`.
- **Instalar en Android:** quedó para después (decisión 118, "Sin paso asignado" de `CURRENT_STATE.md`). Lighthouse y "Application → Manifest" no se corrieron (el panel del navegador no tiene DevTools); en el servidor, el manifest y los íconos responden con su tipo.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
