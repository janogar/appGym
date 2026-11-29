# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T54. Catálogo de ejercicios (B)

Decimocuarta tarea del paso 8 (decisiones 18, 20, 21, 50, 80 y 86 a 94; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). El entrenador busca en el catálogo de ejercicios, crea ejercicios y edita y borra los suyos (409 si se usa).

### Acordado con el usuario (2026-11-29, con /acordar)

- **Ruta y menú.** `/ejercicios`, "Ejercicios" en el menú del ENTRENADOR (después de "Invitaciones"; T55 suma "Plantillas" entre las dos), guardada con `roles={['ENTRENADOR']}`. Lo del ADMIN se decide en T61.
- **Lista y búsqueda.**
  - Un único `GET /api/ejercicios` (solo activos, 18), filtrado en el cliente con:
    - un buscador que ignora mayúsculas y tildes y busca dentro del nombre;
    - un `SegmentedControl` "Todos / P / WU / PLIO";
    - un interruptor "Solo los míos" (`creadoPorId` igual al `sub` del token).
  - Lista compacta: nombre y `Badge` del tipo. Los propios tienen un menú "⋯" con "Editar" y "Borrar"; los ajenos, ninguno.
  - Se muestran 50 por vez, con "Mostrando 50 de N. Buscá para encontrar más" y un botón "Ver más".
- **Tipo.** Un `SegmentedControl` obligatorio con P, WU y PLIO, y la ayuda "P: con peso; calcula los kilos con el RM", "WU: entrada en calor", "PLIO: pliometría". Si un ejercicio propio tiene otro tipo, la edición lo muestra como cuarta opción para no perderlo.
- **Alta y edición.**
  - "Nuevo ejercicio" abre un `Drawer` desde abajo con nombre y tipo; "Editar" abre el mismo cajón precargado (`PUT`).
  - El nombre se guarda tal cual lo escribe el entrenador, sin pasarlo a mayúsculas.
  - El 409 va en el campo nombre: "Ya existe un ejercicio con ese nombre".
  - El 400 va en un `Alert`, y el 403 o el 404 en una notificación roja que vuelve a pedir la lista.
  - Después de guardar: notificación, se vuelve a pedir la lista y el buscador se llena con el nombre nuevo.
- **Borrado.** Un modal "¿Borrar <nombre>?". El 409 se muestra en el mismo modal: "No se puede borrar: ya está en una plantilla, un plan o un RM. Si querés que no se use más, pedíselo al administrador" (desactivar es solo del ADMIN).
- **Tests.** Vitest y MSW en `paginas/Ejercicios.test.tsx`:
  - la búsqueda sin tildes y los filtros;
  - el alta con `{nombre, tipo}`;
  - el nombre repetido (409 en el campo);
  - la edición de uno propio;
  - que uno ajeno no tiene menú;
  - el borrado y el borrado de uno usado (409 en el modal).

  Además, `./mvnw test` y `./mvnw verify` en verde, y una prueba a mano en 375 px.
- **Decisión nueva 104.** 104. **Catálogo de ejercicios en la web.** El entrenador ve el catálogo activo en `/ejercicios`, con búsqueda sin mayúsculas ni tildes y filtros por tipo y por los propios, filtrados en el cliente sobre un único pedido, mostrando 50 por vez. Crea ejercicios y edita y borra los suyos desde un cajón. El tipo se elige entre P, WU y PLIO, y conserva otro valor que ya tenga. El 409 del nombre se muestra en el campo, y el de un borrado de uno usado, en la confirmación. Desactivar queda para el ADMIN (T61). Aprobada el 2026-11-29 (con /acordar); se aplica en T54.

### Qué hacer

1. Escribir la pantalla `/ejercicios` con `GET` y `POST /api/ejercicios`, `PUT` y `DELETE /api/ejercicios/{id}`, según lo acordado.
2. Escribir los tests de Vitest con MSW y probar a mano en el ancho de un celular.
3. Agregar la decisión 104 al final de `DECISIONS.md`.

### Archivos

- `web/src/paginas/` (`Ejercicios` y `Ejercicios.test.tsx`, nuevos), `web/src/rutas.tsx` y `web/src/sesion/menu.ts`
- `docs/DECISIONS.md` y `docs/PROJECT_MAP.md`

### Terminado cuando

- Hay tests de la búsqueda y los filtros, del alta, del nombre repetido (409), de la edición de uno propio, de que uno ajeno no tiene menú y del borrado, incluido el de uno usado (409).
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en el ancho de un celular.

### Fuera de alcance

- Desactivar, reactivar, unificar y borrar ejercicios de otros (ADMIN, T61); las plantillas (T55), la asignación (T56) y el plan de un jugador (T57, T58).
- Cambiar la API: la pantalla usa los endpoints que ya existen.
- Las fotos y los videos de los ejercicios (46).
- Cambiar `deploy.yml` o `actualizar.sh`.

### Verificación pendiente

- **"Compartir" de los códigos en un celular de verdad (T53).** En el panel del navegador no hay Web Share API, así que se probó a mano el "Copiar link" (en 375 px); el botón "Compartir" con `navigator.share` lo cubren solo los tests con el navegador simulado.
- **Copia de los backups fuera del servidor.** Desde el 2026-11-29, `backup.sh` (solo en el servidor) hace un `pg_dump` diario a las 03:30 en `backups/` (quedan los 14 más nuevos, junto con los de `actualizar.sh`), pero el servidor tiene un solo disco: falta llevar una copia a otro lado (por ejemplo, que la Mac la baje sola). Quedó para más adelante.
- **Desplegable del `Select` con búsqueda dentro del cajón en un celular (T51).** En la emulación de celular del panel del navegador (ancho menor a 768 px, con UA de Android y táctil), el desplegable del ejercicio en el alta de `/rm` quedaba oculto: floating-ui lo ubicaba 4 veces más lejos y más ancho de lo real. En escritorio y en 800 px emulados se ve bien, y el alta desde el aviso del plan (con el ejercicio ya elegido) anda en 375 px. Falta probarlo en un celular de verdad.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
