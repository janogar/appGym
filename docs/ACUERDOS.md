# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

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
