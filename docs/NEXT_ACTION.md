# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T49. Jugador: registrar, editar y borrar el resultado de una serie (A)

Octava tarea del paso 8 (decisiones 32, 68, 75, 86 a 96; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). Sobre la pantalla del plan de T48, el jugador registra, edita y borra el resultado de cada serie.

### Acordado con el usuario (2026-11-29, con /acordar)

Se apoya en la pantalla de T48 (decisión 96). Usa `POST`, `PUT` y `DELETE /api/jugadores/{jugadorId}/planes/{planId}/series/{serieId}/resultado` (decisión 75).

- **Cómo se carga.** Al tocar una serie se abre un `Drawer` desde abajo con el formulario ya cargado con lo planificado: peso (los kilos de la serie, o 0 en `SIN_CARGA`), repeticiones y, si la serie las tiene, repeticiones de la parte 2. El botón dice "Guardar", o "Guardar cambios" si la serie ya tiene resultado. Sin botón rápido de un toque.
- **Series por tiempo y campos opcionales.** En una serie por segundos el formulario pide peso y segundos y manda `repeticiones: 0` (la API lo exige y acepta 0, y así no sube el RM, decisión 68). La altura de salto, y la duración en una serie por repeticiones, van plegadas en "Más datos".
- **Qué se puede hacer y cuándo.**
  - Un día futuro (su `fechaActual` es posterior a hoy en Buenos Aires, decisión 96) no abre el formulario y dice "Vas a poder cargar resultados ese día".
  - Una serie con resultado muestra "Editar" y "Borrar" solo dentro de los 7 días desde `registradoEn`. Después queda en lectura, con "Ya no se puede editar: pasaron 7 días".
  - Borrar pide confirmación en el cajón: "¿Borrar el resultado?".
  - Validación en el cliente: peso y repeticiones mayores o iguales a 0, las repeticiones enteras y el peso con coma decimal.
- **Respuestas.**
  - `rmActualizado: true`: notificación verde "¡Nuevo RM en <ejercicio>: 100 kg!" con `@mantine/notifications`, que se suma.
  - El 400 (día futuro, plazo vencido) y el 409 (serie ya registrada, plan inactivo) muestran el `detalle` en un `Alert` dentro del cajón, que queda abierto; con el 409 se vuelve a pedir el plan.
  - Después de guardar o borrar se invalida la consulta del plan (kilos recalculados y ✓ al día).
- **Terminado cuando.**
  - Hay tests de Vitest con MSW para:
    - el alta con los valores precargados;
    - la edición;
    - el borrado con confirmación;
    - el aviso de RM subido;
    - el 400 y el 409 en el cajón;
    - el día futuro sin formulario;
    - la serie fuera de plazo sin botones;
    - la serie por tiempo con `repeticiones: 0`.
  - `./mvnw test` y `./mvnw verify` están en verde, y se probó a mano en 375 px.
- **Decisión nueva 97. Resultados en la web.** El jugador registra, edita y borra el resultado de una serie desde un cajón con lo planificado ya cargado. En una serie por tiempo pide peso y segundos y manda `repeticiones: 0`, así no sube el RM. Un día futuro no deja cargar, y una serie con resultado deja editar y borrar solo dentro de los 7 días desde su carga (32), calculados en el cliente; la API sigue siendo la que decide. Un RM que sube se avisa con una notificación (`@mantine/notifications`). Después de cada cambio se vuelve a pedir el plan.

### Qué hacer

1. Sumar a la pantalla del plan el cajón del resultado con `POST`, `PUT` y `DELETE /api/jugadores/{jugadorId}/planes/{planId}/series/{serieId}/resultado`, según lo acordado.
2. Sumar `@mantine/notifications` para el aviso de RM subido.
3. Escribir los tests de Vitest con MSW y probar a mano en el ancho de un celular.
4. Al cerrar, sumar la decisión 97 a `DECISIONS.md`.

### Archivos

- `web/src/paginas/Plan.tsx` (y, si conviene, el cajón en un archivo nuevo de `web/src/paginas/`), `web/src/main.tsx` (las notificaciones de Mantine), `web/package.json` y `web/package-lock.json`, y `web/src/rutas.test.tsx` (o un test propio de la página)
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Están los tests de la lista acordada (alta precargada, edición, borrado con confirmación, aviso de RM, 400 y 409 en el cajón, día futuro, serie fuera de plazo y serie por tiempo).
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en el ancho de un celular.

### Fuera de alcance

- Mover días y comentarios (T50), los RM (T51) y el progreso (T52).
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
