# Estado actual

En qué punto está el proyecto. Se actualiza al cerrar cada tarea, en el mismo commit.

**Última actualización:** 2026-12-03, se planificaron los pasos 14 a 16 (minutos, bloques con vueltas, plan cerrado por ejercicio y circuitos; decisiones 150–154, T119–T134); siguiente: T118, y después T119.

## Resumen

- **Paso actual:** 13 (arreglos tras usar el paso 12). El paso 12 terminó con T106 el 2026-12-02. Después vienen los pasos 14, 15 y 16, planificados el 2026-12-03.
- **Tarea actual:** T118, cierre del paso 13: merge a `main` con permiso, deploy y prueba a mano de T108–T117 (ver `NEXT_ACTION.md`). Después, T119 (primera del paso 14).
- **Rama de trabajo:** `desarrollo`. Al cerrar los pasos 4 (T22) y 5 (T40) se mergeó a `main` por fast-forward (decisión 42). El push de T40 (2026-11-28) desplegó con `deploy.yml` lo del paso 5; el 2026-11-29 se confirmó en el servidor que la app arrancó con V1–V21. Desde el 2026-11-29 se publica con HTTPS por Tailscale Funnel en `https://erreme.tail7a67d4.ts.net` (decisión 101). Al cerrar el paso 8 (T63) se mergeó por fast-forward (`d71b659`, 2026-11-29) y se desplegó la web; un bug que impida usarla se publica con otro merge (decisión 114). El arreglo de la decisión 103 se publicó así (`687803c`), y sobre esa versión el usuario probó los tres roles a mano: la v1 está cerrada. Al cerrar el paso 9 (T74) se mergeó por fast-forward (`9828d4a`, 2026-11-29) y se desplegó con V22 y V23. El 2026-11-30, con aprobación del usuario, se mergeó `desarrollo` a `main` (fast-forward) y se desplegó T82–T87: `main` y el servidor en `4fe8c03`, base en V27; la decisión 130 levantó la 42 (cada merge a `main` sigue pidiendo aprobación). El 2026-12-01 (T90), con aprobación del usuario, `main` pasó a `9a1c108` (fast-forward) con T88–T91 y se desplegó. El 2026-12-02 (T100), `main` pasó a `09fbb57` (fast-forward) con el paso 11 (V29–V31), y después a `cb6b045` con el paso 12 (sin migraciones), desplegado y probado en el celular (T106).
- **Tests:** 892 del backend y 430 de Vitest (30 archivos) con `./mvnw clean verify` (2026-12-02, T117), todos en verde; ver en "Sin paso asignado" los timeouts de Vitest con carga y el test de zona horaria de T24 (Testcontainers, necesita Docker).
- **La app hoy:** API REST sobre PostgreSQL, sin interfaz (decisión 48): access token JWT (`Bearer`, 15 minutos, `POST /api/auth/login`) y refresh token de 7 días con rotación (`POST /api/auth/refresh` y `/logout`, T16) en una cadena `STATELESS`; desde T43 el refresh token viaja solo en la cookie `refresh_token` (`HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/auth`), que crean login, refresh y `POST /api/yo/password`, leen refresh y logout y borran un refresh fallido y el logout (decisiones 88 y 92); HTTP Basic se quitó en T15. Tiene `GET /api/yo`, el registro con código de invitación (T17: crea solo jugadores) y los códigos del entrenador, los jugadores (T4), el catálogo de ejercicios (T5) y los RM (T9); la lectura y edición del plan, la configuración de ejercicios, los resultados y el progreso del modelo viejo de días (T6–T9, T11) se borraron en T33. Thymeleaf se eliminó en T13. Desde T14, el rol ADMIN existe y el primer ADMIN se crea desde `ADMIN_EMAIL` y `ADMIN_PASSWORD`; no hay usuarios con contraseña fija. Desde T18, el ADMIN lee los datos de cualquier jugador (no los edita) y da de alta entrenadores (`POST /api/entrenadores`). Desde T19, cada usuario cambia su contraseña (`POST /api/yo/password`), el ADMIN la resetea (`POST /api/usuarios/{id}/reset-password`) y con `debeCambiarPassword=true` todo `/api/**` da 403 salvo el cambio y el logout. Desde T20, 5 logins fallidos seguidos bloquean 15 minutos y el ADMIN bloquea y desbloquea usuarios; un bloqueado no loguea ni renueva tokens. Desde T21, los logins fallidos, los bloqueos y desbloqueos, los resets de contraseña y las altas de RM quedan en la auditoría, que lee solo el ADMIN (`GET /api/auditoria`). Desde T23, la base rechaza un email repetido (sin distinguir mayúsculas) o nulo, y el alta que choca da 409. Desde T24, las fechas de "hoy" salen de `app.zona-horaria` (`ZONA_HORARIA`, por defecto `America/Argentina/Buenos_Aires`) y no de la zona del servidor. Desde T25, el entrenador crea y lee sus plantillas del modelo nuevo (`/api/plantillas`, tablas de V9), con series en % del RM, kilos fijos o sin carga; el ADMIN las lee todas. Desde T26, el entrenador edita sus plantillas (agregar, quitar, mover y modificar semanas, días, ejercicios y series) y las borra; V10 difiere los `UNIQUE` de orden para renumerar (decisión 71). Desde T27, el entrenador asigna una plantilla a uno o varios de sus jugadores (`POST /api/plantillas/{id}/asignaciones`): cada uno recibe una copia independiente (tablas de V11) y su plan activo anterior se desactiva (decisión 72). Desde T28, el jugador, su entrenador y el ADMIN leen el plan asignado (`/api/jugadores/{id}/plan`, `/planes` y `/planes/{planId}`) con la fecha de cada día y los kilos de cada serie según el RM de esa fecha, y el entrenador edita su contenido sin tocar la plantilla; un plan inactivo no se edita (decisión 73). Desde T29, el jugador y su entrenador mueven días del plan asignado (decisión 74). Desde T30, el jugador registra, edita y borra el resultado de cada serie del plan asignado (`…/planes/{planId}/series/{serieId}/resultado`, tabla de V13); el RM sube solo con una serie de 1 repetición, y la lectura del plan marca cada serie como hecha (decisión 75). Desde T31, el progreso de un plan (cumplimiento y volumen por semana ISO) y el historial con peso máximo de un ejercicio salen del plan asignado (decisión 76). Desde T32, el jugador comenta cada día del plan asignado (`…/planes/{planId}/dias/{diaId}/comentario`, tabla de V14) y su entrenador y el ADMIN lo leen con el plan (decisión 77). Desde T33, el modelo viejo de días no existe (entidades, endpoints y tablas, borradas por V15 sin migrar datos) y un jugador nuevo nace sin plan hasta que su entrenador le asigne uno (decisión 78). Desde T34, el jugador edita y borra sus RM (`PUT` y `DELETE /api/jugadores/{id}/rm/{rmId}`, sin plazo) y cada edición y borrado queda en la auditoría (`EDICION_RM` y `BORRADO_RM`, V16; decisión 79). Desde T35, cada ejercicio guarda su creador y si está activo (V17): crean el ENTRENADOR y el ADMIN, editan (`PUT /api/ejercicios/{id}`) y borran sin uso (`DELETE`) su creador o el ADMIN, y el ADMIN desactiva y reactiva (`POST …/desactivar` y `…/reactivar`); un ejercicio usado no se borra (409); el listado trae solo los activos salvo con `incluirInactivos`; uno desactivado no se agrega a plantillas ni planes ni se asigna dentro de una plantilla (409), y lo que ya existe lo sigue mostrando; el borrado, la desactivación y la reactivación quedan en la auditoría (decisión 80). Desde T36, el ADMIN unifica un ejercicio duplicado con el que queda (`POST /api/ejercicios/{id}/unificar`): plantillas, planes asignados, resultados y RM del duplicado pasan al que queda sin cambiar peso, repeticiones ni fechas, el duplicado queda desactivado y la unificación queda en la auditoría (`UNIFICACION_EJERCICIO`, V18; decisión 81). Desde T37, su entrenador o el ADMIN desactivan y reactivan a un jugador (`POST /api/jugadores/{id}/desactivar` y `…/reactivar`, idempotentes): queda con `activo` en false y `fechaDesactivacion` (V19), se revocan sus refresh tokens, no loguea ni renueva, su entrenador y el ADMIN lo siguen leyendo y toda escritura sobre él da 409 hasta reactivarlo; `UsuarioResponse` trae `activo`, el listado incluye a los desactivados y las dos acciones quedan en la auditoría (decisión 82). Desde T38, el ADMIN reasigna un jugador a otro entrenador (`POST /api/jugadores/{id}/reasignar`): su historial sigue con él, el nuevo lo lee y escribe y el anterior deja de verlo; da de baja y reactiva entrenadores (`POST /api/entrenadores/{id}/desactivar` y `…/reactivar`, idempotentes), solo sin jugadores activos (409): la baja revoca sus refresh tokens y sus códigos pendientes y deja sus plantillas inactivas (`activa` en `PlantillaResponse`), que el ADMIN pasa a otro entrenador activo (`POST /api/plantillas/{id}/transferir`); `UsuarioResponse` trae `entrenadorId`, y la baja, la reactivación y la reasignación quedan en la auditoría (V20; decisión 83). Desde T42, `web/` tiene la base de la web (React + Vite + TS con Mantine, una página de prueba): `./mvnw package` la arma y la mete en el jar, y Spring la sirve en `/` con el fallback a `index.html` para las rutas que no son de `/api/**` (decisión 87). Desde T44 tiene el cliente HTTP (decisión 93), y desde T45 login, recuperación de la sesión al recargar, cambio de contraseña (obligatorio y voluntario), menú por rol con `AppShell`, botón de tema, logout y páginas de 403 y 404 (decisión 94). Desde T46, `/registro?codigo=…` registra un jugador con el código precargado y entra solo. Desde T47, cada día del plan asignado trae `movidoPorEntrenador`, y los records anidados de los DTO tienen su propio schema en OpenAPI (decisión 95). Desde el cierre del paso 8 (T63) la web cubre los tres roles, se instala como PWA sin service worker (decisión 113) y está publicada en el servidor.

