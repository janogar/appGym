# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T59. API: listados del ADMIN y `activa` en el listado de plantillas (M)

Decimonovena tarea del paso 8 (decisiones 13, 63, 82, 83 y 90; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). Un listado de usuarios para el ADMIN, que usan las pantallas de T60 a T62, y `activa` en el resumen de las plantillas, que resuelve un problema de "Sin paso asignado".

### Acordado con el usuario (2026-11-29, con /acordar)

- **Ruta (90):** un solo `GET /api/usuarios`, solo ADMIN, con los filtros opcionales y combinables `?rol=ADMIN|ENTRENADOR|JUGADOR` y `?entrenadorId=`. Sin filtros devuelve a todos, también a los desactivados. La web arma con esa lista los entrenadores, sus jugadores, la cantidad de activos de cada uno y los nombres de la auditoría y las plantillas (T60 a T62).
- **Respuesta:** DTO nuevo `UsuarioAdminResponse` (no se toca `UsuarioResponse`): `id`, `nombre`, `apellido`, `email`, `rol`, `activo`, `entrenadorId`, `debeCambiarPassword`, `bloqueado` (manual o automático vigente según el `Clock`), `bloqueoManual`, `bloqueadoHasta` (solo con un bloqueo automático vigente; si no, null) y `fechaDesactivacion`. Orden por nombre, apellido e id. Sin paginación.
- **Errores:** 403 a otro rol; 400 con un `rol` inexistente; 404 con un `entrenadorId` inexistente o que no es de un entrenador. Las lecturas no se auditan.
- **`activa` (83):** `PlantillaResumenResponse` suma `activa` (false si su entrenador está dado de baja), con el mismo cálculo que `PlantillaResponse.activa`. Se borra el problema de "Sin paso asignado".
- **Terminado cuando:** hay tests de API de la lista completa y con cada filtro, de `bloqueado` con un bloqueo manual, uno automático vigente y uno vencido, del 403 para ENTRENADOR y JUGADOR, del 400 por rol inválido, del 404 por el `entrenadorId` de un jugador y de `activa` con una plantilla de un entrenador dado de baja. Swagger documenta filtros y códigos. `esquema.ts` regenerado. `./mvnw test` y `./mvnw verify` en verde.

**Decisión nueva 109** (entra a `DECISIONS.md` al cerrar T59):

> **109. Listados del ADMIN.** `GET /api/usuarios` (solo ADMIN; 403 al resto) lista todas las cuentas, también las desactivadas, ordenadas por nombre, con los filtros opcionales `?rol=` y `?entrenadorId=` (400 si el rol no existe, 404 si el id no es de un entrenador). Devuelve `UsuarioAdminResponse`: los datos de `UsuarioResponse` más `debeCambiarPassword`, `bloqueado` (manual, o automático vigente según el `Clock`), `bloqueoManual`, `bloqueadoHasta` y `fechaDesactivacion`. `PlantillaResumenResponse` suma `activa` (83). Concreta la decisión 90. Aprobada el 2026-11-29 (con /acordar); se aplica en T59.

### Qué hacer

1. Escribir `GET /api/usuarios` con sus filtros y `UsuarioAdminResponse`, y sumar `activa` a `PlantillaResumenResponse`, según lo acordado.
2. Escribir los tests de API, documentar Swagger y regenerar `web/src/api/esquema.ts` con `npm run tipos` (decisión 93).

### Archivos

- `controller/` (el controller de usuarios del ADMIN), `service/`, `dto/UsuarioAdminResponse.java` (nuevo), `dto/PlantillaResumenResponse.java`, `service/mapper/PlantillaMapper.java` y sus tests de API (`UsuarioControllerTest`, `PlantillaControllerTest`)
- `web/src/api/esquema.ts`
- `docs/PROJECT_MAP.md` y, por el problema resuelto, `docs/CURRENT_STATE.md` y `docs/HISTORIAL.md`

### Terminado cuando

- Hay tests de API de los casos de "Terminado cuando" de lo acordado.
- Swagger documenta los filtros y los códigos, y `esquema.ts` está regenerado.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).

### Fuera de alcance

- Las pantallas del ADMIN (T60 a T62).
- Paginar o auditar las lecturas.
- Cambiar `UsuarioResponse` o los endpoints que ya existen.
- Cambiar `deploy.yml` o `actualizar.sh`.

### Verificación pendiente

- **"Compartir" de los códigos en un celular de verdad (T53).** En el panel del navegador no hay Web Share API, así que se probó a mano el "Copiar link" (en 375 px); el botón "Compartir" con `navigator.share` lo cubren solo los tests con el navegador simulado.
- **Copia de los backups fuera del servidor.** Desde el 2026-11-29, `backup.sh` (solo en el servidor) hace un `pg_dump` diario a las 03:30 en `backups/` (quedan los 14 más nuevos, junto con los de `actualizar.sh`), pero el servidor tiene un solo disco: falta llevar una copia a otro lado (por ejemplo, que la Mac la baje sola). Quedó para más adelante.
- **Desplegable del `Select` con búsqueda dentro del cajón en un celular (T51, también en el alta de un ejercicio del editor de plantillas, T55).** En la emulación de celular del panel del navegador (ancho menor a 768 px, con UA de Android y táctil), el desplegable del ejercicio en el alta de `/rm` quedaba oculto: floating-ui lo ubicaba 4 veces más lejos y más ancho de lo real. En escritorio y en 800 px emulados se ve bien, y el alta desde el aviso del plan (con el ejercicio ya elegido) anda en 375 px. Falta probarlo en un celular de verdad.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
