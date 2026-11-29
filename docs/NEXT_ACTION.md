# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T56. Asignar una plantilla (M)

Decimosexta tarea del paso 8 (decisiones 72, 86 a 94, 96, 103 y 105; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). El entrenador asigna una plantilla a uno o varios de sus jugadores, con fecha de inicio.

### Acordado con el usuario (2026-11-29, con /acordar)

Se propuso sobre lo que iban a dejar T53 (lista de jugadores) y T55 (editor y lista de plantillas).

- **Desde dónde.** Un botón "Asignar" en la cabecera del editor (`/plantillas/:id`) y en el menú "⋯" de cada tarjeta de `/plantillas`; los dos abren el mismo cajón. Asignar desde la tarjeta de un jugador queda para T57, si hace falta.
- **Jugadores.** Casillas con los jugadores **activos** de `GET /api/jugadores`, con "Todos" arriba y un buscador si son más de 10. Los desactivados no aparecen. Sin activos: "No tenés jugadores activos", con un link a `/jugadores`. No se muestra el plan actual de cada uno.
- **Fecha de inicio.**
  - El `<input type="date">` nativo, por defecto el próximo lunes según "hoy" en Buenos Aires (si hoy es lunes, hoy), sin mínimo.
  - Con una fecha pasada, el aviso: "La fecha es pasada: los días anteriores a hoy van a quedar como vencidos".
  - Debajo, el rango: "Del lunes 7/12 al domingo 3/1 (4 semanas)", calculado como inicio + semanas × 7 − 1.
- **Confirmación y resultado.**
  - El botón dice "Asignar a N jugadores", con la nota fija "Si alguno ya tiene un plan activo, se reemplaza por este; el anterior se conserva en su historial".
  - Si la plantilla no tiene ningún día, el botón queda deshabilitado con "La plantilla está vacía".
  - El 400, el 403, el 404 y el 409 van en un `Alert` del cajón con el `detalle` de la API (todo o nada).
  - Después del 201: el cajón se cierra, notificación "Asignaste <plantilla> a N jugadores" y se invalidan las consultas de planes de esos jugadores.
- **Tests.** Vitest y MSW en `paginas/AsignarPlantilla.test.tsx`:
  - solo se listan los activos;
  - "Todos";
  - el cuerpo `{jugadorIds, fechaInicio}` con el próximo lunes por defecto (`vi.setSystemTime`);
  - el rango;
  - el aviso de fecha pasada;
  - el 400 y el 409 en el cajón;
  - el botón deshabilitado con la plantilla vacía;
  - la notificación de éxito.

  Además, `./mvnw test` y `./mvnw verify` en verde, y una prueba a mano en 375 px.
- **Decisión nueva 106.** 106. **Asignación de plantillas en la web.** El entrenador asigna una plantilla desde su editor o desde la lista de plantillas, en un cajón: elige entre sus jugadores activos (con "Todos") y la fecha de inicio con el selector nativo, por defecto el próximo lunes en Buenos Aires y sin mínimo, con un aviso si es pasada. Se muestra el rango de fechas que va a cubrir y el aviso de que reemplaza al plan activo, que se conserva. Los errores van en el cajón y nada se asigna (todo o nada, 72). Aprobada el 2026-11-29 (con /acordar); se aplica en T56.

### Qué hacer

1. Escribir el cajón de asignar y abrirlo desde el editor y desde la lista de plantillas, con `POST /api/plantillas/{id}/asignaciones`, según lo acordado.
2. Escribir los tests de Vitest con MSW y probar a mano en el ancho de un celular.
3. Agregar la decisión 106 al final de `DECISIONS.md`.

### Archivos

- `web/src/paginas/` (`AsignarPlantilla` y su test, nuevos; `Plantillas` y `EditorPlantilla`)
- `docs/DECISIONS.md` y `docs/PROJECT_MAP.md`

### Terminado cuando

- Hay tests de la asignación y de sus errores (400 y 409), con los casos de lo acordado.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en el ancho de un celular.

### Fuera de alcance

- Ver y editar el plan de un jugador (T57, T58) y asignar desde la tarjeta de un jugador.
- Lo del ADMIN con las plantillas (T61) y `activa` en el listado (T59).
- Cambiar la API: la pantalla usa el endpoint que ya existe.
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
