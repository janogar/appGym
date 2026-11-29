# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## Sin tarea definida: acordar qué sigue

El paso 8 terminó con T63 el 2026-11-29: la web cubre los tres roles, es una PWA instalable (decisión 113) y está publicada en `https://erreme.tail7a67d4.ts.net` desde `main` (`d71b659`). La hoja de ruta de `CURRENT_STATE.md` no tiene otro paso, así que no hay una tarea siguiente definida.

Después del cierre, el 2026-11-29, se arregló el alta directa de un jugador, que no dejaba el cambio obligatorio de contraseña (decisión 103), y se publicó con otro merge a `main` (decisión 114). La prueba de los tres roles de abajo se hace sobre esa versión: en el alta directa de un jugador, el jugador tiene que pedir el cambio de contraseña al entrar.

### Qué hacer

1. Proponer al usuario y acordar qué sigue, antes de tocar código. Puede ser un paso nuevo en la hoja de ruta (con su lista de tareas, como T41 para el paso 8), las verificaciones pendientes de abajo o tareas sueltas tomadas de "Sin paso asignado" en `CURRENT_STATE.md`.
2. Anotar lo acordado: el paso nuevo y sus tareas en `CURRENT_STATE.md`, la decisión nueva si hace falta una (115 en adelante) y la primera tarea en este archivo.

### Terminado cuando

- El usuario aprobó qué sigue y `NEXT_ACTION.md` tiene la primera tarea con su criterio de terminado.

### Fuera de alcance

- Cambiar código antes de ese acuerdo.
- Mergear a `main` sin el permiso explícito del usuario (42 y 114).

### Verificación pendiente

- **Los tres roles en el servidor (T63).** El usuario instaló la app en un iPhone con Safari y la sesión se recupera al reabrirla, pero cerró el paso sin probar a mano ADMIN, ENTRENADOR y JUGADOR en `https://erreme.tail7a67d4.ts.net`. La lista de prueba: alta de un entrenador de prueba y `/auditoria` (ADMIN); cambio obligatorio, código con "Compartir", plantilla con un ejercicio desde el cajón y asignación (ENTRENADOR); registro con el link, resultado de una serie, RM y progreso (JUGADOR); al final, desactivar las dos cuentas de prueba. Un bug que impida usar la app se arregla como tarea propia y se publica con otro merge (decisión 114).
- **"Compartir" de los códigos en un celular de verdad (T53).** En el panel del navegador no hay Web Share API: el botón con `navigator.share` lo cubren solo los tests. Va en la prueba de los tres roles.
- **Desplegable del `Select` con búsqueda dentro del cajón en un celular (T51 y T55).** En la emulación de celular del panel del navegador, el desplegable del ejercicio en el alta de `/rm` quedaba oculto (floating-ui lo ubicaba más lejos y más ancho de lo real); en escritorio y en 800 px se ve bien. Va en la prueba de los tres roles (alta de un RM y de un ejercicio en el editor de plantillas).
- **Instalar en Android (decisión 113).** No se probó: si Chrome de Android no ofrece "Instalar app", se suma un `sw.js` mínimo sin caché que deja pasar todo a la red. Lighthouse y "Application → Manifest" tampoco se corrieron (el panel del navegador no tiene DevTools); en el servidor, el manifest y los íconos responden con su tipo.
- **Copia de los backups fuera del servidor.** Desde el 2026-11-29, `backup.sh` (solo en el servidor) hace un `pg_dump` diario a las 03:30 en `backups/` (quedan los 14 más nuevos, junto con los de `actualizar.sh`), pero el servidor tiene un solo disco: falta llevar una copia a otro lado (por ejemplo, que la Mac la baje sola). Quedó para más adelante.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