## Hoja de ruta

Antes era la sección 7 de `ARQUITECTURA.md` (hoy `DECISIONS.md`). Los números de paso son estables.

| Paso | Contenido | Estado |
|---|---|---|
| 1 | Documento de arquitectura (`DECISIONS.md`) | ✅ Hecho |
| 2 | PostgreSQL + Flyway | ✅ Hecho (`503cadc`) |
| 3 | API REST (`/api/**`) sobre el modelo actual: lógica de los controllers a services, con tests, y eliminar Thymeleaf cuando la API la cubra | ✅ Hecho (T0–T13) |
| 4 | Seguridad: JWT, refresh, roles (ADMIN), invitaciones, contraseñas temporales, auditoría | ✅ Hecho (T14–T22) |
| 5 | Endpoints REST por recurso para el resto del modelo de la v1 | ✅ Hecho (T23–T40) |
| 6 | ~~Eliminar Thymeleaf~~: absorbido por el paso 3. El número se conserva. | — |
| 7 | ~~Cliente de consola~~: descartado (decisión 67). El número se conserva. | — |
| 8 | Web con framework, pensada para celular (decisiones 44 y 67); único cliente de la v1, después del paso 5 | ✅ Hecho (T41–T64) |
| 9 | Backups fuera del servidor, Android, arreglos que ve el usuario y mejoras pedidas tras usar la v1 (decisiones 115 y 116) | ✅ Hecho (T65–T79) |
| 10 | Duplicados, panel del entrenador, progresión, funciones por jugador (peso corporal, RPE, clips de técnica) y videos del catálogo | ✅ Hecho (T80–T91) |
| 11 | Armado rápido de planes: editor más rápido, Enter y "Agregar y seguir", bloques como recuadro, series a repeticiones máximas, RM base y estimado, notación escrita, "Importar escritura" de un día y vocabulario aprendido (decisiones 133–140) | ✅ Hecho (T92–T100) |
| 12 | Arreglos tras usar el paso 11: "Bloque terminado" incompleto, cerrar el día tocándolo, volver a la app en el mismo lugar del plan y unir ejercicios sueltos en un bloque desde el editor | ✅ Hecho (T101–T106) |
| 13 | Arreglos tras usar el paso 12: login que vuelve a la página del usuario anterior, orden del buscador de ejercicios, modo del cajón "+ Ejercicio", Enter después de las series y detalles de textos y del plan | 🔄 En curso (T108–T118; decisiones 145–149) |
| 14 | Minutos en las series (`Bici 5m`) y bloques con vueltas en la escritura (`Bloque X3`, una serie por renglón); arreglo de los bloques que se pierden al asignar una plantilla | ⏳ Pendiente (T119–T123; decisiones 150 y 151) |
| 15 | Plan cerrado por ejercicio: cada ejercicio se abre al tocarlo, y un bloque abre una sola tabla con todos sus ejercicios | ⏳ Pendiente (T124–T127; decisión 152) |
| 16 | Circuitos: grupo con vueltas fijas o libres, cronómetro que sube y "+ Vuelta"; un día con plan y circuito o solo circuito | ⏳ Pendiente (T128–T134; decisiones 153 y 154) |
| Último | Prueba manual de toda la app con el usuario, después del último paso de la hoja de ruta (sigue siendo el último aunque se sumen pasos; pedida el 2026-12-02) | ⏳ Pendiente (T107) |

