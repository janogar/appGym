# Próxima acción

La próxima sesión empieza acá.

## Siguiente tarea: T96 — RM base y RM estimado en el catálogo, V30

- **Objetivo:** permitir configurar en cada ejercicio del catálogo un RM base por defecto (`rm_base_id`) y una estimación desde otro ejercicio (`rm_estimado_de_id` + `rm_estimado_porcentaje`), usarlos al planificar y calcular kilos estimados en un solo salto mostrando `"estimado"` en el plan y en el PDF (decisión 137).
- **Alcance:** migración `V30__rm_base_y_estimado.sql`, `Ejercicio`, catálogo (`CrearEjercicioRequest`, `EjercicioResponse`, `EjercicioMapper`, `EjercicioRepository`, `EjercicioService`, `UnificacionEjercicioService`), default/cálculo (`PlantillaService`, `EdicionPlanAsignadoService`, `PlanAsignadoResponse`, `PlanAsignadoMapper`), web (`esquema.ts`, `Ejercicios.tsx`, `EditorPlantilla.tsx`, `formatoPlan.ts`, `Plan.tsx`, `pdfDia.ts`) y tests.
- **Decisión nueva:** ninguna (implementa la decisión 137).
- **Terminado cuando:**
  - Un tirón de arranque toma el RM del arranque solo; una sentadilla frontal sin RM muestra kilos `"estimado"` con el 80 % de la sentadilla.
  - Tests de migración (`V30`), API y Vitest, y `./mvnw clean verify`, en verde.

## Acordado con el usuario (2026-12-01, con /acordar)

Decisión 137 (ya aprobada en `DECISIONS.md`). Riesgo medio. Backend (con migración) y web.

- **Supuesto sobre tareas previas (validar contra el código tras T94–T95):** V30 corre después de V29; `PlanAsignadoResponse.Serie` ya incluye `alMaximo` de T95 y suma `kilosEstimados`; `EditorPlantilla.tsx` ya tiene bloques de T94 y `"Máximas"` de T95.
- **Migración `V30__rm_base_y_estimado.sql`:**
  - Agrega a `ejercicio`: `rm_base_id integer` (FK a `ejercicio(id)`), `rm_estimado_de_id integer` (FK a `ejercicio(id)`), `rm_estimado_porcentaje double precision`.
  - Restricciones `CHECK`:
    - `rm_base_id IS NULL OR rm_base_id <> id`
    - `rm_estimado_de_id IS NULL OR rm_estimado_de_id <> id`
    - `(rm_estimado_de_id IS NULL) = (rm_estimado_porcentaje IS NULL)`
    - `rm_estimado_porcentaje IS NULL OR (rm_estimado_porcentaje > 0 AND rm_estimado_porcentaje <= 200)`
  - Índices en `rm_base_id` y `rm_estimado_de_id`.
- **Backend — Catálogo (`Ejercicio`, `CrearEjercicioRequest`, `EjercicioResponse`, `EjercicioMapper`, `EjercicioRepository`, `EjercicioService`, `UnificacionEjercicioService`):**
  - `CrearEjercicioRequest` agrega opcionales `rmBaseId`, `rmEstimadoDeId`, `rmEstimadoPorcentaje` (`null` = sin configurar / borra al editar; conservar constructor de 3 args para tests).
  - `EjercicioResponse` agrega `rmBaseId`, `rmBaseNombre`, `rmEstimadoDeId`, `rmEstimadoDeNombre`, `rmEstimadoPorcentaje`.
  - Permisos iguales a la decisión 80 (crean ENTRENADOR y ADMIN; editan creador o ADMIN).
  - Validaciones: auto-referencia (`rmBaseId == id` o `rmEstimadoDeId == id`), par incompleto o porcentaje fuera de `(0, 200]` → `400`; referenciado inexistente → `404`; referenciado desactivado → `409` (en `PUT`, se permite conservar el mismo id desactivado que ya tenía guardado).
  - `EjercicioRepository.estaUsado(id)`: incluir `EXISTS (SELECT 1 FROM ejercicio WHERE rm_base_id = :id OR rm_estimado_de_id = :id)` (impide borrar un ejercicio referenciado: `409`).
  - `UnificacionEjercicioService`: en la misma transacción pasa `rm_base_id` y `rm_estimado_de_id` que apuntaban al duplicado hacia el ejercicio que queda (`WHERE id <> :quedaId`); si el que queda apuntaba al duplicado, limpia su referencia (`NULL`, y `rm_estimado_porcentaje = NULL` si correspondía) para no violar el `CHECK` de auto-referencia.
