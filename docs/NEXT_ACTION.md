# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T47. API: `movidoPorEntrenador` en `PlanAsignadoResponse.Dia` (B)

Sexta tarea del paso 8 (decisiones 73 y 74; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). Resuelve el problema de "Sin paso asignado" visto en T29: el jugador se entera de que no puede mover un día recién con el 409. La web lo necesita en T50 para no mostrar el botón de mover en un día que movió el entrenador.

### Qué hacer

1. Agregar `movidoPorEntrenador` al record `Dia` de `PlanAsignadoResponse`, desde `PlanAsignadoDia.isMovidoPorEntrenador()` (el campo ya existe en la entidad).
2. Escribir el test de API: el campo es `true` en un día que movió el entrenador y `false` en uno que no (también en uno que movió el propio jugador).
3. Regenerar los tipos de la web (`npm run tipos` con la API levantada) y comprobar que `web/src/api/esquema.ts` trae el campo.

### Archivos

- `src/main/java/com/entrenamiento/app_entrenamiento/dto/PlanAsignadoResponse.java` y `service/mapper/PlanAsignadoMapper.java`
- `src/test/java/com/entrenamiento/app_entrenamiento/controller/PlanAsignadoControllerTest.java` (y `service/mapper/PlanAsignadoMapperTest.java` si construye un `Dia`)
- `web/src/api/esquema.ts` (regenerado, no se edita a mano)
- `docs/PROJECT_MAP.md`, y en `docs/CURRENT_STATE.md` sacar el problema de "Sin paso asignado" y anotarlo en `docs/HISTORIAL.md`

### Terminado cuando

- Hay un test de API que comprueba `movidoPorEntrenador` en un día que movió el entrenador y en uno que no.
- Se regeneraron los tipos y `esquema.ts` trae el campo.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).

### Fuera de alcance

- La pantalla del jugador que mueve días (T50) y cualquier otra pantalla de la web.
- Cambiar las reglas de mover un día (decisión 74).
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
