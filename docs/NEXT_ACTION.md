# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T41. Definir las tareas del paso 8 (B)

Primera tarea del paso 8 (web con framework, pensada para celular; decisiones 44 y 67). El paso 5 terminó con T40 y el backend quedó completo para la v1, pero el paso 8 todavía no tiene tareas (`CURRENT_STATE.md`, "Paso 8: tareas"). Es una tarea de definición: no se escribe código.

### Qué hacer

1. Proponer al usuario y acordar, con opciones y la recomendada marcada:
   - el framework de la web;
   - dónde vive en el repo (la decisión 67 lo deja para este momento; ver "Módulos previstos" en `PROJECT_MAP.md`) y cómo se construye y se despliega junto con `deploy.yml`;
   - cómo guarda la web el access token y el refresh token en el navegador, y si hace falta CORS (según si se sirve desde el mismo origen que la API);
   - la lista de tareas del paso 8 (T42 en adelante), cada una con su riesgo (B, M o A) y un criterio de terminado, en el orden de trabajo.
2. Escribir la lista acordada en `CURRENT_STATE.md` ("Paso 8: tareas"), y las decisiones nuevas que apruebe el usuario al final de `DECISIONS.md`.

### Archivos

- `docs/CURRENT_STATE.md` ("Paso 8: tareas" y la hoja de ruta)
- `docs/DECISIONS.md` (solo con decisiones aprobadas por el usuario)
- `docs/PROJECT_MAP.md` ("Módulos previstos")

### Terminado cuando

- El paso 8 tiene su lista de tareas en `CURRENT_STATE.md`, cada una con riesgo y criterio de terminado.
- Las decisiones del framework, de dónde vive la web y del manejo de los tokens están en `DECISIONS.md`, aprobadas por el usuario.
- `NEXT_ACTION.md` describe la primera tarea de código del paso 8.

### Fuera de alcance

- Escribir código de la web o cambiar la API; si la web necesita un cambio en la API, va como tarea del paso 8.
- Arreglar los problemas de "Sin paso asignado" de `CURRENT_STATE.md`.

### Verificación pendiente

- **Servidor después del push a `main` de T40 (2026-11-28).** `deploy.yml` corre `actualizar.sh` en `/DATA/AppData/app-entrenamiento`. Confirmar que la app arrancó y que Flyway aplicó V8–V21: V8 falla si la base ya tiene emails repetidos, y V15 borra las tablas del modelo viejo con lo que tengan (decisión 48). Después: login del primer ADMIN y cambio de su contraseña, si no se hizo. Desde T39 corre el borrado programado a las 04:00 de Buenos Aires (`BORRADO_CRON`; `-` lo apaga). `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se puede ver desde acá.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas por el editor (T25).** El editor puede recompilar clases en `target/` con un classpath incompleto; `./mvnw test` las toma como al día y falla con "Unresolved compilation problems". Si pasa, correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina puede fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
