# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T64. Nombre de la app: Erreme (B)

Decimotercera tarea del paso 8 (decisión 102; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). Se sumó el 2026-11-29 y va después de T53. La app pasa a llamarse "Erreme" en la pestaña del navegador, en el encabezado del `Marco`, arriba del título del login y del registro, y en el título del README y de Swagger.

### Acordado con el usuario (2026-11-29, con /acordar)

Sin decisión nueva: la cubre la 102.

- **Login y registro.** "Erreme" va en un texto chico arriba del `Title`, en negrita y con el color del tema (`Text fw={700} c="blue"` o similar), como marca. Abajo sigue el título actual. Sin logo (los íconos llegan en T63).
- **Encabezado del `Marco`.** "Erreme", con el mismo `Title order={4}`.
- **Pestaña.** `<title>Erreme</title>` en `web/index.html`, igual en todas las páginas; títulos por página, fuera de alcance.
- **Swagger, README y `pom.xml`.**
  - En `OpenApiConfig`, título "Erreme" y descripción "API REST de Erreme. …".
  - En el README, `# Erreme` y abajo la línea "App de entrenamiento para jugadores y entrenadores".
  - En el `pom.xml`, `<description>Erreme</description>` (el `artifactId` no cambia).
- **Tests y criterio.**
  - Vitest: el encabezado, el login y el registro muestran "Erreme".
  - `OpenApiTest`: el título de `/v3/api-docs` es "Erreme".
  - `git grep -i "app de entrenamiento"` sobre `web/`, `README.md`, `src/main` y `pom.xml` no encuentra nada, salvo la línea descriptiva del README.
  - `./mvnw test` y `./mvnw verify` en verde.

### Qué hacer

1. Cambiar el nombre en la web (`index.html`, `Marco`, `Login` y `Registro`), en `OpenApiConfig`, en el README y en el `pom.xml`, según lo acordado.
2. Sumar los tests de Vitest y el de `OpenApiTest`, y revisar con `git grep -i "app de entrenamiento"` que no quede el nombre viejo.

### Archivos

- `web/index.html`, `web/src/sesion/Marco.tsx`, `web/src/paginas/Login.tsx`, `web/src/paginas/Registro.tsx` y `web/src/rutas.test.tsx`
- `src/main/java/com/entrenamiento/app_entrenamiento/config/OpenApiConfig.java` y `src/test/java/com/entrenamiento/app_entrenamiento/config/OpenApiTest.java`
- `README.md` y `pom.xml`
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Hay tests de que el encabezado, el login y el registro muestran "Erreme", y de que el título de `/v3/api-docs` es "Erreme".
- `git grep -i "app de entrenamiento"` sobre `web/`, `README.md`, `src/main` y `pom.xml` no encuentra nada, salvo la línea descriptiva del README.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).

### Fuera de alcance

- El manifest y los íconos de la PWA (T63) y los títulos por página.
- Cambiar el paquete Java, el `artifactId`, la carpeta del repo, la base de datos o la dirección del servidor (102).
- Cambiar `deploy.yml` o `actualizar.sh`.

### Verificación pendiente

- **"Compartir" de los códigos en un celular de verdad (T53).** En el panel del navegador no hay Web Share API, así que se probó a mano el "Copiar link" (en 375 px); el botón "Compartir" con `navigator.share` lo cubren solo los tests con el navegador simulado.
- **Copia de los backups fuera del servidor.** Desde el 2026-11-29, `backup.sh` (solo en el servidor) hace un `pg_dump` diario a las 03:30 en `backups/` (quedan los 14 más nuevos, junto con los de `actualizar.sh`), pero el servidor tiene un solo disco: falta llevar una copia a otro lado (por ejemplo, que la Mac la baje sola). Quedó para más adelante.
- **Desplegable del `Select` con búsqueda dentro del cajón en un celular (T51).** En la emulación de celular del panel del navegador (ancho menor a 768 px, con UA de Android y táctil), el desplegable del ejercicio en el alta de `/rm` quedaba oculto: floating-ui lo ubicaba 4 veces más lejos y más ancho de lo real. En escritorio y en 800 px emulados se ve bien, y el alta desde el aviso del plan (con el ejercicio ya elegido) anda en 375 px. Falta probarlo en un celular de verdad.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
