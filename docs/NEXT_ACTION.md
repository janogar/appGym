# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T78: varias series de una vez

Paso 9 (decisiones 70 y 116). Cargar varias series iguales hoy pide una por una: hace falta un campo "series × volumen" (`3x6`, `3x30s`, `4x3+1`) al agregar un ejercicio y en un ejercicio existente, en la plantilla y en el plan asignado.

### Qué hacer

1. `web/src/seriesVolumen.ts` que lee el campo según el acuerdo de abajo, con `seriesVolumen.test.ts`.
2. En el editor (`EditorPlantilla.tsx`, que usa también el plan asignado): el campo en "+ Ejercicio" y el cajón "+ Varias".
3. Los dos endpoints `…/series/varias`, con sus tests de API y de servicio, y `esquema.ts` regenerado.
4. Tests de Vitest según el acuerdo.

### Acordado con el usuario (2026-11-29, con /acordar)

- **El campo "Series × volumen":**
  - `3x6` son 3 series de 6 repeticiones, `3x30s` son 3 series de 30 segundos y `4x3+1` son 4 series de 3 + 1.
  - Acepta `x`, `X` o `×`, con espacios o sin ellos. Las series van de 1 a 20, y el número de series es obligatorio (`6` solo da error).
  - Debajo se lee lo que entendió ("3 series de 6 repeticiones").
  - Si no lo entiende: "Escribí series × volumen, por ejemplo 3x6, 3x30s o 4x3+1".
- **"+ Ejercicio":** el campo reemplaza a "Cantidad de series" y a los campos de volumen. La carga queda igual y vale para todas. Se sigue mandando en el mismo POST.
- **Ejercicio existente:**
  - "+ Serie" sigue copiando la última serie con un clic.
  - Al lado se suma "+ Varias", que abre un cajón con el campo y la carga, precargados con la última serie (por ejemplo `1x6` al 75 %).
  - Si el ejercicio no tiene series, "+ Serie" abre ese mismo cajón.
  - Editar una serie sigue con el formulario de una serie.
- **API:** endpoints nuevos.
  - `POST /api/plantillas/{id}/ejercicios/{ejercicioId}/series/varias`
  - `POST /api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/series/varias`

  Cada uno:
  - Recibe `{series: [Serie…]}`, de 1 a 20, cada una con las reglas de carga del alta (70).
  - Las agrega al final, todas o ninguna, y devuelve 201 con la plantilla o el plan completo.
  - Tiene los permisos y errores del POST de una serie: 400, 403, 404 y 409.
  - Una lista vacía o de más de 20 da 400.

  El POST de una serie no cambia.
- **Terminado cuando:**
  - `seriesVolumen.test.ts` cubre `3x6`, `3X6`, `3 × 6`, `3x30s`, `4x3+1`, `0x6`, `21x6`, `3x0`, `3x`, `x6` y texto suelto.
  - Tests de Vitest prueban que `3x6` crea 3 series de 6 en "+ Ejercicio" y en "+ Varias", en la plantilla y en el plan asignado, y que "+ Serie" sigue copiando la última con un clic.
  - Tests de API y de servicio de los dos endpoints: 201 con las series al final; 400 con 0 o 21 series o con una serie inválida (y no se agrega ninguna); 403, 404 y 409 como el POST de una serie.
  - `esquema.ts` se regenera.
  - `./mvnw verify` en verde.
- **Decisión nueva 120. Varias series de una vez.** "En el editor de plantillas y del plan asignado, un campo 'series × volumen' (`3x6`, `3x30s`, `4x3+1`, de 1 a 20 series) reemplaza a la cantidad y al volumen al agregar un ejercicio, y '+ Varias' agrega series iguales a un ejercicio existente, precargadas con la última; '+ Serie' sigue copiando la última. `POST …/ejercicios/{ejercicioId}/series/varias`, en la plantilla y en el plan asignado, recibe `{series}` (1 a 20, con las reglas de carga del alta), las agrega al final todas o ninguna y devuelve 201 con el recurso completo, con los permisos y errores del POST de una serie."

### Archivos

- `web/src/seriesVolumen.ts` y `web/src/seriesVolumen.test.ts` (nuevos)
- `web/src/paginas/EditorPlantilla.tsx` y `EditorPlanAsignado.tsx`, con `EditorPlantilla.test.tsx` y `EditorPlanAsignado.test.tsx`
- `controller/PlantillaController` y `PlanAsignadoController`, `service/EdicionPlantillaService` y `EdicionPlanAsignadoService`, y un DTO nuevo en `dto/` para `{series}`
- Sus tests: `EdicionPlantillaControllerTest`, `PlanAsignadoControllerTest`, `EdicionPlantillaServiceTest` y `EdicionPlanAsignadoServiceTest`
- `web/src/api/esquema.ts` (regenerado)

