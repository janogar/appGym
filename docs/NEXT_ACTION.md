# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T79: bloques de ejercicios combinados

Paso 9 (decisión 116, punto 5). Los ejercicios de un día se agrupan en bloques que se hacen combinados: el bloque se guarda en la plantilla y en el plan asignado (migración nueva), se copia al asignar y se ve como A1, A2, B1… en el editor y en el plan del jugador.

### Qué hacer

1. La migración (V23) sobre `plantilla_ejercicio` y `plan_asignado_ejercicio`, con los modelos y las respuestas.
2. La copia al asignar y al duplicar una semana.
3. Los endpoints para unir y separar, en la plantilla y en el plan asignado, con tests de API y de servicio, y `esquema.ts` regenerado.
4. El editor ("Unir con el anterior") y el plan del jugador con A1, A2, B1…, con tests de Vitest.

### Acordado con el usuario (2026-11-29, en el cierre de T78)

- **Cómo se guarda:** una columna `combinado_con_anterior BOOLEAN NOT NULL DEFAULT false` en `plantilla_ejercicio` y `plan_asignado_ejercicio` (V23). Un bloque son los ejercicios seguidos del día unidos así; el primero del día siempre va en `false`.
- **API:** `POST /api/plantillas/{id}/ejercicios/{ejercicioId}/unir` y `…/separar`, y lo mismo en `/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/…`. Devuelven el recurso completo, con los permisos y errores de las otras ediciones (403, 404, 409); unir el primero del día da 400. Las respuestas suman `combinadoConAnterior`, y `CrearPlantillaRequest.Ejercicio` lo acepta opcional, así crear y "Duplicar" conservan los bloques.
- **Mover y quitar:** mover un ejercicio lo saca de su bloque (queda en `false`). Al quitar uno, el siguiente sigue unido al que le queda antes, o en `false` si queda primero. El primero del día siempre vuelve a `false`.
- **Cómo se ve:** cada ejercicio con letra y número por bloque, en el orden del día: A1, A2, B1, C1, C2… (también el que va solo: B1). En el editor de la plantilla y del plan (menú "Unir con el anterior" / "Separar") y en el plan del jugador (`Plan.tsx`); la web lo calcula desde el dato.
- **Asignar:** el dato se copia al plan con el resto del ejercicio.
- **Decisión nueva 121. Bloques de ejercicios combinados.** "Cada ejercicio de un día de la plantilla y del plan asignado guarda si va combinado con el anterior (V23); los ejercicios seguidos combinados forman un bloque y se ven como A1, A2, B1… en el editor y en el plan del jugador. `POST …/ejercicios/{ejercicioId}/unir` y `…/separar`, en la plantilla y en el plan asignado, devuelven el recurso completo con los permisos y errores de la edición; unir el primero del día da 400. Mover un ejercicio lo saca de su bloque; el primero del día nunca va combinado. El dato se copia al asignar y al duplicar una semana."

### Archivos

- `src/main/resources/db/migration/V23__…sql` (nueva)
- `model/PlantillaEjercicio` y `PlanAsignadoEjercicio`, sus días si renumeran, `dto/PlantillaResponse`, `PlanAsignadoResponse` y `CrearPlantillaRequest`, sus mappers
- `service/EdicionPlantillaService`, `EdicionPlanAsignadoService`, `PlantillaService` y `AsignacionPlanService`; `controller/PlantillaController` y `PlanAsignadoController`
- Sus tests de API y de servicio, y un test de la migración sobre una base con datos (como los `Migracion…Test`)
- `web/src/paginas/EditorPlantilla.tsx`, `EditorPlanAsignado.tsx` y `Plan.tsx`, con sus tests
- `web/src/api/esquema.ts` (regenerado)

### Terminado cuando

- Una plantilla con dos ejercicios en un bloque se asigna y el jugador los ve como A1 y A2.
- Tests de API y de servicio de unir y separar (y de mover y quitar dentro de un bloque), y de Vitest en el editor y en el plan del jugador.
- La migración pasa sobre una base con datos.
- `esquema.ts` se regenera.
- `./mvnw verify` en verde.
- La decisión 121 entra a `DECISIONS.md` con el texto acordado.

### Fuera de alcance

- Cambiar las series de un ejercicio por estar en un bloque (descansos, series alternadas).
- El cierre del paso (T74) y el merge a `main` sin permiso del usuario (decisión 42).

### Verificación pendiente

- **`./mvnw clean verify` en verde (T77 y T78).** T77 y T78 se commitearon con el permiso del usuario sin una corrida completa en verde: Java pasó entero (731 en T78) y Vitest falló por tiempo (en T78, 1 de 267: "desactiva y reactiva con confirmación" de `Usuarios.test.tsx`, que pasa solo). Con la máquina liviana, correrla de nuevo.
- **Varias series en el celular (T78).** No se vio a mano: el campo "Series × volumen" con lo que entendió debajo, en "+ Ejercicio" y en el cajón "+ Varias", en el editor de la plantilla y del plan.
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
