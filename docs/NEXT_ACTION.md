# Próxima acción

La próxima sesión empieza acá.

## Siguiente tarea: T95 — Series a repeticiones máximas ("calidad"), V29

- **Objetivo:** permitir planificar series al máximo de repeticiones ("Máximas") tanto en plantillas como en planes asignados, mostrarlas como `"máx. reps"` en el plan del jugador y el PDF, y abrir el cajón del resultado al tocar `"Hecho"` en lugar de guardar directo (decisión 136).
- **Alcance:** migración `V29__series_al_maximo.sql`, entidades/DTOs/validaciones/mappers del backend, endpoints existentes de series/plantillas/planes, `web/src/api/esquema.ts`, editor (`EditorPlantilla.tsx`, `EditorPlanAsignado.tsx`), plan y PDF (`formatoPlan.ts`, `HechoRapido.ts`, `Plan.tsx`, `pdfDia.ts`), más sus tests.
- **Decisión nueva:** ninguna (implementa la decisión 136).
- **Terminado cuando:**
  - Una serie al máximo se asigna, se ve y se registra en el plan asignado y en el PDF.
  - Tests de migración (`V29`), servicios, API y Vitest, y `./mvnw clean verify`, en verde.

## Acordado con el usuario (2026-12-01)

Decisión 136 (ya aprobada en `DECISIONS.md`). Riesgo medio. Backend (con migración) y web.

- **Supuesto sobre tarea previa (validar contra el código tras T94):** `EditorPlantilla.tsx` y `EditorPlanAsignado.tsx` ya tendrán el flujo de bloques de T94; T95 agrega el volumen `"Máximas"` en el formulario de series sin alterar la lógica de bloques.
- **Migración `V29__series_al_maximo.sql`:**
  - Agrega `al_maximo boolean NOT NULL DEFAULT false` a `plantilla_serie` y `plan_asignado_serie`.
  - Reemplaza `ck_plantilla_serie_volumen` y `ck_plan_asignado_serie_volumen` por tres modos mutuamente excluyentes:
    `(NOT al_maximo AND repeticiones IS NOT NULL AND segundos IS NULL) OR (NOT al_maximo AND repeticiones IS NULL AND segundos IS NOT NULL) OR (al_maximo AND repeticiones IS NULL AND segundos IS NULL)`.
  - `ck_*_serie_parte2` ya exige `repeticiones_parte2 IS NULL OR repeticiones IS NOT NULL` (bloquea `parte2` con `al_maximo = true`). `ck_*_serie_carga` no cambia.
- **Backend:**
  - `PlantillaSerie` y `PlanAsignadoSerie`: campo `boolean alMaximo` (`al_maximo`), getter `isAlMaximo()`, constructor y `reemplazar(...)`. Actualizar `PlantillaEjercicio.agregarSerie`, `PlanAsignadoEjercicio.agregarSerie` y `PlanAsignado.desdePlantilla` (copia `alMaximo` al asignar).
  - `CrearPlantillaRequest.Serie`: agrega `Boolean alMaximo` opcional (`null` = `false`; mantener constructor sobrecargado de 7 args para compatibilidad con tests).
  - `PlantillaService.validar`: exige exactamente uno de `repeticiones`, `segundos` o `alMaximo = true` (si hay 0 o > 1, `400`); `repeticionesParte2` con `alMaximo = true` da `400`; carga igual que hoy.
  - `PlantillaResponse.Serie` y `PlanAsignadoResponse.Serie` (y `PlantillaMapper` / `PlanAsignadoMapper`): agregan `boolean alMaximo`.
  - `ResultadoPlanService`: sin cambios (el jugador registra peso y repeticiones hechas; el RM sigue subiendo solo con exactamente 1 repetición sin `repeticionesParte2`, decisiones 68 y 75).
- **Web (`esquema.ts`, `EditorPlantilla.tsx`, `EditorPlanAsignado.tsx`, `formatoPlan.ts`, `HechoRapido.ts`, `Plan.tsx`, `pdfDia.ts`):**
  - `esquema.ts`: suma `alMaximo?: boolean` a `CrearPlantillaRequestSerie`, `PlantillaResponseSerie` y `PlanAsignadoResponseSerie`.
  - Editor: `ElegirVolumen` ofrece `"Por repeticiones"`, `"Por tiempo"` y `"Máximas"`. En `+ Ejercicio` y `+ Varias`, al elegir `"Máximas"` el campo de series pasa a un campo numérico `"Cantidad de series"` (1 a 20, descripción `"N serie(s) al máximo"`, precargado con `"1"` en `+ Varias` si la última serie era al máximo), respetando la cadena de Enter y `"Agregar y seguir"` (T93). Al editar una serie (`FormularioSerie`) con `"Máximas"`, solo se muestra la carga. En la tarjeta se lee `"máx. reps · <carga>"`. `+ Serie` (copiar última) y `"Duplicar"` semana preservan `alMaximo: true` aplicando la progresión de `%` o `kg` normalmente (126).
  - Plan del jugador y PDF: `volumen(serie)` en `formatoPlan.ts` devuelve `"máx. reps"` cuando `alMaximo` es `true`; tanto `Planificado` en `Plan.tsx` como `pdfDia.ts` evitan concatenar `" rep"` cuando `alMaximo` es `true`.
  - `"Hecho"` rápido y resultados: `cuerpoPlanificado(serie)` devuelve `null` si `alMaximo` es `true`. En `/plan`, la fila de una serie al máximo pendiente (en plan activo, día hoy o pasado) **muestra** el botón `"Hecho"`, pero al tocarlo abre el cajón del resultado sin guardar (literal a decisión 136). `"Ejercicio hecho"` y `"Bloque terminado"` saltean las series al máximo y lo avisan en el modal de confirmación separado del aviso de `% sin RM` (`"1 serie al máximo queda sin marcar: cargala desde la serie."` / `"N series al máximo quedan sin marcar: cargalas desde la serie."`). En `ResultadoSerie.tsx`, el cajón precarga el peso planificado y deja `"Repeticiones"` vacío.
- **Archivos:** `V29__series_al_maximo.sql`, `PlantillaSerie.java`, `PlanAsignadoSerie.java`, `PlantillaEjercicio.java`, `PlanAsignadoEjercicio.java`, `PlanAsignado.java`, `CrearPlantillaRequest.java`, `PlantillaResponse.java`, `PlanAsignadoResponse.java`, `PlantillaService.java`, `EdicionPlantillaService.java`, `EdicionPlanAsignadoService.java`, `PlantillaMapper.java`, `PlanAsignadoMapper.java`, `esquema.ts`, `EditorPlantilla.tsx`, `EditorPlanAsignado.tsx`, `formatoPlan.ts`, `HechoRapido.ts`, `Plan.tsx`, `pdfDia.ts`, más sus tests.
- **Verificación:** `MigracionTest` para V29, unitarios y de API (alta/edición en plantilla y plan, validaciones 400, asignación y resultado/RM), Vitest en editor, plan (`"máx. reps"`, `"Hecho"` abre cajón, confirmación de `"Ejercicio hecho"` / `"Bloque terminado"`) y `pdfDia.test.ts`; `./mvnw clean verify`.
- **Fuera de alcance:** notación escrita `max 70%` / `3xmax` (T97), RM base/estimado (T96).
- **Decisión nueva:** ninguna (implementa la decisión 136).

## Verificación pendiente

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
