# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T80: definir el paso 10

El paso 9 terminó con T74 el 2026-11-29 y la hoja de ruta no tiene un paso 10. Las funciones de la sección 6 de `DECISIONS.md` se deciden después de usar la app con jugadores reales (decisión 115).

### Qué hacer

1. Proponer al usuario y acordar el contenido del paso 10: qué entra (por ejemplo, lo de "Sin paso asignado" de `CURRENT_STATE.md`, como instalar en Android y la limpieza interna, o funciones de la sección 6 según lo que pidan los jugadores), en qué orden, y la lista de tareas con riesgo y criterio de terminado.
2. Con el acuerdo, agregar la fila del paso 10 a la hoja de ruta y su lista de tareas en `CURRENT_STATE.md`, y la decisión nueva que lo define al final de `DECISIONS.md`.

### Archivos

- `docs/CURRENT_STATE.md` y `docs/DECISIONS.md`. Ninguno de código.

### Terminado cuando

- El paso 10 está en la hoja de ruta con su lista de tareas (riesgo y criterio) y el usuario aprobó la decisión que lo define.

### Fuera de alcance

- Hacer cualquiera de las tareas del paso 10.
- Mergear o pushear a `main` (decisión 42).

## Verificación pendiente

- **Bloques en el celular (T79).** No se vio a mano: las etiquetas A1, A2, B1… y el menú "Unir con el anterior" / "Separar" en el editor de la plantilla y del plan, y las etiquetas en el plan del jugador.
- **Varias series en el celular (T78).** No se vio a mano: el campo "Series × volumen" con lo que entendió debajo, en "+ Ejercicio" y en el cajón "+ Varias", en el editor de la plantilla y del plan.
- **Tipo al lado en los buscadores (T77).** No se vio a mano: en el celular, que el tipo atenuado entre a la derecha del nombre en las opciones de los `Select` de ejercicios (alta de RM, historial, editor) sin cortar los nombres largos.

- **Bundle dividido (T73).** En el servidor (desplegado en T74), ver que el login, el plan, el progreso con gráficos y el editor cargan, y en la pestaña de red que `graficos` y el chunk del progreso solo bajan en el progreso y en el plan de un jugador del entrenador. Con `curl` se vio que `index.html` no carga `graficos`.
- **Sin zoom en el iPhone (T76).** Desplegado en T74: tocar un campo del login y del editor en Safari del iPhone y ver que no haga zoom, y que el zoom con dos dedos siga funcionando.
- **Backup semanal (T66).** El cron pasó a los domingos a las 03:30 (decisión 117). La primera corrida semanal es el domingo 2026-12-06 (la del 2026-11-29 a las 03:30 fue del cron diario anterior): ver que quede en `backups/backup.log` del servidor y que no haya más de 5 `entrenamiento-*.sql.gz`. En el deploy de T74 quedó un solo `antes-deploy-*`.
- **Deploy y red del servidor hacia npm.** El 2026-11-29, `npm ci` cortó por tiempo dos veces en el deploy de `687803c`. `Dockerfile.servidor` (solo en el servidor; copia previa en `Dockerfile.servidor.antes-cache-npm`) ahora guarda la caché de npm entre deploys (BuildKit) y le da a npm más reintentos y tiempo; con eso pasó, y también el deploy de T74 (`9828d4a`). Si vuelve a fallar, ver la conexión del servidor a `registry.npmjs.org`.
- **Instalar en Android:** quedó para después (decisión 118, "Sin paso asignado" de `CURRENT_STATE.md`). Lighthouse y "Application → Manifest" no se corrieron (el panel del navegador no tiene DevTools); en el servidor, el manifest y los íconos responden con su tipo.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
