# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T62. ADMIN: auditoría en una lista legible (B)

Vigesimosegunda tarea del paso 8 (decisiones 66, 84, 86 a 94, 109 y 110; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). La auditoría del ADMIN en la web, en una lista legible, sobre `GET /api/auditoria`.

### Acordado con el usuario (2026-11-29, con /acordar)

Sobre `GET /api/auditoria`, que ya existe (del más nuevo al más viejo, con `tipo`, `actorId`, `afectadoId`, `fecha` y `detalle`). La API no cambia.

- **Ruta y menú:** `/auditoria`, solo ADMIN, con "Auditoría" en el menú después de "Ejercicios".
- **Cada evento:** un renglón, agrupados por día con encabezados ("Hoy", "Ayer", "lun 23/11", y el año si no es el actual), con la hora en Buenos Aires.
  - El tipo en palabras: "Login fallido", "Bloqueo automático", "Bloqueo", "Desbloqueo", "Reset de contraseña", "RM cargado", "RM editado", "RM borrado", "Ejercicio borrado", "Ejercicio desactivado", "Ejercicio reactivado", "Ejercicios unificados", "Jugador desactivado", "Jugador reactivado", "Entrenador dado de baja", "Entrenador reactivado", "Jugador reasignado" y "Cuenta borrada".
  - Quién y a quién: "Ana Pérez → Juan Gómez", o "Sistema → Juan Gómez" con `actorId` null; si el afectado es el mismo actor (los ejercicios), solo el actor. Los nombres salen de `GET /api/usuarios`; un id que no está, o un null de una cuenta borrada, es "Cuenta borrada".
  - Un badge de color por grupo (accesos, RM, ejercicios y cuentas) y el detalle abajo, en texto chico.
- **Detalle de RM legible:** la web reconoce los tres formatos de RM ("Ejercicio 12, 100.0 kg (carga)", "… del 2026-11-20 → …" y "… kg del 2026-11-20"), cambia "Ejercicio 12" por el nombre (de `GET /api/ejercicios?incluirInactivos=true`) y muestra "100 kg" y "20/11/2026". Si el texto no tiene el formato esperado, va tal cual. Los demás detalles ya traen nombres.
- **Filtros:** un `SegmentedControl` (o un `Select` si no entra en 375 px) "Todos / Accesos / RM / Ejercicios / Cuentas" en `?grupo=`, y un buscador por nombre de persona (actor o afectado) sin mayúsculas ni tildes, filtrados en el cliente sobre un único pedido. 50 por vez, con "Mostrando 50 de N" y "Ver más", como en T54. Sin eventos: "Todavía no hay eventos"; con un filtro que no deja ninguno: "No hay eventos con ese filtro".
- **Errores:** un error de la auditoría va en un `Alert` arriba con "Reintentar". Si fallan solo los nombres (usuarios o ejercicios), la lista se muestra igual, con los ids ("Usuario 7" o el detalle tal cual).
- **Terminado cuando:** hay tests de Vitest con MSW de la lista con eventos de varios tipos (texto del tipo, nombres, "Sistema", "Cuenta borrada" y el agrupado por día), del detalle de RM traducido y de uno con otro formato que queda tal cual, del filtro por grupo y el buscador, y del menú del ADMIN. `./mvnw test` y `./mvnw verify` en verde. Probado a mano en 375 px.

**Decisión nueva 112** (entra a `DECISIONS.md` al cerrar T62):

> **112. Auditoría del ADMIN en la web.** El ADMIN ve la auditoría en `/auditoria`, agrupada por día y del más nuevo al más viejo, con el tipo en palabras, los nombres del actor y del afectado ("Sistema" o "Cuenta borrada" cuando no hay), y filtros por grupo y por persona sobre un único pedido, mostrando 50 por vez. En los eventos de RM, la web cambia el id del ejercicio por su nombre, y muestra el texto tal cual si no lo reconoce. La API no cambia. Aprobada el 2026-11-29 (con /acordar); se aplica en T62.

### Qué hacer

1. Escribir la pantalla `/auditoria` según lo acordado, con la ruta y la entrada del menú.
2. Escribir los tests de Vitest con MSW y probar a mano en 375 px.

### Archivos

- `web/src/paginas/` (la auditoría, nueva, con su test), `web/src/rutas.tsx`, `web/src/sesion/menu.ts` y `web/src/rutas.test.tsx`
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Hay tests de la lista y los demás casos de "Terminado cuando" de lo acordado.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en 375 px.

### Fuera de alcance

- Cambiar la API: si falta algo, se anota y se pregunta.
- Las pantallas de usuarios (T60), plantillas y catálogo (T61), ya hechas.
- La PWA y el cierre del paso (T63).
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