## Paso 13: tareas

Definido el 2026-12-02 a partir de una prueba de la web que reportó el usuario. Empieza después de T106 (cierre del paso 12). Cada tarea de código es un commit que pasa `./mvnw test` y, como todas tocan la web, `./mvnw verify`. Las decisiones 145–149 se aprobaron ese día y están en `DECISIONS.md`.

### Problemas reportados (2026-12-02)

1. **Login después de "Salir":** el usuario siguiente entra a la última página del anterior (pasó tres veces). Si es de otro rol, termina en "No tenés permiso para ver esto"; si es otro jugador, en el `?dia=` de otra persona.
2. **Buscador de ejercicios:** el nombre exacto no sale primero. "sentadilla" deja SENTADILLA 8.ª, y "saltos al cajon" y "cargada de potencia" eligen otro ejercicio (Enter toma el primero).
3. **Cajón "+ Ejercicio":** vuelve al modo escrito cada vez que se abre.
4. **Enter en "Series × repeticiones":** pasa al selector "% del RM" y no a "Porcentaje". Una vez no movió el foco y quedó "3x280" (el % se escribió en las series).
5. **"5 rep" y "8 rep"** en singular, en el cajón y en "Hecho".
6. **Un día sin nombre** se ve como "mié 2/12 ·", con el punto colgado.
7. **El día sigue "PENDIENTE"** con 13 de 22 series hechas.
8. **"Mi plan" desde el menú** abre el plan sin el día abierto; recargar y "atrás" sí lo recuperan.
9. **"Corregir el texto"** (revisión de "Importar escritura") no deja el cursor en el renglón con error.

### Lo que se vio en el código

- **1.** `salir` (`web/src/sesion/ProveedorSesion.tsx`) borra el token, pone `sin-sesion` y después navega a `/login`. Entre el `setSesion` y el `navigate`, `RequiereSesion` vuelve a renderizar la ruta abierta sin sesión y hace `<Navigate to="/login" state={{ desde: <ruta actual> }}>`; `Login.tsx` usa ese `desde` al entrar, sin mirar quién entra. Es la causa probable; T108 la confirma con un test.
- **2.** `filtroEjercicios` (`web/src/busqueda.ts`) solo filtra con `coincide` y deja el orden de las opciones (alfabético, `porNombre`); no hay ranking. "SENTADILLA" queda detrás de "SENTADILLA 4/3/3/2/2…", "SENTADILLA CINTURON RUSO", etc. "saltos" no coincide con "SALTO AL CAJON" (plural) y Enter elige el primero que sí coincide.
- **3.** `useState(true)` del modo escrito en el cajón de "+ Ejercicio" (`EditorPlantilla.tsx`, `escrito` / "Usar los controles"): no recuerda la elección. La 138 dice que los controles son "alternativa", sin decir qué recuerda.
- **4.** La cadena de Enter de la 134 es Series → **Carga** (`SegmentedControl`, `enfocarRadio`) → % o kilos: hoy hace lo que dice la decisión, y lo que pide el usuario la cambia. El "3x280" es otro problema: el foco no salió del campo de series. T111 no lo reprodujo con tests (ver su fila).
- **5.** `' rep'` fijo en `Plan.tsx` (`Planificado`), `formatoPlan.ts` ("Hecho: N rep") y `pdfDia.ts`; `EditorPlantilla.tsx` ya distingue "rep"/"reps". Relacionado: "1 series" en la confirmación de `Plan.tsx` (en "Sin paso asignado").
- **6.** `{fechaCorta(...)} · {dia.nombre}` sin mirar si hay nombre, en `BotonDia`, el título del día y el título del PDF (`Plan.tsx`).
- **7.** `BotonDia` tiene solo dos estados (`estaCompleto` ? "Completo" : "Pendiente").
- **8.** La entrada "Mi plan" de `sesion/menu.ts` va a `/plan` pelado; la 142 guarda la posición en `sessionStorage`, pero `?semana=` y `?dia=` viven solo en la URL, que el menú pierde.
- **9.** "Corregir el texto" (`EditorPlantilla.tsx`, revisión de "Importar escritura") vuelve al paso de escribir sin poner el cursor en el renglón.

### Decisiones

Aprobadas el 2026-12-02, en `DECISIONS.md`:

- **145. Orden del buscador de ejercicios.** Amplía la 116. En los buscadores de ejercicios, primero va el nombre igual a lo escrito (normalizado como la 124: sin tildes ni mayúsculas, plural en singular, abreviaturas completas), después los que empiezan con lo escrito y después el resto, cada grupo en orden alfabético. Enter elige el primero. (T109)
- **146. El cajón "+ Ejercicio" recuerda el modo.** Amplía la 138. El cajón abre en el último modo usado ("Escribir las series" o "Usar los controles"), guardado en el navegador (`localStorage`); la primera vez, escrito. (T110)
- **147. Enter desde las series va a la carga elegida.** Corrige la 134: el selector de carga sale de la cadena de Enter (se cambia tocándolo). Desde "Series × volumen", Enter va a "Porcentaje" o "Kilos" según la carga elegida, y con "Sin carga" guarda. (T112)
- **148. Día empezado.** Amplía la 132. El botón de un día con algunas series hechas muestra "13/22" en lugar de "Pendiente"; sin series hechas, "Pendiente"; con todas, "Completo". (T115)
- **149. "Mi plan" vuelve a la semana y al día.** Amplía la 142. Al entrar a `/plan` sin `?semana=` ni `?dia=` (desde el menú), se recuperan los últimos de esa pestaña (`sessionStorage`, como la posición). Cerrar el día lo borra. (T116)

T108, T111, T113, T114 y T117 son arreglos sin regla nueva.

### Tareas

