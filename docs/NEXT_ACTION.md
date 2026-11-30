# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T87: Videos del catálogo

Sexta tarea del paso 10 (decisión 123; lista en `CURRENT_STATE.md`). Riesgo bajo: expone la columna `video` que ya existe en `ejercicio` (decisión 46) para cargar un link de YouTube no listado (con tramo `start` y `end`) por el creador o el ADMIN (decisión 80) y abrirlo bajo demanda en un modal con botón ▶ desde el catálogo, el editor y el plan.

### Acordado con el usuario (2026-11-30, en el cierre de T86)

- **Links de YouTube y guardado:** aceptar URLs `https://` o `http://` de `youtube.com/watch?v=…`, `youtu.be/…`, `youtube.com/shorts/…` y `youtube.com/embed/…`, preservando `start`/`t` y `end` opcionales en segundos (`end > start` si ambos están), guardando la URL en `ejercicio.video` (sin migración nueva). Vacío o `null` borra el video; otro formato da `400`.
- **Carga en `/ejercicios`:** campo de texto `"Link de YouTube (opcional)"` más dos campos numéricos opcionales `"Inicio (seg)"` y `"Fin (seg)"` que se combinan en el link al guardar.
- **Exposición y reproducción:** `video` (nullable) en `EjercicioResponse`, `CrearEjercicioRequest` (`POST` y `PUT /api/ejercicios`, solo creador o ADMIN según decisión 80), y `ejercicioVideo` (nullable) en `PlantillaResponse.Ejercicio` y `PlanAsignadoResponse.Ejercicio`. En `/ejercicios`, `/plantillas/:id`, `/jugadores/:id/planes/:planId/editar`, `/plan` y `/jugadores/:id/plan`, los ejercicios con video muestran un botón chico `▶` que abre un modal y recién ahí monta el `<iframe>` de `youtube-nocookie.com/embed/<id>?start=…&end=…`.
- **Decisión 129 aprobada (pasa a `docs/DECISIONS.md` al cerrar T87):**
  > 129. **Videos del catálogo en YouTube.** Amplía la 46 y la 123: `ejercicio.video` (nullable) se expone en `EjercicioResponse`, se carga y edita desde `CrearEjercicioRequest` (`POST` y `PUT /api/ejercicios`, solo creador o ADMIN según la decisión 80; vacío o `null` lo borra) y llega en `PlantillaResponse.Ejercicio` y `PlanAsignadoResponse.Ejercicio` como `ejercicioVideo`. Solo acepta links de YouTube (`watch?v=`, `youtu.be/`, `shorts/`, `embed/`) con `start`/`t` y `end` opcionales en segundos (`end > start` si ambos están); otro formato da 400. En la web, `/ejercicios` permite cargar el link y tramo opcional (`start`/`end`), y el catálogo, los editores y los planes (`/plan` y `/jugadores/:id/plan`) muestran un botón ▶ al lado de los ejercicios con video que abre un modal y recién ahí carga el `<iframe>` de `youtube-nocookie.com`. Aprobada en T87 (2026-11-30).

### Qué hacer

1. Backend: exponer `video` en `EjercicioResponse`, aceptarlo y validarlo en `CrearEjercicioRequest` / `EjercicioService` (solo creador o ADMIN al editar, decisión 80), e incluir `ejercicioVideo` en las respuestas de plantilla y plan asignado. Tests de servicio y API.
2. Web: regenerar `web/src/api/esquema.ts`; agregar el campo de link de YouTube + inicio/fin en segundos en alta/edición de `/ejercicios`, y un botón ▶ chico al lado de cada ejercicio con video en el catálogo/editor y en `/plan` (y `/jugadores/:id/plan`), que abre un modal y recién ahí carga el iframe de `youtube-nocookie.com` con `start`/`end`. Tests de Vitest.
3. Al cerrar, pasar la decisión 129 al final de `docs/DECISIONS.md` y actualizar `docs/PROJECT_MAP.md`.

### Archivos

