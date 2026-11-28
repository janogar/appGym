# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T44. Tipos generados y cliente HTTP de la web (B)

Tercera tarea del paso 8 (decisiones 88 y 89; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). Prepara lo que usan todas las pantallas para hablar con la API: los tipos de los DTOs y un cliente que agrega el access token, lo renueva con la cookie de T43 y convierte los errores. Todavía no hay pantallas reales (el login es T45).

### Acordado con el usuario (2026-11-28, con /acordar)

- **Tipos:** se generan con `openapi-typescript` y se usan con `openapi-fetch` (pedidos tipados por ruta, parámetros y cuerpo).
- **Origen del `/v3/api-docs`:** la API levantada. `npm run tipos` corre `openapi-typescript http://localhost:8080/v3/api-docs -o src/api/esquema.ts`, con `./mvnw spring-boot:run` andando (queda en el README). Se versiona solo `esquema.ts`.
- **Archivos, en `web/src/api/`:**
  - `esquema.ts`: generado; no se edita a mano y ESLint lo ignora.
  - `sesion.ts`: el access token en una variable del módulo, nunca en `localStorage` (88), con `obtenerToken`, `guardarToken`, `borrarToken` y `alTerminarSesion(callback)` (lo usa T45 para mandar al login).
  - `errores.ts`: `ErrorApi extends Error` con `status`, `titulo` y `detalle`.
  - `cliente.ts`: el cliente de `openapi-fetch` con un `fetch` propio que aplica las reglas de abajo.
- **Reglas del cliente:**
  - Agrega `Authorization: Bearer <token>` si hay token.
  - Ante un 401, hace un solo `POST /api/auth/refresh`, guarda el token nuevo y repite el pedido una vez. Si el refresh da 401, borra el token, avisa que la sesión terminó y lanza el `ErrorApi` 401.
  - Varios 401 al mismo tiempo comparten un solo refresh en curso (una promesa común). Si salieran dos refresh con la misma cookie, el segundo contaría como reutilización y la API revocaría todas las sesiones del usuario (61).
  - Los pedidos a `/api/auth/*` (login, refresh y logout) no disparan la renovación.
  - Toda respuesta que no es 2xx se convierte en `ErrorApi`: con `status`, `title` y `detail` del `ProblemDetail` (40) cuando lo trae; si no lo trae (por ejemplo un 502 en HTML), con un detalle genérico. Un fallo de red da `status` 0 con "No se pudo conectar con el servidor".
  - Un helper `pedir()` devuelve `data` o lanza el `ErrorApi`, para usarlo en las `queryFn` de TanStack Query.
  - El 403 por `debeCambiarPassword` no se trata acá (T45).
- **MSW:** la versión estable actual (2.x), fijada en el `package-lock.json`. `setup.ts` agrega `server.listen({ onUnhandledRequest: 'error' })`, `resetHandlers` y `close`. Los handlers se definen en cada test.
- **Tests (`src/api/cliente.test.ts`):**
  - Se manda el `Bearer`.
  - Un 401 lleva al refresh y el reintento sale bien, con el token nuevo.
  - Si el refresh falla, la sesión termina y se lanza el 401.
  - Dos pedidos con 401 al mismo tiempo hacen un solo refresh.
  - Un 401 del login no hace refresh.
  - Un `ProblemDetail` se convierte en `ErrorApi` con `status` y `detalle`.
  - Un cuerpo que no es `ProblemDetail` da el detalle genérico.
- **Decisión nueva 93** (entra a `DECISIONS.md` al cerrar esta tarea):
  > **93. Cliente HTTP de la web.** Los tipos se generan con `openapi-typescript` desde la API levantada (`npm run tipos`) a `web/src/api/esquema.ts`, que se versiona, y se usan con `openapi-fetch`. El access token vive en una variable del módulo `api/sesion.ts`. Ante un 401 fuera de `/api/auth/*`, el cliente hace un solo refresh compartido por todos los pedidos en curso y repite cada pedido una vez; si el refresh falla, borra el token y avisa que la sesión terminó. Todo error se convierte en un `ErrorApi` con `status`, `titulo` y `detalle`, tomados del `ProblemDetail` cuando lo hay. Amplía las decisiones 88 y 89.

### Qué hacer

1. Generar los tipos con `npm run tipos` a `web/src/api/esquema.ts` (89), según lo acordado.
2. Escribir `sesion.ts`, `errores.ts` y `cliente.ts` con las reglas acordadas.
3. Sumar MSW a `setup.ts` y escribir los tests de Vitest acordados.

### Archivos

- `web/package.json` y `web/package-lock.json` (dependencias y el script `tipos`)
- `web/src/api/` (`esquema.ts`, `sesion.ts`, `errores.ts`, `cliente.ts`, `cliente.test.ts`)
- `web/src/test/setup.ts` (MSW) y `web/eslint.config.js` (ignorar `esquema.ts`)
- `README.md` (sección "Web": cómo regenerar los tipos), `docs/PROJECT_MAP.md`

### Terminado cuando

- El archivo de tipos está generado y versionado, con su script.
- Los tests de Vitest cubren la renovación (incluido el refresh compartido entre dos pedidos) y el error de un `ProblemDetail`.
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
