# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## T39. Borrado programado y retención de la auditoría — acordado el 2026-11-28

Se propuso sobre lo que deja T38 según su acuerdo (V20, baja de entrenador y `REASIGNACION_JUGADOR` con los nombres de los dos entrenadores en el detalle).

1. **Cuándo corre:** `@Scheduled` con cron configurable `app.borrado.cron`, por defecto todos los días a las 04:00, en la zona de `app.zona-horaria` (T24); `@EnableScheduling`. Sin endpoint para correrlo a mano. En los tests el cron queda apagado (`-`) y se prueba llamando al service con un `Clock` fijo.
2. **Qué cuentas:** `activo=false` y `fechaDesactivacion` anterior a ahora menos 1 año (instante, con el `Clock`). Una cuenta desactivada sin `fechaDesactivacion` (anterior a V19) no se borra. Los ADMIN no se borran (no se desactivan). La reactivación sigue valiendo hasta que el borrado corra: no hay 409 nuevo.
3. **Entrenador con jugadores asignados** (los desactivados que T38 deja con él): no se borra en esa corrida; se borra en una posterior, cuando ya no le quede ninguno (borrados o reasignados).
4. **Qué se borra**, en una transacción por cuenta (una que falla no frena a las demás) y con borrados explícitos en el service, sin `ON DELETE CASCADE` nuevos:
   - Jugador: planes asignados con semanas, días, ejercicios y series (los comentarios caen por cascada), resultados, RM, refresh tokens y el código de invitación que usó.
   - Entrenador: plantillas (los planes que salieron de ellas quedan con `plantilla_id` null), todos sus códigos (usados o no) y refresh tokens. Sus ejercicios quedan en el catálogo (`creado_por_id` pasa a null, V17).
5. **Anonimizar la auditoría:** V21 vuelve nullable `afectado_id`; al borrar la cuenta, sus eventos quedan con `actor_id` y `afectado_id` null, y conservan tipo, fecha y detalle. `EventoAuditoriaResponse.afectadoId` pasa a `Integer`. Los `REASIGNACION_JUGADOR` que nombran al entrenador borrado se reescriben sin nombres, solo con los ids, según el formato de detalle que deje T38.
6. **Retención:** la misma corrida borra los eventos con `fecha` anterior a ahora menos 2 años.
7. **Auditoría del borrado:** un evento `BORRADO_CUENTA` por cuenta: actor null (el sistema), afectado null (ya anonimizado) y el rol en el detalle. La purga de eventos viejos no se audita.
8. **V21:** `afectado_id` nullable y `BORRADO_CUENTA` en el `CHECK` (18 tipos).
9. **Terminado cuando:** con un `Clock` fijo, un jugador y un entrenador desactivados hace más de un año se borran con todo lo del punto 4; uno de menos de un año, uno sin `fechaDesactivacion` y un entrenador con jugadores no se tocan; sus eventos quedan anonimizados y la reasignación sin nombres; los eventos de más de 2 años se borran. Tests unitarios y de integración del service, de migración de V21 y de la configuración del cron; `./mvnw test` en verde.
10. **Decisión 84 (aprobada; entra a `DECISIONS.md` al cerrar T39):**
    > **84. Borrado programado y retención de la auditoría.** Una tarea `@Scheduled` diaria (`app.borrado.cron`, por defecto a las 04:00 en `app.zona-horaria`; sin endpoint) borra las cuentas con `activo=false` y `fechaDesactivacion` de hace más de 1 año según el `Clock` (sin fecha, no se borran), una transacción por cuenta. Del jugador borra planes asignados, resultados, RM, refresh tokens y el código que usó; del entrenador, plantillas, códigos y refresh tokens, y sus ejercicios quedan en el catálogo. Un entrenador con jugadores asignados no se borra hasta que no le quede ninguno. Sus eventos de auditoría quedan con actor y afectado en null (V21 vuelve nullable `afectado_id`) y los `REASIGNACION_JUGADOR` que lo nombran pierden los nombres. Cada borrado deja `BORRADO_CUENTA` (sistema, con el rol en el detalle). La misma corrida borra los eventos de más de 2 años. Aprobada en T39.
