# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T83: panel del entrenador "Hoy / esta semana"

Segunda tarea del paso 10 (decisión 123; lista en `CURRENT_STATE.md`). Riesgo medio: suma una migración, dos endpoints y la página de inicio del entrenador.

### Qué hacer

1. V25: `leido_en` en `comentario_dia` (null = sin leer). Editar un comentario lo vuelve a sin leer.
2. `GET /api/entrenador/panel` (solo ENTRENADOR; otro rol 403): sus jugadores activos en un solo pedido, cada uno con si tiene día hoy y si lo entrenó, los días entrenados y planificados de la semana, el cumplimiento de la semana (decisión 76) y si es bajo, sus RM nuevos de la semana y sus comentarios sin leer.
3. `POST …/planes/{planId}/dias/{diaId}/comentario/leido` (su entrenador): marca el comentario como leído, idempotente.
4. Web: página "Hoy", primera del menú del entrenador y su inicio al loguearse ("Jugadores" sigue en el menú), con "Leído" en cada comentario.
5. `esquema.ts` regenerado, `OpenApiTest` con los endpoints nuevos, tests de API, de la migración y de Vitest.
6. Al cerrar, la decisión 125 (abajo) al final de `DECISIONS.md`.

### Archivos

- `src/main/resources/db/migration/V25__comentario_leido.sql` (nueva) y `model/ComentarioDia.java`.
- `service/` (un service nuevo para el panel, y el de comentarios para el leído y la edición), `controller/` y `dto/` nuevos.
- `web/src/paginas/` (página nueva y su test), `web/src/rutas.tsx`, `web/src/sesion/Marco.tsx` (menú), `web/src/api/esquema.ts`.
- Tests: `config/OpenApiTest`, tests de API del panel y del comentario, test de la migración.

### Terminado cuando

- El entrenador ve a todos sus jugadores activos en un solo pedido, con quién entrenó hoy y en la semana, el cumplimiento bajo (menos de 70 %), los RM nuevos y los comentarios sin leer.
- "Leído" saca un comentario de los sin leer; editarlo lo vuelve a mostrar.
- Otro rol recibe 403 en el panel, y otro entrenador o el jugador reciben 403 en el leído.
- `./mvnw clean verify` en verde.

### Fuera de alcance

- Notificaciones o avisos fuera de la app.
- Responder comentarios (sección 5; la excepción de la decisión 123 es solo para los clips).
- Las demás tareas del paso 10.

### Acordado con el usuario (2026-11-30, en el cierre de T82)

- **Comentarios sin leer:** V25 suma `leido_en` al comentario del día. Null es sin leer, y editar un comentario lo vuelve a sin leer. En el panel, "Leído" lo marca con un POST del entrenador.
- **Cumplimiento bajo:** menos de 70 % de series hechas sobre planificadas en la semana, hasta hoy (decisión 76). Sin series planificadas no es bajo.
- **Semana:** la semana ISO, de lunes a hoy (como el progreso de la decisión 76), para quién entrenó, el cumplimiento y los RM nuevos.
- **Lugar:** página nueva "Hoy", primera en el menú del entrenador y su inicio al loguearse. "Jugadores" sigue en el menú.
- **Decisión nueva (125, entra a `DECISIONS.md` al cerrar T83):** panel del entrenador "Hoy / esta semana". `GET /api/entrenador/panel` (solo ENTRENADOR) devuelve en un pedido sus jugadores activos con: si tiene día hoy y si lo entrenó; los días entrenados y planificados de la semana ISO hasta hoy; el cumplimiento de la semana (76), bajo si es menos de 70 %; los RM nuevos de la semana; y los comentarios sin leer. El comentario del día guarda `leidoEn` (V25): null es sin leer, su entrenador lo marca leído con un POST idempotente y editarlo lo vuelve a sin leer. En la web es la página "Hoy", inicio del entrenador.

## Después: T83–T90 (acordado el 2026-11-30, decisión 123)

El usuario eligió estas funciones de una lista de ideas y respondió cómo hacerlas. Número, riesgo y criterio de cada una en `CURRENT_STATE.md`.

- **Orden:** las rápidas primero. (1) Duplicados (T82, hecha). (2) Panel del entrenador (arriba). (3) Duplicar una semana con progresión. (4) Peso corporal. (5) RPE y cómo llega. (6) Videos del catálogo. (7) Clips de técnica.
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
