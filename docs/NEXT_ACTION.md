# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## Planificar el paso 4 (seguridad)

El paso 3 terminó con T13. El paso 4 todavía no tiene tareas definidas en `CURRENT_STATE.md`.

### Qué hacer

1. Con el usuario, dividir el paso 4 en tareas numeradas, con riesgo (B, M o A), al estilo de "Paso 3: tareas". El contenido sale de la hoja de ruta (JWT, refresh, roles con ADMIN, invitaciones, contraseñas temporales, auditoría) y de los "Bloqueantes para publicar (paso 4)" de `CURRENT_STATE.md`:
   - registro libre que permite crear cuentas ENTRENADOR (decisión 16);
   - contraseñas fijas de `DatosUsuariosIniciales` (decisión 6);
   - migración V3 para el rol ADMIN;
   - reglas del registro según la decisión 7.
2. Agregar la sección "Paso 4: tareas" a `CURRENT_STATE.md` y reescribir este archivo con la primera tarea.

### Archivos

`docs/CURRENT_STATE.md` y `docs/NEXT_ACTION.md`. Ningún archivo de código.

### Terminado cuando

- `CURRENT_STATE.md` tiene la lista de tareas del paso 4, aprobada por el usuario.
- `NEXT_ACTION.md` describe la primera tarea del paso 4 con el formato de siempre (qué hacer, archivos, terminado cuando, fuera de alcance).

### Fuera de alcance

- Escribir código o migraciones.
- Tomar decisiones nuevas sin la aprobación del usuario. Si hacen falta, van al final de `DECISIONS.md` con el número siguiente.
- Mergear a `main`: no se hace hasta cerrar el paso 4 (decisión 42).

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
