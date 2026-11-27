# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T35. Ciclo de vida de los ejercicios (M)

Segunda tarea de "RM y ejercicios" del paso 5 (lista en `CURRENT_STATE.md`, "Paso 5: tareas"). Hoy el catálogo solo se lista, se lee (`GET /api/ejercicios`, `GET /api/ejercicios/{id}`) y se amplía (`POST /api/ejercicios`, solo ENTRENADOR, nombre único con 409, decisión 50). La entidad `Ejercicio` no guarda quién lo creó ni si está activo. Falta editar, borrar y desactivar ejercicios según la sección 5 ("Ejercicios") y las decisiones 18, 20 y 21.

### Qué hacer

1. **Al empezar, proponer al usuario y acordar** antes de codificar:
   - la migración `V17__…`: columnas `creado_por_id` (FK a `usuario`, nullable para los ejercicios que ya existen y los de `DatosIniciales`) y `activo`; qué pasa con el `creadoPor` de los ejercicios existentes;
   - si el ADMIN también crea ejercicios (sección 5: "el admin y los entrenadores pueden crear ejercicios"; hoy `POST` es solo ENTRENADOR);
   - las rutas y sus respuestas: por ejemplo `PUT` o `PATCH /api/ejercicios/{id}` (nombre y tipo; el nombre sigue único con 409), `DELETE` (204) y `POST …/desactivar` y `…/reactivar`; los códigos de error (400, 403, 404, 409);
   - quién escribe: edita el entrenador que lo creó o el ADMIN; borra su creador o el ADMIN (decisión 20); desactiva el ADMIN (sección 5); si su creador también desactiva; un jugador recibe 403;
   - qué es "usado" (sección 5): aparece en plantillas (también como ejercicio base), planes asignados, resultados del plan o `RegistroRM`. Uno usado no se borra (409) y se desactiva;
   - qué hace un ejercicio desactivado (decisión 21): no se agrega a plantillas ni planes nuevos (400 o 409 al crear una plantilla, agregar un ejercicio o reemplazar una serie con él), los planes y resultados existentes lo siguen mostrando; si el listado del catálogo lo muestra (decisión 18: "catálogo activo completo") y cómo se ve en `EjercicioResponse`;
   - si el borrado o la desactivación de un ejercicio van a la auditoría (sección 5, "borrados"; decisión 58: los eventos se agregan con la función que los produce) y, si van, sus tipos en el `CHECK` (otra migración o la misma `V17`);
   - la decisión nueva con su número (80) y su texto.
2. Implementar en `EjercicioService` y `EjercicioController`, y el control de "ejercicio desactivado" donde se agregan ejercicios a plantillas y planes (`PlantillaService.validar` lo usan también la edición de plantillas y del plan asignado).
3. Tests unitarios y de API de cada caso acordado, de migración de `V17`, y el conteo de operaciones de `OpenApiTest`.

### Archivos

- `model/Ejercicio`, `repository/EjercicioRepository` (y las consultas de "usado" en los repositorios de plantillas, planes, resultados y RM si hacen falta)
- `service/EjercicioService`, `api/EjercicioController`, `service/mapper/EjercicioMapper`, `service/PlantillaService` (ejercicio desactivado)
- `dto`: `EjercicioResponse` y un request de edición si no sirve `CrearEjercicioRequest`
- `init/DatosIniciales` si cambia cómo se crean los ejercicios iniciales
- `model/TipoEventoAuditoria` si se acuerda auditar
- Migración `V17__…` y su test de migración
- Tests: `service/EjercicioServiceTest`, `api/EjercicioControllerTest`, los tests de plantillas y del plan asignado que agreguen un ejercicio desactivado, `api/AuditoriaControllerTest` si se audita, `config/OpenApiTest`
- `docs/PROJECT_MAP.md` (endpoints, migraciones y tests)

### Terminado cuando

- El creador o el ADMIN editan un ejercicio con las reglas acordadas; los demás reciben 403 sin cambios.
- Un ejercicio sin uso se borra; uno usado no se borra y se desactiva; los planes, plantillas y resultados existentes lo siguen mostrando.
- Un ejercicio desactivado no se agrega a plantillas ni planes nuevos.
- Lo que se acuerde auditar queda en la auditoría; una acción rechazada no deja evento.
- `./mvnw test` está en verde.
- `PROJECT_MAP.md` y `CURRENT_STATE.md` reflejan los endpoints, la migración y la decisión nueva.

### Fuera de alcance

- Unificar ejercicios (decisión 19): T36.
- Exponer `foto` y `video` (decisión 46).
- Cambiar la edición y el borrado de RM (decisión 79) o la regla de RM por resultado (decisión 68).
- Merge a `main` (decisión 42): T40.

### Verificación pendiente

- **Servidor después del push a `main` (T22).** El push ya se hizo (`origin/main` en `f4cbf73`, 2026-11-27 a las 00:32), así que `deploy.yml` probablemente corrió `actualizar.sh`. Revisar en el servidor (`/DATA/AppData/app-entrenamiento`) si la app arrancó: que `actualizar.sh` defina las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que haya un PostgreSQL. Después: login del primer ADMIN y cambio de su contraseña. `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se pudo ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`. Después de borrar clases (T33) también conviene `./mvnw clean test`, para que no queden clases ni reportes viejos en `target/`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20, auditoría de T21, plantillas de T25, edición de plantillas de T26, asignación de T27, lectura y edición del plan asignado de T28, mover días de T29, resultados del plan de T30, progreso del plan de T31, comentarios por día de T32, el alta de un jugador sin plan de T33 y la edición y el borrado de RM de T34, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` (los de edición y borrado de T34 usan el `Clock`) en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina (por ejemplo, un runner en UTC), entre las 21:00 y las 24:00 hora argentina puede fallar. En la Mac de desarrollo no pasa. Los tests del plan asignado toman "hoy" del `Clock` de la app y no tienen este problema.
- **V15 en el servidor (T33).** Si el servidor ya arrancó con V1–V14, V15 borra las tablas viejas con lo que tengan (decisión 48: nadie depende de esos datos).
