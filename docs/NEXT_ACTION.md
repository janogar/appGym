# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T68: ejercicios iniciales con nombre y tipo rotos

Paso 9 (decisión 115). `DatosIniciales` lee `ejercicios.csv` cortando cada línea por coma, sin entender las comillas, y carga fila por fila sin una transacción.

### Qué hacer

1. Leer bien el CSV de `DatosIniciales` (comas y comillas dentro de los campos) y cargarlo en una sola transacción.
2. Una migración que corrija los ejercicios ya cargados en el servidor sin tocar ids, planes, resultados ni RM.
3. Tests del lector, de la carga y de la migración (ver el acuerdo).

### Acordado con el usuario (2026-11-29, con /acordar)

Hoy `DatosIniciales` corta cada línea de `ejercicios.csv` por coma, sin entender las comillas. De las 530 filas, 27 tienen comillas y quedan mal: las que tienen comas dentro del nombre quedan con el nombre cortado, un tipo que es un pedazo del nombre y un `video` que es otro pedazo; las que tienen `""` conservan las comillas sobrantes.

1. **Lector del CSV:** uno chico propio en `init/` (comillas, `""`, comas dentro de comillas, BOM), con tests unitarios. Sin dependencias nuevas.
2. **Carga en una sola transacción:** `@Transactional` y `saveAll`. Si una fila falla, no se carga nada y el error queda en el log. Se mantiene la condición de arranque (`count() > 3` → no carga).
3. **Migración `V22__corregir_ejercicios_iniciales.sql`:** SQL fijo, generado una vez desde el CSV, con 27 `UPDATE`. Cada uno pone `nombre`, `tipo` y `video` correctos (`video` en `NULL` si el CSV no lo trae), con el filtro `WHERE creado_por_id IS NULL AND nombre = '<roto>' AND tipo = '<roto>'`. Solo toca las filas que siguen tal como las dejó la carga rota; no cambia ids, planes, resultados ni RM.
4. **Nombres duplicados:** `ejercicio.nombre` no tiene `UNIQUE`; si queda un duplicado, el entrenador lo unifica con la herramienta que ya existe (V18). Nada especial en la migración.
5. **Tests:**
   - Lector: comas dentro de comillas, `""`, campo vacío, BOM.
   - `DatosInicialesTest`: ningún nombre con `"`, todos los tipos en `{WU, P, PLIO}`, 530 ejercicios.
   - `MigracionCorregirEjerciciosInicialesTest`: base hasta V21 con 2 o 3 filas rotas (una referida por un plan y un RM); en V22 quedan corregidas con el mismo id y las referencias intactas; una fila rota que alguien ya editó no se toca.
   - `./mvnw test` en verde.
6. **Terminado cuando:** ningún ejercicio inicial tiene comillas sobrantes ni un tipo que sea un pedazo del nombre; el filtro por tipo los encuentra; la migración pasa en una base con los datos rotos. En el servidor se comprueba después del próximo merge (T74 o uno aparte con permiso, decisión 114).

Sin decisión nueva (la 115 la cubre).

### Archivos

- `src/main/java/com/entrenamiento/app_entrenamiento/init/DatosIniciales.java` y un lector nuevo del CSV en `init/`
- `src/main/resources/ejercicios.csv` (solo para leerlo y generar la migración)
- `src/main/resources/db/migration/V22__corregir_ejercicios_iniciales.sql` (nueva)
- `src/test/java/com/entrenamiento/app_entrenamiento/DatosInicialesTest.java`
- Tests nuevos: el del lector y `MigracionCorregirEjerciciosInicialesTest` (como `MigracionComentariosDiaTest`)

### Terminado cuando

- Ningún ejercicio inicial tiene comillas sobrantes ni un tipo que sea un pedazo del nombre, y el filtro por tipo los encuentra.
- La migración pasa en una base con los datos rotos, sin cambiar ids ni referencias.
- `./mvnw test` en verde.
- Comprobado en el servidor después del próximo merge (T74 o uno aparte con permiso, decisión 114).

### Fuera de alcance

- Cambiar la condición de arranque (`count() > 3`) o el contenido del CSV.
- Un `UNIQUE` en `ejercicio.nombre` o unificar duplicados en la migración.
- Otras tareas del paso 9 (T70–T79).
- Mergear a `main` sin permiso del usuario (decisión 42).

### Verificación pendiente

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
