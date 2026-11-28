# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T44. Tipos generados y cliente HTTP de la web (B)

Tercera tarea del paso 8 (decisiones 88 y 89; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). Prepara lo que usan todas las pantallas para hablar con la API: los tipos de los DTOs y un cliente que agrega el access token, lo renueva con la cookie de T43 y convierte los errores. Todavía no hay pantallas reales (el login es T45).

### Qué hacer

1. Proponer al usuario y acordar antes de codificar: con qué se generan y se usan los tipos (`openapi-typescript` solo, o con `openapi-fetch`), de dónde sale el `/v3/api-docs` para el script (la API levantada en `localhost:8080` o un archivo exportado), dónde vive el cliente en `web/src/` y cómo guarda el access token en memoria (88), y la versión de MSW (89).
2. Generar los tipos desde `/v3/api-docs` con `openapi-typescript` a un archivo versionado, con un script de npm para regenerarlos (89).
3. Escribir el cliente HTTP:
   - agrega `Authorization: Bearer <accessToken>` con el token en memoria;
   - ante un 401, llama una sola vez a `POST /api/auth/refresh` (la cookie la manda el navegador), guarda el access token nuevo y repite el pedido; si el refresh también da 401, la sesión terminó;
   - convierte un `ProblemDetail` (decisión 40) en un error con `status` y `detail` que una pantalla pueda mostrar.
4. Tests de Vitest con la API simulada con MSW (89): la renovación (401, refresh y reintento correcto; refresh fallido) y el error de un `ProblemDetail`.

### Archivos

- `web/package.json` y `web/package-lock.json` (dependencias y el script de los tipos)
- El archivo de tipos generado y el cliente, en `web/src/` (ubicación a acordar)
- Los tests de Vitest y, si hace falta, `web/src/test/setup.ts` (MSW)
- `README.md` (sección "Web": cómo regenerar los tipos), `docs/PROJECT_MAP.md`

### Terminado cuando

- El archivo de tipos está generado y versionado, con su script.
- Los tests de Vitest cubren la renovación y el error de un `ProblemDetail`.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- `PROJECT_MAP.md` está al día con el cliente, los tipos y el script.

### Fuera de alcance

- Pantallas: login, recuperar la sesión al recargar, logout y cambio de contraseña (T45).
- Cambios en la API o en Swagger.
- Cambiar `deploy.yml` o `actualizar.sh`.

### Verificación pendiente

- **Cookie del refresh token de T43 a mano.** Los tests de API (MockMvc) comprueban la cookie, pero no se probó con la app levantada: login, refresh y logout en Swagger UI o con `curl -c cookies.txt` / `-b cookies.txt` en `http://localhost:8080`.
- **Servidor después del push a `main` de T40 (2026-11-28).** `deploy.yml` corre `actualizar.sh` en `/DATA/AppData/app-entrenamiento`. Hay que confirmar que la app arrancó y que Flyway aplicó V8–V21: V8 falla si la base ya tiene emails repetidos, y V15 borra las tablas del modelo viejo con lo que tengan (decisión 48). Después: login del primer ADMIN y cambio de su contraseña, si no se hizo. Desde T39 corre el borrado programado a las 04:00 de Buenos Aires (`BORRADO_CRON`; `-` lo apaga). `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se puede ver desde acá.
- **Servidor para el paso 8 (antes de T63).** Hay que confirmar que tiene dominio y HTTPS (decisión 91) y salida a internet al correr `./mvnw package`, porque el plugin baja Node y los paquetes npm (87).
- **Web de T42 en el navegador.** `./mvnw package` y el jar se probaron con `curl` (ver `SESSION_LOG.md`), pero la página no se abrió en un navegador: falta ver el tema según el sistema y la navegación a `/prueba`, y `npm run dev` con la API levantada.
- **Node en la Mac.** No está instalado (en T42 se usó el que baja el plugin en `web/node`). Para desarrollar la web hay que instalar Node 26.13.1 (README, "Web").
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
