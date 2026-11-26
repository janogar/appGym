# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T21. Auditoría (M)

Octava tarea del paso 4 (lista en `CURRENT_STATE.md`, "Paso 4: tareas"). Desde T19 y T20 existen el reset de contraseñas, los bloqueos y el conteo de logins fallidos, pero no queda registro de quién hizo qué. Esta tarea suma la tabla de auditoría y registra los eventos de las funciones que ya existen (decisión 58), con lectura solo para el ADMIN (decisión 17).

### Qué hacer

1. **Migración V7.** Tabla de auditoría con quién (actor; puede faltar, como en un login fallido), qué (tipo de evento), sobre quién (usuario afectado) y cuándo (instante UTC), más un detalle opcional. Entidad y repository nuevos.
2. **Eventos (decisión 58).** Registrar:
   - login fallido (contraseña incorrecta de un usuario existente, `LoginService`/`BloqueoService`);
   - bloqueo automático, bloqueo manual y desbloqueo (`BloqueoService`);
   - reset de contraseña (`PasswordService`);
   - alta de RM (`RegistroRMService` y el RM que crea `ResultadoService` al superar el vigente).
3. **Lectura.** `GET /api/auditoria`, solo ADMIN (403 al resto), del evento más nuevo al más viejo.
4. **Swagger.** Documentar el endpoint nuevo; `OpenApiTest` ajusta la cantidad de operaciones.
5. **Tests.** Unitarios de los services que registran eventos. De API: cada evento queda registrado con actor, tipo, afectado y fecha; `GET /api/auditoria` del ADMIN los lista en orden; 403 de ENTRENADOR y JUGADOR; 401 sin token.
6. **Documentación.** README (auditoría) y `PROJECT_MAP.md` (migración, endpoint y tests).

### Archivos

- `src/main/resources/db/migration/V7__auditoria.sql`, una entidad en `model/` y un repository en `repository/`
- Un service de auditoría en `service/` y un mapper en `service/mapper/` si hace falta (decisión 39)
- `service/LoginService.java` o `service/BloqueoService.java`, `service/PasswordService.java`, `service/RegistroRMService.java`, `service/ResultadoService.java`
- Un controller en `api/` y un record de respuesta en `dto/`
- Tests unitarios y de API afectados y nuevos, `config/OpenApiTest.java`
- `README.md`, `docs/PROJECT_MAP.md`

### Terminado cuando

- Los logins fallidos, los bloqueos (automático y manual), los desbloqueos, los resets de contraseña y las altas de RM quedan en la auditoría con quién, qué, sobre quién y cuándo.
- `GET /api/auditoria` lo lee solo el ADMIN; otro rol recibe 403.
- `./mvnw test` en verde.

### Fuera de alcance

- Retención de 2 años, anonimización y borrado de cuentas (decisiones 17 y 56: paso 5).
- Eventos de funciones que todavía no existen: desactivaciones, reactivaciones, borrados, ediciones y borrados de RM, unificaciones (decisión 58).
- Mergear a `main` (decisión 42).

### A decidir al empezar

- Columnas exactas: actor y afectado como FK a `usuario` o como id sin FK (pensando en la anonimización del paso 5), tipo como texto con `CHECK` o enum, y qué va en el detalle (por ejemplo, el email intentado o el peso del RM).
- Si el login fallido de un email inexistente se audita (hoy no cuenta para el bloqueo y no hay usuario afectado).
- Paginación o filtros de `GET /api/auditoria` (por tipo, usuario o fechas), o una lista completa en la v1.
- Si el evento se guarda en la misma transacción que la acción o aparte, para que un login fallido (que responde 401) no pierda su registro.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, y bloqueos de T20, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
