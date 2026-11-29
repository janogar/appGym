# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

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