| Tarea | Riesgo | Contenido | Terminado cuando | Estado |
|---|---|---|---|---|
| T108 | M | Login después de "Salir" (problema 1): reproducir con un test (A sale desde `/plan?dia=…`, entra B de otro rol y otro jugador) y arreglar que `salir` no deje `desde`; el login vuelve a `desde` solo cuando el guardia mandó al login sin que nadie saliera | Tras "Salir", el siguiente entra a su inicio (`/plan`, `/hoy` o `/usuarios`); una sesión vencida sigue volviendo a la ruta pedida; tests de Vitest | Hecho: 2026-12-02. `salir` deja `sin-sesion` con `salio: true` (`contexto.ts`) y `RequiereSesion` manda al login sin `desde` en ese caso; una sesión vencida o una recarga siguen guardando `desde`. 3 tests nuevos en `rutas.test.tsx` (ADMIN y otro jugador tras "Salir" desde `/plan?dia=11`, que fallaban antes del arreglo, y sesión vencida que vuelve a `/usuarios?buscar=ana`). No probado a mano |
| T109 | M | Orden del buscador (decisión 145) en `filtroEjercicios` (`busqueda.ts`), con la normalización de la 124 (ver si ya está en la web o copiarla de `EjercicioService`) | "sentadilla" deja SENTADILLA primera, "cargada de potencia" deja CARGADA DE POTENCIA primera y "saltos al cajon" el que se llama así, y Enter los elige; tests de Vitest en `busqueda.test.ts` y un test del cajón | Hecho: 2026-12-02. `normalizarNombre` en `busqueda.ts` (copia de `NombresEjercicio.normalizar`) y `filtroEjercicios` ordena por igual / empieza con / resto, alfabético en cada grupo, antes de cortar en 20; también entran los iguales o que empiezan con lo escrito ya normalizado. Con la búsqueda vacía, el orden de siempre. Tests en `busqueda.test.ts` y uno de "+ Ejercicio" en `EditorPlantilla.test.tsx`. Enter elige el primero solo en "+ Ejercicio" (ver "Sin paso asignado"). No probado a mano |
| T110 | B | El cajón "+ Ejercicio" recuerda el modo (decisión 146) | Elegir "Usar los controles", cerrar y abrir deja los controles, también tras recargar; tests de Vitest | Hecho: 2026-12-02. `FormularioEjercicio` en `EditorPlantilla.tsx` lee y guarda el modo en `localStorage` (`'editor:modo-ejercicio'`, con `try/catch`; escrito por defecto o ante otro valor). 3 tests nuevos en `EditorPlantilla.test.tsx`; limpieza de `localStorage` y ajuste de reaperturas en `EditorPlantilla.test.tsx` y `EditorPlanAsignado.test.tsx`. No probado a mano |
| T111 | M | Diagnóstico del "3x280": reproducir con un test que Enter en "Series × volumen" no mueva el foco (con lo escrito válido, inválido o con el desplegable del buscador abierto) | Se sabe en qué caso pasa y hay un test que lo reproduce y queda en verde con el arreglo; si no se reproduce, se anota y se cierra sin código | Hecho: 2026-12-02. No se reproduce: 4 tests nuevos en `EditorPlantilla.test.tsx` escriben "3x2", Enter, Enter y "80" con lo escrito válido, inválido o sin ejercicio, y con el desplegable de "Ejercicio" abierto de dos formas; el 80 queda en "Porcentaje". Sin cambios en `EditorPlantilla.tsx`. Causas posibles que jsdom no prueba: Enter con `isComposing` (teclado del celular) o que el navegador no enfoque el radio oculto de "% del RM"; T112 lleva el Enter directo a "Porcentaje". No probado a mano |
| T112 | B | Enter desde las series va a la carga elegida (decisión 147), en "+ Ejercicio", "+ Varias" y editar serie | Enter en las series lleva a "Porcentaje" o "Kilos", o guarda con "Sin carga"; tests de Vitest ajustados a la cadena nueva | Hecho: 2026-12-02. Se quitó `enfocarRadio` y el `ref`/`onKeyDown` del `SegmentedControl` de carga en `EditorPlantilla.tsx`; `CamposCarga` recibe una única `valorRef` para Porcentaje/Kilos, y Enter desde las series en "+ Ejercicio" (controles), "+ Varias" y editar serie pasa directo a ese campo o guarda con "Sin carga" (`enterKeyHint="done"`). Tests ajustados en `EditorPlantilla.test.tsx` y `EditorPlanAsignado.test.tsx`. No probado a mano |
| T113 | B | "rep" / "reps" según el número en `Plan.tsx`, `formatoPlan.ts` y `pdfDia.ts`, y "1 serie" en la confirmación del hecho rápido (sale de "Sin paso asignado") | "1 rep", "5 reps", "Hecho: 8 reps", "¿Marcar hecha 1 serie…"; tests de Vitest | Hecho: 2026-12-02. `conUnidadRep` y `volumenConUnidad` en `formatoPlan.ts`, usados en `hecho`, `Planificado` (`Plan.tsx`) y `pdfDia.ts`; confirmación de 1 serie en `Plan.tsx` pasa a "¿Marcar hecha 1 serie…" y botón "Marcar hecha". Tests actualizados y agregados en `pdfDia.test.ts`, `rutas.test.tsx` y `JugadorEntrenador.test.tsx`. No probado a mano |
| T114 | B | Día sin nombre: sin "·" colgado en el botón del día, el título y el PDF | Un día sin nombre se ve "mié 2/12"; tests de Vitest | Hecho: 2026-12-02. `tituloDia` en `formatoPlan.ts` (omite `" · "` cuando `nombre` falta, es vacío o solo espacios), usado en el título del día, `BotonDia` y el cajón de mover día (`Plan.tsx`) y en `contenidoPdfDia` (`pdfDia.ts`). Tests agregados en `pdfDia.test.ts` y `rutas.test.tsx`. No probado a mano |
| T115 | B | Día empezado (decisión 148) en `BotonDia` | Un día con 13 de 22 series hechas muestra "13/22"; tests de Vitest | Hecho: 2026-12-02. `estadoDia` en `Plan.tsx` reemplaza a `estaCompleto` en `BotonDia`: devuelve `"Pendiente"` sin series hechas, `"<hechas>/<total>"` con algunas hechas y `"Completo"` con todas hechas. Tests actualizados y agregados en `rutas.test.tsx` y `JugadorEntrenador.test.tsx`. No probado a mano |
| T116 | M | "Mi plan" vuelve a la semana y al día (decisión 149), en `/plan` | Abrir un día, ir a otra página y volver con "Mi plan" deja el mismo día; cerrar el día y volver no lo abre; tests de Vitest | Hecho: 2026-12-02. En `Plan.tsx` (`!soloLectura`), se guarda semana/día en `sessionStorage` (`plan:${jugadorId}:${plan.id}`) y al entrar a `/plan` sin `?semana=` ni `?dia=` se recupera antes del montaje (para conservar también el scroll) y se sincroniza la URL con `replace: true`; cerrar el día tocándolo borra el día guardado y deja la semana. Tests en `rutas.test.tsx`. No probado a mano |
| T117 | B | "Corregir el texto" pone el cursor al principio del primer renglón con error (selección en el `Textarea`) | Tras "Corregir el texto", el cursor está en ese renglón; test de Vitest | Hecho: 2026-12-02. En `FormularioImportarEscritura` (`EditorPlantilla.tsx`), `corregir()` calcula el inicio del primer renglón con error en `texto` (`inicioDeLinea`) y al volver a `'escribir'` un `useEffect` enfoca `textoRef` y llama `setSelectionRange(posicion, posicion)`. Tests en `EditorPlantilla.test.tsx`. No probado a mano |
| T118 | M | Cierre del paso: merge a `main` con permiso, deploy y prueba a mano en el celular y en la web de escritorio de los nueve arreglos; mover esta lista a `HISTORIAL.md` | `main` desplegado con el paso 13 y probado a mano | Pendiente |