- **Backend — Default de RM base y cálculo de RM estimado:**
  - `PlantillaService` y `EdicionPlanAsignadoService`: en series `PORCENTAJE_RM` con `ejercicioBaseId == null`, si el ejercicio del día tiene `rmBase` configurado usa ese `rmBase` (validando que esté activo → `409` si está desactivado); si se manda explícitamente `ejercicioBaseId = delDia.ejercicio.id`, respeta el propio ejercicio. En `reemplazarEjercicio`, las series en `%` que tomaban el RM del ejercicio reemplazado pasan al nuevo (o a su `rmBase` si tiene uno activo).
  - `PlanAsignadoMapper` y `PlanAsignadoResponse.Serie`: suma `boolean kilosEstimados`. Para `PORCENTAJE_RM` con `base = serie.ejercicioBase`: (1) busca RM propio de `base` vigente según fecha del día y `hoy` (decisión 29); si hay, calcula `kilos` normal y `kilosEstimados = false`. (2) Si no hay y `base.rmEstimadoDe != null`, busca RM propio de `base.rmEstimadoDe` vigente en la misma fecha (**un solo salto**, sin recursión); si hay, `kilos = redondear05((rmOrigen * rmEstimadoPorcentaje / 100.0) * porcentaje / 100.0)` (decisión 30) y `kilosEstimados = true`. (3) Si no hay ninguno, `kilos = null`, `kilosEstimados = false`.
  - No guarda `RegistroRM` ni modifica `RMService`, `ProgresoPlanService` ni `ResumenEntrenadorService`.
- **Web (`esquema.ts`, `Ejercicios.tsx`, `EditorPlantilla.tsx`, `formatoPlan.ts`, `Plan.tsx`, `pdfDia.ts`):**
  - `esquema.ts`: actualiza `CrearEjercicioRequest`, `EjercicioResponse` y `PlanAsignadoResponseSerie` (`kilosEstimados?: boolean`).
  - `Ejercicios.tsx`: el formulario de alta/edición suma `"Su % sale del RM de (opcional)"` (`Select` buscable excluyendo el propio, `clearable`, placeholder `"El mismo ejercicio"`) y `"RM estimado (opcional)"` (`Select` `"Estimar desde el RM de"` + `"Porcentaje (%)"` en `(0, 200]`), conservando un referenciado desactivado en las opciones si ya estaba guardado. La lista muestra de forma compacta si están configurados. El alta rápida inline en `EditorPlantilla.tsx` sigue pidiendo solo nombre y tipo (122).
  - `EditorPlantilla.tsx`: al elegir un ejercicio en `+ Ejercicio` con `rmBaseId`, precarga `"RM de"` con ese `rmBaseId`; si el entrenador elige el propio ejercicio cuando el catálogo tiene `rmBaseId`, envía explícitamente `ejercicioBaseId: ejercicioId` para que el backend no aplique el default.
  - `Plan.tsx`, `formatoPlan.ts`, `pdfDia.ts`: cuando `serie.kilos != null && serie.kilosEstimados`, muestran los kilos con `"estimado"` (`60 kg (75 %, estimado)`). En `TarjetaEjercicio` y en el PDF se muestra el aviso para cargar RM propio (`"Kilos estimados: cargá tu RM de <base>"` con link a `/rm?cargar=<baseId>`, o `"Kilos estimados: falta su RM de <base>"` en `soloLectura` / `"Kilos estimados: falta el RM de <base>"` en PDF). `"Hecho"` rápido **sí** se habilita en series con kilos estimados (usa los kilos estimados que ve el jugador).
- **Archivos:** `V30__rm_base_y_estimado.sql`, `Ejercicio.java`, `CrearEjercicioRequest.java`, `EjercicioResponse.java`, `EjercicioMapper.java`, `EjercicioRepository.java`, `EjercicioService.java`, `UnificacionEjercicioService.java`, `PlantillaService.java`, `EdicionPlantillaService.java`, `EdicionPlanAsignadoService.java`, `PlanAsignadoResponse.java`, `PlanAsignadoMapper.java`, `esquema.ts`, `Ejercicios.tsx`, `EditorPlantilla.tsx`, `formatoPlan.ts`, `Plan.tsx`, `pdfDia.ts`, más sus tests.
- **Verificación:** `MigracionTest` para V30, unitarios y API (catálogo, 400/404/409, `estaUsado`, unificar con y sin auto-referencia, default de `rmBase` y override al propio, cálculo de `kilosEstimados` en 1 salto y reemplazo al cargar RM propio), Vitest en `Ejercicios.test.tsx`, `EditorPlantilla.test.tsx`, `Plan`/`rutas.test.tsx` y `pdfDia.test.ts`; `./mvnw clean verify`.
- **Fuera de alcance:** cadenas recursivas de RM estimado, notación escrita (T97), importar día (T98), vocabulario aprendido (T99).
- **Decisión nueva:** ninguna (implementa la decisión 137).

## Verificación pendiente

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
