# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T53. Entrenador: jugadores y códigos de invitación (M)

Duodécima tarea del paso 8 (decisiones 10, 14, 16, 62, 82 y 86 a 94; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). Primera pantalla del entrenador: la lista de sus jugadores (con los desactivados), el alta directa, desactivar y reactivar, y los códigos de invitación (generar, compartir el link y revocar).

### Qué hacer

1. Proponer al usuario y acordar: las rutas y el menú del ENTRENADOR (qué pasa con su "Inicio"), cómo se ve la lista de jugadores en el celular y cómo se distinguen los desactivados, el formulario del alta directa (`POST /api/jugadores`) y sus errores (409 de email repetido), la confirmación de desactivar y reactivar, y la pantalla de códigos: generar, el link `/registro?codigo=…` compartido con el botón del celular (Web Share API, con copiar al portapapeles si no está), el estado de cada código y revocar.
2. Escribir las pantallas con `GET` y `POST /api/jugadores`, `POST /api/jugadores/{id}/desactivar` y `…/reactivar`, y `GET`, `POST /api/codigos-invitacion` y `POST …/{id}/revocar`, según lo acordado.
3. Escribir los tests de Vitest con MSW y probar a mano en el ancho de un celular.

### Archivos

- `web/src/paginas/` (las páginas del entrenador, nuevas), `web/src/rutas.tsx`, `web/src/sesion/menu.ts` y `web/src/rutas.test.tsx` (o un test propio de las páginas)
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Hay tests de la lista, del alta, de la desactivación y de los códigos (incluido el link).
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en el ancho de un celular.

### Fuera de alcance

- El catálogo de ejercicios (T54), las plantillas (T55), la asignación (T56) y ver o editar el plan y el progreso de un jugador (T57, T58).
- Cambiar la API: las pantallas usan los endpoints que ya existen.
- Cambiar `deploy.yml` o `actualizar.sh`.

### Verificación pendiente

- **Servidor después del push a `main` de T40 (2026-11-28).** `deploy.yml` corre `actualizar.sh` en `/DATA/AppData/app-entrenamiento`. Hay que confirmar que la app arrancó y que Flyway aplicó V8–V21: V8 falla si la base ya tiene emails repetidos, y V15 borra las tablas del modelo viejo con lo que tengan (decisión 48). Después: login del primer ADMIN y cambio de su contraseña, si no se hizo. Desde T39 corre el borrado programado a las 04:00 de Buenos Aires (`BORRADO_CRON`; `-` lo apaga). `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se puede ver desde acá.
- **Servidor para el paso 8 (antes de T63).** Hay que confirmar que tiene dominio y HTTPS (decisión 91) y salida a internet al correr `./mvnw package`, porque el plugin baja Node y los paquetes npm (87).
- **Desplegable del `Select` con búsqueda dentro del cajón en un celular (T51).** En la emulación de celular del panel del navegador (ancho menor a 768 px, con UA de Android y táctil), el desplegable del ejercicio en el alta de `/rm` quedaba oculto: floating-ui lo ubicaba 4 veces más lejos y más ancho de lo real. En escritorio y en 800 px emulados se ve bien, y el alta desde el aviso del plan (con el ejercicio ya elegido) anda en 375 px. Falta probarlo en un celular de verdad.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
