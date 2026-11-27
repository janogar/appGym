# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T34. Edición y borrado de RM (B)

Primera tarea de "RM y ejercicios" del paso 5 (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). Hoy el jugador solo carga RM (`POST /api/jugadores/{id}/rm`) y los lee (`GET …/rm`); cada alta queda en la auditoría como `ALTA_RM` (decisiones 58 y 66). Falta que el jugador edite y borre sus RM, y que cada edición y borrado quede en la auditoría (decisiones 37 y 58).

### Qué hacer

1. **Al empezar, proponer al usuario y acordar** antes de codificar:
   - las rutas y sus respuestas: por ejemplo `PUT` y `DELETE /api/jugadores/{jugadorId}/rm/{rmId}`, qué reciben (peso, fecha) y qué devuelven (200 con el `RegistroRMResponse`, 204), y los códigos de error (400 peso ≤ 0 o fecha futura como en el alta; 404 de un RM inexistente o de otro jugador);
   - quién escribe: solo el propio jugador (escritura propia, decisión 41); su entrenador, el ADMIN y otro jugador reciben 403, como en el alta;
   - si hay plazo para editar o borrar (los resultados tienen 7 días, decisión 32; el RM no tiene regla escrita);
   - qué pasa con un RM que subió por un resultado (decisión 68): si se edita y se borra igual que uno cargado a mano;
   - los tipos nuevos de auditoría (por ejemplo `EDICION_RM` y `BORRADO_RM`), su detalle (ejercicio y peso, sin emails ni nombres, decisión 66) y la migración `V16__…` que los suma al `CHECK` `ck_evento_auditoria_tipo`;
   - la decisión nueva con su número (79) y su texto.
2. Implementar en `RegistroRMService` y `RMController`, con la auditoría en la misma transacción de la acción (decisión 66).
3. Tests unitarios y de API de cada caso acordado, de migración del `CHECK` nuevo, y el conteo de operaciones de `OpenApiTest`.

### Archivos

- `service/RegistroRMService`, `api/RMController`, `service/mapper/RegistroRMMapper` si hace falta
- `dto`: un request de edición si no sirve `CargarRMRequest`
- `model/TipoEventoAuditoria` y `model/RegistroRM` (si hace falta un método para editar)
- `repository/RegistroRMRepository` si hace falta una consulta
- Migración `V16__…` (tipos nuevos en el `CHECK` de `evento_auditoria`) y su test de migración
- Tests: `service/RegistroRMServiceTest`, `api/RMControllerTest`, `api/AuditoriaControllerTest`, `api/AdminAccesoControllerTest` (el ADMIN no edita ni borra RM), `config/OpenApiTest`
- `docs/PROJECT_MAP.md` (endpoints, migraciones y tests)

### Terminado cuando

- El jugador edita y borra sus RM con las reglas acordadas; los demás reciben 403 sin cambios.
- Cada edición y borrado queda en la auditoría con el tipo y el detalle acordados; una acción rechazada no deja evento.
- El RM vigente (decisión 28) y los kilos del plan asignado (decisión 29) usan los RM después de editar o borrar.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` y `CURRENT_STATE.md` reflejan los endpoints, la migración y la decisión nueva.

### Fuera de alcance

- Cambiar el alta de RM, la regla de RM por resultado (decisión 68) o los resultados del plan (decisión 75).
- Ciclo de vida y unificación de ejercicios: T35 y T36.
- Merge a `main` (decisión 42): T40.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`. Después de borrar clases (T33) también conviene `./mvnw clean test`, para que no queden clases ni reportes viejos en `target/`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21, plantillas de T25, edición de plantillas de T26, asignación de T27, lectura y edición del plan asignado de T28, mover días de T29, resultados del plan de T30, progreso del plan de T31, comentarios por día de T32 y el alta de un jugador sin plan de T33, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** `RMControllerTest` compara con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina puede fallar. En la Mac de desarrollo no pasa. Los tests del plan asignado toman "hoy" del `Clock` de la app y no tienen este problema.
- **V15 en el servidor (T33).** Si el servidor ya arrancó con V1–V14, V15 borra las tablas viejas con lo que tengan (decisión 48: nadie depende de esos datos).
