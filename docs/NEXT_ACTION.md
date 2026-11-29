# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T53. Entrenador: jugadores y códigos de invitación (M)

Duodécima tarea del paso 8 (decisiones 10, 14, 16, 62, 82 y 86 a 94; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). Primera pantalla del entrenador: la lista de sus jugadores (con los desactivados), el alta directa, desactivar y reactivar, y los códigos de invitación (generar, compartir el link y revocar).

### Acordado con el usuario (2026-11-29, con /acordar)

- **Rutas y menú.** `/jugadores` y `/codigos`, guardadas con `roles={['ENTRENADOR']}`. Para el ENTRENADOR, `/` redirige a `/jugadores` (como el JUGADOR a `/plan`). Su menú: "Jugadores", "Invitaciones" y "Cambiar contraseña". El `Inicio` provisorio queda solo para el ADMIN hasta T60.
- **Lista de jugadores.** Una tarjeta por jugador con nombre y email. Primero los activos; después los desactivados, bajo el título "Desactivados", atenuados y con un `Badge` "Desactivado". Cada tarjeta tiene un menú "⋯" con "Desactivar" o "Reactivar" (T57 le suma "Ver plan"). Sin jugadores: "Todavía no tenés jugadores", con los botones "Agregar jugador" e "Invitar".
- **Alta directa.** "Agregar jugador" abre un `Drawer` desde abajo con nombre, email y contraseña (`PasswordInput`, con el botón de ver, para poder dictarla). La validación en el cliente es la de la API: nombre no vacío, email válido y contraseña de 10 o más. Abajo, la nota "Va a tener que cambiarla al entrar". El 409 va en el campo email ("Ya existe un usuario con ese email."); el 400, en un `Alert` del cajón. Después del alta: se cierra el cajón, notificación "Agregaste a X" y se vuelve a pedir la lista.
- **Desactivar y reactivar.** Con un modal de confirmación:
  - Desactivar: "¿Desactivar a X? No va a poder entrar. Vas a seguir viendo sus datos, y su cuenta se borra al año si no la reactivás.", con el botón rojo "Desactivar".
  - Reactivar: "¿Reactivar a X?".
  - Después: notificación y se vuelve a pedir la lista. El 403 y el 404 van en una notificación roja.
- **Códigos (`/codigos`, "Invitaciones").**
  - "Generar código" crea el código y abre un cajón con el código grande y el link `${window.location.origin}/registro?codigo=XXXX`. El botón "Compartir" usa `navigator.share` con el texto "Te invito a Erreme: <link>". Si el navegador no lo tiene, el botón es "Copiar link" (portapapeles) y avisa "Link copiado".
  - Lista en tarjetas, en el orden de la API: el código, un `Badge` del estado y el dato que corresponde:
    - Pendiente: "Vence el d/m".
    - Usado: "Lo usó <nombre>", cruzando `usadoPorId` con la lista de jugadores; si no está, "Usado el d/m".
    - Vencido o revocado: la fecha.
  - Los pendientes tienen "Compartir" y "Revocar". Revocar pide confirmación: "¿Revocar el código X? El link deja de servir". El 409 (ya se usó) va en una notificación y vuelve a pedir la lista.
  - Sin códigos: "Todavía no generaste códigos".
- **Tests.** Vitest y MSW en archivos propios (`paginas/Jugadores.test.tsx` y `paginas/Codigos.test.tsx`); en `rutas.test.tsx`, solo la redirección y el menú. Cubren:
  - la lista con activos y desactivados;
  - el alta correcta, el 409 en el email y el 400;
  - desactivar y reactivar con confirmación;
  - generar y compartir: el link, con `navigator.share` simulado y con el portapapeles como alternativa;
  - revocar y el 409 al revocar;
  - que `/` del ENTRENADOR lleva a `/jugadores` y que un JUGADOR que entra a `/jugadores` va a `/sin-permiso`.
- **Decisión nueva 103 (entra a `DECISIONS.md` al cerrar la tarea).** 103. **Jugadores e invitaciones en la web.** El entrenador ve sus jugadores en `/jugadores` y, para él, `/` redirige ahí. Los activos van primero y los desactivados aparte, con desactivar y reactivar desde cada tarjeta, previa confirmación. El alta directa va en un cajón; el 409 se muestra en el email y el jugador queda con cambio obligatorio de contraseña. En `/codigos` genera, comparte y revoca códigos. El link `/registro?codigo=…` se arma con el origen de la página y se comparte con la Web Share API, o se copia al portapapeles si no está. Aprobada el 2026-11-29 (con /acordar); se aplica en T53.

### Qué hacer

1. Escribir las pantallas con `GET` y `POST /api/jugadores`, `POST /api/jugadores/{id}/desactivar` y `…/reactivar`, y `GET`, `POST /api/codigos-invitacion` y `POST …/{id}/revocar`, según lo acordado.
2. Escribir los tests de Vitest con MSW y probar a mano en el ancho de un celular.

### Archivos

- `web/src/paginas/` (`Jugadores`, `Codigos` y sus tests, nuevos), `web/src/rutas.tsx`, `web/src/sesion/menu.ts`, `web/src/paginas/Plan.tsx` (`InicioSegunRol`) y `web/src/rutas.test.tsx`
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Hay tests de la lista, del alta, de la desactivación y de los códigos (incluido el link).
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en el ancho de un celular.

### Fuera de alcance

- El catálogo de ejercicios (T54), las plantillas (T55), la asignación (T56) y ver o editar el plan y el progreso de un jugador (T57, T58).
- Cambiar la API: las pantallas usan los endpoints que ya existen.
- El nombre Erreme en la web, el README y Swagger (T64, decisión 102), que va después de esta tarea.
- Cambiar `deploy.yml` o `actualizar.sh`.

### Verificación pendiente

- **Copia de los backups fuera del servidor.** Desde el 2026-11-29, `backup.sh` (solo en el servidor) hace un `pg_dump` diario a las 03:30 en `backups/` (quedan los 14 más nuevos, junto con los de `actualizar.sh`), pero el servidor tiene un solo disco: falta llevar una copia a otro lado (por ejemplo, que la Mac la baje sola). Quedó para más adelante.
- **Desplegable del `Select` con búsqueda dentro del cajón en un celular (T51).** En la emulación de celular del panel del navegador (ancho menor a 768 px, con UA de Android y táctil), el desplegable del ejercicio en el alta de `/rm` quedaba oculto: floating-ui lo ubicaba 4 veces más lejos y más ancho de lo real. En escritorio y en 800 px emulados se ve bien, y el alta desde el aviso del plan (con el ejercicio ya elegido) anda en 375 px. Falta probarlo en un celular de verdad.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
