# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T55. Plantillas: listado, alta y editor (A)

Decimoquinta tarea del paso 8 (decisiones 21, 26, 70, 71, 80 y 86 a 94; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). El entrenador ve sus plantillas, crea una y la edita entera (semanas, días, ejercicios y series: agregar, quitar, mover y renombrar; observaciones), pensado para celular y usable en PC.

### Acordado con el usuario (2026-11-29, con /acordar)

- **Rutas y menú.** `/plantillas` (la lista) y `/plantillas/:id` (el editor, con la semana en `?semana=`), con "Plantillas" en el menú del ENTRENADOR, entre "Invitaciones" y "Ejercicios". Guardadas con `roles={['ENTRENADOR']}`.
- **Lista y alta.**
  - Una tarjeta por plantilla con nombre, "N semanas" y "Creada el d/m", en el orden de la API. Tocar la tarjeta abre el editor.
  - Sin plantillas: "Todavía no tenés plantillas" y el botón "Nueva plantilla".
  - "Nueva plantilla" abre un cajón que pide solo el nombre. El `POST /api/plantillas` va con `semanas: [{dias: []}]` y se pasa al editor.
  - `activa` no se muestra (no está en el resumen hasta T59).
- **Guardado.** Cada cambio va enseguida a su endpoint (decisión 71) y la respuesta, que es la plantilla completa, reemplaza la caché con `setQueryData`, sin "Guardar". Arriba, "Guardando…" o "Guardado". Un error (400, 404, 409) va en una notificación roja y vuelve a pedir la plantilla.
- **Pantalla en el celular.**
  - Cabecera: el nombre (editable con un lápiz, `PATCH`) y un menú "⋯" con "Borrar plantilla".
  - Debajo, el selector de semanas (`SegmentedControl` con scroll horizontal), "+ Semana" y el menú de la semana: Subir, Bajar, Duplicar y Quitar.
  - Los días van en tarjetas ordenadas por número ("Día 1 · Fuerza", el nombre es opcional y se edita en línea).
  - Dentro de cada día, los ejercicios: nombre, observación en gris (editable en línea) y las series en renglones cortos ("1. 8 reps · 75 % de SENTADILLA", "2. 8+4 reps · 20 kg", "3. 30 s · sin carga"). El ejercicio base se muestra solo si es otro.
  - "+ Ejercicio" al final del día; "+ Día" al final de la semana, eligiendo el número entre los libres del 1 al 7.
  - Un ejercicio desactivado se ve con un `Badge` "Desactivado".
- **En la PC** (desde `md`), los días de la semana van en una grilla de 2 o 3 columnas.
- **Mover.** "Subir" y "Bajar" en el menú "⋯" de semanas, ejercicios y series (`…/mover` con `{posicion}`), sin arrastrar y soltar. Un día cambia de número con "Cambiar a día…", entre los libres.
- **Agregar ejercicio y series.**
  - "+ Ejercicio" abre un cajón con el `Select` con búsqueda entre los activos del catálogo, la observación opcional y el armado rápido de las series:
    - cantidad (3 por defecto);
    - "Por repeticiones" (con "parte 2" opcional) o "Por tiempo" (segundos);
    - carga "% del RM" (%, y ejercicio base, por defecto el mismo), "Kilos fijos" o "Sin carga".

    Crea N series iguales en un solo `POST …/ejercicios`.
  - Tocar una serie abre un cajón con el mismo formulario para una sola serie (`PUT`) y "Quitar".
  - "+ Serie" copia la última (un `POST …/series` con sus valores).
  - La validación es la de la decisión 70: % mayor que 0 y hasta 115, kilos mayores que 0 y enteros positivos. Solo se mandan los campos del tipo de carga elegido.
- **Duplicar.** Solo la semana: "Duplicar" manda una copia completa de la semana elegida con `POST …/semanas` y queda al final. Duplicar un día, no.
- **Quitar y borrar.**
  - Quitar una semana, un día o un ejercicio pide confirmación si tiene contenido ("¿Quitar la semana 2 con sus 3 días?"); una serie se quita sin confirmar.
  - "Borrar plantilla" confirma con "Los planes que ya asignaste no cambian" (26) y vuelve a `/plantillas`.
  - El nombre del día y la observación, si se dejan vacíos, se borran (71).
