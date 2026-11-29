# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T76: sin zoom al tocar un campo en el celular

Paso 9 (decisión 116, punto 2). En el iPhone, Safari hace zoom al tocar un campo con letra de menos de 16 px, y los campos de Mantine usan 14 px (`sm`).

### Qué hacer

1. En el tema de Mantine (`web/src/main.tsx`, hoy `MantineProvider` sin `theme`), dar letra de 16 px a los campos (`TextInput`, `PasswordInput`, `NumberInput`, `Select`, `Textarea` y los demás inputs) en pantallas chicas, sin cambiar cómo se ven en la computadora.
2. El viewport de `web/index.html` queda sin `maximum-scale` ni `user-scalable=no`: el zoom con dos dedos sigue funcionando.
3. Un test de Vitest (o del tema) que fija ese tamaño.
4. Probar en el iPhone después de publicar (merge aparte con permiso, decisión 114, o T74).

### Archivos

- `web/src/main.tsx` (o un archivo nuevo del tema en `web/src/`, si queda más claro)
- `web/index.html` (solo para comprobar el viewport)
- Un test nuevo de Vitest en `web/src/`

### Terminado cuando

- En el iPhone, tocar un campo del login o del editor no hace zoom.
- Un test de Vitest o del tema fija el tamaño de 16 px de los campos en pantallas chicas.
- `./mvnw verify` en verde.

### Fuera de alcance

- Bloquear el zoom con dos dedos (`maximum-scale`, `user-scalable`).
- Otros cambios de estilo de la web, y T77–T79.
- Mergear a `main` sin permiso del usuario (decisión 42).

### Verificación pendiente

- **Compresión en el servidor (T75).** Después del próximo merge a `main` (T74 o uno aparte con permiso, decisión 114), medir que el JS llegue comprimido y con caché: `curl -sI -H "Accept-Encoding: gzip" https://erreme.tail7a67d4.ts.net/assets/<archivo>.js` debe mostrar `Content-Encoding: gzip` y `Cache-Control: max-age=31536000, public, immutable`, e `index.html` seguir con `no-store`.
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
