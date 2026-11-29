# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## T64. Nombre de la app: Erreme — acordado el 2026-11-29

Sin decisión nueva: la cubre la 102.

- **Login y registro.** "Erreme" va en un texto chico arriba del `Title`, en negrita y con el color del tema (`Text fw={700} c="blue"` o similar), como marca. Abajo sigue el título actual. Sin logo (los íconos llegan en T63).
- **Encabezado del `Marco`.** "Erreme", con el mismo `Title order={4}`.
- **Pestaña.** `<title>Erreme</title>` en `web/index.html`, igual en todas las páginas; títulos por página, fuera de alcance.
- **Swagger, README y `pom.xml`.**
  - En `OpenApiConfig`, título "Erreme" y descripción "API REST de Erreme. …".
  - En el README, `# Erreme` y abajo la línea "App de entrenamiento para jugadores y entrenadores".
  - En el `pom.xml`, `<description>Erreme</description>` (el `artifactId` no cambia).
- **Tests y criterio.**
  - Vitest: el encabezado, el login y el registro muestran "Erreme".
  - `OpenApiTest`: el título de `/v3/api-docs` es "Erreme".
  - `git grep -i "app de entrenamiento"` sobre `web/`, `README.md`, `src/main` y `pom.xml` no encuentra nada, salvo la línea descriptiva del README.
  - `./mvnw test` y `./mvnw verify` en verde.

## T54. Catálogo de ejercicios — acordado el 2026-11-29

- **Ruta y menú.** `/ejercicios`, "Ejercicios" en el menú del ENTRENADOR (después de "Invitaciones"; T55 suma "Plantillas" entre las dos), guardada con `roles={['ENTRENADOR']}`. Lo del ADMIN se decide en T61.
- **Lista y búsqueda.**
  - Un único `GET /api/ejercicios` (solo activos, 18), filtrado en el cliente con:
    - un buscador que ignora mayúsculas y tildes y busca dentro del nombre;
    - un `SegmentedControl` "Todos / P / WU / PLIO";
    - un interruptor "Solo los míos" (`creadoPorId` igual al `sub` del token).
  - Lista compacta: nombre y `Badge` del tipo. Los propios tienen un menú "⋯" con "Editar" y "Borrar"; los ajenos, ninguno.
  - Se muestran 50 por vez, con "Mostrando 50 de N. Buscá para encontrar más" y un botón "Ver más".
- **Tipo.** Un `SegmentedControl` obligatorio con P, WU y PLIO, y la ayuda "P: con peso; calcula los kilos con el RM", "WU: entrada en calor", "PLIO: pliometría". Si un ejercicio propio tiene otro tipo, la edición lo muestra como cuarta opción para no perderlo.
- **Alta y edición.**
  - "Nuevo ejercicio" abre un `Drawer` desde abajo con nombre y tipo; "Editar" abre el mismo cajón precargado (`PUT`).
  - El nombre se guarda tal cual lo escribe el entrenador, sin pasarlo a mayúsculas.
  - El 409 va en el campo nombre: "Ya existe un ejercicio con ese nombre".
  - El 400 va en un `Alert`, y el 403 o el 404 en una notificación roja que vuelve a pedir la lista.
  - Después de guardar: notificación, se vuelve a pedir la lista y el buscador se llena con el nombre nuevo.
- **Borrado.** Un modal "¿Borrar <nombre>?". El 409 se muestra en el mismo modal: "No se puede borrar: ya está en una plantilla, un plan o un RM. Si querés que no se use más, pedíselo al administrador" (desactivar es solo del ADMIN).
- **Tests.** Vitest y MSW en `paginas/Ejercicios.test.tsx`:
  - la búsqueda sin tildes y los filtros;
  - el alta con `{nombre, tipo}`;
  - el nombre repetido (409 en el campo);
  - la edición de uno propio;
  - que uno ajeno no tiene menú;
  - el borrado y el borrado de uno usado (409 en el modal).

  Además, `./mvnw test` y `./mvnw verify` en verde, y una prueba a mano en 375 px.