- **Reuso para T58.** El editor es un componente que recibe la plantilla en una forma común y un objeto con las operaciones. T55 implementa solo las de `/api/plantillas/{id}/…`; T58 le pasa las del plan asignado (73) y suma mover días con fecha.
- **Tests.** Vitest y MSW en `paginas/Plantillas.test.tsx` y `paginas/EditorPlantilla.test.tsx`, sobre una plantilla de dos semanas:
  - la lista, crear una plantilla y abrir el editor;
  - cambiar de semana;
  - agregar un día y un ejercicio con 3 series (el cuerpo del `POST`);
  - editar una serie (el `PUT` solo con los campos de su tipo);
  - "+ Serie" copia la última;
  - subir un ejercicio (`{posicion}`);
  - cambiar el número de un día;
  - quitar con confirmación;
  - duplicar una semana;
  - renombrar y borrar la plantilla;
  - un 409 en una notificación.

  Además, `./mvnw test` y `./mvnw verify` en verde, y una prueba a mano en 375 px y en la PC.
- **Decisión nueva 105.** 105. **Editor de plantillas en la web.** El entrenador ve sus plantillas en `/plantillas` y las edita en `/plantillas/:id`, con la semana en `?semana=`. Cada cambio se manda enseguida a su endpoint y la respuesta reemplaza la caché, sin un "Guardar". Las partes se mueven con "Subir" y "Bajar", sin arrastrar, y un día cambia de número. Un ejercicio se agrega con N series iguales armadas de una vez; "+ Serie" copia la última y una semana se duplica con `POST …/semanas`. En la PC los días van en grilla. El editor recibe los datos y las operaciones desde afuera, para que T58 lo reuse con el plan asignado. Aprobada el 2026-11-29 (con /acordar); se aplica en T55.

### Qué hacer

1. Escribir `/plantillas` y `/plantillas/:id` con los endpoints de `/api/plantillas` que ya existen, según lo acordado.
2. Escribir los tests de Vitest con MSW y probar a mano en el ancho de un celular y en la PC.
3. Agregar la decisión 105 al final de `DECISIONS.md`.

### Archivos

- `web/src/paginas/` (`Plantillas`, `EditorPlantilla` y sus tests, nuevos), `web/src/rutas.tsx` y `web/src/sesion/menu.ts`
- `docs/DECISIONS.md` y `docs/PROJECT_MAP.md`

### Terminado cuando

- Hay tests del editor sobre una plantilla de dos semanas, con los casos de lo acordado.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en el ancho de un celular y en la PC.

### Fuera de alcance

- Asignar una plantilla (T56), ver y editar el plan de un jugador (T57, T58), y lo del ADMIN con las plantillas (lectura y pase, T61).
- `activa` en el listado de plantillas (T59).
- Arrastrar y soltar, y duplicar un día.
- Cambiar la API: la pantalla usa los endpoints que ya existen.
- Cambiar `deploy.yml` o `actualizar.sh`.

### Verificación pendiente

- **"Compartir" de los códigos en un celular de verdad (T53).** En el panel del navegador no hay Web Share API, así que se probó a mano el "Copiar link" (en 375 px); el botón "Compartir" con `navigator.share` lo cubren solo los tests con el navegador simulado.
- **Copia de los backups fuera del servidor.** Desde el 2026-11-29, `backup.sh` (solo en el servidor) hace un `pg_dump` diario a las 03:30 en `backups/` (quedan los 14 más nuevos, junto con los de `actualizar.sh`), pero el servidor tiene un solo disco: falta llevar una copia a otro lado (por ejemplo, que la Mac la baje sola). Quedó para más adelante.
- **Desplegable del `Select` con búsqueda dentro del cajón en un celular (T51).** En la emulación de celular del panel del navegador (ancho menor a 768 px, con UA de Android y táctil), el desplegable del ejercicio en el alta de `/rm` quedaba oculto: floating-ui lo ubicaba 4 veces más lejos y más ancho de lo real. En escritorio y en 800 px emulados se ve bien, y el alta desde el aviso del plan (con el ejercicio ya elegido) anda en 375 px. Falta probarlo en un celular de verdad.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
