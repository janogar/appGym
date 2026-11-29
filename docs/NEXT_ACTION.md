# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T51. Jugador: sus RM (M)

Décima tarea del paso 8 (decisiones 28, 29, 54, 79, 86 a 98; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). El jugador carga, edita y borra sus RM y ve el historial por ejercicio en una pantalla propia, y el aviso "cargá tu RM" del plan lleva ahí.

### Acordado con el usuario (2026-11-29, con /acordar)

Usa `GET` y `POST /api/jugadores/{id}/rm` (54), `PUT` y `DELETE …/rm/{rmId}` (79) y `GET /api/ejercicios` (lo lee cualquier rol). Toca el aviso "cargá tu RM" de T48.

- **Ruta, menú y link desde el plan.** Ruta `/rm` y la entrada "Mis RM" en el menú del JUGADOR. El aviso "Cargá tu RM de X" de T48 pasa a ser un link a `/rm?cargar=<ejercicioBaseId>`, que abre el alta con ese ejercicio ya elegido.
- **Lista.** Una fila por ejercicio, en el orden de la API (por nombre), con el nombre y el RM vigente ("100 kg · 12/11/2026"). Al tocarla se despliega el historial, del más nuevo al más viejo (`Accordion`): cada registro con peso, fecha, "Editar" y "Borrar", y el vigente marcado. Arriba va el botón "Cargar RM". Sin RM: "Todavía no cargaste ningún RM", con el mismo botón.
- **Formularios.**
  - Alta (cajón): ejercicio con un `Select` con búsqueda entre los activos del catálogo; peso mayor que 0, con coma decimal; fecha con el `<input type="date">` nativo (decisión 98), con hoy por defecto y `max` en hoy.
  - Edición (cajón): peso y fecha, sin cambiar el ejercicio.
  - Borrar: confirmación "¿Borrar el RM de 100 kg del 12/11?", sin plazo (79).
  - Errores: el 400 y el 404 se muestran en un `Alert` en el cajón.
  - Después de cada acción se invalidan las consultas de RM y del plan, porque los kilos dependen del RM vigente (29).
- **Terminado cuando.**
  - Hay tests de Vitest con MSW para:
    - la lista con el vigente y el historial;
    - el alta (cuerpo `{ejercicioId, peso, fecha}`);
    - la edición;
    - el borrado con confirmación;
    - el link desde el aviso de T48, que abre el alta con el ejercicio elegido;
    - un peso inválido rechazado en el cliente;
    - la lista vacía.
  - `./mvnw test` y `./mvnw verify` están en verde, y se probó a mano en 375 px.
- **Decisión nueva 99. RM en la web.** El jugador ve sus RM en `/rm`: una fila por ejercicio con el vigente, y el historial desplegable con edición y borrado sin plazo (79). El alta elige el ejercicio entre los activos del catálogo y la fecha con el selector nativo (hoy por defecto, nunca futura). El aviso "cargá tu RM" del plan abre el alta con el ejercicio base ya elegido (`/rm?cargar=<id>`). Cada cambio vuelve a pedir el plan, porque cambia los kilos.

### Qué hacer

1. Sumar la ruta `/rm` (solo JUGADOR) y "Mis RM" en el menú del JUGADOR, con la lista por ejercicio y el historial, según lo acordado.
2. Sumar los cajones de alta y edición y el borrado con confirmación, con `POST /api/jugadores/{id}/rm`, `PUT` y `DELETE …/rm/{rmId}`, según lo acordado.
3. Pasar el aviso "Cargá tu RM de X" de la pantalla del plan a un link a `/rm?cargar=<ejercicioBaseId>`.
4. Escribir los tests de Vitest con MSW y probar a mano en el ancho de un celular.
5. Al cerrar, sumar la decisión 99 a `DECISIONS.md`.

### Archivos

- Una página nueva en `web/src/paginas/` (y, si conviene, sus cajones en archivos aparte), `web/src/rutas.tsx`, `web/src/sesion/menu.ts`, `web/src/paginas/Plan.tsx` (solo el aviso sin RM) y `web/src/rutas.test.tsx` (o un test propio de la página)
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Están los tests de la lista acordada (lista con el vigente y el historial, alta con su cuerpo, edición, borrado con confirmación, link desde el aviso del plan con el ejercicio elegido, peso inválido rechazado y lista vacía).
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en el ancho de un celular.

### Fuera de alcance

- El progreso (T52).
- Cambiar el cajón del resultado (T49), mover un día o el comentario del día (T50), salvo el aviso sin RM del plan.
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
