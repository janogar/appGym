# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T77: buscador de ejercicios por palabras

Paso 9 (decisiones 115 y 116; reemplaza el criterio de T69). Los `Select` de ejercicios no comparten un filtro: hace falta uno que normalice y exija todas las palabras en cualquier orden, con pocos resultados y el tipo al lado.

### Qué hacer

1. `web/src/busqueda.ts` con `normalizar`, `coincide` y `filtroEjercicios`, según el acuerdo de abajo.
2. Usarlo en los `Select` de ejercicios y en el buscador de `/ejercicios`, con hasta 20 resultados y el tipo al lado.
3. Tests de Vitest según el acuerdo.

### Acordado con el usuario (2026-11-29, con /acordar)

- **Filtro compartido en `web/src/busqueda.ts`:**
  - `normalizar(texto)`: sin tildes ni mayúsculas.
  - `coincide(texto, busqueda)`: parte la búsqueda en palabras y exige todas, en cualquier orden y dentro de las palabras ("caj" encuentra "cajón").
  - `filtroEjercicios`: el `filter` de Mantine que usa `coincide` y respeta los grupos del historial.
- **Busca solo en el nombre**, no en el tipo.
- **Dónde:**
  - Los `Select` de ejercicios: alta de RM (`CajonRM`), historial (`HistorialEjercicio`), y ejercicio y ejercicio base del editor (`EditorPlantilla`, también en el plan asignado).
  - El buscador de `/ejercicios`: `Ejercicios.tsx` usa el `normalizar` y el `coincide` compartidos.
  - `Usuarios`, `Auditoria` y `AsignarPlantilla` no se tocan (limpieza interna, 115).
- **Hasta 20 resultados** (`limit` de Mantine sobre lo ya filtrado). Con la búsqueda vacía, se muestran los primeros por orden alfabético.
- **El tipo al lado:** las opciones suman `tipo` y un `renderOption` compartido muestra el tipo atenuado a la derecha del nombre. Sin tipo, solo el nombre. El valor elegido muestra solo el nombre.
- **Orden:** el alfabético de hoy, sin ranking.
- **Terminado cuando:**
  - `busqueda.test.ts` cubre tildes y mayúsculas, el orden de las palabras ("activacion cajon" y "cajon activacion"), una palabra que falta, espacios de más y la búsqueda vacía.
  - Un test de Vitest por lugar (alta de RM, historial, editor de plantilla, editor del plan asignado y `/ejercicios`) escribe "cajon activacion" y ve solo los ejercicios con las dos palabras y su tipo al lado. También comprueba el límite de 20.
  - `./mvnw verify` en verde.
  - La API no cambia.
- Sin decisión nueva: la regla es la de la 116.

### Archivos

- `web/src/busqueda.ts` y `web/src/busqueda.test.ts` (nuevos)
- `web/src/paginas/CajonRM.tsx`, `HistorialEjercicio.tsx`, `EditorPlantilla.tsx` y `Ejercicios.tsx`
- Los tests de esos lugares: `web/src/rutas.test.tsx` (alta de RM e historial), `EditorPlantilla.test.tsx`, `EditorPlanAsignado.test.tsx` y `Ejercicios.test.tsx`

### Terminado cuando

- `busqueda.test.ts` cubre tildes y mayúsculas, el orden de las palabras, una palabra que falta, espacios de más y la búsqueda vacía.
- En cada lugar (alta de RM, historial, editor de plantilla, editor del plan asignado y `/ejercicios`), un test escribe "cajon activacion" y ve solo los ejercicios con las dos palabras y su tipo al lado, y comprueba el límite de 20.
- `./mvnw verify` en verde.
- La API no cambia.

### Fuera de alcance

- `Usuarios`, `Auditoria` y `AsignarPlantilla` (su `normalizar` copiado queda para la limpieza interna, decisión 115).
- Buscar por tipo, ordenar por relevancia o cambiar la API.
- Otras tareas del paso 9 (T74, T78, T79).
- Mergear a `main` sin permiso del usuario (decisión 42).

### Verificación pendiente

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