Orden sugerido: T108 (lleva a otro usuario a datos ajenos; hecha) → T109 (elige mal el ejercicio; hecha) → T111 (hecha) → T112 (hecha) → T110 (hecha) → T113 (hecha) → T114 (hecha) → T115 (hecha) → T116 (hecha) → T117 (hecha) → T118.

## Pasos 14 a 16: pedido del usuario (2026-12-03)

Planificados el 2026-12-03 a partir de un pedido del usuario. Empiezan después de T118 (cierre del paso 13). Cada tarea de código es un commit que pasa `./mvnw test` y, si toca la web, `./mvnw verify`. Las decisiones 150–154 se aprobaron ese día (con el plan) y están en `DECISIONS.md`.

### Pedido

1. **Minutos:** poder escribir `Bici 5m`.
2. **Vueltas en el bloque:** en "Importar escritura", las series se ponen en el bloque y cada renglón lleva solo repeticiones y carga (o tiempo, %, etc.):
   ```
   Bloque X3
   Sentadilla de arranque 4x20kg
   Abdominales con disco 10x10kg
   Activación escapular con mancuernas 6x3kg
   ```
   Un ejercicio suelto sigue con todas sus series: `CARGADA CAB BAJOS 1x3 60% 1x2 70% 3x1 75%`.
3. **Plan cerrado:** en el plan, cada ejercicio no muestra sus series hasta tocarlo; un bloque, al tocarlo, muestra las series de todos sus ejercicios juntas.
4. **Circuitos:** un grupo con un cronómetro que arranca al empezar y un botón para sumar una vuelta cada vez que el jugador termina una vuelta de todos los ejercicios. El entrenador define la cantidad de vueltas o las deja libres. Un día puede tener un plan normal y un circuito, o solo un circuito.

Respuestas del usuario a las dudas (2026-12-03): dentro de `Bloque X3` va una sola serie por renglón; un bloque abierto se ve como una tabla por ejercicio, todo junto (no por vuelta); el cerrado vale para el jugador y el entrenador, y el PDF sigue igual; el circuito no lleva tiempos de trabajo ni de pausa ni avisos, solo el tiempo total y las vueltas.

### Lo que se vio en el código

- **Bloques al asignar:** `PlanAsignado.desde` (`model/PlanAsignado.java`) copia ejercicios y series pero no `combinadoConAnterior`, así que los bloques de la plantilla llegan sueltos al plan del jugador (estaba en "Sin paso asignado", visto en T95). Los bloques con vueltas y los circuitos dependen de eso: va primero (T119).
- **Tiempo:** las series por tiempo ya guardan `segundos` (`@Positive`, sin máximo en la API; `CHECK` de volumen en V11). La notación (`notacionSeries.ts`, regex `VOLUMEN`) y "Series × volumen" (`seriesVolumen.ts`) solo conocen `30s`; los minutos se pueden resolver en la web sin migración.
- **Escritura:** `leerEscritura` (`escrituraDia.ts`) reconoce un renglón `Bloque` (`esBloque`) y `escribirDia` vuelve el día a texto con `agruparEnBloques` (`bloques.ts`). `Bloque X3` se expande en la web a series sueltas.
- **Plan:** `TarjetaEjercicio` (`Plan.tsx`) muestra siempre la tabla de series; `ContenidoDelDia` envuelve cada bloque en `RecuadroBloque` con `BloqueTerminado` al pie. La vista del entrenador es la misma con `soloLectura`.
- **Circuitos:** no hay nada; hace falta guardar en el grupo que es circuito y sus vueltas (V32) y un resultado propio (V33), porque las series del circuito no se marcan una por una.

### Decisiones

Aprobadas el 2026-12-03, en `DECISIONS.md`:

- **150. Minutos en las series.** `5m`, `5min` y `1m30s` en la notación y en "Series × volumen", guardados en segundos; se ven "5 min" y "1 min 30 s". (T120)
- **151. Bloques con vueltas en la escritura.** `Bloque X3` con una serie por renglón, guardado como 3 series iguales por ejercicio; vuelve a texto como `Bloque X3`; el editor muestra "3 vueltas". (T121, T122)
- **152. Plan cerrado por ejercicio.** Ejercicio cerrado con resumen y estado, se abre al tocarlo; un bloque abre una sola tabla con todos sus ejercicios; jugador y entrenador; el PDF no cambia. (T124–T126)
- **153. Circuitos.** Bloque marcado como circuito con vueltas fijas o libres (V32), una serie por ejercicio, `Circuito X5` en la escritura y "+ Circuito" en el editor. (T128, T130, T131)
- **154. Cronómetro y resultado del circuito.** "Empezar", cronómetro que sube, "+ Vuelta" y "Deshacer vuelta", estado en `localStorage`, Wake Lock y resultado guardado (V33) que cuenta para el día, el cumplimiento y el panel. (T129, T132, T133)

T119 es un arreglo sin regla nueva.

