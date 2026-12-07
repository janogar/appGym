# Próxima acción

La próxima sesión empieza acá.

## Siguiente tarea: T139 — V35: clips que no se borran con la serie y duran 30 días

Primera tarea del paso 18, "Mis videos" (T139–T142, decisión 158). El paso 17 se cerró con T138 el 2026-12-07.

- **Qué hacer:** migración V35. `clip_tecnica` suma `ejercicio_id` (FK a `ejercicio`), `fecha` (`date`) y `serie_texto`, rellenados desde la serie para los clips existentes. `serie_id` pasa a nullable con `ON DELETE SET NULL` (sin perder el `UNIQUE`). `ClipTecnicaService` guarda esos datos al subir, y el plan sigue mostrando el clip en su serie. `ClipTecnicaService.DIAS_DE_VIDA` pasa de 90 a 30, y el borrado programado borra los clips de más de 30 días. `UnificacionEjercicioService` pasa también `clip_tecnica.ejercicio_id` (decisión 81).
- **Archivos:** `src/main/resources/db/migration/V35__*.sql` (nueva), `model/ClipTecnica.java`, `service/ClipTecnicaService.java`, `service/BorradoProgramadoService.java` (solo si el plazo no sale de `DIAS_DE_VIDA`), `service/UnificacionEjercicioService.java`; tests: `MigracionClipsTecnicaTest.java` (o uno nuevo para V35), `controller/ClipTecnicaControllerTest.java`, `service/UnificacionEjercicioServiceTest.java`, `service/BorradoProgramadoServiceTest.java` / `BorradoProgramadoIntegracionTest.java`.
- **Terminado cuando:** tests de migración (relleno de ejercicio, fecha y serie para clips existentes), de servicio y de API en verde. Quitar la serie (o el ejercicio, el día o la semana) conserva el clip. La unificación lo mueve al ejercicio que queda. El borrado programado borra a los 30 días. `./mvnw clean test` en verde.
- **Fuera de alcance:** los endpoints `GET /api/jugadores/{id}/clips` y `…/enlace` (T140), la web (T141), los avisos push (paso 19).
- **Decisión nueva:** la 158 entra a `DECISIONS.md` al cerrar el paso (T142), con lo acordado abajo. Cambia la 131: los clips duran 30 días, no 90.
- **Siguiente:** T140 (endpoints de la lista y el enlace).

### Acordado con el usuario (2026-12-07, en el cierre de T138)

- **Decisión asociada:** 158 (texto en "Decisiones propuestas" de `docs/CURRENT_STATE.md`, pasos 17 a 19, ya ajustado a 30 días).
- **Respuestas del usuario a las preguntas 5–7:**
  5. **El clip deja de borrarse cuando el entrenador quita la serie** (`serie_id` → `ON DELETE SET NULL`) y queda en el historial.
  6. **Todos los clips duran 30 días desde que se suben**, estén o no en el plan (no 90, ni tres meses de calendario). Cambia la 131 (`DIAS_DE_VIDA` = 30). "Mis videos" muestra los últimos 30 días.
  7. **El entrenador también tiene la vista "Videos"** del jugador (pestaña en `/jugadores/:id`, con el comentario).

## Verificación pendiente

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
