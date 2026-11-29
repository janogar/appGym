# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T61. ADMIN, plantillas y catálogo (M)

Vigesimoprimera tarea del paso 8 (decisiones 13, 19, 80, 81, 83, 86 a 94, 104, 105, 109 y 110; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). Las pantallas del ADMIN para las plantillas (en lectura, con el pase a otro entrenador de una plantilla inactiva) y el catálogo de ejercicios (editar, desactivar, reactivar, unificar y borrar), sobre los endpoints que ya existen.

### Acordado con el usuario (2026-11-29, con /acordar)

Todo sobre endpoints que ya existen: `GET /api/plantillas` le devuelve al ADMIN todas (con `activa`, 109), `GET /api/plantillas/{id}` se la deja leer, `POST /api/plantillas/{id}/transferir` (83) y, en ejercicios, `PUT`, `DELETE`, `desactivar`, `reactivar` (80) y `unificar` (81).

- **Rutas y menú:** las mismas del entrenador, `/plantillas`, `/plantillas/:id` y `/ejercicios`, con `roles: ['ENTRENADOR', 'ADMIN']`. Menú del ADMIN: "Usuarios · Plantillas · Ejercicios · Cambiar contraseña". La lista de plantillas cambia según el rol (un componente aparte para el ADMIN); el editor y el catálogo son los mismos componentes con opciones según el rol.
- **Lista de plantillas del ADMIN:** una tarjeta por plantilla con el nombre, "de <entrenador>", "N semanas · Creada el d/m" y el badge "Inactiva" si su entrenador está dado de baja. Los nombres salen de `GET /api/usuarios?rol=ENTRENADOR`. Arriba, un `Select` "Entrenador" (Todos por defecto, en `?entrenador=`) y el interruptor "Solo inactivas". Las inactivas van primero. Sin plantillas: "Todavía no hay plantillas". Sin "Nueva plantilla" ni "Asignar".
- **Una plantilla en lectura:** `Editor` (T55) recibe `soloLectura`, como `VistaPlan` en T57. Muestra lo mismo (semanas en `?semana=`, días en grilla, series en renglones cortos, el badge "Desactivado") sin ningún botón de edición, sin "+" y sin cajones. Arriba: "← Plantillas", el nombre sin lápiz, "de <entrenador>" y el badge "Inactiva". Sin "Borrar plantilla".
- **Pase a otro entrenador:** "Pasar a otro entrenador" en el menú "⋯" de la tarjeta y en la cabecera de la lectura, solo en una inactiva. Abre un cajón con un `Select` de los entrenadores activos y la nota "Los planes ya asignados desde esta plantilla no cambian". Después del 200: la notificación "La plantilla pasó a <nombre>" y se vuelven a pedir `['plantillas']` y la plantilla. El 400, el 404 y el 409 van en un `Alert` del cajón; un 409 también vuelve a pedir la lista. Además, "Ver plantillas" en el menú "⋯" de un entrenador en `/usuarios` lleva a `/plantillas?entrenador=<id>`.
- **Catálogo del ADMIN (`/ejercicios`, el componente de T54):** pide `?incluirInactivos=true`; en lugar de "Solo los míos", un `SegmentedControl` "Activos / Desactivados / Todos" (Activos por defecto). Los desactivados van atenuados con el badge "Desactivado". Menú "⋯" en todos: Editar, Desactivar o Reactivar, "Unificar con otro…" y Borrar.
  - Desactivar confirma en un modal: "No se va a poder agregar a plantillas ni planes; lo que ya lo usa no cambia y su RM se sigue cargando". Reactivar va directo, con una notificación.
  - Borrar, como en T54 (el 409 de uno usado en el modal), con el agregado "Podés desactivarlo o unificarlo con otro".
- **Unificar (19, 81):** desde el duplicado, un cajón "Unificar <X> en…" con un `Select` con búsqueda entre los activos sin X, que explica que RM, resultados y series pasan al elegido, que X queda desactivado y que no se puede deshacer; el botón dice "Unificar X en Y". Después del 200 el cajón muestra el resumen sin cerrarse: "X quedó unificado en Y" y solo las filas distintas de 0 ("En plantillas: 3 ejercicios y 12 series · En planes: 5 ejercicios y 20 series · 40 resultados · 2 RM"); si todo es 0, "No había nada que pasar"; y "Cerrar". Se vuelve a pedir `['ejercicios']`. El 400, el 404 y el 409 van en un `Alert` del cajón.
- **Terminado cuando:** hay tests de Vitest con MSW de la lista del ADMIN (filtro y badge), la lectura sin botones, el pase (correcto y 409), desactivar y reactivar, unificar con el resumen (también todo en 0) y su 409, el borrado de uno usado y el menú del ADMIN. `./mvnw test` y `./mvnw verify` en verde. Probado a mano en 375 px.

**Decisión nueva 111** (entra a `DECISIONS.md` al cerrar T61):

> **111. Plantillas y catálogo del ADMIN en la web.** El ADMIN usa las mismas rutas que el entrenador: `/plantillas`, `/plantillas/:id` y `/ejercicios`. Ve las plantillas de todos los entrenadores, filtradas por entrenador y por inactivas, y las lee con el editor de T55 en modo solo lectura. Pasa una plantilla inactiva a un entrenador activo desde la tarjeta o desde la lectura. En el catálogo ve también los desactivados, y edita, desactiva, reactiva, unifica y borra cualquier ejercicio. Al unificar, ve un resumen de las filas que cambiaron. Aprobada el 2026-11-29 (con /acordar); se aplica en T61.

### Qué hacer

1. Escribir las pantallas según lo acordado: la lista de plantillas del ADMIN, `soloLectura` en `Editor`, el cajón del pase, las opciones del ADMIN en `Ejercicios` con el cajón de unificar, "Ver plantillas" en `/usuarios`, y las rutas y el menú.
2. Escribir los tests de Vitest con MSW y probar a mano en 375 px.

### Archivos

- `web/src/paginas/` (la lista de plantillas del ADMIN, nueva; `Plantillas`, `EditorPlantilla`, `Ejercicios` y `Usuarios`, ampliadas, con sus tests), `web/src/rutas.tsx`, `web/src/sesion/menu.ts` y `web/src/rutas.test.tsx`
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Hay tests del pase y de unificar (con el resumen de las filas cambiadas), y los demás casos de "Terminado cuando" de lo acordado.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en 375 px.

### Fuera de alcance

- La auditoría del ADMIN (T62).
- Las acciones sobre usuarios (T60, hecha).
- Cambiar la API: si falta algo, se anota y se pregunta.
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
