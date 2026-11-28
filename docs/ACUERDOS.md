# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## T49. Jugador: registrar, editar y borrar el resultado de una serie — acordado el 2026-11-29

Se apoya en la pantalla de T48 (decisión 96). Usa `POST`, `PUT` y `DELETE /api/jugadores/{jugadorId}/planes/{planId}/series/{serieId}/resultado` (decisión 75).

- **Cómo se carga.** Al tocar una serie se abre un `Drawer` desde abajo con el formulario ya cargado con lo planificado: peso (los kilos de la serie, o 0 en `SIN_CARGA`), repeticiones y, si la serie las tiene, repeticiones de la parte 2. El botón dice "Guardar", o "Guardar cambios" si la serie ya tiene resultado. Sin botón rápido de un toque.
- **Series por tiempo y campos opcionales.** En una serie por segundos el formulario pide peso y segundos y manda `repeticiones: 0` (la API lo exige y acepta 0, y así no sube el RM, decisión 68). La altura de salto, y la duración en una serie por repeticiones, van plegadas en "Más datos".
- **Qué se puede hacer y cuándo.**
  - Un día futuro (su `fechaActual` es posterior a hoy en Buenos Aires, decisión 96) no abre el formulario y dice "Vas a poder cargar resultados ese día".
  - Una serie con resultado muestra "Editar" y "Borrar" solo dentro de los 7 días desde `registradoEn`. Después queda en lectura, con "Ya no se puede editar: pasaron 7 días".
  - Borrar pide confirmación en el cajón: "¿Borrar el resultado?".
  - Validación en el cliente: peso y repeticiones mayores o iguales a 0, las repeticiones enteras y el peso con coma decimal.
- **Respuestas.**
  - `rmActualizado: true`: notificación verde "¡Nuevo RM en <ejercicio>: 100 kg!" con `@mantine/notifications`, que se suma.
  - El 400 (día futuro, plazo vencido) y el 409 (serie ya registrada, plan inactivo) muestran el `detalle` en un `Alert` dentro del cajón, que queda abierto; con el 409 se vuelve a pedir el plan.
  - Después de guardar o borrar se invalida la consulta del plan (kilos recalculados y ✓ al día).
- **Terminado cuando.**
  - Hay tests de Vitest con MSW para:
    - el alta con los valores precargados;
    - la edición;
    - el borrado con confirmación;
    - el aviso de RM subido;
    - el 400 y el 409 en el cajón;
    - el día futuro sin formulario;
    - la serie fuera de plazo sin botones;
    - la serie por tiempo con `repeticiones: 0`.
  - `./mvnw test` y `./mvnw verify` están en verde, y se probó a mano en 375 px.
- **Decisión nueva 97. Resultados en la web.** El jugador registra, edita y borra el resultado de una serie desde un cajón con lo planificado ya cargado. En una serie por tiempo pide peso y segundos y manda `repeticiones: 0`, así no sube el RM. Un día futuro no deja cargar, y una serie con resultado deja editar y borrar solo dentro de los 7 días desde su carga (32), calculados en el cliente; la API sigue siendo la que decide. Un RM que sube se avisa con una notificación (`@mantine/notifications`). Después de cada cambio se vuelve a pedir el plan.

## T50. Jugador: mover un día y el comentario del día — acordado el 2026-11-29

Se apoya en la pantalla de T48 y en el "hoy" de la decisión 96. Usa `POST …/planes/{planId}/dias/{diaId}/mover` (74) y `POST`, `PUT` y `DELETE …/dias/{diaId}/comentario` (77).

- **Mover un día.** En la cabecera del día, un botón "Mover día" abre un cajón con un `<input type="date">` nativo (sin `@mantine/dates`), con `min` en hoy. Si `fechaActual` es distinta de `fechaOriginal` y la original no es pasada, hay un atajo: "Volver al lun 1/12".
- **Cuándo aparece el botón.** Solo si el día no lo movió el entrenador, su `fechaActual` es hoy o posterior y ninguna serie está hecha. Si no se puede mover, el botón no aparece y no se explica por qué (salvo "Movido por tu entrenador", que ya muestra T48).
- **Después de mover.** La respuesta (el plan completo) se guarda en la caché (`setQueryData`) y se queda en el mismo día (`?dia=` no cambia), que se reordena dentro de su semana por la fecha nueva. Un 400 o un 409 muestran el `detalle` en el cajón y vuelven a pedir el plan.
- **Comentario del día.** Al final del día va la sección "Comentario para tu entrenador":
  - Sin comentario y con el día no futuro: un `Textarea` con contador (1 a 1000 caracteres, no en blanco, validado en el cliente) y "Guardar".
  - Con comentario: el texto, "Editado el 2/12" si tiene `editadoEn`, "Editar" (el mismo `Textarea`) y "Borrar" (con confirmación). Editar y borrar no tienen plazo.
  - En un día futuro: "Vas a poder comentar este día cuando llegue".
  - El 400 y el 409 se muestran en un `Alert` en la sección. Después de cada acción se invalida la consulta del plan.
- **Terminado cuando.**
  - Hay tests de Vitest con MSW para:
    - mover un día (cuerpo `{fecha}` y día reordenado);
    - el atajo a la fecha original;
    - la falta del botón en un día movido por el entrenador, uno pasado y uno con series hechas;
    - el 409;
    - alta, edición y borrado del comentario;
    - un comentario en blanco rechazado en el cliente;
    - el día futuro sin comentario.
  - `./mvnw test` y `./mvnw verify` están en verde, y se probó a mano en 375 px.