### Terminado cuando

- `seriesVolumen.test.ts` cubre `3x6`, `3X6`, `3 × 6`, `3x30s`, `4x3+1`, `0x6`, `21x6`, `3x0`, `3x`, `x6` y texto suelto.
- Tests de Vitest prueban que `3x6` crea 3 series de 6 en "+ Ejercicio" y en "+ Varias", en la plantilla y en el plan asignado, y que "+ Serie" sigue copiando la última con un clic.
- Tests de API y de servicio de los dos endpoints: 201 con las series al final; 400 con 0 o 21 series o con una serie inválida (y no se agrega ninguna); 403, 404 y 409 como el POST de una serie.
- `esquema.ts` se regenera.
- `./mvnw verify` en verde.
- La decisión 120 entra a `DECISIONS.md` con el texto acordado.

### Fuera de alcance

- Cambiar el POST de una serie o el formulario para editar una serie.
- Otras tareas del paso 9 (T74, T79).
- Mergear a `main` sin permiso del usuario (decisión 42).

### Verificación pendiente

- **`./mvnw clean verify` en verde (T77).** T77 se commiteó con el permiso del usuario sin una corrida completa en verde: Java pasó entero (723) y Vitest falló por tiempo con la máquina cargada (la última vez, 1 de 253, en el progreso de `rutas.test.tsx`). Con la máquina liviana, correrla de nuevo.
- **Tipo al lado en los buscadores (T77).** No se vio a mano: en el celular, que el tipo atenuado entre a la derecha del nombre en las opciones de los `Select` de ejercicios (alta de RM, historial, editor) sin cortar los nombres largos.

- **Bundle dividido (T73).** Con la app compilada (el jar sobre un PostgreSQL descartable, como en T45), ver que el login, el plan, el progreso con gráficos y el editor cargan, y en la pestaña de red que `graficos` y el chunk del progreso solo bajan en el progreso y en el plan de un jugador del entrenador. Después del próximo merge a `main`, lo mismo en el servidor.
- **Ejercicios iniciales corregidos (T68).** Después del próximo merge a `main` (T74 o uno aparte con permiso, decisión 114), ver en el log del deploy que Flyway aplicó V22 y, en `/ejercicios`, que los 27 ejercicios que tenían comas o comillas en el CSV (por ejemplo `BANCO PLANO CON COLCHON, BODOQUE, ROLO EN EL PECHO` y `ROTACION EXTERNA "W" CON SOGA`) aparecen con su nombre completo, sin comillas sobrantes, y el filtro por tipo los encuentra en P o WU. Si alguno quedó duplicado, unificarlo (V18).

- **Sin zoom en el iPhone (T76).** Después del próximo merge a `main` (T74 o uno aparte con permiso, decisión 114), tocar un campo del login y del editor en Safari del iPhone y ver que no haga zoom, y que el zoom con dos dedos siga funcionando.
- **Compresión en el servidor (T75).** Después del próximo merge a `main` (T74 o uno aparte con permiso, decisión 114), medir que el JS llegue comprimido y con caché: `curl -sI -H "Accept-Encoding: gzip" https://erreme.tail7a67d4.ts.net/assets/<archivo>.js` debe mostrar `Content-Encoding: gzip` y `Cache-Control: max-age=31536000, public, immutable`, e `index.html` seguir con `no-store`.
- **Backup semanal (T66).** El cron pasó a los domingos a las 03:30 (decisión 117). Ver que la primera corrida quede en `backups/backup.log` del servidor y que no haya más de 5 `entrenamiento-*.sql.gz`.
- **Deploy y red del servidor hacia npm.** El 2026-11-29, `npm ci` cortó por tiempo dos veces en el deploy de `687803c`. `Dockerfile.servidor` (solo en el servidor; copia previa en `Dockerfile.servidor.antes-cache-npm`) ahora guarda la caché de npm entre deploys (BuildKit) y le da a npm más reintentos y tiempo; con eso pasó. Si vuelve a fallar, ver la conexión del servidor a `registry.npmjs.org`.
- **Instalar en Android:** quedó para después (decisión 118, "Sin paso asignado" de `CURRENT_STATE.md`). Lighthouse y "Application → Manifest" no se corrieron (el panel del navegador no tiene DevTools); en el servidor, el manifest y los íconos responden con su tipo.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
