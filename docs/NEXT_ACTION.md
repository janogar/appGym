# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T60. ADMIN, usuarios (M)

Vigésima tarea del paso 8 (decisiones 9, 13, 63, 64, 65, 82, 83, 86 a 94 y 109; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). La pantalla de usuarios del ADMIN: entrenadores (alta, baja y reactivación, con el 409 si tiene jugadores), reset de contraseñas, bloqueos, y jugadores (desactivar, reactivar y reasignar), sobre el `GET /api/usuarios` de T59.

### Acordado con el usuario (2026-11-29, con /acordar)

Sobre lo acordado para T59 (`GET /api/usuarios` con `UsuarioAdminResponse`); las acciones usan los endpoints existentes (63, 64, 65, 82 y 83).

- **Ruta y menú:** `/usuarios` ("Usuarios" en el menú del ADMIN), y para él `/` redirige ahí. Se borra el `Inicio` provisorio y su entrada "Inicio" del menú; sus tests pasan a probar la redirección.
- **Organización:** un solo pedido y tres pestañas en `?vista=`: Entrenadores, Jugadores y Administradores. Activos primero y desactivados aparte (como T53), y un buscador por nombre o email sin mayúsculas ni tildes. Cada tarjeta: nombre, email y los badges "Desactivado", "Bloqueado" ("Bloqueado hasta 14:35" si es automático) y "Debe cambiar la contraseña". Entrenadores: "N jugadores activos" y "Ver jugadores", que abre Jugadores filtrada (`?entrenador=<id>`). Jugadores: el nombre de su entrenador, un `Select` para filtrar por entrenador y el badge "Entrenador dado de baja" si corresponde.
- **Acciones (menú "⋯"):**
  - Entrenador: "Dar de baja", con una confirmación que avisa que se cierran sus sesiones, se revocan sus códigos y sus plantillas quedan inactivas; con jugadores activos, la confirmación dice "Tiene N jugadores activos: reasignalos o desactivalos antes" y no deja confirmar (un 409 de la API igual se muestra en el modal). "Reactivar".
  - Jugador: "Desactivar" y "Reactivar", con confirmación; "Reasignar" en un cajón con un `Select` de los entrenadores activos sin el actual (400 y 409 en el cajón).
  - Todos, también los ADMIN: "Resetear contraseña", "Bloquear" con una confirmación que avisa que se cierran sus sesiones (el ADMIN no lo ve en su propia tarjeta) y "Desbloquear" sin confirmación.
  - "Nuevo entrenador" arriba de la pestaña Entrenadores: un cajón con nombre, apellido, email y contraseña temporal; el 409 en el email y el 400 en un `Alert`.
- **Contraseña temporal (alta y reset):** `PasswordInput` (10 o más) con "Generar", que arma 12 caracteres sin ambiguos. Después del 201 o el 204, el cajón muestra la contraseña con "Copiar" y la nota "Va a tener que cambiarla al entrar".
- **Errores y caché:** el 400 y el 409 van en el modal o el cajón; el 403 y el 404, en una notificación roja, y se vuelve a pedir la lista. Después de cada acción se invalida `['usuarios']`.
- **Terminado cuando:** hay tests en `Usuarios.test.tsx` de las tres pestañas y los filtros, el alta de un entrenador (201 y 409 en el email), la baja de un entrenador con jugadores activos (no se confirma, y el 409 de la API) y la reactivación, el reset (204 y 400 por contraseña corta), bloquear y desbloquear (y que el ADMIN no se bloquee a sí mismo), desactivar y reactivar a un jugador, reasignar (solo activos, y el 409) y la redirección de `/` para el ADMIN. `./mvnw test` y `./mvnw verify` en verde. Probado a mano en 375 px.

**Decisión nueva 110** (entra a `DECISIONS.md` al cerrar T60):

> **110. Usuarios del ADMIN en la web.** El ADMIN ve las cuentas en `/usuarios`, que es su inicio, con pestañas de entrenadores, jugadores y administradores sobre un único `GET /api/usuarios` (109), y con los badges de desactivado, bloqueado y cambio de contraseña pendiente. Desde cada tarjeta da de baja y reactiva entrenadores (la baja con jugadores activos no se puede confirmar), desactiva, reactiva y reasigna jugadores, y resetea, bloquea y desbloquea cualquier cuenta, salvo bloquearse a sí mismo. El alta de entrenadores y el reset usan una contraseña temporal que se puede generar y queda a la vista para copiarla. Aprobada el 2026-11-29 (con /acordar); se aplica en T60.

### Qué hacer

1. Escribir `/usuarios` según lo acordado, con `GET /api/usuarios` (109) y los endpoints de acciones que ya existen, y la redirección de `/` para el ADMIN en lugar de `Inicio`.
2. Escribir los tests de Vitest con MSW (`Usuarios.test.tsx`, y los de `rutas.test.tsx` para la redirección) y probar a mano en 375 px.

### Archivos

- `web/src/paginas/Usuarios.tsx` y `Usuarios.test.tsx` (nuevos), `web/src/paginas/Inicio.tsx` (se borra), `InicioSegunRol` en `web/src/paginas/Plan.tsx`, `web/src/rutas.tsx`, `web/src/sesion/menu.ts` y `web/src/rutas.test.tsx`
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Hay tests de cada acción y de sus errores, con los casos de "Terminado cuando" de lo acordado.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en 375 px.

### Fuera de alcance

- Las plantillas, el catálogo y la auditoría del ADMIN (T61 y T62).
- Cambiar la API: si falta algo, se anota y se pregunta.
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
