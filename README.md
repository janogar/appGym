# Erreme

**Erreme** is a full-stack, mobile-first web application and Progressive Web App (PWA) built for strength coaches, athletes, and administrators to design multi-week training plans, log workouts, and analyze performance in production.

## Key Features

- **Training Templates & Fast Builder** — Multi-week plans using `% of 1RM`, fixed loads, bodyweight/timed sets, blocks, circuits, and quick text-notation import with learned coach vocabulary.
- **Athlete Daily Workout** — Automatic load calculations from 1RM history, quick set/circuit logging, pre- and post-session wellness & pain-zone tracking, technique video clips, YouTube exercise demos, and themed PDF export.
- **Progress & Analytics** — Weekly compliance and volume charts, 1RM evolution graphs (`3m` / `1y` / all), body weight & relative strength tracking (`× BW`), and a coach dashboard (`/hoy`) with high-pain alerts.
- **Web Push Notifications** — Service Worker + VAPID push notifications and in-app notification bell for new 1RMs, completed sessions, uploaded clips, comments, and high-pain alerts.
- **Security & Roles** — Multi-role RBAC (`ADMIN`, `COACH`, `ATHLETE`), invite-code onboarding, stateless JWT access tokens (`15 min`) with rotating `HttpOnly` refresh cookies (`7 days`), automatic lockout, full audit trail, and OpenAPI-typed client generation.

## Tech Stack

- **Backend:** Java 21, Spring Boot 4, Spring Security (OAuth2 Resource Server / Nimbus JWT + VAPID), Spring Data JPA, PostgreSQL 18, Flyway, springdoc-openapi, Maven Wrapper (`./mvnw`)
- **Frontend (`web/`):** React 19, TypeScript 6, Vite 8, React Router 8, Mantine 9 (`@mantine/core`, `@mantine/charts`, `@mantine/notifications`), TanStack Query 5, Recharts, `openapi-fetch`, `jsPDF`
- **Testing:** **1,656 automated tests** (1,073 backend JUnit 5 / Mockito / Testcontainers / ArchUnit + 583 Vitest / Testing Library / MSW)
- **Deployment:** Docker / PostgreSQL 18, GitHub Actions (`deploy.yml`), HTTPS via Tailscale Funnel, automated backups

Project documentation in `docs/`: `DECISIONS.md`, `PROJECT_MAP.md`, `CURRENT_STATE.md`, and `NEXT_ACTION.md`.

---

## Documentación técnica y operación (ES)

## Requisitos

- Java 21
- Docker (con Docker Compose) para la base de datos local y para los tests
- Internet la primera vez que Maven Wrapper necesite descargar Maven, y en cada `./mvnw package` o `./mvnw verify` que tenga que bajar Node o los paquetes npm de la web
- Node 26.13.1 (solo para desarrollar la web; ver "Web")

## Base de datos local

La aplicación usa PostgreSQL. Para levantarla:

```bash
docker compose up -d
```

Esto crea el contenedor `entrenamiento-postgres` (PostgreSQL 18) con un volumen persistente (`postgres_18_data`), así los datos sobreviven a reinicios. Para detenerla: `docker compose down` (conserva los datos) o `docker compose down -v` (borra también el volumen).

El esquema lo crea Flyway al arrancar la aplicación (`src/main/resources/db/migration`). Hibernate solo lo valida (`ddl-auto=validate`).

### Variables de entorno

| Variable | Usada por | Valor por defecto (solo desarrollo local) |
|---|---|---|
| `DB_URL` | aplicación | `jdbc:postgresql://localhost:5433/entrenamiento` |
| `DB_USER` | aplicación y compose | `entrenamiento` |
| `DB_PASSWORD` | aplicación y compose | `entrenamiento` |
| `DB_NAME` | compose | `entrenamiento` |
| `DB_PORT` | compose (puerto del host) | `5433` |
| `ADMIN_EMAIL` | aplicación (primer ADMIN) | sin valor |
| `ADMIN_PASSWORD` | aplicación (primer ADMIN) | sin valor |
| `JWT_SECRET` | aplicación (firma del access token, HS256) | sin valor: **obligatoria**, al menos 32 bytes |

