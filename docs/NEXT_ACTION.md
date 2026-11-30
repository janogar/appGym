# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T85: funciones por jugador y peso corporal con fuerza relativa

Cuarta tarea del paso 10 (decisión 123; lista en `CURRENT_STATE.md`). Riesgo medio: agrega migración V26, endpoints de funciones por jugador y peso corporal, y su interfaz en `/jugadores`, `/jugadores/:id` y `/progreso`.

### Qué hacer

1. Migración `V26__funciones_y_peso_corporal.sql`: agregar en `usuario` las 3 banderas booleanas con `DEFAULT FALSE` (`usa_peso_corporal`, `usa_rpe`, `usa_clips`) y crear `registro_peso_corporal` (`id`, `jugador_id` FK a `usuario(id)` con `ON DELETE CASCADE`, `fecha`, `peso` > 0, `creado_en`), asegurándose de que el borrado programado de cuenta (decisión 84) también la limpie.
2. Backend: exponer `funciones` (`pesoCorporal`, `rpe`, `clips`) en `UsuarioResponse`, agregar `PATCH /api/jugadores/{id}/funciones` (solo su entrenador; 403 otro rol/entrenador; 409 jugador desactivado), y crear entidad/repositorio/servicio/controller para `/api/jugadores/{jugadorId}/peso-corporal` (`GET`, `POST`, `PUT /{pesoId}`, `DELETE /{pesoId}`: lectura para jugador/entrenador/ADMIN; escritura solo propio jugador, 400 peso ≤ 0 o fecha futura, 409 función apagada o jugador desactivado). Tests de servicio, API y migración.
3. Web: regenerar `web/src/api/esquema.ts`; agregar modal/cajón **"Funciones"** con los 3 switches en el entrenador (`/jugadores` y encabezado de `/jugadores/:id`); en `/progreso` (jugador y entrenador), mostrar sección **"Peso corporal"** (visible cuando está activa o si hay registros previos, incluso sin plan asignado) con gráfico, historial, alta/edición/borrado para el jugador y **fuerza relativa** (`RM ÷ peso corporal vigente`, en `× PC`, 2 decimales) junto a los RM vigentes y en el historial del ejercicio. Tests de Vitest.
4. Al cerrar, pasar la decisión 127 (abajo) al final de `docs/DECISIONS.md` y actualizar `docs/PROJECT_MAP.md`.

### Archivos

- `src/main/resources/db/migration/V26__funciones_y_peso_corporal.sql`.
- `Usuario.java`, `UsuarioResponse.java`, `UsuarioService.java`, `JugadorController.java` (y `BorradoProgramadoService.java` si borra explícitamente tablas del jugador).
- Nueva entidad `RegistroPesoCorporal`, repositorio, DTOs, servicio y controller de peso corporal.
- Tests en `src/test/java/com/entrenamiento/app_entrenamiento/` (API, servicio y migración).
- `web/src/api/esquema.ts`, `web/src/paginas/Jugadores.tsx`, `web/src/paginas/JugadorEntrenador.tsx`, `web/src/paginas/Progreso.tsx`, `web/src/paginas/HistorialEjercicio.tsx` (o componente nuevo para peso corporal/funciones) y sus tests de Vitest.

### Terminado cuando

- El entrenador activa/desactiva las 3 funciones de un jugador (arrancan en `false`); con `pesoCorporal` apagada, `POST`/`PUT`/`DELETE` de peso corporal dan 409 y `GET` sigue legible.
- Con `pesoCorporal` activa, el jugador carga, edita y borra su peso corporal con historial, y `/progreso` muestra la evolución del peso y la fuerza relativa (`× PC`) tanto para el jugador como para el entrenador.
- `./mvnw clean verify` en verde y `npm run lint` limpio.

### Fuera de alcance

- RPE y "cómo llega" (T86), videos del catálogo (T87), clips de técnica (T88–T89).
- Cálculo histórico de fuerza relativa por fecha exacta de cada RM en el backend.

### Acordado con el usuario (2026-11-30, en el cierre de T84)

- **Funciones apagadas:** escritura (`POST`/`PUT`/`DELETE`) de peso corporal da **409**; lectura (`GET`) sigue permitida (para consultar historial previo si antes estuvo prendida).
- **Ubicación en la web:** sección **"Peso corporal"** dentro de `/progreso` (visible cuando está activa o si ya tiene registros previos, incluso sin plan asignado), con peso actual, gráfico, historial y alta/edición/borrado, sin agregar pestaña nueva al menú. En el entrenador, modal **"Funciones"** con los 3 switches desde `/jugadores` y el encabezado de `/jugadores/:id`.
- **Fuerza relativa:** calculada en la web a partir de `/rm` y `/peso-corporal` como `RM vigente ÷ peso corporal vigente` (en `× PC`, 2 decimales), mostrada junto a los RM vigentes y en el historial del ejercicio (`pesoMaximo ÷ peso vigente`), sin endpoints nuevos de cálculo.
- **Decisión nueva (127, entra a `DECISIONS.md` al cerrar T85):** funciones por jugador y peso corporal. `usuario` guarda tres banderas booleanas por jugador (`usa_peso_corporal`, `usa_rpe`, `usa_clips`, V26, por defecto `false`), expuestas en `UsuarioResponse` y editables solo por su entrenador con `PATCH /api/jugadores/{id}/funciones` (403 otro rol/entrenador, 409 jugador desactivado). El peso corporal se guarda en `registro_peso_corporal` (V26, se borra con la cuenta, decisión 84) con `/api/jugadores/{jugadorId}/peso-corporal`: `GET` lo leen el jugador, su entrenador y el ADMIN; `POST`, `PUT /{pesoId}` y `DELETE /{pesoId}` son solo del propio jugador (peso > 0, fecha no futura, sin plazo, como RM en decisión 79) y dan 409 si la función está apagada o el jugador desactivado. En la web, el entrenador activa las funciones por jugador y `/progreso` muestra el peso corporal (cuando está activa o hay historial) y la fuerza relativa (`RM ÷ peso corporal vigente`, en `× PC`).

## Después: T83–T90 (acordado el 2026-11-30, decisión 123)

El usuario eligió estas funciones de una lista de ideas y respondió cómo hacerlas. Número, riesgo y criterio de cada una en `CURRENT_STATE.md`.

- **Orden:** las rápidas primero. (1) Duplicados (T82, hecha). (2) Panel del entrenador (T83, hecha). (3) Duplicar una semana con progresión (T84, hecha). (4) Peso corporal (arriba). (5) RPE y cómo llega. (6) Videos del catálogo. (7) Clips de técnica.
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
