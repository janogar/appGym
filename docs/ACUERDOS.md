# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## T59. API: listados del ADMIN y `activa` en el listado de plantillas — acordado el 2026-11-29

- **Ruta (90):** un solo `GET /api/usuarios`, solo ADMIN, con los filtros opcionales y combinables `?rol=ADMIN|ENTRENADOR|JUGADOR` y `?entrenadorId=`. Sin filtros devuelve a todos, también a los desactivados. La web arma con esa lista los entrenadores, sus jugadores, la cantidad de activos de cada uno y los nombres de la auditoría y las plantillas (T60 a T62).
- **Respuesta:** DTO nuevo `UsuarioAdminResponse` (no se toca `UsuarioResponse`): `id`, `nombre`, `apellido`, `email`, `rol`, `activo`, `entrenadorId`, `debeCambiarPassword`, `bloqueado` (manual o automático vigente según el `Clock`), `bloqueoManual`, `bloqueadoHasta` (solo con un bloqueo automático vigente; si no, null) y `fechaDesactivacion`. Orden por nombre, apellido e id. Sin paginación.
- **Errores:** 403 a otro rol; 400 con un `rol` inexistente; 404 con un `entrenadorId` inexistente o que no es de un entrenador. Las lecturas no se auditan.
- **`activa` (83):** `PlantillaResumenResponse` suma `activa` (false si su entrenador está dado de baja), con el mismo cálculo que `PlantillaResponse.activa`. Se borra el problema de "Sin paso asignado".
- **Terminado cuando:** hay tests de API de la lista completa y con cada filtro, de `bloqueado` con un bloqueo manual, uno automático vigente y uno vencido, del 403 para ENTRENADOR y JUGADOR, del 400 por rol inválido, del 404 por el `entrenadorId` de un jugador y de `activa` con una plantilla de un entrenador dado de baja. Swagger documenta filtros y códigos. `esquema.ts` regenerado. `./mvnw test` y `./mvnw verify` en verde.

**Decisión nueva 109:**

> **109. Listados del ADMIN.** `GET /api/usuarios` (solo ADMIN; 403 al resto) lista todas las cuentas, también las desactivadas, ordenadas por nombre, con los filtros opcionales `?rol=` y `?entrenadorId=` (400 si el rol no existe, 404 si el id no es de un entrenador). Devuelve `UsuarioAdminResponse`: los datos de `UsuarioResponse` más `debeCambiarPassword`, `bloqueado` (manual, o automático vigente según el `Clock`), `bloqueoManual`, `bloqueadoHasta` y `fechaDesactivacion`. `PlantillaResumenResponse` suma `activa` (83). Concreta la decisión 90. Aprobada el 2026-11-29 (con /acordar); se aplica en T59.

## T60. ADMIN: usuarios — acordado el 2026-11-29

Sobre lo acordado para T59 (`GET /api/usuarios` con `UsuarioAdminResponse`); las acciones usan los endpoints existentes (63, 64, 65, 82 y 83).

- **Ruta y menú:** `/usuarios` ("Usuarios" en el menú del ADMIN), y para él `/` redirige ahí. Se borra el `Inicio` provisorio y su entrada "Inicio" del menú; sus tests pasan a probar la redirección.
- **Organización:** un solo pedido y tres pestañas en `?vista=`: Entrenadores, Jugadores y Administradores. Activos primero y desactivados aparte (como T53), y un buscador por nombre o email sin mayúsculas ni tildes. Cada tarjeta: nombre, email y los badges "Desactivado", "Bloqueado" ("Bloqueado hasta 14:35" si es automático) y "Debe cambiar la contraseña". Entrenadores: "N jugadores activos" y "Ver jugadores", que abre Jugadores filtrada (`?entrenador=<id>`). Jugadores: el nombre de su entrenador, un `Select` para filtrar por entrenador y el badge "Entrenador dado de baja" si corresponde.
- **Acciones (menú "⋯"):**
  - Entrenador: "Dar de baja", con una confirmación que avisa que se cierran sus sesiones, se revocan sus códigos y sus plantillas quedan inactivas; con jugadores activos, la confirmación dice "Tiene N jugadores activos: reasignalos o desactivalos antes" y no deja confirmar (un 409 de la API igual se muestra en el modal). "Reactivar".
  - Jugador: "Desactivar" y "Reactivar", con confirmación; "Reasignar" en un cajón con un `Select` de los entrenadores activos sin el actual (400 y 409 en el cajón).
  - Todos, también los ADMIN: "Resetear contraseña", "Bloquear" con una confirmación que avisa que se cierran sus sesiones (el ADMIN no lo ve en su propia tarjeta) y "Desbloquear" sin confirmación.
  - "Nuevo entrenador" arriba de la pestaña Entrenadores: un cajón con nombre, apellido, email y contraseña temporal; el 409 en el email y el 400 en un `Alert`.
- **Contraseña temporal (alta y reset):** `PasswordInput` (10 o más) con "Generar", que arma 12 caracteres sin ambiguos. Después del 201 o el 204, el cajón muestra la contraseña con "Copiar" y la nota "Va a tener que cambiarla al entrar".
- **Errores y caché:** el 400 y el 409 van en el modal o el cajón; el 403 y el 404, en una notificación roja, y se vuelve a pedir la lista. Después de cada acción se invalida `['usuarios']`.
- **Terminado cuando:** hay tests en `Usuarios.test.tsx` de las tres pestañas y los filtros, el alta de un entrenador (201 y 409 en el email), la baja de un entrenador con jugadores activos (no se confirma, y el 409 de la API) y la reactivación, el reset (204 y 400 por contraseña corta), bloquear y desbloquear (y que el ADMIN no se bloquee a sí mismo), desactivar y reactivar a un jugador, reasignar (solo activos, y el 409) y la redirección de `/` para el ADMIN. `./mvnw test` y `./mvnw verify` en verde. Probado a mano en 375 px.

**Decisión nueva 110:**

> **110. Usuarios del ADMIN en la web.** El ADMIN ve las cuentas en `/usuarios`, que es su inicio, con pestañas de entrenadores, jugadores y administradores sobre un único `GET /api/usuarios` (109), y con los badges de desactivado, bloqueado y cambio de contraseña pendiente. Desde cada tarjeta da de baja y reactiva entrenadores (la baja con jugadores activos no se puede confirmar), desactiva, reactiva y reasigna jugadores, y resetea, bloquea y desbloquea cualquier cuenta, salvo bloquearse a sí mismo. El alta de entrenadores y el reset usan una contraseña temporal que se puede generar y queda a la vista para copiarla. Aprobada el 2026-11-29 (con /acordar); se aplica en T60.
