# Próxima acción

La próxima sesión empieza acá.

## Siguiente tarea: T118 — Cierre del paso 13: merge a `main`, deploy y prueba a mano

El paso 13 (T108–T118, decisiones 145–149) está en `CURRENT_STATE.md`. T108–T117 se hicieron el 2026-12-02.

- **Qué hacer:** pedir permiso al usuario para mergear `desarrollo` a `main` (fast-forward, decisión 130), desplegar en el servidor y recorrer con el usuario a mano en la web de escritorio y en el celular las verificaciones pendientes del paso 13 (T108–T117). Al cerrar T118, mover la lista de tareas del paso 13 de `CURRENT_STATE.md` a `HISTORIAL.md` dejando solo la fila del paso 13 en la hoja de ruta.
- **Archivos:** ninguno de código; al cerrar, `docs/CURRENT_STATE.md`, `docs/HISTORIAL.md`, `docs/NEXT_ACTION.md` y `docs/SESSION_LOG.md`.
- **Decisión nueva:** ninguna.
- **Terminado cuando:** `main` desplegado con el paso 13 y probado a mano con el usuario en el celular y en la web de escritorio (cada punto de T108–T117 verificado o anotado si aparece algo).
- **Fuera de alcance:** cambios nuevos de código no ligados al cierre o deploy, y la prueba manual completa de toda la app (T107, último paso).

## Después de T118: T119 — Asignar una plantilla copia los bloques

Primera tarea del paso 14. Los pasos 14 a 16 (minutos, bloques con vueltas, plan cerrado por ejercicio y circuitos; T119–T134, decisiones 150–154) se planificaron el 2026-12-03 y están en `CURRENT_STATE.md`.

- **Qué hacer:** en `PlanAsignado.desde` (`src/main/java/.../model/PlanAsignado.java`), copiar `combinadoConAnterior` de cada `PlantillaEjercicio` al `PlanAsignadoEjercicio` (con `combinarConAnterior`). Hoy un bloque de la plantilla llega suelto al plan del jugador, y los bloques con vueltas (151) y los circuitos (153) dependen de que se copie. Ver si duplicar una semana del plan asignado ya lo copia.
- **Archivos:** `model/PlanAsignado.java` y un test de API de la asignación (por ejemplo en el test de `POST /api/plantillas/{id}/asignaciones`).
- **Decisión nueva:** ninguna (la 121 ya dice que el dato se copia al asignar).
- **Terminado cuando:** un test de API asigna una plantilla con un bloque y el plan asignado lo trae con los mismos `combinadoConAnterior`; `./mvnw clean test` en verde; se quita de "Sin paso asignado" (ya quitado al planificar) y se marca hecha en `CURRENT_STATE.md`.
- **Fuera de alcance:** los planes ya asignados con bloques perdidos no se corrigen solos (se pueden volver a unir desde el editor o reasignar).
- **Siguiente:** T120 (minutos, decisión 150).

## Verificación pendiente

- **Cursor en el primer renglón con error al corregir escritura (T117).** Lo cubren los tests de Vitest en `EditorPlantilla.test.tsx`; no se vio a mano en el navegador ni en el celular que en "Importar escritura", al tocar `"Corregir el texto"` sobre un renglón `⚠`, vuelva al paso de escribir con el foco en el `Textarea` y el cursor al principio del primer renglón con error.

- **"Mi plan" vuelve a la semana y al día (T116).** Lo cubren los tests de Vitest en `rutas.test.tsx`; no se vio a mano en el navegador ni en el celular que abrir un día en `/plan`, ir a otra página y volver desde `"Mi plan"` deje la misma semana y el mismo día (con la posición), ni que cerrar el día y volver no lo abra.

- **Día empezado en el botón del plan (T115).** Lo cubren los tests de Vitest en `rutas.test.tsx` y `JugadorEntrenador.test.tsx`; no se vio a mano en el navegador ni en el celular que un día con algunas series hechas muestre `"<hechas>/<total>"`, sin hechas `"Pendiente"` y con todas `"Completo"`.

- **Día sin nombre sin "·" colgado (T114).** Lo cubren los tests de Vitest y `pdfDia.test.ts`; no se vio a mano en el navegador ni en el celular que un día sin nombre muestre `"mié 2/12"` (sin `" · "`) en el botón del día, el título del día, el cajón de mover día y el PDF.

- **Singular/plural de "rep"/"reps" y "1 serie" en el plan (T113).** Lo cubren los tests de Vitest; no se vio a mano en el navegador ni en el celular que 1 repetición muestre "1 rep", varias "5 reps" / "Hecho: 8 reps" (en `/plan`, `/jugadores/:id/plan` y el PDF) y que marcar 1 sola serie pregunte "¿Marcar hecha 1 serie…".

- **Modo recordado en "+ Ejercicio" (T110).** Lo cubren los tests de Vitest; no se vio a mano en el navegador ni en el celular que cambiar a "Usar los controles", cerrar y volver a abrir "+ Ejercicio" (y recargar) deje los controles, ni volver a "Escribir las series".

- **Enter desde las series a la carga elegida (T112).** Lo cubren los tests de Vitest; no se vio a mano en el navegador ni en el celular que en "+ Ejercicio" (controles), "+ Varias" y editar serie Enter pase directo a "Porcentaje" o "Kilos" y que con "Sin carga" muestre "Listo" y guarde.

- **El "3x280" (T111).** No se reprodujo con tests: Enter en "Series × repeticiones" con lo escrito válido, inválido, sin ejercicio y con el desplegable de "Ejercicio" abierto. Tras T112, ver a mano en el celular que "3x2", Enter y "80" dejen el 80 en "Porcentaje".

- **Orden del buscador (T109).** Lo cubren los tests de Vitest; no se vio a mano con el catálogo real que "sentadilla", "cargada de potencia" y "saltos al cajon" dejen primero el ejercicio de ese nombre en "+ Ejercicio" y que Enter lo elija, ni el orden en los otros buscadores.

- **Login después de "Salir" (T108).** Lo cubren los tests de Vitest; no se vio a mano en el celular que, tras "Salir" desde `/plan?dia=…`, otro usuario entre a su inicio.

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
