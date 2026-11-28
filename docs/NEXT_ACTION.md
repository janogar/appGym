# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T43. API: refresh token en cookie (M)

Segunda tarea del paso 8 (decisión 88; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). El refresh token deja de viajar en el cuerpo y pasa a una cookie `HttpOnly` en login, refresh, `yo/password` y logout. Swagger se actualiza.

### Qué hacer

Lo que dice "Acordado con el usuario" (abajo), sobre la decisión 88.

### Archivos

- `controller/AuthController`, `controller/YoController` (`POST /api/yo/password`) y una clase nueva `controller/RefreshTokenCookie`
- `service/LoginService` (record `Sesion`) y lo que haga falta en los services de refresh, logout y cambio de contraseña
- `dto/LoginResponse`; se borra `dto/RefreshTokenRequest`
- Tests: `AuthControllerTest`, `PasswordControllerTest`, `BloqueoControllerTest`, `UsuarioControllerTest`, `support/ApiTest` (helper de la cookie) y los unitarios de servicios que toquen `Sesion`
- `README.md` (autenticación con la cookie), `docs/PROJECT_MAP.md`

### Terminado cuando

- Los tests de API comprueban los atributos de la cookie, el cuerpo sin `refreshToken`, el refresh y el logout por cookie, y que se mantienen la rotación y la reutilización.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` está al día: los DTOs, los endpoints de auth y `AuthControllerTest`.

### Fuera de alcance

- La web: login, sesión, cliente HTTP y tipos generados (T44 y T45).
- El reset de contraseña del ADMIN: no toca cookies.
- Cambiar `deploy.yml` o `actualizar.sh`.

### Acordado con el usuario (2026-11-28, con /acordar)

Sobre la decisión 88 (tokens en el navegador).

1. **Nombre de la cookie:** `refresh_token`. `__Host-` no sirve porque exige `Path=/`.
2. **Dónde se arma:** una clase nueva `controller/RefreshTokenCookie` arma la cookie y la que la borra, con `ResponseCookie`. `LoginService` devuelve un record interno `Sesion(LoginResponse respuesta, String refreshToken)`; el controller pone el token en la cookie y devuelve solo `respuesta`. Los servicios no reciben `HttpServletResponse`.
3. **DTOs:** `LoginResponse` pasa a `{accessToken, tipo, expiraEn}`. Se borra `RefreshTokenRequest`. `refresh` y `logout` no leen el cuerpo: si llega uno con `refreshToken`, se ignora (no da 400).
4. **Reglas por endpoint** (rotación, reutilización y revocación quedan igual):

   | Endpoint | Cookie de entrada | Respuesta |
   |---|---|---|
   | `POST /api/auth/login` | — | 200 + `Set-Cookie` nueva |
   | `POST /api/auth/refresh` | `refresh_token` | 200 + cookie rotada. Sin cookie, o con una inválida, vencida o reutilizada: 401 con el mismo mensaje de hoy y la cookie borrada (`Max-Age=0`) |
   | `POST /api/auth/logout` | `refresh_token` (opcional) | 204 siempre, y siempre borra la cookie |
   | `POST /api/yo/password` | — | 200 + cookie nueva (sirve aunque la cookie use `Path=/api/auth`) |
   | `POST /api/usuarios/{id}/reset-password` | — | Sin cambios, sin cookie |

5. **`Secure`:** siempre, sin propiedad para apagarlo. Chrome y Firefox aceptan cookies `Secure` en `http://localhost`.
6. **Swagger:** se actualizan las descripciones de login, refresh, logout y `yo/password`, y se documenta el header `Set-Cookie` en sus `@ApiResponse`. La cookie no se declara como parámetro (`@Parameter(in = COOKIE)`), para que no entre en los tipos de T44.
7. **Tests:**
   - Se adaptan `AuthControllerTest`, `PasswordControllerTest`, `BloqueoControllerTest` y los casos de `UsuarioControllerTest` que leen `refreshToken` del cuerpo. Un helper en `ApiTest` saca la cookie de la respuesta. Los tests unitarios de servicios solo cambian en lo que toque `Sesion`.
   - Casos nuevos:
     - los atributos exactos de la cookie (`HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/auth`, `Max-Age=604800`);
     - el cuerpo no trae `refreshToken`, en login, refresh y `yo/password`;
     - el refresh con la cookie rota (la nueva sirve y la vieja da 401);
     - reutilizar una cookie revoca todas las del usuario;
     - el refresh sin cookie da 401;
     - el refresh con el formato viejo (token solo en el cuerpo) da 401;
     - el logout por cookie revoca el token y devuelve la cookie borrada, y el logout sin cookie da 204.
8. **Terminado cuando:**
   - Se cumple lo de `CURRENT_STATE.md`.
   - `./mvnw test` está en verde.
   - `PROJECT_MAP.md` está al día: los DTOs, los endpoints de auth y `AuthControllerTest`.

#### Decisión nueva

92. **Detalle de la cookie del refresh token.** La cookie se llama `refresh_token`, siempre lleva `Secure` y la arma `controller/RefreshTokenCookie` con `ResponseCookie`; `LoginService` devuelve el token aparte de `LoginResponse`. `refresh` y `logout` ignoran el cuerpo. Un `refresh` que da 401 y todo `logout` devuelven la cookie borrada (`Max-Age=0`, misma ruta). El reset del ADMIN no toca cookies. Swagger documenta `Set-Cookie` sin declarar la cookie como parámetro. Amplía la decisión 88. Aplicada en T43.

### Verificación pendiente

- **Servidor después del push a `main` de T40 (2026-11-28).** `deploy.yml` corre `actualizar.sh` en `/DATA/AppData/app-entrenamiento`. Hay que confirmar que la app arrancó y que Flyway aplicó V8–V21: V8 falla si la base ya tiene emails repetidos, y V15 borra las tablas del modelo viejo con lo que tengan (decisión 48). Después: login del primer ADMIN y cambio de su contraseña, si no se hizo. Desde T39 corre el borrado programado a las 04:00 de Buenos Aires (`BORRADO_CRON`; `-` lo apaga). `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se puede ver desde acá.
- **Servidor para el paso 8 (antes de T63).** Hay que confirmar que tiene dominio y HTTPS (decisión 91) y salida a internet al correr `./mvnw package`, porque el plugin baja Node y los paquetes npm (87).
- **Web de T42 en el navegador.** `./mvnw package` y el jar se probaron con `curl` (ver `SESSION_LOG.md`), pero la página no se abrió en un navegador: falta ver el tema según el sistema y la navegación a `/prueba`, y `npm run dev` con la API levantada.
- **Node en la Mac.** No está instalado (en T42 se usó el que baja el plugin en `web/node`). Para desarrollar la web hay que instalar Node 26.13.1 (README, "Web").
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