### Paso 14: minutos y bloques con vueltas en la escritura

| Tarea | Riesgo | Contenido | Terminado cuando | Estado |
|---|---|---|---|---|
| T119 | M | Asignar una plantilla copia los bloques: `PlanAsignado.desde` copia `combinadoConAnterior` de cada ejercicio | Test de API: asignar una plantilla con un bloque deja el bloque igual en el plan asignado; sale de "Sin paso asignado" | Pendiente |
| T120 | B | Minutos (decisión 150) en `notacionSeries.ts` (`leerNotacion`, `escribirNotacion`, `describirParte`), `seriesVolumen.ts`, `volumen` de `formatoPlan.ts`, `pdfDia.ts` y el cajón del resultado | `Bici 5m` se guarda con 300 s y se ve "5 min"; `1m30s` da 90 s y "1 min 30 s"; un día con 300 s vuelve a texto como `5m`; tests de Vitest | Pendiente |
| T121 | M | `Bloque X3` (decisión 151) en `escrituraDia.ts` (`leerEscritura`, `escribirDia`) y en el cajón "Importar escritura" de `EditorPlantilla.tsx` (revisión, "Así queda", `EJEMPLO_DIA` y "¿Cómo se escribe?") | El ejemplo del pedido arma 3 series por ejercicio en un bloque; `3x5 60%` dentro de `Bloque X3` da el error; un bloque con N series iguales vuelve a texto como `Bloque XN`; `Bloque` sin X sigue igual; tests de Vitest | Pendiente |
| T122 | B | "3 vueltas" en el recuadro del bloque del editor (`RecuadroBloque` en `EditorPlantilla.tsx`) cuando todos sus ejercicios tienen N series iguales | Test de Vitest | Pendiente |
| T123 | M | Cierre del paso 14: merge a `main` con permiso, deploy y prueba a mano en el celular y en la web de escritorio | `main` desplegado con el paso 14 y probado a mano | Pendiente |

Orden sugerido: T119 → T120 → T121 → T122 → T123.

### Paso 15: plan cerrado por ejercicio

| Tarea | Riesgo | Contenido | Terminado cuando | Estado |
|---|---|---|---|---|
| T124 | M | Ejercicio suelto cerrado en `VistaPlan` (`Plan.tsx`, `TarjetaEjercicio`): resumen con `escribirNotacion`, estado ("2/5" o ✓), abrir y cerrar al tocar; los avisos de RM se ven cerrado | El jugador y el entrenador ven cada ejercicio cerrado y lo abren; "Hecho", "Ejercicio hecho" y el cajón del resultado siguen andando; tests de `rutas.test.tsx` y `JugadorEntrenador.test.tsx` ajustados | Pendiente |
| T125 | M | Bloque cerrado (recuadro con un renglón por ejercicio y "3 vueltas" si corresponde) que se abre como una sola tabla con todos sus ejercicios y sus series, con "Hecho" por fila y "Bloque terminado" (`ContenidoDelDia`, `BloqueTerminado`) | Tests de Vitest | Pendiente |
| T126 | B | Recordar los ejercicios y bloques abiertos en la pestaña junto con el día (`sessionStorage`, como las decisiones 142 y 149) | Volver con "Mi plan" o recargar deja abiertos los mismos; cerrar el día los olvida; tests de Vitest | Pendiente |
| T127 | M | Cierre del paso 15: merge a `main` con permiso, deploy y prueba a mano en el celular | `main` desplegado con el paso 15 y probado a mano | Pendiente |

Orden sugerido: T124 → T125 → T126 → T127.

### Paso 16: circuitos

| Tarea | Riesgo | Contenido | Terminado cuando | Estado |
|---|---|---|---|---|
| T128 | A | Modelo y API del circuito (decisión 153): V32 (`circuito` y `vueltas` en el primer ejercicio del grupo, en la plantilla y en el plan asignado), crear (agregar en modo circuito), cambiar vueltas y deshacer, copia al asignar, al duplicar semana y al reemplazar el día; DTO, OpenAPI y tipos de la web (`npm run tipos`) | Tests de API de cada operación, con permisos y el 409 del plan inactivo | Pendiente |
| T129 | A | Resultado del circuito (decisión 154): V33 (`resultado_circuito`), `POST`/`PUT`/`DELETE …/planes/{planId}/ejercicios/{ejercicioId}/circuito`, embebido en el plan, estado del día, cumplimiento (`ProgresoPlanService`), panel del entrenador y borrado de cuenta | Tests de API y de servicio | Pendiente |
| T130 | M | Escritura `Circuito X5` y `Circuito` (vueltas libres) en `escrituraDia.ts` y en el cajón "Importar escritura" | Tests de Vitest | Pendiente |
| T131 | M | Editor: "+ Circuito" junto a "+ Bloque", recuadro "Circuito · 5 vueltas" (o "vueltas libres"), "Cambiar vueltas" y "Deshacer circuito" en `EditorPlantilla.tsx` (plantilla y plan asignado) | Tests de Vitest | Pendiente |
| T132 | A | Jugador: tarjeta del circuito en `/plan` con "Empezar", cronómetro que sube, "+ Vuelta", "Deshacer vuelta" y "Terminar"; estado en `localStorage`; Wake Lock; guardar, ver, editar y borrar el resultado | Tests de Vitest con `vi.useFakeTimers`; un día con solo un circuito funciona | Pendiente |
| T133 | B | Entrenador y PDF: el resultado del circuito ("5 vueltas en 18:32" y el tiempo de cada vuelta) en `/jugadores/:id/plan`, y el circuito en `pdfDia.ts` | Tests de Vitest y de `pdfDia.test.ts` | Pendiente |
| T134 | M | Cierre del paso 16: merge a `main` con permiso, deploy (V32 y V33) y prueba a mano en el celular, también con la pantalla bloqueada durante el cronómetro | `main` desplegado con el paso 16 y probado a mano | Pendiente |

Orden sugerido: T128 → T129 → T130 → T131 → T132 → T133 → T134.

## Último paso: prueba manual de toda la app

Pedido por el usuario el 2026-12-02: cuando estén terminados todos los pasos de la hoja de ruta, se prueba la app a mano antes de dar el trabajo por cerrado. Va después del último paso, aunque se sumen pasos nuevos.

