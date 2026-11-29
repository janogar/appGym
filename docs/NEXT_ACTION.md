# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T75: carga más rápida de la web

Paso 9 (decisión 116, punto 1). Hoy el JS de la web (1,3 MB) llega sin comprimir y con `no-store`, así que el celular lo baja entero en cada apertura.

### Qué hacer

1. Comprimir las respuestas en Spring (`server.compression.*` en `application.properties`), incluidos JS, CSS, JSON y HTML.
2. Los archivos con hash de `/assets/` se guardan en el navegador sin vencimiento (`Cache-Control: public, max-age=31536000, immutable`). `index.html`, el fallback de la SPA y `/api/**` siguen sin caché.
3. Ver de dónde sale hoy el `no-store` (los encabezados por defecto de Spring Security en `SecurityConfig`) y cambiarlo solo para `/assets/**`.
4. Test que comprueba la compresión y los encabezados de caché de un asset, de `index.html` y de la API.
5. Después del merge (T74 o un merge aparte con permiso, decisión 114), medir en el servidor que el JS llega comprimido.

### Archivos

- `src/main/resources/application.properties`
- `src/main/java/com/entrenamiento/app_entrenamiento/config/SpaConfig.java`
- `src/main/java/com/entrenamiento/app_entrenamiento/config/SecurityConfig.java`
- `src/test/java/com/entrenamiento/app_entrenamiento/config/` (test nuevo o `SpaFallbackTest`) y, si hace falta, un asset de prueba en `src/test/resources/static/assets/`

### Terminado cuando

- Un test comprueba la compresión y los encabezados de caché de un asset, de `index.html` y de la API.
- `./mvnw test` en verde.
- Medido en el servidor (después de publicar), el JS llega comprimido.

### Fuera de alcance

- Service worker o caché offline (decisión 113).
- Dividir el bundle (T73) y los cambios de T76–T79.
- Mergear a `main` sin permiso del usuario (decisión 42).

### Verificación pendiente

- **Backup semanal (T66).** El cron pasó a los domingos a las 03:30 (decisión 117). Ver que la primera corrida quede en `backups/backup.log` del servidor y que no haya más de 5 `entrenamiento-*.sql.gz`.
- **Deploy y red del servidor hacia npm.** El 2026-11-29, `npm ci` cortó por tiempo dos veces en el deploy de `687803c`. `Dockerfile.servidor` (solo en el servidor; copia previa en `Dockerfile.servidor.antes-cache-npm`) ahora guarda la caché de npm entre deploys (BuildKit) y le da a npm más reintentos y tiempo; con eso pasó. Si vuelve a fallar, ver la conexión del servidor a `registry.npmjs.org`.
- **Instalar en Android:** es T67. Lighthouse y "Application → Manifest" no se corrieron (el panel del navegador no tiene DevTools); en el servidor, el manifest y los íconos responden con su tipo.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
