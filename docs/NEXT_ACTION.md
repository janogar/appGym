# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T48. Jugador: plan activo por semanas y el día de hoy (A)

Séptima tarea del paso 8 (decisiones 29, 30, 51, 73 y 86 a 94; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). Primera pantalla del jugador: su plan activo por semanas y el día de hoy, con ejercicios, series y kilos.

### Acordado con el usuario (2026-11-29, con /acordar)

- **Rutas y menú.** Ruta `/plan`, con el día elegido en `?dia=<diaId>` (recargar o volver atrás lo conserva). Para el JUGADOR, `/` redirige a `/plan`; "Mi plan" se suma al menú solo para JUGADOR. `Inicio` sigue igual para los otros roles.
- **Cómo se ve.** Arriba el nombre del plan y un selector de semanas ("Sem 1", "Sem 2", …; `SegmentedControl` o `Tabs` deslizables). Debajo, los días de esa semana como botones con fecha y nombre ("lun 1/12 · Piernas"), marcados como hoy, completo (todas las series hechas) o pendiente; debajo, el contenido del día elegido. Los días se agrupan por la semana del plan y se ordenan por `fechaActual`. Un día movido muestra "Movido del lun 1/12", y "Movido por tu entrenador" si `movidoPorEntrenador`.
- **Qué día se abre.** "Hoy" es la fecha en Buenos Aires (la zona de la API, `app.zona-horaria`), no la del celular. Se abre el día con `fechaActual` igual a hoy (si hay dos, el primero). Si hoy no hay, el próximo, con el aviso "Hoy no tenés entrenamiento. El próximo es el jue 3/12". Si no queda ninguno (plan terminado), el último.
- **Cada serie.** Cada ejercicio muestra su nombre, la observación debajo y una fila por serie: número, repeticiones ("5", "5 + 3" con `repeticionesParte2`, o "30 s") y la carga:
  - `PORCENTAJE_RM` con kilos: **"82,5 kg"** y "(75 %)" en gris, o "(75 % de Sentadilla)" si el ejercicio base es otro.
  - `PORCENTAJE_RM` sin kilos: "75 %" y un aviso por ejercicio: "Cargá tu RM de <ejercicio base> para ver los kilos". Sin link: el link llega con T51.
  - `KILOS_FIJOS`: "60 kg". `SIN_CARGA`: solo las repeticiones o los segundos.
  - Una serie hecha lleva un ✓ y su resultado en gris ("Hecho: 80 kg × 5"), solo para leer (cargarlo es T49).
  - Los kilos van con coma decimal (es-AR).
- **Mensajes.**
  - Sin plan (404): "Todavía no tenés un plan asignado. Cuando tu entrenador te asigne uno, lo vas a ver acá.", sin botón.
  - Un día sin ejercicios: "Este día no tiene ejercicios."
  - Otro error: `Alert` con el `detalle` del `ErrorApi`, como en `Inicio`.
  - El comentario del día no se muestra (T50).
- **Decisión nueva 96. Plan del jugador en la web.** El jugador ve su plan activo en `/plan` (el día elegido va en `?dia=`), y para él `/` redirige ahí. La web calcula "hoy" en la zona de la API (Buenos Aires), no en la del celular. Se abre el día de hoy; si no hay, el próximo con un aviso, y si el plan terminó, el último. Los días se agrupan por semana del plan y se ordenan por `fechaActual`. Una serie en % con kilos muestra los kilos con el % al lado; sin RM, el % y un aviso por ejercicio. Sin plan activo (404), un mensaje sin error. (Entra a `DECISIONS.md` al cerrar T48.)

### Qué hacer

1. Escribir la pantalla con `GET /api/jugadores/{id}/plan` (el id sale de la sesión), según lo acordado. Los tipos del plan son `PlanAsignadoResponse`, `PlanAsignadoResponseSemana`, `PlanAsignadoResponseDia`, `PlanAsignadoResponseEjercicio` y `PlanAsignadoResponseSerie` de `esquema.ts` (decisión 95).
2. Escribir los tests de Vitest con MSW y probar a mano en el ancho de un celular.
3. Al cerrar, sumar la decisión 96 a `DECISIONS.md`.

### Archivos

- `web/src/paginas/` (la página del plan, nueva), `web/src/rutas.tsx`, `web/src/sesion/menu.ts` y `web/src/rutas.test.tsx` (o un test propio de la página)
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Hay tests del día con kilos (en %, fijos y sin carga), del aviso sin RM y del jugador sin plan.
- Hay tests del día que se abre (hoy, el próximo y el último, con `vi.setSystemTime`), de "Mi plan" en el menú solo para JUGADOR y de `/` que redirige a `/plan`.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en el ancho de un celular.

### Fuera de alcance

- Registrar resultados (T49), mover días y comentarios (T50), los RM (T51) y el progreso (T52).
- Cambiar la API: la pantalla usa los endpoints que ya existen.
- Cambiar `deploy.yml` o `actualizar.sh`.

### Verificación pendiente

- **Servidor después del push a `main` de T40 (2026-11-28).** `deploy.yml` corre `actualizar.sh` en `/DATA/AppData/app-entrenamiento`. Hay que confirmar que la app arrancó y que Flyway aplicó V8–V21: V8 falla si la base ya tiene emails repetidos, y V15 borra las tablas del modelo viejo con lo que tengan (decisión 48). Después: login del primer ADMIN y cambio de su contraseña, si no se hizo. Desde T39 corre el borrado programado a las 04:00 de Buenos Aires (`BORRADO_CRON`; `-` lo apaga). `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se puede ver desde acá.
- **Servidor para el paso 8 (antes de T63).** Hay que confirmar que tiene dominio y HTTPS (decisión 91) y salida a internet al correr `./mvnw package`, porque el plugin baja Node y los paquetes npm (87).
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
