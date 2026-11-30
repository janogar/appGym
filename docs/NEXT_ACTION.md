# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T81: la lista de los buscadores sale corrida en Android

Bug de la versión publicada (`9828d4a`): en Android no se puede agregar un ejercicio a una plantilla. Por la decisión 114 se arregla en `desarrollo` como tarea propia y se publica con otro merge a `main`, con permiso del usuario. Va antes de T80. Riesgo bajo: cambia dónde aparece la lista de los `Select`, no qué muestra ni cómo se elige.

### Causa (vista el 2026-11-29 con la app local a 375 px y en un video del usuario)

- Los `Select` de Mantine 9.8.2 ubican la lista en `bottom` (centrada bajo el campo). `use-popover.mjs` calcula la posición (offset, flip, shift) antes de que el middleware `size` le dé el ancho del campo (`width: 'target'`), con la lista todavía en 0 de ancho: queda con `left` en el centro del campo (`187.5px` a 375 px) y termina en 530 px.
- En Android ese desborde ensancha la página (`innerWidth` pasó de 375 a 530), y el cajón (`width: 100%`) se ensancha con ella: se cortan la X, el campo y las opciones.
- Con el teclado abierto la posición queda fuera de la pantalla (se midió `top: 2848px`) y la lista no se ve; al salir del campo sin elegir, el `Select` borra lo escrito y queda "Elegí un ejercicio".

### Qué hacer

1. Crear un tema de Mantine (en `main.tsx`, o en un `web/src/tema.ts` que importe `main.tsx`; hoy `MantineProvider` no recibe `theme`) con el valor por defecto de `Select`: `comboboxProps: { position: 'bottom-start' }`. La lista arranca en el borde izquierdo del campo y, con su mismo ancho, no se sale de la pantalla. Cubre todos los `Select` (ejercicios en el editor, el alta de RM, el historial y el catálogo; usuarios, plantillas, progreso).
2. Un test que compruebe que un `Select` renderizado con el tema usa `bottom-start` (jsdom no mide el layout: el test cubre la configuración, no la posición).
3. Probar en la web local a 375 px: "+ Ejercicio", escribir "Activación escapular"; la lista alineada con el campo e `innerWidth` en 375.
4. Con permiso del usuario, merge a `main` y deploy (decisiones 42 y 114). `desarrollo` tiene `a72a44e` (reemplazar y crear ejercicios, bloques en recuadros, series por tiempo) sin publicar: un fast-forward lo publicaría también. Preguntar al usuario si va junto.

### Archivos

- `web/src/main.tsx` (o `web/src/tema.ts` nuevo) y su test.
- `docs/CURRENT_STATE.md` y `docs/NEXT_ACTION.md` al cerrar.

### Terminado cuando

- A 375 px, la lista de "+ Ejercicio" queda alineada con el campo y la página no se ensancha.
- `./mvnw clean verify` en verde.
- El usuario lo prueba en su Android sobre el servidor: con el teclado abierto ve la lista y elige "Activación escapular". Si con el teclado sigue sin verse, eso pasa a una tarea aparte.

### Fuera de alcance

- Que el `Select` no borre lo escrito al salir sin elegir, o cambiar el aviso "Elegí un ejercicio".
- Lo de "Sin paso asignado" y el paso 10.

### Avance (2026-11-29)

- Hecho: `web/src/tema.ts` (tema de Mantine con `comboboxProps: { position: 'bottom-start' }` por defecto en `Select`), pasado a `MantineProvider` en `main.tsx`, y su test en `tema.test.tsx` (abre un `Select` con el tema y mira `data-position`). `./mvnw clean verify` en verde: 753 del backend y 277 de Vitest.
- Probado en la web local a 375 px (PostgreSQL descartable, entrenador de prueba): en "+ Ejercicio", con "Activación escapular", la lista arranca en el borde del campo (izquierda 16 px, 343 de ancho, igual que el campo), `innerWidth` y `scrollWidth` quedan en 375, y se elige "ACTIVACION ESCAPULAR CON BANDA".
- Falta: con permiso del usuario, merge a `main` y deploy (punto 4; preguntar si `a72a44e` va junto), y la prueba del usuario en su Android con el teclado abierto.

## Después: T80, definir el paso 10

El paso 9 terminó con T74 y la hoja de ruta no tiene paso 10 (decisión 115). Proponer al usuario y acordar qué entra (lo de "Sin paso asignado", como instalar en Android y la limpieza interna, o funciones de la sección 6 según lo que pidan los jugadores), en qué orden y la lista de tareas con riesgo y criterio; con el acuerdo, la fila del paso 10 y su lista en `CURRENT_STATE.md` y la decisión nueva al final de `DECISIONS.md`. Sin código ni merge.

### Ya acordado que entra al paso 10 (2026-11-29): detectar ejercicios duplicados

El usuario pidió detectar ejercicios que son el mismo escrito de otra forma, también al crear uno. T80 le pone número, orden, riesgo y criterio; lo de abajo ya está decidido.