Los valores por defecto sirven solo para desarrollo local. En cualquier otro entorno hay que definirlas.

`JWT_SECRET` no tiene valor por defecto: sin ella, o con menos de 32 bytes, la aplicación no arranca. Cada entorno usa su propio secreto, que nunca va al repositorio. Para generar uno:

```bash
openssl rand -base64 48
```

El compose publica PostgreSQL en el puerto **5433** del host (y no en el 5432) para no chocar con un PostgreSQL instalado en la máquina. Con los valores por defecto no hace falta definir ninguna variable. Para usar otro puerto:

```bash
DB_PORT=5434 docker compose up -d
DB_URL=jdbc:postgresql://localhost:5434/entrenamiento ./mvnw spring-boot:run
```

## Arranque

```bash
docker compose up -d
JWT_SECRET='un-secreto-de-al-menos-32-bytes' ./mvnw spring-boot:run
```

La API queda en `http://localhost:8080/api/...`. Fuera de `/api/**`, `/actuator/**` y Swagger, los GET son de la web: un archivo que existe se sirve tal cual y cualquier otra ruta devuelve `index.html` (ver "Web"). `spring-boot:run` no arma la web: si no quedó armada de un `./mvnw package` anterior, esas rutas dan 404. Un `/api/...` que no existe da 401 sin credenciales y 404 con credenciales.

### Autenticación

`POST /api/auth/login` (público) recibe email y contraseña y devuelve un access token JWT que dura 15 minutos. El refresh token, que dura 7 días, no va en el cuerpo: llega en la cookie `refresh_token` (`HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/auth`, `Max-Age` de 7 días), que el navegador guarda y manda solo a `/api/auth`. Con `curl`, `-c` la guarda en un archivo y `-b` la manda:

```bash
curl -s -c cookies.txt -X POST http://localhost:8080/api/auth/login -H 'Content-Type: application/json' -d '{"email": "admin@ejemplo.com", "password": "una-clave-segura"}'
```

```json
{"accessToken": "eyJ...", "tipo": "Bearer", "expiraEn": 900}
```

La cookie lleva siempre `Secure`: los navegadores la aceptan en `https://` y en `http://localhost`, pero no en `http://` con otra dirección (decisiones 88 y 91).

`expiraEn` está en segundos. El resto de `/api/**` (salvo `POST /api/registro` y las rutas de `/api/auth`) pide el token en el header `Authorization: Bearer <accessToken>`; sin token, o con uno vencido o mal firmado, responde 401. HTTP Basic ya no se acepta.

Cuando el access token vence, se renueva con la cookie, sin volver a hacer login. `POST /api/auth/refresh` (público) lee el refresh token de la cookie, devuelve un access token nuevo con el mismo formato que el login y reemplaza la cookie por una nueva: el refresh token usado deja de servir. Si se presenta uno ya usado, se revocan todos los refresh tokens del usuario y hay que volver a hacer login. Sin cookie, o con un token vencido, revocado, inexistente o de un usuario desactivado, da 401 y borra la cookie. El cuerpo se ignora: un `refreshToken` en el cuerpo ya no sirve.

```bash
curl -s -b cookies.txt -c cookies.txt -X POST http://localhost:8080/api/auth/refresh
```

Para cerrar sesión, `POST /api/auth/logout` (público) revoca el refresh token de la cookie, la borra y responde 204 (también sin cookie o si el token no existe o ya no servía). El access token sigue valiendo hasta que vence, 15 minutos como máximo.

```bash
curl -s -b cookies.txt -c cookies.txt -X POST http://localhost:8080/api/auth/logout
```

### Cambio de contraseña

Cada usuario cambia su contraseña en `POST /api/yo/password` con su access token, mandando la actual y la nueva (al menos 10 caracteres):

```bash
curl -s -X POST http://localhost:8080/api/yo/password -H 'Authorization: Bearer <accessToken>' -H 'Content-Type: application/json' -d '{"passwordActual": "temporal-1234", "passwordNueva": "mi-clave-definitiva"}'
```

Responde 200 con un access token nuevo, en el mismo formato que el login, y una cookie `refresh_token` nueva: hay que seguir con esos. Todos los refresh tokens anteriores del usuario dejan de servir. Con la contraseña actual incorrecta o una nueva corta da 400 y no cambia nada.