| Tarea | Riesgo | Contenido | Terminado cuando | Estado |
|---|---|---|---|---|
| T107 | M | Prueba manual de toda la app con el usuario, sobre `main` desplegado: los tres roles (ADMIN, ENTRENADOR, JUGADOR) en la web de escritorio y en el celular, recorriendo los puntos de "Verificación pendiente" de `NEXT_ACTION.md` que sigan abiertos | Cada punto queda probado o anotado como problema en "Problemas conocidos"; "Verificación pendiente" queda vacía o solo con lo que no se puede probar a mano | Pendiente |

## Pasos 3, 4, 5, 8, 9, 10 y 11: tareas

Terminados. Sus listas de tareas (T0–T100) y lo que pasó del paso 4 al 5 están en `HISTORIAL.md`.

## Problemas conocidos

### Bloqueantes para publicar (paso 4)

- Ninguno en el código, revisado en T22: el registro crea solo jugadores (T17), no hay contraseñas fijas (T14) y V1–V7 aplican sobre un PostgreSQL vacío (los datos de SQLite no se migran: decisiones 2 y 48).
- Condición del servidor, no del código: `actualizar.sh` tiene que definir las variables de "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*` y Swagger apagado) y tiene que haber un PostgreSQL. El usuario dio el servidor por revisado al aprobar el merge de T40 (2026-11-28), y el 2026-11-29 se confirmó que la app arrancó con V1–V21, que el primer ADMIN cambió su contraseña y que `ADMIN_PASSWORD` quedó vacío en el `.env`.

### Sin paso asignado