- **Medido en `ejercicios.csv` (530 filas):** normalizando, 30 grupos con 65 ejercicios iguales ("ARRANQUE DE FUERZA / ARRANQUE DE FZA / ARRANQUE FZA", "ABD C/DISCO / ABDOMINALES C DISCO / ABDOMINALES CON DISCO"). Por similitud, unos 100 pares más con plurales y errores de tipeo ("ATRANQUE", "ALTOS AL CAJON"), pero también falsos parecidos: "ACT ESCAPULAR SENTADO" y "ACOSTADO", "TIRON + ARRANQUE" y "TIRON DE ARRANQUE", "SALTOS VALLAS" y "SALTOS VALLAS 4 A". Por eso nada se une solo: la app sugiere y el ADMIN unifica con lo de la decisión 81.
- **Normalizar en `EjercicioService`:** sin tildes ni mayúsculas, signos como espacios salvo el `+` (une ejercicios: cuenta), abreviaturas del gimnasio escritas completas (ABD, FZA, C/, MANC, ACT, COLG, POT, CAB, EXT, LAT…), plural a singular y sin "de", "con", "al", "el", "la". Similitud de texto en memoria sobre el catálogo (unos 500): sin `pg_trgm` ni servicios externos.
- **Sin IA** (elegido por el usuario): ni en la app ni para la limpieza del catálogo.
- **Al crear y al editar se bloquea la coincidencia exacta normalizada** (elegido por el usuario): 409 como el nombre repetido de hoy, con el nombre del que ya existe. Lo que solo se parece no bloquea: se avisa.
- **`GET /api/ejercicios/similares?nombre=…`:** los más parecidos del catálogo activo con su puntaje. La web los muestra en el cajón de alta mientras se escribe ("¿Es alguno de estos?"), con elegir el existente o crear igual.
- **`GET /api/ejercicios/duplicados` (ADMIN):** grupos sospechosos. En el catálogo del ADMIN, "Posibles duplicados" con el botón Unificar de T61; así se limpian también los grupos actuales.
- **Decisión nueva (número al cerrar la tarea, hoy sería la 123), amplía la 18:** el nombre de un ejercicio es único también después de normalizarlo (tildes, mayúsculas, signos salvo `+`, abreviaturas, plurales y palabras de unión); los nombres solo parecidos se avisan y no se bloquean; la detección no usa IA ni servicios externos.
- **Catálogo ya limpio (V24, 2026-11-29):** a pedido del usuario se borraron 99 ejercicios iniciales repetidos (72 grupos revisados con él, ninguno en uso) y `ejercicios.csv` quedó en 431. Quedaron sin tocar, por dudosos: "TIRON + ARRANQUE" y "TIRON DE ARRANQUE" (y SALIDA), "FLEX CADERA" y "FLEXIONES DE CADERA", los que traen la dosis en el nombre ("SALTOS VALLAS 4 A", "BICEPS C/MANC 8 A", "…6/6", "…CORTITOSX4"), "PAUSA RODILLAS" y "PAUSA 2\" EN LA RODILLA", "+ METIDAS" y "+ METIDAS DE ARRANQUE", "ARRANQUE DE FZA + SENTADILLA" y "+ SENTADILLA DE ARRANQUE", y "ACT ESCAPULAR (VIDEO 1)" y "ACTIVACION ESCAPULAR VIDEO". Esos y los que choquen después con la regla nueva no se bloquean ni se renombran solos: quedan en "Posibles duplicados" hasta que el ADMIN los unifique.

### Ya acordado que entra al paso 10 (2026-11-30): funciones nuevas

El usuario eligió estas funciones de una lista de ideas y respondió cómo hacerlas. T80 les pone número, riesgo y criterio. Varias tocan la sección 6 (videos) y las decisiones 13 y 46, así que llevan su decisión nueva.

- **Orden:** las rápidas primero. (1) Duplicados (arriba). (2) Panel del entrenador. (3) Duplicar una semana con progresión. (4) Peso corporal. (5) RPE y cómo llega. (6) Videos del catálogo. (7) Clips de técnica.
- **Panel del entrenador "Hoy / esta semana":** en una sola pantalla, quién entrenó y quién no, el cumplimiento bajo, los RM nuevos y los comentarios sin leer. Junta datos que ya existen.
- **Duplicar una semana con progresión:** al duplicar, las series en % suben puntos de % (por ejemplo +2,5) y las de kilos fijos suben kg (por ejemplo +5). El entrenador elige cuánto, en la plantilla y en el plan asignado.
- **Funciones por jugador:** el entrenador activa por jugador el peso corporal, el RPE con el cómo llega y los clips de técnica. Falta decidir si arrancan apagadas.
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
- **Queda para T80:** si las funciones por jugador arrancan apagadas; los límites del clip (propuesta: 30 s y 100 MB); medir cuánto tarda en subir un clip de 30 MB por Funnel desde el celular, antes de los clips; y si el entrenador comenta un clip, que cambia la regla de comentarios sin respuesta (sección 5).

## Verificación pendiente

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