Un usuario marcado para cambiar la contraseña (`debeCambiarPassword`) puede hacer login y renovar el token, pero mientras no la cambie solo le responden `POST /api/yo/password` y el logout: el resto de `/api/**` da 403. Es el caso del primer ADMIN, de un entrenador recién dado de alta y de un usuario al que el ADMIN le reseteó la contraseña. El primer paso de cada uno es, entonces, el login con la contraseña temporal y el cambio con el `accessToken` que devuelve.

### Registro con código de invitación

El registro no es libre: hace falta un código de invitación de un entrenador. El entrenador lo genera con su token (`POST /api/codigos-invitacion`), ve los suyos con `GET /api/codigos-invitacion` y puede revocar uno pendiente con `POST /api/codigos-invitacion/{id}/revocar`. Cada código tiene 10 caracteres, sirve una sola vez y vence a los 7 días.

```bash
curl -s -X POST http://localhost:8080/api/codigos-invitacion -H 'Authorization: Bearer <accessToken del entrenador>'
```

```json
{"id": 1, "codigo": "K7QM2XHP9R", "estado": "PENDIENTE", "creadoEn": "...", "venceEn": "...", "usadoEn": null, "usadoPorId": null, "revocadoEn": null}
```

Con ese código, el jugador se registra en `POST /api/registro` (público) con nombre, apellido, email, contraseña (al menos 10 caracteres) y código. Queda como JUGADOR del entrenador que generó el código, sin plan hasta que su entrenador le asigne uno, y el código pasa a usado. El rol no se elige: el registro no crea entrenadores ni administradores. Un código inexistente, vencido, usado o revocado da 400.

```bash
curl -s -X POST http://localhost:8080/api/registro -H 'Content-Type: application/json' -d '{"nombre": "Ana", "apellido": "Pérez", "email": "ana@ejemplo.com", "password": "una-clave-larga", "codigo": "K7QM2XHP9R"}'
```

La documentación interactiva (Swagger UI) está en `http://localhost:8080/swagger-ui/index.html`. Para probar endpoints protegidos: ejecutar `POST /api/auth/login` desde Swagger, copiar el `accessToken`, apretar "Authorize" y pegarlo (sin el prefijo `Bearer`).

## Usuarios iniciales

La base arranca sin usuarios y el código no trae credenciales. El primer ADMIN se crea al arrancar a partir de `ADMIN_EMAIL` y `ADMIN_PASSWORD`:

```bash
ADMIN_EMAIL=admin@ejemplo.com ADMIN_PASSWORD='una-clave-segura' JWT_SECRET='un-secreto-de-al-menos-32-bytes' ./mvnw spring-boot:run
```

- Se crea solo si no existe ningún ADMIN. Si ya hay uno, no se toca nada (ni su contraseña), aunque las variables cambien.
- Queda activo y marcado para cambiar la contraseña (`debeCambiarPassword`): después del primer login, lo primero es cambiarla en `POST /api/yo/password` (ver "Cambio de contraseña"); hasta entonces el resto de la API le da 403.
- Si falta alguna de las dos variables, no se crea ningún ADMIN: la app arranca igual y deja un aviso en el log.
- El registro público (`POST /api/registro`) crea solo jugadores: no hay forma de registrarse como ADMIN ni como ENTRENADOR.

### Alta de entrenadores

Los entrenadores los da de alta el ADMIN, con su access token, en `POST /api/entrenadores`. Manda nombre, apellido, email y una contraseña temporal de al menos 10 caracteres, que le pasa al entrenador por fuera de la app:

```bash
curl -s -X POST http://localhost:8080/api/entrenadores -H 'Authorization: Bearer <accessToken del ADMIN>' -H 'Content-Type: application/json' -d '{"nombre": "Carla", "apellido": "Gómez", "email": "carla@ejemplo.com", "password": "temporal-1234"}'
```

Responde 201 con el usuario creado (sin la contraseña). El entrenador queda activo y marcado para cambiar la contraseña (`debeCambiarPassword`): hace login con la temporal, la cambia en `POST /api/yo/password` y, con el access token nuevo, ya puede generar códigos de invitación. Un email repetido da 409, datos incompletos o una contraseña corta dan 400, y cualquier otro rol recibe 403.

