# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T42. Base del proyecto web (M)

Primera tarea de código del paso 8 (decisiones 86, 87 y 89; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). Arma el proyecto `web/` y su integración con Maven y Spring, con una sola página de prueba. Todavía no hay pantallas reales.

### Qué hacer

1. Crear `web/` con Vite + React + TypeScript (86): Mantine con el tema según el sistema, React Router, TanStack Query y ESLint. Una página de inicio de prueba y una segunda ruta, para probar el fallback.
2. Configurar el proxy de Vite: `/api` va a `http://localhost:8080` (87).
3. Sumar Vitest + Testing Library (89) con un test de la página de prueba, y los scripts `npm test` y `npm run build`.
4. En `pom.xml`, agregar `frontend-maven-plugin` con una versión fija de Node (la LTS vigente) (87):
   - `npm ci` y `npm run build` en `prepare-package`, con `web/dist` copiado a `target/classes/static`;
   - los tests de Vitest en `verify`;
   - `./mvnw test` no toca la web.
5. Hacer que Spring sirva la SPA: `SecurityConfig` deja pasar los archivos estáticos y las rutas de la SPA, sin cambios en `/api/**`. Una ruta que no es de `/api/**` ni un archivo estático devuelve `index.html`, y `/api/**` inexistente sigue dando lo de hoy (401 sin credenciales, 404 con credenciales).
6. Escribir un test de integración del fallback (con un `index.html` de prueba en `src/test/resources/static/` o equivalente) y de que `/api/**` no cambió.
7. Ignorar en `.gitignore` `web/node_modules`, `web/node` y `web/dist`.
8. Explicar en el README el desarrollo de la web: instalar Node en la Mac (la misma versión que el plugin), `npm run dev` con la API levantada, `npm test` y `./mvnw verify`.

### Archivos

- `web/` (nuevo: `package.json`, `package-lock.json`, `vite.config.ts`, `tsconfig*.json`, `index.html`, `src/…`, el test de Vitest)
- `pom.xml`
- `src/main/java/com/entrenamiento/app_entrenamiento/config/SecurityConfig.java`
- El fallback de la SPA: una clase nueva en `config` o en `controller` (respetando ArchUnit)
- Un test de integración nuevo del fallback, y `src/test/resources/static/index.html` si hace falta
- `.gitignore`, `README.md`

### Terminado cuando

- `./mvnw package` arma un jar que sirve la web en `/` y deja `/api/**` como estaba.
- Recargar una ruta de la SPA (por ejemplo `/prueba`) no da 404 ni 401.
- `./mvnw test` no compila la web y sigue en verde.
- `./mvnw verify` corre el test de Vitest y pasa.
- El README explica cómo desarrollar la web.

### Fuera de alcance

- Login, sesión, cliente HTTP y tipos generados (T44 y T45).
- La cookie del refresh token y cualquier otro cambio en la API (T43).
- La PWA (manifest e íconos, T63).
- Cambiar `deploy.yml` o `actualizar.sh` (decisión 87).

### Verificación pendiente

- **Servidor después del push a `main` de T40 (2026-11-28).** `deploy.yml` corre `actualizar.sh` en `/DATA/AppData/app-entrenamiento`. Hay que confirmar que la app arrancó y que Flyway aplicó V8–V21: V8 falla si la base ya tiene emails repetidos, y V15 borra las tablas del modelo viejo con lo que tengan (decisión 48). Después: login del primer ADMIN y cambio de su contraseña, si no se hizo. Desde T39 corre el borrado programado a las 04:00 de Buenos Aires (`BORRADO_CRON`; `-` lo apaga). `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se puede ver desde acá.
- **Servidor para el paso 8 (antes de T63).** Hay que confirmar que tiene dominio y HTTPS (decisión 91) y salida a internet al correr `./mvnw package`, porque el plugin baja Node y los paquetes npm (87).
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