- `EjercicioResponse.java`, `CrearEjercicioRequest.java`, `EjercicioService.java`, `EjercicioMapper.java`, `PlantillaResponse.java`, `PlantillaMapper.java`, `PlanAsignadoResponse.java`, `PlanAsignadoMapper.java`.
- Tests en `src/test/java/com/entrenamiento/app_entrenamiento/` (API, servicio y mapper).
- `web/src/api/esquema.ts`, `web/src/paginas/Ejercicios.tsx`, `web/src/paginas/EditorPlantilla.tsx`, `web/src/paginas/Plan.tsx` (y modal de video) y sus tests de Vitest.

### Terminado cuando

- Un ejercicio con link de YouTube muestra ▶ en el catálogo/editor y en el plan y abre un modal que recién al tocarlo carga el video (respetando `start`/`end`).
- `./mvnw clean verify` en verde y `npm run lint` limpio.

### Fuera de alcance

- Clips de técnica (T88–T89).
- Videos de IA, GIFs o subida de archivos de video al servidor.

## Después: T83–T90 (acordado el 2026-11-30, decisión 123)

El usuario eligió estas funciones de una lista de ideas y respondió cómo hacerlas. Número, riesgo y criterio de cada una en `CURRENT_STATE.md`.

- **Orden:** las rápidas primero. (1) Duplicados (T82, hecha). (2) Panel del entrenador (T83, hecha). (3) Duplicar una semana con progresión (T84, hecha). (4) Peso corporal (T85, hecha). (5) RPE y cómo llega (T86, hecha). (6) Videos del catálogo (arriba). (7) Clips de técnica.
- **Panel del entrenador "Hoy / esta semana":** en una sola pantalla, quién entrenó y quién no, el cumplimiento bajo, los RM nuevos y los comentarios sin leer. Junta datos que ya existen.
- **Duplicar una semana con progresión:** al duplicar, las series en % suben puntos de % (por ejemplo +2,5) y las de kilos fijos suben kg (por ejemplo +5). El entrenador elige cuánto, en la plantilla y en el plan asignado.
- **Funciones por jugador:** el entrenador activa por jugador el peso corporal, el RPE con el cómo llega y los clips de técnica. Arrancan apagadas.
- **Peso corporal:** el jugador anota su peso, con historial, y el progreso muestra la fuerza relativa.
- **RPE y cómo llega:** RPE opcional del 1 al 10 al cargar el resultado de una serie, y antes del día tres preguntas: sueño, fatiga y dolor. El entrenador las ve con el plan.
- **Videos del catálogo:** un link de YouTube (no listado) por ejercicio, uno solo para todos, en la columna `video` que ya existe (decisión 46). Lo cargan el creador o el ADMIN, como la edición (decisión 80). Se ve con un botón ▶ chico al lado del ejercicio, que abre un modal y recién ahí carga el video, con `start` y `end` para mostrar solo el tramo. Sin videos de IA ni GIF.
- **Clips de técnica:**
  - El jugador sube un clip a una serie desde la cámara o la galería.
  - El archivo va al disco del servidor, en una carpeta propia montada en el contenedor (por ejemplo `/DATA/AppData/app-entrenamiento-videos`), con un nombre al azar. La base guarda solo sus datos.
  - ffmpeg lo convierte a MP4 de 720p sin audio, le borra los metadatos (GPS) y saca una portada; después borra el original. Hay que instalar ffmpeg en `Dockerfile.servidor`, que hoy no lo tiene.
  - Se sirve con un link firmado que vence a los 5 minutos, porque el `<video>` no manda el token, y con pedidos por partes (`Range`) para el iPhone.
  - Los ven el jugador, su entrenador y el ADMIN, como el resto (decisión 13).
  - Sin backup: si falla el disco, se aceptan perder (decisión 117). Se borran solos a los 90 días, y el borrado programado (decisión 84) borra también los archivos.
  - Espacio: el servidor tenía 75 GB libres de 109 el 2026-11-30. Con 20 jugadores y 3 clips por semana, unos 2 GB con el borrado a los 90 días.
- **Afuera:** calculadora de discos y temporizador de descanso, fotos de seguimiento y nutrición.
- **Decidido en T80:** las funciones por jugador arrancan apagadas; un clip tiene hasta 30 s y 100 MB; el entrenador deja un comentario por clip (excepción a la sección 5 solo para los clips); T88 mide la subida por Funnel antes de los clips.

## Verificación pendiente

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
