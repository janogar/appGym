# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T70: no reintentar los 4xx

Paso 9 (decisión 115). Hoy `web/src/main.tsx` crea `new QueryClient()` sin opciones, así que TanStack Query reintenta 3 veces, con espera creciente, cualquier error: un 403 o un 404 tarda en mostrarse.

### Qué hacer

1. Una función `reintentar(fallos, error)` que no reintente los `ErrorApi` 4xx y sí los errores de red y los 5xx.
2. Un `crearQueryClient()` que la use para las consultas, y que `main.tsx` lo use.
3. Tests de Vitest (ver el acuerdo).

### Acordado con el usuario (2026-11-29, con /acordar)

Hoy `main.tsx` crea `new QueryClient()` sin opciones: TanStack reintenta 3 veces con espera creciente cualquier error.

1. **Qué se reintenta:** `reintentar(fallos, error)` en `web/src/api/errores.ts`. Un `ErrorApi` con status 400–499 → `false`; el status 0 (sin red), los 5xx y cualquier otro error, hasta 3 veces como hoy. El 408 y el 429 no tienen excepción (la API no los devuelve).
2. **Dónde:** `crearQueryClient()` en `web/src/api/`, con `defaultOptions.queries.retry: reintentar`; la usa `main.tsx`. Las mutaciones quedan como están (sin reintentos). Los tests que ya ponen `retry: false` no se tocan.
3. **El 401:** sin cambios. `cliente.ts` ya hace el refresh antes; si falla, el 401 que queda no se reintenta.
4. **Tests de Vitest:**
   - `reintentar`: 400, 403 y 404 → `false`; 0, 500 y 503 → `true` mientras `fallos < 3`, `false` en el cuarto.
   - Con `crearQueryClient()` y un `fetch` simulado: un 403 queda en error después de un solo pedido; un 503 vuelve a pedir.
   - `./mvnw verify` en verde.
5. **Terminado cuando:** un 403 o un 404 se muestra sin esperar reintentos, con test.

Sin decisión nueva (la 115 la cubre).

### Archivos

- `web/src/api/errores.ts` (`reintentar`)
- Un archivo nuevo en `web/src/api/` con `crearQueryClient()`
- `web/src/main.tsx`
- Tests nuevos de Vitest junto a esos archivos

### Terminado cuando

- Un 403 o un 404 se muestra sin esperar reintentos, con test.
- Los errores de red y los 5xx se siguen reintentando, con test.
- `./mvnw verify` en verde.

### Fuera de alcance

- Reintentos de las mutaciones.
- Cambiar el refresh del 401 en `cliente.ts`.
- Tocar los tests que ya ponen `retry: false`.
- Otras tareas del paso 9 (T71–T79).
- Mergear a `main` sin permiso del usuario (decisión 42).

### Verificación pendiente

- **Ejercicios iniciales corregidos (T68).** Después del próximo merge a `main` (T74 o uno aparte con permiso, decisión 114), ver en el log del deploy que Flyway aplicó V22 y, en `/ejercicios`, que los 27 ejercicios que tenían comas o comillas en el CSV (por ejemplo `BANCO PLANO CON COLCHON, BODOQUE, ROLO EN EL PECHO` y `ROTACION EXTERNA "W" CON SOGA`) aparecen con su nombre completo, sin comillas sobrantes, y el filtro por tipo los encuentra en P o WU. Si alguno quedó duplicado, unificarlo (V18).

- **Sin zoom en el iPhone (T76).** Después del próximo merge a `main` (T74 o uno aparte con permiso, decisión 114), tocar un campo del login y del editor en Safari del iPhone y ver que no haga zoom, y que el zoom con dos dedos siga funcionando.
- **Compresión en el servidor (T75).** Después del próximo merge a `main` (T74 o uno aparte con permiso, decisión 114), medir que el JS llegue comprimido y con caché: `curl -sI -H "Accept-Encoding: gzip" https://erreme.tail7a67d4.ts.net/assets/<archivo>.js` debe mostrar `Content-Encoding: gzip` y `Cache-Control: max-age=31536000, public, immutable`, e `index.html` seguir con `no-store`.
- **Backup semanal (T66).** El cron pasó a los domingos a las 03:30 (decisión 117). Ver que la primera corrida quede en `backups/backup.log` del servidor y que no haya más de 5 `entrenamiento-*.sql.gz`.
- **Deploy y red del servidor hacia npm.** El 2026-11-29, `npm ci` cortó por tiempo dos veces en el deploy de `687803c`. `Dockerfile.servidor` (solo en el servidor; copia previa en `Dockerfile.servidor.antes-cache-npm`) ahora guarda la caché de npm entre deploys (BuildKit) y le da a npm más reintentos y tiempo; con eso pasó. Si vuelve a fallar, ver la conexión del servidor a `registry.npmjs.org`.
- **Instalar en Android:** quedó para después (decisión 118, "Sin paso asignado" de `CURRENT_STATE.md`). Lighthouse y "Application → Manifest" no se corrieron (el panel del navegador no tiene DevTools); en el servidor, el manifest y los íconos responden con su tipo.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
