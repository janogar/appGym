# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T15. Login con JWT de acceso (A)

Segunda tarea del paso 4 (lista en `CURRENT_STATE.md`, "Paso 4: tareas"). Reemplaza HTTP Basic por un access token JWT (decisiones 1 y 57, sección 3). Es de riesgo alto porque cambia la autenticación de todos los tests de API.

### Qué hacer

1. **Dependencia.** `spring-boot-starter-oauth2-resource-server` en `pom.xml`. Sin jjwt y sin filtro propio (decisión 57).
2. **Firma y validación.** `JwtEncoder` y `JwtDecoder` de Nimbus con HS256 y el secreto de la variable `JWT_SECRET`, leída por una propiedad en `application.properties`. Sin `JWT_SECRET`, o con uno demasiado corto para HS256, la app no arranca. Nunca un secreto en el código; los tests usan uno propio de test.
3. **`POST /api/auth/login`** (público). Recibe `{email, password}` y devuelve `{accessToken, tipo: "Bearer", expiraEn}`, con 15 minutos de vida (sección 3). El token lleva el id del usuario (`sub`) y el rol. Credenciales incorrectas o usuario inactivo dan 401 en `ProblemDetail`, sin decir cuál de las dos falló.
4. **Cadena de seguridad.** `SecurityConfig` valida `Bearer` con `oauth2ResourceServer().jwt()` y deja de usar `httpBasic` (decisión 1). Sigue `STATELESS`, solo `/api/**` y Swagger; 401 y 403 en JSON como hoy (`RespuestaProblemaJson`).
5. **Principal.** Los controllers siguen recibiendo el usuario autenticado con id y rol: el `Jwt` se convierte al principal que usan hoy (`UsuarioPrincipal` o `UsuarioAutenticado`), sin ir a la base en cada request. Los controllers no cambian más allá de eso.
6. **Tests.** `support/ApiTest` pasa a Bearer (el helper `conCredenciales` emite un token o hace login). Tests nuevos del login: 200 con token válido, 401 con contraseña incorrecta, con usuario inactivo y con token vencido, mal firmado o sin `Bearer`. `YoControllerTest` y `SeguridadRutasTest` se ajustan a Bearer.
7. **Swagger.** `OpenApiConfig` pasa del esquema `basic` al `bearer` (JWT); el login figura como público. `OpenApiTest` se ajusta.
8. **Documentación.** README: cómo obtener el token, cómo usarlo en Swagger ("Authorize") y la variable `JWT_SECRET`. `PROJECT_MAP.md`: endpoint de login, dependencia y tests.

### Archivos

- `pom.xml`, `src/main/resources/application.properties`
- `config/SecurityConfig.java`, `config/OpenApiConfig.java`
- `security/` (conversión del `Jwt` al principal; `UsuarioPrincipal`, `UsuarioAutenticado`)
- `api/AuthController.java` (nuevo), un service de login en `service/` (nuevo) y sus records en `dto/`
- `service/UsuarioDetailsService.java`, si el login lo reutiliza para validar la contraseña
- `src/test/java/.../support/ApiTest.java`, `support/ApiTestInfraestructuraTest.java`, `api/YoControllerTest.java`, `config/SeguridadRutasTest.java`, `config/OpenApiTest.java` y el test nuevo del login
- `README.md`, `docs/PROJECT_MAP.md`

### Terminado cuando

- `POST /api/auth/login` devuelve un access token de 15 minutos firmado con `JWT_SECRET`.
- `/api/**` acepta `Authorization: Bearer <token>` y rechaza HTTP Basic con 401.
- Un token vencido, mal firmado o sin `Bearer` da 401 en `ProblemDetail`.
- Swagger UI permite autorizarse con el token.
- `./mvnw test` en verde.

### Fuera de alcance

- Refresh token y logout (T16).
- Registro con códigos de invitación (T17); permisos del ADMIN (T18).
- Hacer cumplir `debeCambiarPassword` (T19); bloqueos e intentos fallidos (T20); auditoría de logins fallidos (T21).
- Mergear a `main` (decisión 42).

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
