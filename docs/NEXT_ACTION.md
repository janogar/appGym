# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T50. Jugador: mover un día y el comentario del día (M)

Novena tarea del paso 8 (decisiones 74, 77, 86 a 97; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). Sobre la pantalla del plan de T48 y T49, el jugador mueve un día (sin botón si lo movió el entrenador) y escribe, edita y borra el comentario del día.

### Acordado con el usuario (2026-11-29, con /acordar)

Se apoya en la pantalla de T48 y en el "hoy" de la decisión 96. Usa `POST …/planes/{planId}/dias/{diaId}/mover` (74) y `POST`, `PUT` y `DELETE …/dias/{diaId}/comentario` (77).

- **Mover un día.** En la cabecera del día, un botón "Mover día" abre un cajón con un `<input type="date">` nativo (sin `@mantine/dates`), con `min` en hoy. Si `fechaActual` es distinta de `fechaOriginal` y la original no es pasada, hay un atajo: "Volver al lun 1/12".
- **Cuándo aparece el botón.** Solo si el día no lo movió el entrenador, su `fechaActual` es hoy o posterior y ninguna serie está hecha. Si no se puede mover, el botón no aparece y no se explica por qué (salvo "Movido por tu entrenador", que ya muestra T48).
- **Después de mover.** La respuesta (el plan completo) se guarda en la caché (`setQueryData`) y se queda en el mismo día (`?dia=` no cambia), que se reordena dentro de su semana por la fecha nueva. Un 400 o un 409 muestran el `detalle` en el cajón y vuelven a pedir el plan.
- **Comentario del día.** Al final del día va la sección "Comentario para tu entrenador":
  - Sin comentario y con el día no futuro: un `Textarea` con contador (1 a 1000 caracteres, no en blanco, validado en el cliente) y "Guardar".
  - Con comentario: el texto, "Editado el 2/12" si tiene `editadoEn`, "Editar" (el mismo `Textarea`) y "Borrar" (con confirmación). Editar y borrar no tienen plazo.
  - En un día futuro: "Vas a poder comentar este día cuando llegue".
  - El 400 y el 409 se muestran en un `Alert` en la sección. Después de cada acción se invalida la consulta del plan.
- **Terminado cuando.**
  - Hay tests de Vitest con MSW para:
    - mover un día (cuerpo `{fecha}` y día reordenado);
    - el atajo a la fecha original;
    - la falta del botón en un día movido por el entrenador, uno pasado y uno con series hechas;
    - el 409;
    - alta, edición y borrado del comentario;
    - un comentario en blanco rechazado en el cliente;
    - el día futuro sin comentario.
  - `./mvnw test` y `./mvnw verify` están en verde, y se probó a mano en 375 px.
- **Decisión nueva 98. Mover días y comentarios en la web.** El jugador mueve un día con el selector de fecha nativo del navegador (sin `@mantine/dates`), con mínimo en hoy y un atajo para volver a su fecha original. El botón solo aparece si el día no lo movió el entrenador, no es pasado y no tiene series hechas (74). El comentario va al final del día: se escribe si el día no es futuro, y se edita y borra sin plazo (77).

### Qué hacer

1. Sumar a la pantalla del plan el botón "Mover día" con su cajón, con `POST /api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/mover`, según lo acordado.
2. Sumar la sección "Comentario para tu entrenador" con `POST`, `PUT` y `DELETE /api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/comentario`, según lo acordado.
3. Escribir los tests de Vitest con MSW y probar a mano en el ancho de un celular.
4. Al cerrar, sumar la decisión 98 a `DECISIONS.md`.

### Archivos

- `web/src/paginas/Plan.tsx` (y, si conviene, el cajón de mover y la sección del comentario en archivos nuevos de `web/src/paginas/`) y `web/src/rutas.test.tsx` (o un test propio de la página)
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Están los tests de la lista acordada (mover un día con el día reordenado, atajo a la fecha original, sin botón en un día movido por el entrenador, pasado o con series hechas, el 409, alta, edición y borrado del comentario, comentario en blanco rechazado y día futuro sin comentario).
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en el ancho de un celular.

### Fuera de alcance

- Los RM (T51) y el progreso (T52).
- Cambiar el cajón del resultado de una serie (T49).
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
