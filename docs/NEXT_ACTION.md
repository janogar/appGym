# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## Planificar el paso 5 (endpoints REST por recurso)

El paso 4 terminó con T22. El paso 5 todavía no tiene tareas definidas en `CURRENT_STATE.md`.

### Qué hacer

1. Con el usuario, dividir el paso 5 en tareas numeradas a partir de T23, con riesgo (B, M o A), al estilo de "Paso 4: tareas". El contenido sale de la hoja de ruta (endpoints REST por recurso para el resto del modelo de la v1) y de lo que pasó del paso 4 (`CURRENT_STATE.md`, "Pasan al paso 5", decisión 56):
   - desactivar y reactivar jugadores (decisiones 10 y 14);
   - baja de entrenador y reasignación de jugadores (11 y 12);
   - borrado `@Scheduled` de cuentas al año y anonimización de la auditoría (17, sección 5), y retención de 2 años de la auditoría;
   - unificar ejercicios (19);
   - edición y borrado de RM con su auditoría (37).
   - En "Sin paso asignado", la decisión 29 (RM según la fecha del día) se resuelve con el modelo nuevo del paso 5.
2. Agregar la sección "Paso 5: tareas" a `CURRENT_STATE.md` y reescribir este archivo con la primera tarea.

### Archivos

`docs/CURRENT_STATE.md` y `docs/NEXT_ACTION.md`. Ningún archivo de código.

### Terminado cuando

- `CURRENT_STATE.md` tiene la lista de tareas del paso 5, aprobada por el usuario.
- `NEXT_ACTION.md` describe la primera tarea del paso 5 con el formato de siempre (qué hacer, archivos, terminado cuando, fuera de alcance).

### Fuera de alcance

- Escribir código o migraciones.
- Tomar decisiones nuevas sin la aprobación del usuario. Si hacen falta, van al final de `DECISIONS.md` con el número siguiente.

### Verificación pendiente

- **Push a `main` (T22).** `main` está mergeada en local, pero el push despliega. Antes de hacerlo, confirmar en el servidor (`/DATA/AppData/app-entrenamiento`) que `actualizar.sh` define las variables de la sección "Despliegue" del README (`JWT_SECRET`, `DB_*`, `ADMIN_*`, Swagger apagado) y que hay un PostgreSQL. Después del despliegue: login del primer ADMIN y cambio de su contraseña.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20 y auditoría de T21, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
