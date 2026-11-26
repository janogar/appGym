# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T14. Rol ADMIN y primer ADMIN (M)

Primera tarea del paso 4 (lista en `CURRENT_STATE.md`, "Paso 4: tareas"). Resuelve dos bloqueantes para publicar: las contraseñas fijas de `DatosUsuariosIniciales` y la falta de la migración V3 para el rol ADMIN.

### Qué hacer

1. **Migración V3.** El `CHECK` `ck_usuario_rol` de `usuario.rol` admite `ADMIN`, y se agrega la columna `debe_cambiar_password` (`boolean NOT NULL DEFAULT false`).
2. **Modelo.** `Rol.ADMIN` y el campo `debeCambiarPassword` en `Usuario`, con getter y setter.
3. **Primer ADMIN (decisión 6).** Al arrancar, si no existe ningún usuario ADMIN, se crea uno con el email de `ADMIN_EMAIL`, la contraseña de `ADMIN_PASSWORD` (con BCrypt), activo y con `debeCambiarPassword=true`. Si ya hay un ADMIN, no se toca nada. Si faltan las variables, no se crea y se deja un aviso en el log; la app arranca igual. Nunca credenciales en el código.
4. **Sin contraseñas fijas.** `DatosUsuariosIniciales` deja de crear `entrenador@local` y `jugador@local` con `entrenador123` y `jugador123`. La asociación de entrenamientos, RM y resultados huérfanos no aplica, porque la base arranca vacía (decisión 2).
5. **Tests.** `DatosInicialesTest` deja de buscar los usuarios fijos. Tests nuevos del primer ADMIN: se crea con las variables, con `debeCambiarPassword=true` y la contraseña cifrada; no se duplica si ya hay uno; sin variables no se crea.
6. **Documentación.** README: la sección "Usuarios iniciales" pasa a explicar `ADMIN_EMAIL` y `ADMIN_PASSWORD`. `PROJECT_MAP.md`: V3 en migraciones y el cambio en `init`.

### Archivos

- `src/main/resources/db/migration/V3__rol_admin.sql` (nuevo)
- `model/Rol.java`, `model/Usuario.java`
- `init/DatosUsuariosIniciales.java` y un inicializador del primer ADMIN en `init/` (nuevo, o el mismo archivo renombrado)
- `src/main/resources/application.properties` (propiedades que leen `ADMIN_EMAIL` y `ADMIN_PASSWORD`)
- `src/test/java/.../DatosInicialesTest.java` y el test nuevo del primer ADMIN
- `README.md`, `docs/PROJECT_MAP.md`

### Terminado cuando

- V3 aplica sobre una base con V1 y V2, y `usuario.rol` acepta `ADMIN`.
- Con `ADMIN_EMAIL` y `ADMIN_PASSWORD`, al arrancar existe un único ADMIN con `debeCambiarPassword=true`; sin ellas, la app arranca sin ADMIN.
- No queda ninguna contraseña fija en el código (`grep` de `entrenador123` y `jugador123` sin resultados en `src/`).
- `./mvnw test` en verde.

### Fuera de alcance

- JWT, login, refresh tokens (T15, T16).
- Hacer cumplir `debeCambiarPassword` (T19) o darle permisos al ADMIN en `SecurityConfig` o `AccesoJugadorService` (T18).
- Las columnas de otras tareas: `apellido` (T17), intentos y bloqueo (T20).
- Cambiar el registro: sigue aceptando el rol del request hasta T17.
- Mergear a `main` (decisión 42).

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
