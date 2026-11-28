# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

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
