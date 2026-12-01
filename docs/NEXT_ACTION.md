# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T94: Bloques como recuadro ("+ Bloque", "+ Ejercicio al bloque", mover y deshacer un bloque, "Sacar del bloque")

Tercera tarea del paso 11 (decisiones 133 y 135; lista en `CURRENT_STATE.md`). Riesgo medio. Backend y web.

### Qué hacer

1. Backend (plantillas y planes asignados, sin migración: sigue usando `combinadoConAnterior`, decisión 121):
   - Agregar un ejercicio al final de un bloque existente (aunque haya ejercicios debajo), mover un bloque entero y deshacer un bloque (dejando sus ejercicios sueltos), respetando permisos y errores de la edición (decisiones 71 y 73) y devolviendo el recurso completo.
   - Al mover un ejercicio (Subir / Bajar): dentro del bloque lo mueve sin sacarlo; en el borde del bloque lo saca del bloque (reemplaza la regla anterior de la decisión 121).
   - Conservar las rutas `unir` y `separar` existentes aunque la web deje de usarlas.
   - Actualizar `web/src/api/esquema.ts` con los endpoints nuevos.
2. Web (`EditorPlantilla`, `EditorPlanAsignado`, `RecuadroBloque` y `bloques.ts`):
   - En cada día, mostrar abajo `+ Ejercicio` y `+ Bloque`. `+ Bloque` abre el cajón de agregar en modo bloque: con "Agregar y seguir" (134) los ejercicios van uno tras otro al mismo bloque, y "Terminar bloque" lo cierra.
   - Cada bloque de 2+ ejercicios se ve como un recuadro con `+ Ejercicio al bloque` y un menú `⋯` con Subir, Bajar y "Deshacer bloque". Un bloque de un solo ejercicio se ve como ejercicio suelto.
   - El menú de un ejercicio dentro de un bloque ofrece "Sacar del bloque" en lugar de "Unir con el anterior" y "Separar".
3. Tests unitarios y de API (plantillas y planes asignados) y tests de Vitest que armen un día con dos bloques sin usar "Unir", muevan/deshagan bloques y saquen ejercicios del bloque.

### Archivos

- `src/main/java/com/entrenamiento/app_entrenamiento/service/EdicionPlantillaService.java`
- `src/main/java/com/entrenamiento/app_entrenamiento/service/EdicionPlanAsignadoService.java`
- `src/main/java/com/entrenamiento/app_entrenamiento/controller/PlantillaController.java`
- `src/main/java/com/entrenamiento/app_entrenamiento/controller/PlanAsignadoController.java`
- `src/test/java/com/entrenamiento/app_entrenamiento/service/EdicionPlantillaServiceTest.java`
- `src/test/java/com/entrenamiento/app_entrenamiento/service/EdicionPlanAsignadoServiceTest.java`
- `src/test/java/com/entrenamiento/app_entrenamiento/controller/EdicionPlantillaControllerTest.java`
- `src/test/java/com/entrenamiento/app_entrenamiento/controller/PlanAsignadoControllerTest.java`
- `web/src/api/esquema.ts`
- `web/src/bloques.ts`
- `web/src/paginas/RecuadroBloque.tsx`
- `web/src/paginas/EditorPlantilla.tsx`
- `web/src/paginas/EditorPlanAsignado.tsx`
- `web/src/paginas/EditorPlantilla.test.tsx`
- `web/src/paginas/EditorPlanAsignado.test.tsx`

### Terminado cuando

- Un día con dos bloques se arma sin "Unir", usando `+ Bloque`, `+ Ejercicio al bloque`, mover/deshacer bloque y "Sacar del bloque" (en plantillas y en planes asignados).
- Tests de API, servicios y Vitest, y `./mvnw clean verify`, en verde.

### Fuera de alcance

- Migraciones de base de datos.
- Series a repeticiones máximas (T95), RM base/estimado (T96) ni notación escrita (T97–T98).

## Verificación pendiente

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
