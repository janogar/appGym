# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T73: dividir el bundle por rutas

Paso 9 (decisión 115). `vite build` avisa que el chunk principal pasa los 500 kB: toda la web, con `recharts` y `@mantine/charts`, baja en un solo archivo aunque los gráficos solo se usan en el progreso.

### Qué hacer

1. Cargar cada página de `rutas.tsx` con `lazy` de React Router, según el acuerdo de abajo.
2. Si el chunk principal sigue pasando los 500 kB, sacar React y Mantine a chunks aparte en `vite.config.ts`.
3. Recargar una vez ante `vite:preloadError` en `main.tsx`, con la marca en `sessionStorage`.
4. Tests de Vitest según el acuerdo.

### Acordado con el usuario (2026-11-29, con /acordar)

- **Cómo:** `lazy` de React Router en cada página de `rutas.tsx`, para que cada una sea su propio chunk. `ProveedorSesion`, `RequiereSesion`, `Marco`, `Login` y `NoEncontrada` se cargan desde el inicio. `recharts` y `@mantine/charts` quedan solo en el chunk del progreso.
- **Si el chunk principal sigue pasando los 500 kB:** sacar React y Mantine a chunks aparte con la opción de Vite 8. No se sube `chunkSizeWarningLimit`.
- **Chunk viejo después de un deploy:** `main.tsx` escucha `vite:preloadError` y recarga la página una vez (`index.html` tiene `no-store`). Una marca en `sessionStorage` evita el bucle: si vuelve a fallar, se muestra el error.
- **Sin indicador nuevo** mientras baja un chunk: React Router mantiene la página anterior hasta que la nueva está lista.
- **Tests:** los que renderizan con `rutas` pueden pasar a esperar la página (`findBy…`), sin cambiar lo que comprueban. Un test nuevo de `vite:preloadError` comprueba que recarga una vez y no dos.
- **Terminado cuando:** `./mvnw verify` en verde y el log de `vite build` sin el aviso de 500 kB. El tamaño del chunk principal y el del progreso quedan anotados en `CURRENT_STATE.md`. Se prueba a mano con la app compilada que el login, el plan, el progreso con gráficos y el editor cargan.
- **Fuera de alcance:** `SpaConfig` y la caché de T75.
- **Decisión nueva 119. Bundle dividido por páginas.** "La web carga cada página en su propio chunk (`lazy` de React Router), y React y Mantine van en chunks aparte, así que los gráficos solo bajan en el progreso. No se sube el límite de 500 kB de Vite. Si un chunk ya no existe porque hubo un deploy con la app abierta, la web recarga la página una vez para traer el `index.html` nuevo."

### Archivos

- `web/src/rutas.tsx`
- `web/src/main.tsx`
- `web/vite.config.ts`
- `web/src/rutas.test.tsx` y los tests de `web/src/paginas/` que renderizan con `rutas` (solo para esperar la página con `findBy…`)
- Un test nuevo de `vite:preloadError`
- `docs/DECISIONS.md` (decisión 119, al cerrar)

### Terminado cuando

- El log de `vite build` no tiene el aviso de 500 kB.
- `recharts` y `@mantine/charts` quedan solo en el chunk del progreso.
- El test de `vite:preloadError` comprueba que recarga una vez y no dos.
- `./mvnw verify` en verde.
- El tamaño del chunk principal y el del progreso quedan anotados en `CURRENT_STATE.md`.
- Probado a mano con la app compilada: el login, el plan, el progreso con gráficos y el editor cargan.

### Fuera de alcance

- `SpaConfig` y la caché de T75.
- Subir `chunkSizeWarningLimit`.
- Un indicador de carga nuevo mientras baja un chunk.
- Otras tareas del paso 9 (T74, T77–T79).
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