- **Enter elige el primero solo en "+ Ejercicio" (T109):** la decisión 145 dice que Enter elige el primero, pero solo `SelectorEjercicio` (`EditorPlantilla.tsx`) tiene `selectFirstOptionOnChange`; "Ejercicio base", "Ejercicio para…" de "Importar escritura", `/ejercicios`, `CajonRM.tsx` y `HistorialEjercicio.tsx` ordenan igual, pero Enter no elige nada si no se marcó una opción.
- **401 intermitente en `CargaWebTest` y `ManifestPwaTest` (T109):** en una corrida de `./mvnw clean verify` los 6 tests dieron 401 en lugar de 200 (los assets y el manifest de `src/test/resources/static`); solos y en la corrida siguiente pasaron.
- **Pedido de clips sin handler en los tests del plan del entrenador (T104):** `rutas.test.tsx` no define `GET /api/jugadores/7/planes/1/clips`, y MSW avisa de un pedido sin respuesta (el test pasa igual).
- **Título viejo de un test del editor (T105):** en `EditorPlantilla.test.tsx`, "sin ejercicios combinados no hay recuadros ni opciones de unir o separar en el menú" sigue pasando porque busca "Unir con el anterior", pero desde la decisión 143 ese menú sí muestra "Unir con el de arriba".
- **Tests del plan del entrenador repartidos (T101):** viven en `JugadorEntrenador.test.tsx`, pero el de cerrar el día tocándolo quedó en `rutas.test.tsx` (con sus propios handlers), porque NEXT_ACTION pedía ese archivo.
- **El alta rápida de "Importar escritura" no avisa duplicados (T98):** la decisión 139 pide que "Crear" muestre el aviso de la 124, pero `AltaRapidaEjercicio` (en `EditorPlantilla.tsx`) no lo tiene; el componente `Similares` está en `Ejercicios.tsx`. El 409 de nombre igual lo frena igual.
- **Un nombre con "max" o un número al final se corta antes (T98):** `separarRenglon` corta en el primer punto desde el cual el resto se lee como notación, así que un ejercicio llamado, por ejemplo, "Salto max" lee "max" como serie.
- **`Textarea` con `autosize` de Mantine falla en jsdom** (no existe `document.fonts`): el cajón de T98 usa `rows` fijo.
- **Alta de una serie sin uso en el editor:** desde T78, "+ Serie" sin series abre el cajón "+ Varias", así que la rama de alta de `FormularioSerie` (`serie === null`) y el título "Nueva serie de…" del cajón de una serie ya no se usan (visto en T78).
- **Tests de la web que fallan por tiempo con la máquina cargada:** con una carga de 18 a 30, `./mvnw clean verify` falló en T77 con tests distintos en cada corrida (`Usuarios.test.tsx`, `Jugadores.test.tsx`, el plan y el progreso de `rutas.test.tsx`), que pasan solos; los primeros del progreso (página lazy) llegaron a fallar también solos. Esperan con el tiempo por defecto de `findBy` (1 s) (visto en T77). En T91 (2026-12-01) volvió a pasar en una corrida de `npx vitest run`: `Ejercicios.test.tsx` › "borrado › cancelar no borra" y `Usuarios.test.tsx` › "jugadores › desactiva y reactiva con confirmación" fallaron y pasaron solos; dentro de `./mvnw clean verify` pasaron los 330. El 2026-12-01 se encontró una causa en los menús: el Popover de Mantine pone `display: none` al menú abierto cuando floating-ui (`hideDetached`) da el botón por fuera de la vista, y en jsdom todo mide 0, así que depende de cuándo termine de calcular la posición. Se arregló con `<MantineProvider env="test">` en `Jugadores.test.tsx` y `Usuarios.test.tsx` (los 2 fallaban: "desactiva y reactiva con confirmación" y "un jugador desactivado no ofrece Funciones…"); los otros 16 archivos que renderizan `MantineProvider` sin `env="test"` pueden tener la misma falla al abrir menús o popovers. En T103 (2026-12-02), dentro de `./mvnw clean verify`, falló `EditorPlantilla.test.tsx` › "agregar › duplica con descarga (negativos) y con 0 copia igual" (no apareció "Acciones de la semana 1") y el archivo solo pasó entero. En T104 (2026-12-02) fallaron, en dos corridas, 4 tests de `EditorPlantilla.test.tsx` y `Ejercicios.test.tsx`, y se arreglaron: `abrirEditor` espera hasta 5 s el chunk del editor, "duplica con descarga" espera `?semana=3` antes de elegir "Sem 1" (la navegación tardía a la semana nueva pisaba ese clic), "arma un día con dos bloques" tiene 15 s y el menú de Ejercicios se busca con `hidden: true`.
- **CSS de los gráficos en toda la app:** `main.tsx` importa `@mantine/charts/styles.css` para todas las páginas, aunque los gráficos solo están en el progreso; es poco CSS (visto en T73).
- **"Series" en el resumen de unificar:** la API cuenta en `seriesPlantilla` y `seriesPlan` solo las series cuya base cambió, no todas las del duplicado; en la prueba de T61, una plantilla con 2 series del duplicado mostró "1 ejercicio y 1 serie", y la palabra "series" puede confundir (visto en T61).
- **Zona de la API y `normalizar` repetidos en la web:** `fechas.ts` no exporta la zona, así que `Usuarios.tsx` repite `America/Argentina/Buenos_Aires` para la hora del bloqueo; y `normalizar` (sin mayúsculas ni tildes) está copiado en `AsignarPlantilla.tsx` y `Usuarios.tsx`, cuando desde T77 está en `web/src/busqueda.ts` (visto en T60).
- **`fechaCorta` repetida en la web:** el formato "mar 8/12" está en `Plan.tsx` (sin exportar) y en una copia en `EditorPlantilla.tsx` (T58 no podía tocar `Plan.tsx`); convendría uno solo, por ejemplo en `fechas.ts` (visto en T58).
- **Backups solo en el disco del servidor (decisión 117).** Si falla el disco, se pierden los datos y los backups; es un riesgo aceptado por el usuario en T66.
- **Instalar la web en Android (decisión 118, antes T67).** La sesión ya se recupera al reabrir la web en el celular; falta probar "Instalar app" en Chrome de Android y, si no la ofrece, un `sw.js` mínimo sin caché (113).
- **Comentario desactualizado en `ProgresoPlanService`** (línea 23): dice que `ProgresoService` sigue hasta T33, que ya lo borró (visto en T33).
- **Imports de paquetes enteros sin usar** en `AppEntrenamientoApplication` y `CalculadoraEntrenamiento` (`model.*`, `repository.*`, …) (visto en T33).
- **Comentario cargado y día quitado en la misma transacción:** Hibernate fallaría al hacer `flush`, porque el borrado del comentario lo hace la base (`ON DELETE CASCADE`); hoy ningún flujo lo carga antes (visto en T32).
- **Borrado de un ejercicio que otro pedido empieza a usar** entre el chequeo y el `DELETE`: el service lo traduce a 409, pero no tiene test (visto en T35).
- **`RMControllerTest.sinFechaUsaLaDeHoy` falla también en la Mac de desarrollo** cuando está en CET, entre las 00:00 y las 04:00 (la app usa Buenos Aires, todavía el día anterior). Con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"` pasa; es el problema de zona horaria de T24 (visto en T37).
- **El login con un JSON mal formado da 400**, que Swagger no documenta (visto en T40; desde T43 refresh y logout ignoran el cuerpo y ya no dan 400).
- **Jugador reactivado con su entrenador dado de baja:** el ADMIN puede reactivar a un jugador desactivado que quedó con un entrenador dado de baja (T37 lo permite); queda activo con un entrenador inactivo hasta que lo reasigne (visto en T38).
- **Un entrenador dado de baja sigue escribiendo con su access token** hasta que vence (15 minutos como máximo), como el jugador desactivado de T37; sus escrituras no dan 409 (visto en T38).
- **Clases viejas del paquete `api` en `target/`:** después del renombre de la decisión 85, `./mvnw test` sin `clean` corre los tests compilados del paquete viejo y falla `api.RMControllerTest`; con `./mvnw clean test` pasa (visto en T41).
- **`AuditoriaService.registrar` toma la fecha de `Instant.now()` y no del `Clock`:** los eventos (también `BORRADO_CUENTA`) llevan la hora real aunque el service que los produce use un `Clock` fijo (visto en T39).
- **El build de la web avisa que el bundle pasa los 500 kB:** `vite build` deja un solo `index-*.js` de 1,18 MB (347 kB con gzip) desde que T52 sumó `recharts`; dividirlo por rutas con `import()` lo achicaría (visto en T52).
- **Aviso "cargá tu RM" con un ejercicio base desactivado:** `/rm?cargar=<id>` abre el alta con el selector vacío, porque el catálogo lista solo los activos, aunque su RM se puede seguir cargando (decisión 80) (visto en T51).
- **Helpers de los tests de la web repetidos:** `token()` y `renderizar()` están copiados en `rutas.test.tsx`, `Jugadores.test.tsx`, `Codigos.test.tsx`, `Ejercicios.test.tsx` (T54), `Plantillas.test.tsx` y `EditorPlantilla.test.tsx` (T55), `AsignarPlantilla.test.tsx` (T56) y `JugadorEntrenador.test.tsx` (T57); un módulo común en `src/test/` los dejaría en un solo lugar (visto en T53).
- **README con las migraciones hasta V21:** la sección "Despliegue" dice que Flyway aplica V1–V21; desde T79 son V1–V23 (visto en T68).
- **Comentario de `ComentarioDia` equivocado:** su documentación dice "El comentario del día para el entrenador", pero es el editor del jugador ("Comentario para tu entrenador") (visto en T57).
- **TypeScript fijo en 6.0:** `typescript-eslint` 8 todavía no acepta TypeScript 7, que es el que trae la plantilla de Vite; hay que subirlo cuando lo soporte (visto en T42).
- **Tests de la web lentos dentro de `./mvnw verify`:** en una corrida de T56, justo después de `./mvnw clean test`, cuatro tests del resultado de una serie de `rutas.test.tsx` pasaron los 5 s de Vitest (quedaron en "Cargando"); solos y en la corrida siguiente de `verify` pasaron todos. En otra, un `Menu.Item` de Mantine no apareció a tiempo como accesible (se resolvió con `hidden: true`, como en `EditorPlantilla.test.tsx`). En T76, dos tests de "desactivar y reactivar" de `Jugadores.test.tsx` fallaron en una corrida de `verify` (no apareció "Acciones de Carla"; la lista se pidió 3 veces en vez de 2) y pasaron solos y en la corrida siguiente. En T74, `Usuarios.test.tsx` › "desactiva y reactiva con confirmación" falló así; la causa era que abría el menú del jugador siguiente con el modal todavía cerrándose, y ahora espera a que se cierre (`9828d4a`). Si se repite, subir `testTimeout` o ver qué los demora (visto en T56).
- **`HEAD /` sin `Cache-Control`:** en el servidor, el GET de `/` trae `no-store`, pero un `HEAD /` no trae `Cache-Control`; los navegadores piden con GET (visto en T74).
- **`ACT ESCAPULAR C/T PARED"` con una comilla al final:** así viene en la fila 318 de `ejercicios.csv`, que termina el campo con `"""`, y V22 lo dejó fiel al CSV (visto en T74).

Los problemas resueltos y obsoletos están en `HISTORIAL.md`.