### Reset de contraseña

No hay recuperación por email. Si un usuario olvida su contraseña, el ADMIN le asigna una temporal (al menos 10 caracteres) en `POST /api/usuarios/{id}/reset-password` y se la pasa por fuera de la app:

```bash
curl -s -X POST http://localhost:8080/api/usuarios/7/reset-password -H 'Authorization: Bearer <accessToken del ADMIN>' -H 'Content-Type: application/json' -d '{"password": "temporal-5678"}'
```

Responde 204. El usuario queda marcado para cambiar la contraseña y se revocan todos sus refresh tokens; un access token que ya tuviera sigue valiendo hasta que vence (15 minutos como máximo). El ADMIN nunca ve la contraseña guardada. Un usuario inexistente da 404, una contraseña corta 400 y cualquier otro rol recibe 403.

### Bloqueos

Bloquear no es lo mismo que desactivar. Hay dos tipos de bloqueo:

- **Automático:** 5 contraseñas incorrectas seguidas bloquean al usuario 15 minutos, y el bloqueo se levanta solo al vencer. Un login correcto reinicia el conteo. Los intentos con un email que no existe y los que se hacen mientras el usuario ya está bloqueado no cuentan.
- **Manual:** lo pone el ADMIN y solo él lo levanta.

```bash
curl -s -X POST http://localhost:8080/api/usuarios/7/bloquear -H 'Authorization: Bearer <accessToken del ADMIN>'
curl -s -X POST http://localhost:8080/api/usuarios/7/desbloquear -H 'Authorization: Bearer <accessToken del ADMIN>'
```

- Los dos responden 204, también si el usuario ya estaba en ese estado.
- Desbloquear levanta el bloqueo manual y también un bloqueo automático vigente.
- Bloquear revoca todos los refresh tokens del usuario. Un access token que ya tuviera sigue valiendo hasta que vence (15 minutos como máximo).
- Un usuario bloqueado recibe en el login el mismo 401 que cualquier fallo, y no puede renovar el token.
- Un usuario inexistente da 404, el ADMIN que intenta bloquearse a sí mismo recibe 400 y cualquier otro rol recibe 403.

El ADMIN también lee los datos de cualquier jugador (`GET /api/jugadores/{id}` y el plan, RM, resultados y progreso que cuelgan de esa ruta), pero no los edita: editar el plan o cargar resultados o RM le da 403.

### Auditoría

Quedan registrados, con quién, qué, sobre quién y cuándo (UTC):

- cada login fallido por contraseña incorrecta de un usuario existente (un email que no existe no se registra);
- el bloqueo automático, el bloqueo manual y el desbloqueo;
- el reset de contraseña;
- cada alta de RM, cargada por el jugador o creada al registrar un resultado que supera el RM vigente (el detalle dice el ejercicio y el peso).

En los eventos que produce el sistema (login fallido y bloqueo automático) el actor queda vacío. Una acción rechazada (403, 400, 404) no deja registro.

```bash
curl -s http://localhost:8080/api/auditoria -H 'Authorization: Bearer <accessToken del ADMIN>'
```

Devuelve la lista completa, del evento más nuevo al más viejo. Solo la lee el ADMIN: cualquier otro rol recibe 403.

## Web

La web es una SPA de React + Vite + TypeScript en `web/` (decisiones 86 y 87): Mantine para los componentes, React Router para las rutas y TanStack Query para los pedidos a la API. En producción no hay servidor Node: `./mvnw package` la arma y la mete en el jar, y Spring la sirve desde el mismo origen que la API.

### Instalar Node en la Mac