- **Decisión nueva 98. Mover días y comentarios en la web.** El jugador mueve un día con el selector de fecha nativo del navegador (sin `@mantine/dates`), con mínimo en hoy y un atajo para volver a su fecha original. El botón solo aparece si el día no lo movió el entrenador, no es pasado y no tiene series hechas (74). El comentario va al final del día: se escribe si el día no es futuro, y se edita y borra sin plazo (77).

## T51. Jugador: sus RM — acordado el 2026-11-29

Usa `GET` y `POST /api/jugadores/{id}/rm` (54), `PUT` y `DELETE …/rm/{rmId}` (79) y `GET /api/ejercicios` (lo lee cualquier rol). Toca el aviso "cargá tu RM" de T48.

- **Ruta, menú y link desde el plan.** Ruta `/rm` y la entrada "Mis RM" en el menú del JUGADOR. El aviso "Cargá tu RM de X" de T48 pasa a ser un link a `/rm?cargar=<ejercicioBaseId>`, que abre el alta con ese ejercicio ya elegido.
- **Lista.** Una fila por ejercicio, en el orden de la API (por nombre), con el nombre y el RM vigente ("100 kg · 12/11/2026"). Al tocarla se despliega el historial, del más nuevo al más viejo (`Accordion`): cada registro con peso, fecha, "Editar" y "Borrar", y el vigente marcado. Arriba va el botón "Cargar RM". Sin RM: "Todavía no cargaste ningún RM", con el mismo botón.
- **Formularios.**
  - Alta (cajón): ejercicio con un `Select` con búsqueda entre los activos del catálogo; peso mayor que 0, con coma decimal; fecha con el `<input type="date">` nativo (decisión 98), con hoy por defecto y `max` en hoy.
  - Edición (cajón): peso y fecha, sin cambiar el ejercicio.
  - Borrar: confirmación "¿Borrar el RM de 100 kg del 12/11?", sin plazo (79).
  - Errores: el 400 y el 404 se muestran en un `Alert` en el cajón.
  - Después de cada acción se invalidan las consultas de RM y del plan, porque los kilos dependen del RM vigente (29).
- **Terminado cuando.**
  - Hay tests de Vitest con MSW para:
    - la lista con el vigente y el historial;
    - el alta (cuerpo `{ejercicioId, peso, fecha}`);
    - la edición;
    - el borrado con confirmación;
    - el link desde el aviso de T48, que abre el alta con el ejercicio elegido;
    - un peso inválido rechazado en el cliente;
    - la lista vacía.
  - `./mvnw test` y `./mvnw verify` están en verde, y se probó a mano en 375 px.
- **Decisión nueva 99. RM en la web.** El jugador ve sus RM en `/rm`: una fila por ejercicio con el vigente, y el historial desplegable con edición y borrado sin plazo (79). El alta elige el ejercicio entre los activos del catálogo y la fecha con el selector nativo (hoy por defecto, nunca futura). El aviso "cargá tu RM" del plan abre el alta con el ejercicio base ya elegido (`/rm?cargar=<id>`). Cada cambio vuelve a pedir el plan, porque cambia los kilos.

## T52. Progreso del jugador — acordado el 2026-11-29

Usa `GET /api/jugadores/{id}/planes`, `GET …/planes/{planId}/progreso` y `GET …/progreso/ejercicios/{ejercicioId}` (76). Suma `@mantine/charts` y `recharts` (86).

- **Ruta y plan.** Ruta `/progreso` y la entrada "Progreso" en el menú del JUGADOR. Arriba, un `Select` con sus planes (`GET …/planes`), con el activo por defecto. Sin planes: "Todavía no tenés planes; tu progreso va a aparecer acá".
- **Progreso del plan.**
  - Un número grande con el cumplimiento total ("72 %", y debajo "36 de 50 series hasta hoy"). Con `porcentaje` null: "Todavía no hay series para contar".
  - Un gráfico de barras del cumplimiento por semana y otro del volumen por semana (kg), rotulados con el lunes de cada semana ("1/12").
  - Debajo de cada gráfico, la tabla con los mismos números.
- **Historial por ejercicio.**
  - Un `Select` con búsqueda que agrupa primero los ejercicios del plan elegido ("De este plan") y después el resto de los activos del catálogo ("Otros").
  - Al elegir uno: el peso máximo ("Peso máximo: 105 kg", o "Sin resultados") y un gráfico de línea con el peso más alto de cada fecha.
  - Debajo, los resultados, del más nuevo al más viejo: fecha, "100 kg × 3" o "45 s" y, si es de otro plan o de una serie quitada, una nota en gris.
- **Reuso en T57.** Las secciones son componentes que reciben el `jugadorId`, para que el entrenador las reuse en modo lectura en T57. En T52 solo las usa la página del jugador.
- **Terminado cuando.**
  - Hay tests de Vitest con MSW para:
    - el cumplimiento y el volumen por semana (en las tablas);
    - `porcentaje` null;
    - el cambio de plan en el selector;
    - el historial con peso máximo y resultados;
    - un ejercicio sin resultados;
    - el jugador sin planes.
  - `ResizeObserver` se simula en `setup.ts` para que los gráficos rendericen en jsdom.
  - `./mvnw test` y `./mvnw verify` están en verde, y se probó a mano en 375 px.
- **Decisión nueva 100. Progreso en la web.** El jugador ve su progreso en `/progreso`, con un selector de planes (el activo por defecto). Para el plan muestra el cumplimiento total y, por semana ISO, el cumplimiento y el volumen en gráficos de barras de Mantine Charts, cada uno con su tabla. El historial por ejercicio muestra el peso máximo (35), un gráfico de línea con el peso más alto por fecha y la lista de resultados. Los ejercicios del plan elegido aparecen primero. Las secciones reciben el `jugadorId` para que el entrenador las reuse en T57.
