# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T45. Login, sesión, contraseña, menú por rol, tema, 401 y 403 (M)

Cuarta tarea del paso 8 (decisiones 61, 64, 65, 86, 88 y 93; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). Primeras pantallas reales de la web, sobre el cliente de T44. En `web/src/api/cliente.ts` el refresh compartido es la función `renovar()`, que T44 dejó sin exportar.

### Acordado con el usuario (2026-11-28, con /acordar)

Se apoya en lo que deja T44 según su acuerdo: `api/cliente.ts`, `api/sesion.ts` (con `alTerminarSesion`) y `ErrorApi`. Con `debeCambiarPassword`, la API da 403 en todo (también en `GET /api/yo`), salvo `POST /api/yo/password` y el logout (64).

- **Rol y `debeCambiarPassword`:** se leen del payload del access token (`sub`, `rol`, `debeCambiarPassword`) con `atob`, sin verificar la firma. Sirven solo para decidir qué se muestra; la API sigue autorizando. Con sesión y sin el claim, se pide `GET /api/yo` para el nombre. La API no cambia.
- **Rutas y páginas** (en `web/src/paginas/` y `web/src/sesion/`):
  - `/login`: email y contraseña. Un 401 muestra "Email o contraseña incorrectos" (el mismo para un bloqueado, 65). Después vuelve a la ruta pedida o va a `/`.
  - `/cambiar-password`: actual, nueva (≥ 10) y la nueva repetida. Largo y coincidencia se controlan en el cliente. Un 400 muestra el `detalle`. Si sale bien, guarda el token nuevo y va a `/`.
  - `/`: inicio con "Hola, <nombre>" y el rol; las tareas de cada rol lo reemplazan.
  - `/sin-permiso` (403): "No tenés permiso para ver esto", con un botón al inicio.
  - Una ruta que no existe muestra una página 404 dentro de la SPA.
  - Se borran `Inicio`/`Prueba` de T42 y su test pasa a las rutas nuevas. `SpaFallbackTest` usa su propio `index.html` y no se toca.
- **Recuperar la sesión al recargar:**
  - Sin token en memoria, se llama una vez a `refresh`, con un loader de pantalla completa mientras tanto. Con 200 sigue en la ruta pedida; con 401 va a `/login`.
  - Usa la promesa compartida de T44, porque `StrictMode` monta dos veces y dos refresh con la misma cookie contarían como reutilización (61).
  - No hay renovación por adelantado antes de `expiraEn`.
- **Guardia `RequiereSesion`:**
  - Sin sesión → `/login`, recordando la ruta pedida.
  - Con el claim `debeCambiarPassword`, todas las rutas llevan a `/cambiar-password` y el menú solo ofrece "Salir".
  - Con un rol que no corresponde → `/sin-permiso`.
  - Cuando `alTerminarSesion` avisa → `/login` con "Tu sesión terminó, volvé a entrar".
  - Un `ErrorApi` 403 dentro de una pantalla se muestra en esa pantalla, sin redirigir.
- **Menú y logout:**
  - `AppShell` de Mantine: burger en el celular y barra lateral fija en pantallas grandes (86).
  - El menú sale de una lista por rol. En T45 tiene "Inicio", "Cambiar contraseña" y "Salir"; cada tarea siguiente suma sus entradas.
  - Salir: `POST /api/auth/logout`, borrar el token, `queryClient.clear()` e ir a `/login`. Si el logout falla, sale igual.
- **Tema:** un botón en el encabezado alterna claro y oscuro con `useMantineColorScheme`. Por defecto sigue al del sistema y Mantine guarda la elección en `localStorage`.
- **Tests de Vitest con MSW:**
  - Login correcto lleva al inicio con el nombre; un login con 401 muestra el mensaje.
  - Al recargar, un refresh con 200 entra sin login y uno con 401 lleva al login.
  - Con el claim, el cambio obligatorio redirige y después de cambiar se llega al inicio.
  - Una nueva corta o distinta de la repetida da error sin llamar a la API.
  - Una ruta de otro rol lleva a 403.
  - El logout lleva al login.
- **Prueba a mano:** en 375 px de ancho, con la API y `npm run dev` levantados: login, recargar, cambio obligatorio (con un reset del ADMIN), logout y tema. Antes hay que instalar Node en la Mac.
- **Terminado cuando:** pasan esos tests, `./mvnw test` y `./mvnw verify` están en verde y se probó a mano en el ancho de un celular.
- **Decisión nueva 94** (entra a `DECISIONS.md` al cerrar T45):
  > **94. Sesión en la web.** La web saca el rol y `debeCambiarPassword` del payload del access token, sin verificar la firma, solo para decidir qué muestra; la API sigue siendo la que autoriza. Al cargar la página recupera la sesión con un único refresh compartido. Con `debeCambiarPassword` todas las rutas llevan a `/cambiar-password`. Una ruta de otro rol lleva a `/sin-permiso`, y una sesión terminada, a `/login` con un aviso. El logout borra el token y la caché de pedidos aunque la API falle. El menú sale de una lista por rol que cada tarea amplía. Amplía la decisión 88.

### Qué hacer

1. Escribir las páginas, la guardia `RequiereSesion`, la recuperación de la sesión y el menú, según lo acordado.
2. Escribir los tests de Vitest acordados.
3. Probar a mano en 375 px de ancho.

### Archivos

- `web/src/paginas/` y `web/src/sesion/` (nuevos), `web/src/rutas.tsx`, `web/src/rutas.test.tsx`, `web/src/main.tsx`
- `web/src/api/cliente.ts` y `web/src/api/sesion.ts` (solo si hace falta exponer el refresh compartido)
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Pasan los tests acordados de login, recuperar la sesión, cambio obligatorio, 403 y logout.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en el ancho de un celular.

### Fuera de alcance

- Registro con código (T46) y las pantallas de cada rol.
- Cambios en la API o en Swagger.
- Cambiar `deploy.yml` o `actualizar.sh`.

### Verificación pendiente

- **Cliente de T44 contra la API real.** Los tests usan MSW; el cliente (`Bearer`, refresh compartido, `ErrorApi`) no se probó todavía con la API levantada. Lo cubre la prueba a mano de T45.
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