Hace falta la misma versión que usa `frontend-maven-plugin` en `pom.xml` (`nodeVersion`): **Node 26.13.1**. Por ejemplo, con [nvm](https://github.com/nvm-sh/nvm):

```bash
nvm install 26.13.1
```

```bash
nvm use 26.13.1
```

También sirve el instalador de nodejs.org con esa versión. Maven no lo necesita: el plugin baja su propio Node a `web/node` (ignorado por git).

### Desarrollo

Con la API levantada en `localhost:8080` (ver "Arranque"), en otra terminal:

```bash
cd web
```

```bash
npm install
```

```bash
npm run dev
```

La web queda en `http://localhost:5173`. Vite recarga los cambios al guardar y redirige `/api` a `http://localhost:8080`, así que no hace falta CORS.

Otros scripts, dentro de `web/`:

- `npm test`: los tests de la web (Vitest + Testing Library).
- `npm run lint`: ESLint.
- `npm run build`: chequea los tipos y arma `web/dist`.
- `npm run tipos`: regenera `src/api/esquema.ts`, los tipos de la API, desde `http://localhost:8080/v3/api-docs` (decisión 89). Necesita la API levantada con `./mvnw spring-boot:run` (ver "Arranque") y Swagger encendido, como en desarrollo. Se corre cada vez que cambia un DTO o un endpoint, y `esquema.ts` se commitea con ese cambio; no se edita a mano.

### Instalarla como app

La web es una PWA instalable con service worker para avisos push (decisiones 86, 113 y 159): `web/public/manifest.webmanifest`, `web/public/sw.js` y los íconos, generados desde `web/iconos/erreme.svg`. No hay botón "Instalar" en la app; se instala desde el navegador, con la web abierta en `https://erreme.tail7a67d4.ts.net`:

- **Android (Chrome):** menú ⋮ → "Instalar app" (o "Agregar a la pantalla principal").
- **iPhone (Safari):** botón Compartir → "Agregar a inicio".
- **Computadora (Chrome o Edge):** el ícono de instalar en la barra de direcciones, o menú → "Instalar Erreme".

### Con Maven

- `./mvnw test` no compila ni prueba la web.
- `./mvnw package` corre `npm ci` y `npm run build` y copia `web/dist` a `target/classes/static`. El jar sirve la web en `/`, y recargar una ruta de la SPA (por ejemplo `/plan`) devuelve `index.html`.
- `./mvnw verify` hace lo mismo y además corre los tests de la web (`npm test`). Una tarea que toca la web pasa `./mvnw test` y también `./mvnw verify` (decisión 89).

## Despliegue

Cada push a `main` despliega: `.github/workflows/deploy.yml` corre en el runner del servidor (`self-hosted`) y ejecuta `./actualizar.sh` en `/DATA/AppData/app-entrenamiento`. `actualizar.sh` no está en el repositorio. Es quien arranca la aplicación, así que tiene que definir las variables de abajo, con los valores del servidor y nunca los de desarrollo.

El servidor necesita Java 21 y un PostgreSQL al que llegue `DB_URL`. La base arranca vacía: al primer arranque, Flyway aplica las migraciones (V1–V21; V15 borra las tablas del modelo viejo de días) y Hibernate solo valida el esquema (`ddl-auto=validate`). Los datos de la versión anterior (SQLite) no se migran (decisiones 2 y 48).

El jar trae la web: el `./mvnw package` del despliegue también la arma, y la primera vez baja Node a `web/node` (decisión 87). La app queda en `https://erreme.tail7a67d4.ts.net` (decisión 101): Tailscale Funnel termina el HTTPS, con un certificado de Let's Encrypt que Tailscale renueva solo, y pasa el tráfico a `127.0.0.1:8081`, el único puerto de la app, que no escucha en otras interfaces. En el servidor, `tailscale funnel status` muestra si está activo, `tailscale funnel --bg 8081` lo prende (queda prendido después de reiniciar) y `tailscale funnel --https=443 off` lo apaga. El HTTPS hace falta para la cookie `Secure` y para instalar la web como app (decisión 91).

Backups (decisión 117): quedan solo en el servidor, en `backups/`, sin copia en otra máquina. `backup.sh` (solo en el servidor) hace un `pg_dump` por semana, los domingos a las 03:30 (cron del usuario `jano`, log en `backups/backup.log`), y se guardan los 5 más nuevos (`entrenamiento-*.sql.gz`). Aparte, `actualizar.sh` hace uno antes de cada despliegue (`antes-deploy-*.sql.gz`) y queda solo el último. Para forzar un backup: `./backup.sh` en `/DATA/AppData/app-entrenamiento`. El servidor tiene un solo disco: si falla, se pierden los datos y los backups.

Para restaurar un backup en una base descartable (por ejemplo, para revisarlo en la Mac):

```bash
scp servidor:/DATA/AppData/app-entrenamiento/backups/entrenamiento-AAAAMMDD-HHMMSS.sql.gz .
docker run --rm -d --name restaurar -e POSTGRES_USER=entrenamiento -e POSTGRES_PASSWORD=prueba -e POSTGRES_DB=entrenamiento -p 5544:5432 postgres:18
gunzip -c entrenamiento-AAAAMMDD-HHMMSS.sql.gz | docker exec -i restaurar psql -q -U entrenamiento -d entrenamiento
docker exec restaurar psql -U entrenamiento -d entrenamiento -c "select max(version) from flyway_schema_history"
```

El dump trae el esquema y las filas de Flyway, así que la app puede arrancar contra esa base (`DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`). Para restaurarlo en el servidor, hay que vaciar antes la base del contenedor `postgres` (con la app parada) y pasarle el dump con el mismo `psql`. `docker stop restaurar` borra la base descartable.

| Variable | Obligatoria | Si falta |
|---|---|---|
| `JWT_SECRET` | Sí, al menos 32 bytes | La aplicación no arranca (tampoco si tiene menos de 32 bytes). |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Sí | Se usan los valores de desarrollo (`localhost:5433`, usuario y contraseña `entrenamiento`). Si ahí no hay una base con esas credenciales, la aplicación no arranca. |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Solo para el primer arranque | Arranca igual, pero no crea el primer ADMIN y deja un aviso en el log. Sin ADMIN no se pueden dar de alta entrenadores. Una vez creado, las variables ya no tienen efecto (ver "Usuarios iniciales"). |
| `ZONA_HORARIA` | No | Se usa `America/Argentina/Buenos_Aires`. Define el día de "hoy" (fecha de resultados, RM y semanas), sin depender de la zona del servidor. Con un identificador inválido la aplicación no arranca (propiedad `app.zona-horaria`). |
| `BORRADO_CRON` | No | Se usa `0 0 4 * * *`: todos los días a las 04:00 (en la zona de `ZONA_HORARIA`) se borran las cuentas desactivadas hace más de 1 año y los eventos de auditoría de más de 2 años (decisión 84). Es un cron de Spring (segundo, minuto, hora, día, mes, día de la semana); con `-` no se borra nada (propiedad `app.borrado.cron`). |
| `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT` | No | Arranca igual, deja un aviso en el log y no manda avisos push (el resto de la app no cambia). Hacen falta las tres: la pública (punto P-256 sin comprimir de 65 bytes) y la privada (escalar de 32 bytes), en base64url sin relleno, y el sujeto, un `mailto:` o un `https:`. Con claves inválidas la aplicación no arranca (propiedades `app.push.clave-publica`, `app.push.clave-privada` y `app.push.sujeto`; decisión 159). |
| `SPRINGDOC_API_DOCS_ENABLED=false`, `SPRINGDOC_SWAGGER_UI_ENABLED=false` | Sí, en producción | Swagger UI y `/v3/api-docs` quedan publicados. Por defecto están encendidos; en producción se apagan con estas dos variables (propiedades `springdoc.api-docs.enabled` y `springdoc.swagger-ui.enabled`). |

`DB_NAME` y `DB_PORT` los usa solo `docker-compose.yml`: hacen falta en el servidor únicamente si el PostgreSQL se levanta con ese compose.

Claves VAPID de los avisos push: se generan una vez con `npx web-push generate-vapid-keys`, que da la pública y la privada exactamente en el formato de arriba. La privada es secreta: va solo en el entorno del servidor, nunca en el repositorio. Si se cambian las claves, las suscripciones que los celulares ya hicieron dejan de servir y cada celular tiene que volver a suscribirse.

## Tests

```bash
./mvnw test
```

Los tests de integración usan Testcontainers: levantan su propio PostgreSQL temporal, por lo que necesitan Docker en ejecución pero no usan ni modifican la base local. Usan su propio secreto JWT (`src/test/resources/config/application.properties`), así que no hace falta definir `JWT_SECRET`.

`./mvnw test` no incluye los tests de la web. Para correrlos también: `./mvnw verify` (o `npm test` dentro de `web/`, ver "Web").
