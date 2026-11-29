# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T57. Entrenador: ver el plan, los planes y el progreso de un jugador (M)

Decimoséptima tarea del paso 8 (decisiones 13, 14, 73, 76, 77, 86 a 94, 96, 100 y 103; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). El entrenador ve el plan de uno de sus jugadores (con los resultados y los comentarios), su lista de planes y su progreso, reusando las vistas del jugador en modo lectura.

### Qué hacer

1. Proponer al usuario y acordar: desde dónde se llega (la tarjeta del jugador en `/jugadores`) y las rutas (por ejemplo `/jugadores/:id/plan`, con el día en `?dia=`), cómo se reusan `Plan`, `ProgresoPlan` y `HistorialEjercicio` en modo lectura (sin el cajón del resultado, sin mover días ni comentar), cómo se ven los resultados cargados y el comentario del jugador, la lista de sus planes (`GET /api/jugadores/{id}/planes`, el activo y los anteriores) y qué ve de un jugador desactivado (14) o sin plan.
2. Escribir las pantallas con `GET /api/jugadores/{id}/plan`, `GET …/planes`, `GET …/planes/{planId}` y el progreso, según lo acordado.
3. Escribir los tests de Vitest con MSW y probar a mano en el ancho de un celular.

### Archivos

- `web/src/paginas/` (las páginas del entrenador, nuevas; `Plan`, `Progreso`, `ProgresoPlan`, `HistorialEjercicio` y `Jugadores`), `web/src/rutas.tsx` y sus tests
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Hay tests de la lectura de un plan con resultados y comentarios.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en el ancho de un celular.

### Fuera de alcance

- Editar el plan asignado y mover sus días (T58), y asignar desde la tarjeta de un jugador si no se acuerda acá.
- Lo del ADMIN (T59 a T62).
- Cambiar la API: las pantallas usan los endpoints que ya existen.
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
