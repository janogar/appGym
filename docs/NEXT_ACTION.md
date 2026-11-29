# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T58. Entrenador: editar el plan asignado (M)

Decimoctava tarea del paso 8 (decisiones 13, 14, 71, 73, 74, 75, 77, 82, 86 a 94, 105 y 107; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). El entrenador edita el plan activo de uno de sus jugadores reusando el `Editor` de T55, incluido mover días (queda fijado, decisión 74).

### Acordado con el usuario (2026-11-29, con /acordar)

Propuesto sobre lo que deja T57 (en curso al acordar): `/jugadores/:id/plan?plan=<id>` en lectura, con pestañas Plan y Progreso.

- **Ruta:** "Editar plan" en la vista de T57, solo si el plan elegido está activo y el jugador también. Lleva a `/jugadores/:id/planes/:planId/editar`, con la semana en `?semana=` y el link "← Ver plan".
- **Encabezado:** el nombre del plan editable con el lápiz (`PATCH /planes/{planId}`), "Guardando…" o "Guardado" y el nombre del jugador. Sin borrar el plan (la API no lo tiene, 73).
- **Días (73, 74):** el número no cambia. Cada tarjeta muestra "Día 3 · mar 8/12" y "Movido por vos" si la fecha cambió. En lugar de "Cambiar a día…" está "Mover a otra fecha…": un cajón con la fecha nativa, sin mínimo (vale una pasada) y el atajo "Volver al <fecha original>". En el `Editor`, `DiaEditable` suma `fechaActual`, `fechaOriginal` y `movidoPorEntrenador` (opcionales), y `Operaciones.moverDia` pasa a ser `{ porNumero }` o `{ porFecha }`. La plantilla no cambia.
- **Series con resultados (75):** una serie hecha muestra ✓. Quitar una serie, un ejercicio, un día o una semana con series hechas avisa en la confirmación: "Tiene N series hechas: sus resultados quedan en el historial del jugador, pero no en el plan". Editar una serie hecha se permite sin aviso. Sumado en el cierre de T57: quitar una sola serie con resultado también pide confirmación, y quitar un día o una semana con comentario avisa que el comentario se borra (77).
- **Lo demás, igual que la plantilla:** "+ Semana" y "Duplicar" (`POST …/semanas` con la copia; los días nuevos toman la fecha de la fórmula, 22), "+ Día" con número libre, ejercicios y series (agregar, mover, quitar y editar), el badge del ejercicio desactivado y el 409 de uno nuevo (80).
- **Caché y errores:** la respuesta reemplaza `['plan', jugadorId, planId]`, y se invalidan `['plan', jugadorId]` (el activo), `planes` y el progreso de ese plan. Un error va en una notificación roja y se vuelve a pedir el plan (como T55). Un 409 de plan inactivo o jugador desactivado: notificación "Este plan ya no se puede editar: <detalle>" y vuelta a la vista de T57. Entrar por URL a un plan inactivo muestra "Este plan no está activo; solo se puede ver" con el link a la vista, sin editor.
- **Terminado cuando:** hay tests en `EditorPlanAsignado.test.tsx` de renombrar el plan, agregar una serie, mover un día a una fecha pasada, "Volver al…", el aviso al quitar algo con series hechas, el 409 en una operación, el plan inactivo abierto por URL y la falta de "Editar plan" en un plan inactivo y en un jugador desactivado. Los tests de la plantilla siguen en verde. `./mvnw test` y `./mvnw verify` en verde. Probado a mano en 375 y 1440 px.

**Decisión nueva 108** (T57 quedó con la 107; entra a `DECISIONS.md` al cerrar T58):

> **108. Edición del plan asignado en la web.** El entrenador edita el plan activo de un jugador activo en `/jugadores/:id/planes/:planId/editar` (con la semana en `?semana=`), al que llega con "Editar plan" desde la vista del plan. Reusa el editor de plantillas (105) con las operaciones del plan (73). Los días no cambian de número: se mueven a otra fecha con el selector nativo, sin mínimo y con un atajo a la fecha original (74). Quitar algo con series hechas avisa que los resultados quedan en el historial (75), y un día o una semana con comentario, que el comentario se borra (77). Un plan inactivo o un jugador desactivado no se editan: el 409 vuelve a la vista en lectura. Aprobada el 2026-11-29 (con /acordar); se aplica en T58.

### Qué hacer

1. Escribir la pantalla según lo acordado, con los endpoints de `/api/jugadores/{jugadorId}/planes/{planId}/…` que ya existen.
2. Escribir los tests de Vitest con MSW (`EditorPlanAsignado.test.tsx`) y probar a mano en 375 y 1440 px.

### Archivos

- `web/src/paginas/EditorPlantilla.tsx` (el `Editor` y sus props), `JugadorEntrenador.tsx`, `MoverDia.tsx`, las páginas nuevas, `web/src/rutas.tsx` y sus tests
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Hay tests de la edición y de un plan inactivo (409), con los casos de "Terminado cuando" de lo acordado.
- Los tests de la plantilla siguen en verde; `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en 375 y 1440 px.

### Fuera de alcance

- Lo del ADMIN (T59 a T62).
- Cambiar la API: las pantallas usan los endpoints que ya existen.
- Asignar una plantilla desde la tarjeta de un jugador (decisión 107).
- Cambiar `deploy.yml` o `actualizar.sh`.

### Verificación pendiente

- **"Compartir" de los códigos en un celular de verdad (T53).** En el panel del navegador no hay Web Share API, así que se probó a mano el "Copiar link" (en 375 px); el botón "Compartir" con `navigator.share` lo cubren solo los tests con el navegador simulado.
- **Copia de los backups fuera del servidor.** Desde el 2026-11-29, `backup.sh` (solo en el servidor) hace un `pg_dump` diario a las 03:30 en `backups/` (quedan los 14 más nuevos, junto con los de `actualizar.sh`), pero el servidor tiene un solo disco: falta llevar una copia a otro lado (por ejemplo, que la Mac la baje sola). Quedó para más adelante.
- **Desplegable del `Select` con búsqueda dentro del cajón en un celular (T51, también en el alta de un ejercicio del editor de plantillas, T55).** En la emulación de celular del panel del navegador (ancho menor a 768 px, con UA de Android y táctil), el desplegable del ejercicio en el alta de `/rm` quedaba oculto: floating-ui lo ubicaba 4 veces más lejos y más ancho de lo real. En escritorio y en 800 px emulados se ve bien, y el alta desde el aviso del plan (con el ejercicio ya elegido) anda en 375 px. Falta probarlo en un celular de verdad.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