- **Decisión nueva 104.** 104. **Catálogo de ejercicios en la web.** El entrenador ve el catálogo activo en `/ejercicios`, con búsqueda sin mayúsculas ni tildes y filtros por tipo y por los propios, filtrados en el cliente sobre un único pedido, mostrando 50 por vez. Crea ejercicios y edita y borra los suyos desde un cajón. El tipo se elige entre P, WU y PLIO, y conserva otro valor que ya tenga. El 409 del nombre se muestra en el campo, y el de un borrado de uno usado, en la confirmación. Desactivar queda para el ADMIN (T61). Aprobada el 2026-11-29 (con /acordar); se aplica en T54.

## T55. Plantillas: listado, alta y editor — acordado el 2026-11-29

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

## T56. Asignar una plantilla — acordado el 2026-11-29

Se propuso sobre lo que van a dejar T53 (lista de jugadores) y T55 (editor y lista de plantillas).

- **Desde dónde.** Un botón "Asignar" en la cabecera del editor (`/plantillas/:id`) y en el menú "⋯" de cada tarjeta de `/plantillas`; los dos abren el mismo cajón. Asignar desde la tarjeta de un jugador queda para T57, si hace falta.
- **Jugadores.** Casillas con los jugadores **activos** de `GET /api/jugadores`, con "Todos" arriba y un buscador si son más de 10. Los desactivados no aparecen. Sin activos: "No tenés jugadores activos", con un link a `/jugadores`. No se muestra el plan actual de cada uno.
- **Fecha de inicio.**
  - El `<input type="date">` nativo, por defecto el próximo lunes según "hoy" en Buenos Aires (si hoy es lunes, hoy), sin mínimo.
  - Con una fecha pasada, el aviso: "La fecha es pasada: los días anteriores a hoy van a quedar como vencidos".
  - Debajo, el rango: "Del lunes 7/12 al domingo 3/1 (4 semanas)", calculado como inicio + semanas × 7 − 1.
- **Confirmación y resultado.**
  - El botón dice "Asignar a N jugadores", con la nota fija "Si alguno ya tiene un plan activo, se reemplaza por este; el anterior se conserva en su historial".
  - Si la plantilla no tiene ningún día, el botón queda deshabilitado con "La plantilla está vacía".
  - El 400, el 403, el 404 y el 409 van en un `Alert` del cajón con el `detalle` de la API (todo o nada).
  - Después del 201: el cajón se cierra, notificación "Asignaste <plantilla> a N jugadores" y se invalidan las consultas de planes de esos jugadores.
- **Tests.** Vitest y MSW en `paginas/AsignarPlantilla.test.tsx`:
  - solo se listan los activos;
  - "Todos";
  - el cuerpo `{jugadorIds, fechaInicio}` con el próximo lunes por defecto (`vi.setSystemTime`);
  - el rango;
  - el aviso de fecha pasada;
  - el 400 y el 409 en el cajón;
  - el botón deshabilitado con la plantilla vacía;
  - la notificación de éxito.

  Además, `./mvnw test` y `./mvnw verify` en verde, y una prueba a mano en 375 px.
- **Decisión nueva 106.** 106. **Asignación de plantillas en la web.** El entrenador asigna una plantilla desde su editor o desde la lista de plantillas, en un cajón: elige entre sus jugadores activos (con "Todos") y la fecha de inicio con el selector nativo, por defecto el próximo lunes en Buenos Aires y sin mínimo, con un aviso si es pasada. Se muestra el rango de fechas que va a cubrir y el aviso de que reemplaza al plan activo, que se conserva. Los errores van en el cajón y nada se asigna (todo o nada, 72). Aprobada el 2026-11-29 (con /acordar); se aplica en T56.
