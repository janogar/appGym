# Decisiones

Este documento registra decisiones ya tomadas. No se modifican ni se amplían sin una decisión explícita. La sección 8 completa los puntos que las secciones 1 a 6 dejaban sin definir.

Reglas de mantenimiento:

- La numeración de las secciones y de los puntos de la sección 8 es estable: otros documentos y commits los citan ("decisión 28").
- Una decisión nueva se agrega al final de la sección 8 con el número siguiente. Nunca se renumera.
- Si una decisión se reemplaza, se tacha y se indica el punto que la reemplaza; no se borra.

Documentos relacionados: `PROJECT_MAP.md` (dónde está cada cosa), `CURRENT_STATE.md` (en qué estamos), `NEXT_ACTION.md` (qué sigue).

## 1. Objetivo

App de entrenamiento de levantamiento olímpico. El entrenador arma planes con % del RM y la app calcula los kilos de cada jugador.

## 2. Arquitectura

- **Backend:** Spring Boot, API REST pura (JSON) bajo `/api/**`.
  - Capas `controller -> service -> repository`.
  - Los controllers no tienen lógica de negocio.
  - DTOs de entrada y salida (records); nunca se exponen entidades. Ninguna entidad sale de la capa de services.
  - Documentación de la API con springdoc-openapi (Swagger UI).
- ~~**Cliente de consola:** proyecto/módulo aparte, con menús numerados, que consume la API por HTTP.~~ Descartado: lo reemplaza el punto 67 de la sección 8.
- **Web futura** (framework a definir): consume la misma API.
- **Thymeleaf se abandona** desde el paso 3: no se mantiene ni se adapta ninguna pantalla. Sus controllers quedan solo como referencia y se eliminan (con plantillas, `WebModelAdvice`, la dependencia y el `formLogin`) cuando la API cubre su funcionalidad.
- **Base de datos:** PostgreSQL + Flyway para migraciones (no `ddl-auto=update`).

## 3. Seguridad

- JWT de acceso (15 min) + refresh token guardado en la base, revocable y con rotación.
- Contraseñas con BCrypt. API stateless.
- Sin token o con token inválido: `401`. Sin permiso: `403`.
- Los usuarios bloqueados o desactivados no pueden loguearse ni renovar tokens.
- Además del rol, cada consulta verifica la propiedad:
  - un entrenador no accede a jugadores de otro entrenador;
  - un jugador no accede a datos ajenos aunque cambie el id en la URL.
- Excepción: el ADMIN lee sin verificación de propiedad, pero no escribe fuera de sus funciones (punto 13 de la sección 8).

## 4. Roles y permisos

| Rol | Permisos |
|---|---|
| **ADMIN** | Alta y baja de entrenadores. Bloquear usuarios y levantar bloqueos manuales (9). Desactivar y reactivar jugadores (10). Reasignar jugadores a otro entrenador (11, 12). Pasar a otro entrenador las plantillas de un entrenador dado de baja (11, 26). Resetear contraseñas. Gestionar el catálogo de ejercicios, incluido unificar (19) y borrar ejercicios sin uso (20). Lectura de todo. |
| **ENTRENADOR** | Generar y revocar códigos de invitación (16). Gestionar solo a sus jugadores. Crear ejercicios y borrar los que creó si no se usan (20). Crear plantillas, editarlas, borrarlas (26) y asignarlas. Editar planes asignados, incluidas las fechas de los días (24). Ver RM, resultados, progreso y comentarios de sus jugadores. Desactivar y reactivar a sus jugadores. |
| **JUGADOR** | Registrarse con código de invitación. Ver solo su plan. Mover días sueltos de su plan. Cargar sus RM. Registrar resultados y editarlos o borrarlos hasta 7 días después (32). Ver su progreso. Dejar comentarios y editarlos (36). |

Los números entre paréntesis remiten a los puntos de la sección 8.

## 5. Reglas de negocio

### Usuarios

- Cada jugador tiene un solo entrenador (FK en jugador).
- Alta de jugador por `CodigoInvitacion` (código, entrenador, vencimiento, usado).
- Baja: la cuenta se desactiva (`activo=false`, `fechaDesactivacion`). Se puede reactivar dentro del año.
- Una tarea `@Scheduled` diaria borra las cuentas desactivadas hace más de 1 año, con sus RM, resultados, comentarios y planes.

### Contraseñas

- Sin recuperación por email.
- El admin asigna una contraseña temporal y el usuario debe cambiarla en el próximo login (`debeCambiarPassword=true`).
- El admin nunca ve contraseñas.
- Al resetear una contraseña se revocan los refresh tokens del usuario.

### Ejercicios

- Catálogo general. El admin y los entrenadores pueden crear ejercicios; cada ejercicio guarda `creadoPor`.
- Nombre único sin distinguir mayúsculas.
- El entrenador edita solo los ejercicios que creó; el admin edita, unifica y desactiva cualquiera.
- Un ejercicio cuenta como usado si aparece en planes, plantillas, resultados o `RegistroRM`. Un ejercicio usado no se borra: se desactiva.

### Planes

- Estructura: `Plantilla > Semana > Día > EjercicioDelDía > Serie`.
- Tipo de carga por serie: `PORCENTAJE_RM`, `KILOS_FIJOS` o `SIN_CARGA` (solo repeticiones o tiempo).
- Al asignar una plantilla se crea una **copia independiente** (`PlanAsignado`). Editar la plantilla no cambia los planes ya asignados. Excepción: unificar ejercicios (punto 19 de la sección 8).
- El plan asignado tiene fecha de inicio; las fechas de cada día se calculan desde ahí.
- El jugador puede mover días sueltos y el cambio queda visible para el entrenador.

### Kilos y RM

- El jugador carga sus RM, con historial (`RegistroRM`: jugador, ejercicio, kg, fecha).
- Los kilos se calculan en el momento con el RM vigente y se redondean a 0,5 kg.
- Si el RM cambia, los kilos futuros se recalculan; los resultados ya registrados no cambian. Excepción: unificar ejercicios (punto 19 de la sección 8).
- Si falta el RM para una serie en %, se muestra el % con el aviso "cargá tu RM para ver los kilos".
- Solo kilogramos.

### Resultados, progreso y comentarios

- `ResultadoSerie`: peso, repeticiones y `duracionSegundos` (opcional) reales.
- Progreso:
  - historial de RM;
  - volumen (peso × repeticiones por semana);
  - cumplimiento (% de series hechas sobre planificadas);
  - peso máximo por ejercicio.
- Comentario por día del plan: lo escribe el jugador y lo lee el entrenador, sin respuestas.

### Auditoría

- Registro de acciones sensibles: quién, qué, sobre quién y cuándo.
- Incluye: logins fallidos, resets de contraseña, bloqueos, desactivaciones, reactivaciones, borrados, cambios de RM y unificaciones de ejercicios.

## 6. Fuera de la v1

Pagos, libras, notificaciones, videos y fotos (incluidos los links a videos externos, punto 46), apps publicadas en Play Store o App Store (punto 44).

## 7. Orden de trabajo

Se movió a `CURRENT_STATE.md` (hoja de ruta, pasos 1 a 8, con su estado). Los números de paso no cambian.

## 8. Decisiones complementarias

Resuelven los huecos detectados al redactar las secciones 1 a 6. La numeración es estable para poder referenciarlas.

### Transición y entorno

1. **Seguridad durante la transición.** Hay una sola `SecurityFilterChain`. En el paso 3, `/api/**` usa HTTP Basic con roles (temporal) y la misma cadena conserva el `formLogin` solo mientras existan los controllers web de referencia. Al eliminar Thymeleaf, la cadena queda sin estado y solo con `/api/**`. En el paso 4, HTTP Basic se reemplaza por JWT.
2. **Datos existentes.** No se migran datos de SQLite: la base PostgreSQL arranca vacía con Flyway.
3. **Tests.** Tests de integración con Testcontainers (PostgreSQL); tests unitarios con Mockito, sin base.
4. ~~**Cliente de consola.** Es un módulo Maven en el mismo repo (proyecto multi-módulo: `api` y `consola`).~~ Reemplazada por el punto 67.
5. **Fechas y zona horaria.** Instantes en UTC; fechas del plan como `LocalDate`; la tarea diaria usa una zona configurable (`app.zona-horaria`).

### Usuarios y seguridad

6. **Primer ADMIN.** Al arrancar, si no existe ninguno, se crea desde variables de entorno (`ADMIN_EMAIL`, `ADMIN_PASSWORD`) con `debeCambiarPassword=true`. Nunca credenciales en el código.
7. **Login y registro.** Login con email (único) y contraseña. Registro: nombre, apellido, email, contraseña (mínimo 10 caracteres) y código de invitación.
8. **Refresh token.** Dura 7 días, con rotación. Si se reutiliza uno ya usado, se revocan todos los del usuario. El logout revoca el refresh token.
9. **Bloqueo vs. desactivación.** Bloqueado es distinto de desactivado (baja). Hay dos tipos de bloqueo:
   - **Manual** (sanción del admin): solo lo levanta el ADMIN.
   - **Automático**: 15 minutos tras 5 logins fallidos seguidos; se levanta solo al vencer.
10. **Desactivar jugadores.** Desactiva a un jugador su entrenador o el admin; reactivan ambos.
11. **Baja de entrenador.** Un entrenador con jugadores activos no se puede desactivar: antes el admin reasigna sus jugadores (con historial). Sus códigos pendientes se revocan; sus ejercicios quedan en el catálogo; sus plantillas quedan inactivas y el admin puede pasarlas a otro entrenador. Es la única excepción a que el ADMIN ve las plantillas solo en lectura (punto 26).
12. **Cambio de entrenador.** Un jugador puede cambiar de entrenador solo por reasignación del admin. Se conserva el historial y el entrenador anterior deja de verlo.
13. **Propiedad y ADMIN.** El ADMIN lee todo sin verificación de propiedad, pero solo escribe en sus funciones (no edita planes, RM ni resultados, salvo la referencia al ejercicio al unificar (punto 19)).
14. **Jugador desactivado.** El entrenador ve en modo lectura los datos de un jugador desactivado hasta su borrado.
15. **`debeCambiarPassword`.** Con `debeCambiarPassword=true` el usuario solo puede cambiar la contraseña y hacer logout; el resto da `403`.
16. **Códigos de invitación.** De un solo uso, vencen a los 7 días, el entrenador puede revocarlos.
17. **Borrado de cuentas y auditoría.** Al borrar una cuenta se borran sus tokens y códigos. La auditoría se conserva anonimizada (sin nombre ni email). La auditoría se guarda 2 años y solo la lee el ADMIN.

### Ejercicios

18. **Nombre y visibilidad.** Nombre único global; todos los entrenadores ven el catálogo activo completo.
19. **Unificar.** Solo ADMIN: RM, resultados y series del duplicado pasan al ejercicio que queda; el duplicado se desactiva. Es una excepción explícita a "los resultados ya registrados no cambian" y a "copias independientes" (sección 5): solo cambia la referencia al ejercicio en RM, resultados y series (de plantillas y planes asignados); peso, repeticiones y fechas no se tocan. La operación queda en la auditoría.
20. **Borrar.** Un ejercicio sin uso lo puede borrar su creador o el ADMIN.
21. **Ejercicio desactivado.** No se puede agregar a planes nuevos; los planes y resultados existentes lo siguen mostrando.

### Planes

22. **Fechas de los días.** Cada `Día` tiene un número dentro de la semana (1 a 7). `fecha = fechaInicio + (semana - 1) * 7 + (día - 1)`.
23. **Mover días.** El jugador solo mueve días sin resultados y nunca a una fecha pasada. Se guardan `fechaOriginal` y `fechaActual`.
24. **Jugador vs. entrenador.** El jugador solo cambia fechas; el entrenador edita contenido. Si el entrenador también cambia una fecha, vale la del entrenador.
25. **Planes simultáneos.** Un solo plan activo por jugador. Una plantilla se puede asignar a varios jugadores de una vez (una copia para cada uno).
26. **Plantillas.** Son privadas de su entrenador, que las edita y borra. Borrar una plantilla no afecta planes asignados. El ADMIN las ve en lectura, con una excepción: puede pasar a otro entrenador las plantillas de un entrenador dado de baja (punto 11).

### Kilos, RM y resultados

27. **Ejercicio base del %.** Cada serie en % indica el ejercicio base del que toma el RM; por defecto, el mismo ejercicio.
28. **RM vigente.** Es el de fecha más reciente (desempate por id). Se puede cargar con fecha pasada, no futura.
29. **RM según la fecha.** Días pasados sin resultados usan el RM vigente en la fecha de ese día; días futuros, el RM actual.
30. **Redondeo.** Al múltiplo de 0,5 kg más cercano; los .25 y .75 suben (comportamiento actual de `Math.round`).
31. **Series por tiempo.** `ResultadoSerie` suma `duracionSegundos` (opcional) para series por tiempo.
32. **Edición de resultados.** El jugador puede editar o borrar sus resultados hasta 7 días después; no puede cargar resultados de días futuros. El entrenador no edita resultados.

### Progreso y comentarios

33. **Serie hecha.** Una serie está hecha si tiene un `ResultadoSerie` registrado.
34. **Volumen.** Por semana ISO (lunes a domingo). Las series `SIN_CARGA` no suman volumen, pero sí cumplimiento.
35. **Peso máximo.** Sale de `ResultadoSerie`, no de `RegistroRM`.
36. **Comentarios.** Un comentario por día de plan; el jugador lo puede editar y se guarda la fecha de edición.
37. **Auditoría de RM.** Registra altas, ediciones y borrados.

### Paso 3: API REST

Tomadas al planificar el paso 3. Rigen hasta que el paso 4 las reemplace donde se indica.

38. **Autenticación durante el paso 3: HTTP Basic.** Una sola `SecurityFilterChain`, con HTTP Basic sobre el `UsuarioDetailsService` actual y los mismos roles (detalla el punto 1). No se adelanta JWT:
    - JWT implica refresh tokens en la base, rotación, revocación y logout (punto 8); mezclarlo con el traslado de la lógica junta dos cambios grandes.
    - Lo que deja el paso 3 (roles por ruta y propiedad en los services) no depende del mecanismo; en el paso 4 solo cambia el filtro.
    - Swagger UI y los tests (`httpBasic(...)` de `spring-security-test`) funcionan con Basic sin trabajo extra.
    - Costo aceptado: las credenciales viajan en cada request. Nada se publica hasta el paso 4.
    - Transición: hasta T13 la cadena conserva `formLogin` para los controllers web de referencia. Basic no guarda contexto en sesión, así que `/api/**` ya funciona sin estado. CSRF se ignora en `/api/**`. En T13 se quitan `formLogin` y CSRF y la cadena pasa a `STATELESS`.
39. **Mapeo entidad-DTO: mappers manuales.** Uno por agregado (`UsuarioMapper`, `EjercicioMapper`, `DiaMapper`, …) en `service.mapper`, con métodos estáticos y usados solo por los services. No MapStruct:
    - Varios DTOs incluyen valores calculados (kilos con el RM vigente, serie completada) que necesitan otros services; en MapStruct eso requiere `@Context` o expresiones en texto.
    - No suma un procesador de anotaciones al build; un mapper manual se prueba con un unitario directo.
    - El modelo de planes se reemplaza más adelante (`Plantilla > Semana > Día > …`), así que estos mappers tienen vida corta.
40. **Errores con `ProblemDetail` (RFC 9457)** desde un `@RestControllerAdvice`. Los services dejan de ignorar datos inválidos y lanzan excepciones de dominio. Es un cambio deliberado: hoy esos casos terminan en un redirect silencioso, y en una API un error silencioso no se distingue de un éxito.

    | Excepción | HTTP |
    |---|---|
    | Bean Validation o `DatosInvalidosException` | 400 |
    | Sin credenciales o credenciales inválidas | 401 |
    | Rol incorrecto o `AccesoDenegadoException` (propiedad) | 403 |
    | `RecursoNoEncontradoException` | 404 |
    | `ConflictoException` (email duplicado, serie ya registrada) | 409 |

41. **Propiedad sin sesión.** Desaparece el "jugador seleccionado" en sesión. Los recursos del jugador cuelgan de `/api/jugadores/{jugadorId}/…` y `AccesoJugadorService` decide:

    | Operación | Quién puede |
    |---|---|
    | Lectura (plan, resultados, RM, progreso) | El propio jugador o su entrenador |
    | Escritura del plan (días, ejercicios, configuración, semanas) | Su entrenador |
    | Escritura de resultados y RM | El propio jugador |

    Un id ajeno en la URL da 403 (sección 3). En el paso 4 se suma la excepción del ADMIN (punto 13). El usuario autenticado se expone como `UsuarioAutenticado(id, rol)`, tomado del principal; los controllers no cargan entidades.
42. **No se mergea `desarrollo` a `main` hasta cerrar el paso 4.** El push a `main` despliega (`.github/workflows/deploy.yml`) y el registro libre como ENTRENADOR sigue abierto (ver bloqueantes en `CURRENT_STATE.md`).
43. **Cada tarea es un commit** que compila y pasa `./mvnw test`.

### Alcance y clientes

Confirmadas en la revisión del 2026-11-25.

44. **La web es la interfaz de los usuarios y se diseña para celular.** Jugadores y entrenadores la usan desde el navegador del celular en el gimnasio. No hay app en Play Store ni App Store en la v1. ~~El cliente de consola (paso 7) se mantiene y va antes que la web.~~ Reemplazada por el punto 67.
45. **Altura de salto.** `ResultadoSerie` conserva `alturaSaltoCm` como campo opcional en la v1, además de peso, repeticiones y duración (punto 31).
46. **Fotos y links a videos de ejercicios.** Las columnas `foto` y `video` de `ejercicio` no se exponen en la API de la v1 (sección 6).
47. **Escala de la v1: varios entrenadores.** La v1 es una plataforma multi-entrenador; ADMIN, invitaciones, reasignación y auditoría (secciones 3 a 5) entran tal como están.
48. **Datos y continuidad.** Lo desplegado hoy en `main` (Thymeleaf + SQLite) es solo de prueba y nadie depende de ello. Confirma el punto 2 (no se migran datos) y que la app quede sin interfaz entre T13 y el paso 8.
49. **Orden del paso 3.** Se mantiene: primero la API sobre el modelo actual y después el modelo nuevo (paso 5), aunque parte de los endpoints se rehaga.
50. **Nombre de ejercicio único desde el paso 3.** `POST /api/ejercicios` rechaza con 409 un nombre que ya existe, sin distinguir mayúsculas y después de quitar espacios. Adelanta la regla de la sección 5 y el punto 18. La web y `DatosIniciales` no la aplican y la tabla no tiene `UNIQUE`. Aprobada en T5 (2026-11-26).
51. **Kilos en la lectura del plan.** `kilos` de una serie es `null` si el ejercicio no es de tipo `P`, si la serie es por tiempo, si el bloque no tiene porcentaje (0 %) o si falta el RM; `dia.html` mostraba 0 kg en esos casos. El RM vigente se busca por id de ejercicio, no por nombre. Aprobada en T6 (2026-11-26).
52. **Respuestas de la edición del plan.** `PATCH` del día y `POST …/mover` devuelven 200 con el `DiaDetalleResponse` actualizado; `POST …/ejercicios` devuelve 201 con el mismo response; `DELETE …/ejercicios/{ejercicioDelDiaId}` devuelve 204 sin cuerpo. `mover` recibe `{"direccion": "ARRIBA" | "ABAJO"}`. `POST /api/jugadores/{id}/semanas` devuelve 201 con `SemanaResponse` (`numero`, `fechaInicio`, `fechaFin`, `activa`). Aprobada en T7 (2026-11-26).
53. **Configuración de ejercicio en la API.** Cada modo usa sus campos de serie: `REPETICIONES` `{repeticiones}`, `COMBINADAS` `{repeticiones, repeticionesParte2}`, `SEGUNDOS` `{segundos}`; un campo de otro modo da 400. En un bloque con datos, una serie en 0 o sin valor da 400 (la web la omitía). `porcentaje` va en % de 0 a 115 (`null` = 0) y se guarda como fracción. Los bloques guardados se numeran seguido (1, 2, …), sin huecos por los omitidos. Aprobada en T8 (2026-11-26).
54. **Resultados y RM en la API.** `POST /api/jugadores/{id}/dias/{dia}/resultados` lleva todo en el cuerpo: `{ejercicioDelDiaId, bloque, serie, peso, repeticiones, repeticionesParte2?, segundos?, alturaSaltoCm?}` (`segundos` como en el modelo; peso y repeticiones obligatorios, todo ≥ 0). Un bloque que no está configurado en ese ejercicio del día, o una serie que no existe en el bloque, da 400 (la web lo aceptaba). El 201 devuelve el resultado creado con `rmActualizado`. `GET /api/jugadores/{id}/rm` devuelve una entrada por ejercicio, ordenadas por nombre, con `vigente` y `historial` (del más reciente al más viejo). `POST /api/jugadores/{id}/rm` recibe `{ejercicioId, peso, fecha?}` (`fecha` null = hoy) y devuelve 201 con el registro. Aprobada en T9 (2026-11-26).
55. **Respuestas del progreso.** `GET …/dias/{dia}/resumen` devuelve `{dia, nombre, fecha, seriesTotales, seriesCompletadas, seriesPendientes, porcentajeCompletado, ejerciciosRealizados, volumenTotal, pesoMaximo}` con el criterio mixto actual. `GET …/estadisticas` devuelve solo los totales (`cantidadSeries`, `cantidadEjercicios`, `volumenTotal`, `pesoMaximo`), sin la lista de resultados, que sale de `GET …/resultados`. `GET …/ejercicios/{ejercicioId}/historial` devuelve el ejercicio, sus totales y sus resultados, sin los RM, que salen de `GET …/rm`. Cada resultado del historial lleva `ejercicioDelDiaId`, que es `null` si el ejercicio se quitó del día (T10). Aprobada en T11 (2026-11-26).

### Paso 4: seguridad

56. **Alcance del paso 4.** Del rol ADMIN entra solo lo de seguridad: lectura de todo (punto 13), alta de entrenadores, reset de contraseñas y bloqueos (punto 9). Pasan al paso 5: desactivar y reactivar jugadores (10, 14), baja de entrenador y reasignación (11, 12), el borrado programado de cuentas y la anonimización y retención de la auditoría (17), unificar ejercicios (19) y la edición y el borrado de RM con su auditoría (37). Aprobada al planificar el paso 4 (2026-11-26).
57. **JWT con `spring-boot-starter-oauth2-resource-server`.** El access token se firma y se valida con Nimbus (HS256), con el secreto en la variable de entorno `JWT_SECRET`. Spring valida el `Bearer`; no hay filtro propio ni jjwt. Aprobada al planificar el paso 4 (2026-11-26).
58. **Auditoría del paso 4.** Registra los eventos de funciones que ya existen: logins fallidos, bloqueos y desbloqueos, resets de contraseña y altas de RM. Los demás eventos de la sección 5 (desactivaciones, reactivaciones, borrados, ediciones y borrados de RM, unificaciones) se agregan con la función que los produce. Aprobada al planificar el paso 4 (2026-11-26).
59. **El registro público no crea ADMIN.** `POST /api/registro` rechaza el rol `ADMIN` con 400 ("Selecciona un rol válido."), igual que un rol desconocido. El único ADMIN inicial se crea al arrancar desde `ADMIN_EMAIL` y `ADMIN_PASSWORD` (punto 6). Rige hasta que T17 saque el rol del request. Aprobada en T14 (2026-11-26).
60. **Respuesta del login y principal desde el token.** `POST /api/auth/login` devuelve `{accessToken, tipo: "Bearer", expiraEn}` con `expiraEn` en segundos (900). Todo fallo da el mismo 401. El token lleva `sub` = id y `rol`, y el principal se arma desde el token sin ir a la base: un usuario desactivado conserva el acceso hasta que vence su access token (15 min como máximo). Aprobada en T15 (2026-11-26).
61. **Logout y reutilización del refresh token.** `POST /api/auth/logout` es público, recibe solo `{refreshToken}` y responde siempre 204, aunque el token no exista o ya no sirva. En `POST /api/auth/refresh`, cualquier token revocado (por rotación o por logout) cuenta como reutilización: se revocan todos los del usuario y da 401. El refresh devuelve el mismo formato que el login. Aprobada en T16 (2026-11-26).
62. **Códigos de invitación y registro.** El código tiene 10 caracteres de un alfabeto sin ambiguos (sin 0/O, 1/I/L), se guarda en claro y es único. Rutas: `POST` y `GET /api/codigos-invitacion`, y `POST /api/codigos-invitacion/{id}/revocar` (200; ajeno o inexistente 404, usado 409; revocado o vencido queda igual). Un código inexistente, vencido, usado o revocado da 400 en el registro con un solo mensaje. La contraseña mínima de 10 rige también en `POST /api/jugadores`. Reemplaza a la decisión 59. Aprobada en T17 (2026-11-26).
63. **Alta de entrenadores y lectura del ADMIN.** `POST /api/entrenadores` (solo ADMIN) recibe `{nombre, apellido, email, password}`; la contraseña temporal la elige el ADMIN (≥ 10) y el entrenador queda con `debeCambiarPassword=true`. Responde 201 con `UsuarioResponse`; 400, 409 y 403 de otro rol. El ADMIN lee por los endpoints por id existentes, sin listados nuevos. Aprobada en T18 (2026-11-26).
64. **Contraseñas.** `debeCambiarPassword` se hace cumplir con un claim en el access token (sin ir a la base, como la decisión 60): con ese claim, todo `/api/**` da 403 salvo `POST /api/yo/password` y el logout; el login y el refresh siguen funcionando. `POST /api/yo/password` recibe `{passwordActual, passwordNueva}` (≥ 10), revoca todos los refresh tokens del usuario y devuelve 200 con un par nuevo sin el claim; la actual incorrecta o la nueva corta dan 400. `POST /api/usuarios/{id}/reset-password` (solo ADMIN) recibe `{password}` con la temporal que elige el ADMIN (≥ 10), responde 204, deja `debeCambiarPassword=true` y revoca todos sus refresh tokens; 400, 404 y 403 de otro rol. Aprobada en T19 (2026-11-27).
65. **Bloqueos.** Cuenta como fallo solo una contraseña incorrecta de un usuario existente: no cuentan un email inexistente ni un intento mientras está bloqueado. Al 5.º fallo seguido queda bloqueado 15 minutos y el contador vuelve a 0; un login correcto lo reinicia. `POST /api/usuarios/{id}/bloquear` y `/desbloquear` (solo ADMIN) responden 204 y son idempotentes; 404 si el usuario no existe y 403 a otro rol. Bloquear revoca todos sus refresh tokens y da 400 si el ADMIN se bloquea a sí mismo. Desbloquear levanta el bloqueo manual y el automático vigente y reinicia el contador. Un bloqueado recibe el mismo 401 en el login y 401 en el refresh; su access token vigente sigue hasta vencer (decisión 60). V6: `intentos_fallidos`, `bloqueado_hasta` y `bloqueo_manual`. Aprobada en T20 (2026-11-27).
66. **Auditoría.** Tabla `evento_auditoria` (V7): actor (null = el sistema, como en el login fallido y el bloqueo automático) y afectado como FK a `usuario`, tipo como texto con `CHECK` y enum `TipoEventoAuditoria`, fecha UTC y un detalle opcional sin emails ni nombres (en `ALTA_RM`, el ejercicio y el peso). El evento se guarda en la transacción de la acción: una acción rechazada no deja registro; el login fallido no se pierde porque `BloqueoService.registrarFallo` hace commit antes del 401. Un login fallido con un email inexistente no se audita. `GET /api/auditoria` (solo ADMIN, 403 al resto) devuelve la lista completa, del más nuevo al más viejo, sin paginación. Aprobada en T21 (2026-11-27).

### Clientes

67. **Sin cliente de consola.** Se descarta el paso 7: la web (paso 8) es el único cliente de la v1 y va después del paso 5. Un cliente de consola sería trabajo que se tira apenas exista la web, y para probar la API alcanzan Swagger, `curl` y los tests. Reemplaza al punto 4 y a la última oración del punto 44. El backend sigue siendo un solo módulo Maven; dónde vive la web en el repo se decide junto con su framework. Aprobada el 2026-11-27.

### Paso 5: endpoints por recurso

68. **RM automático por resultado.** Un resultado sube el RM solo si es de 1 repetición y su peso supera el RM vigente; la serie que lo sube queda registrada como un alta de RM en la auditoría. Las series de más repeticiones no tocan el RM. Reemplaza el comportamiento heredado de la web (cualquier serie). Se aplica en T30. Aprobada al planificar el paso 5 (2026-11-27).
69. **Reemplazo del modelo viejo de días.** El modelo de la sección 5 (`Plantilla`, `PlanAsignado` y sus semanas, días, ejercicios y series) se crea en tablas nuevas y convive con el viejo (`Entrenamiento`, `EjercicioEntrenamiento`, `BloqueCarga`, `SemanaEntrenamiento`) hasta T33, que borra las tablas, entidades y endpoints viejos sin migrar datos (decisiones 48 y 49). Aprobada al planificar el paso 5 (2026-11-27).
70. **Plantillas en la API.** `POST /api/plantillas` (solo ENTRENADOR) recibe la plantilla completa y devuelve 201 con ella; `GET /api/plantillas` devuelve las del entrenador o, al ADMIN, todas, de la más nueva a la más vieja, sin sus partes; `GET /api/plantillas/{id}` la lee completa su entrenador o el ADMIN. Otro entrenador y un jugador reciben 403. Las semanas se numeran por su posición; los días llevan su número de 1 a 7 sin repetir en la semana; ejercicios y series toman el orden de la lista; no hay límite de series ni de ejercicios. Cada serie lleva repeticiones (con `repeticionesParte2` opcional, para combinadas) o segundos, uno solo, y solo los campos de su tipo de carga: `PORCENTAJE_RM` {porcentaje, más de 0 a 115, y ejercicio base opcional, por defecto el mismo ejercicio (27)}, `KILOS_FIJOS` {kilos}, `SIN_CARGA` ninguno; un campo de otro tipo da 400. Un ejercicio o ejercicio base inexistente en el cuerpo da 404, como en `POST …/rm`. El porcentaje se guarda en % (75 = 75 %), no como fracción como en el modelo viejo. Aprobada en T25 (2026-11-27).
71. **Edición de plantillas en la API.** Cuelga de `/api/plantillas/{id}` y la hace solo su entrenador; otro entrenador, el ADMIN y un jugador reciben 403. `DELETE` borra la plantilla con todas sus partes (204) y `PATCH` la renombra. Semanas, días, ejercicios y series se agregan (`POST`, 201, al final; un día, con su número de 1 a 7 libre en la semana), se quitan (`DELETE`) y se mueven dentro de su mismo padre (`POST …/mover`: `{posicion}` de 1 a la cantidad de partes; un día, `{numero}` libre). Además, `PATCH` renombra un día o cambia la observación de un ejercicio (vacío o null los borra) y `PUT` reemplaza una serie con las reglas de la decisión 70, conservando su orden. Cada parte se direcciona por su id (`/semanas/{id}`, `/dias/{id}`, `/ejercicios/{id}`, `/series/{id}`); una parte inexistente o de otra plantilla da 404. Las respuestas devuelven la plantilla completa. Al quitar o mover, semanas, ejercicios y series se renumeran 1, 2, … sin huecos; los días conservan su número (22). V10 vuelve `DEFERRABLE INITIALLY DEFERRED` los `UNIQUE` de número de semana y de orden de ejercicio y serie para poder renumerar; el del día queda inmediato. Aprobada en T26 (2026-11-27).
72. **Asignación de plantillas.** `POST /api/plantillas/{id}/asignaciones` lo hace solo el entrenador dueño de la plantilla, y solo a sus jugadores (41); otro entrenador, el ADMIN y un jugador reciben 403, un jugador ajeno 403, y una plantilla o un jugador inexistente 404. Recibe `{jugadorIds, fechaInicio}` y devuelve 201 con un resumen por plan (`id`, `jugadorId`, `plantillaId`, `nombre`, `fechaInicio`, `semanas`) en el orden del pedido. Una lista vacía, un jugador repetido o la falta de fecha dan 400; `fechaInicio` puede ser pasada. Es todo o nada: si un jugador falla, no se asigna a ninguno. Plan activo (25): asignar desactiva el plan activo anterior del jugador, que se conserva; un índice único parcial asegura uno solo por jugador. Cada día guarda ya `fechaOriginal` y `fechaActual` (23), iguales al copiar (22). La plantilla de origen queda solo como referencia (`plantilla_id`), que pasa a NULL si se borra la plantilla (26). Aprobada en T27 (2026-11-27).
73. **Lectura y edición del plan asignado.** Cuelga de `/api/jugadores/{jugadorId}`: `GET /plan` (el activo; 404 si no tiene), `GET /planes` (todos, del más nuevo al más viejo, sin sus partes y con `activo`) y `GET /planes/{planId}` (completo, también inactivo); leen el jugador, su entrenador y el ADMIN (41, 13). Cada día lleva `fechaOriginal` y `fechaActual`; cada serie, `kilos`: en `PORCENTAJE_RM`, el % del RM del ejercicio base según la fecha actual del día (29), redondeado (30), o null sin RM; en `KILOS_FIJOS`, los kilos; en `SIN_CARGA`, null. Edita solo su entrenador, bajo `/planes/{planId}`, con las operaciones y respuestas de la decisión 71 salvo borrar el plan y mover un día: el número de un día solo se elige al agregarlo, y cambiar su fecha es T29. Un día o una semana nuevos toman la fecha de la fórmula (22). Al quitar o mover una semana, los días de las renumeradas recalculan `fechaOriginal` y `fechaActual` se corre los mismos días. Un plan inactivo se lee pero no se edita (409). Una parte de otro plan, o un plan de otro jugador, da 404. Aprobada en T28 (2026-11-27).
74. **Mover días del plan asignado.** `POST /api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/mover` recibe `{fecha}` y devuelve 200 con el plan completo. Cambia solo `fechaActual`: `fechaOriginal` y el número del día no cambian, y el número solo se elige al agregar el día (73). Mueven el propio jugador y su entrenador (41); el ADMIN, otro jugador y un entrenador ajeno reciben 403. Cualquier fecha vale: dos días pueden quedar en la misma, un día puede salir de su semana y volver a su `fechaOriginal`. El jugador no mueve a una fecha pasada ni desde un día pasado, ni un día con resultados (400; los resultados llegan en T30). El entrenador mueve a cualquier fecha, también pasada. Vale la del entrenador (24): un día que movió el entrenador queda marcado (V12, `movido_por_entrenador`) y el jugador recibe 409 si lo intenta mover. Al renumerar una semana, la `fechaActual` de un día movido se corre igual que la de los demás (73). Un plan inactivo da 409. Aprobada en T29 (2026-11-27).
75. **Resultados sobre el plan asignado.** Tabla nueva `resultado_serie_plan` (V13), no `resultado_serie` (69): `serie_id` con `UNIQUE` (una serie se registra una sola vez; la segunda da 409) y `ON DELETE SET NULL`, para que el resultado de una serie que quita el entrenador quede como historial; por eso guarda también el jugador y el ejercicio. Lleva peso, repeticiones, `repeticionesParte2`, `duracionSegundos` (31) y `alturaSaltoCm` (45), `fecha` = la `fechaActual` del día y `registradoEn` = el instante de la carga. Rutas bajo `/api/jugadores/{jugadorId}/planes/{planId}/series/{serieId}/resultado`: `POST` (201) y `PUT` (200) reciben `{peso, repeticiones, repeticionesParte2?, duracionSegundos?, alturaSaltoCm?}` (peso y repeticiones obligatorios, todo ≥ 0, como la 54) y devuelven el resultado con `rmActualizado`; `DELETE` da 204. Escribe solo el propio jugador (41); su entrenador, el ADMIN y otro jugador reciben 403. Un día es futuro si su `fechaActual` es posterior a hoy (`Clock`): 400. Los 7 días de edición y borrado (32) corren desde la carga; después, 400. Un plan inactivo da 409 en las tres. El RM (68) sube solo si el resultado es de exactamente 1 repetición, sin `repeticionesParte2`, con peso mayor que 0 y que el RM vigente del ejercicio de la serie (no del ejercicio base); el RM nuevo lleva fecha de hoy y queda como `ALTA_RM` (origen "resultado"). La edición aplica la misma regla y nunca baja el RM; borrar un resultado no toca el RM (su edición y borrado son T34). La lectura del plan (73) marca cada serie con `hecha` (33) y su `resultado` (null si no tiene). Un día con resultados ya no lo mueve el jugador (74). Aprobada en T30 (2026-11-27).
76. **Progreso sobre el plan asignado.** `GET /api/jugadores/{jugadorId}/planes/{planId}/progreso` (también de un plan inactivo) devuelve el cumplimiento del plan (`seriesPlanificadas`, `seriesHechas`, `porcentaje`) y, por semana ISO de la más vieja a la más nueva (`inicio` el lunes, `fin` el domingo), el mismo cumplimiento y el `volumen`. El cumplimiento cuenta las series de los días con `fechaActual` hasta hoy (`Clock`), con las `SIN_CARGA` (33, 34); cada día cuenta en la semana de su `fechaActual`; `porcentaje` es null si no hay ninguna. El volumen es peso × repeticiones de los resultados del plan en la semana ISO de su `fecha` (la `fechaActual` del día, decisión 75), sin las series `SIN_CARGA` (34). `GET /api/jugadores/{jugadorId}/progreso/ejercicios/{ejercicioId}` devuelve todos los resultados del jugador en el ejercicio, de cualquier plan y también los que quedaron sin serie (`serieId` y `planId` null), del más nuevo al más viejo, con `cantidadSeries` y `pesoMaximo` (el mayor peso registrado, null sin resultados; decisión 35). Los resultados sin serie no cuentan en el progreso del plan. Leen el jugador, su entrenador y el ADMIN (41, 13). Los endpoints de progreso del modelo viejo (decisión 55) quedan hasta T33. Aprobada en T31 (2026-11-27).
77. **Comentarios por día del plan asignado.** Tabla `comentario_dia` (V14) con `UNIQUE` del día y `ON DELETE CASCADE`: si el entrenador quita el día o su semana, el comentario se borra con él. Texto de 1 a 1000 caracteres, no en blanco; `creadoEn` y `editadoEn` (null hasta la primera edición, decisión 36). Rutas bajo `/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/comentario`: `POST` (201; un día ya comentado da 409) y `PUT` (200) reciben `{texto}` y devuelven `{id, diaId, texto, creadoEn, editadoEn}`; `DELETE` da 204. Escribe solo el propio jugador (41); su entrenador, el ADMIN y otro jugador reciben 403. No se comenta un día futuro (`fechaActual` posterior a hoy según el `Clock`, 400); editar y borrar no tienen plazo. Un plan inactivo da 409 en las tres. La lectura va con el plan (73): cada día lleva `comentario` (null sin él), que leen el jugador, su entrenador y el ADMIN. Sin respuestas (sección 5). Aprobada en T32 (2026-11-27).
78. **Retiro del modelo viejo.** T33 borra las entidades, tablas (V15), endpoints y tests del modelo viejo de días (69), sin migrar datos (48). Un jugador nuevo nace sin plan hasta que su entrenador le asigne uno (T27). Quedan `RegistroRM` y sus endpoints, el catálogo de ejercicios y `CalculadoraEntrenamiento.redondearPeso`. El alta de RM por resultado y el acceso del ADMIN se prueban sobre el plan asignado. Aprobada en T33 (2026-11-27).
79. **Edición y borrado de RM.** `PUT /api/jugadores/{jugadorId}/rm/{rmId}` recibe `{peso, fecha}` (los dos obligatorios; el ejercicio no cambia) y devuelve 200 con el `RegistroRMResponse`; `DELETE` da 204. Valen las reglas del alta (54): peso mayor que 0 y fecha no futura, si no 400. Escribe solo el propio jugador (41); su entrenador, el ADMIN y otro jugador reciben 403 (13). Un RM inexistente o de otro jugador da 404. No hay plazo: a diferencia de los resultados (32), el RM se corrige o se borra en cualquier momento. Un RM que subió por un resultado (68) se edita y se borra igual que uno cargado a mano, y el resultado no cambia. El RM vigente (28) y los kilos del plan (29, 73) salen de los RM que quedan. Cada edición queda en la auditoría como `EDICION_RM` (ejercicio, peso y fecha de antes y de después) y cada borrado como `BORRADO_RM` (ejercicio, peso y fecha), sin emails ni nombres (66); V16 los suma al `CHECK`. Aprobada en T34 (2026-11-27).
80. **Ciclo de vida de los ejercicios.** V17 suma a `ejercicio` `creado_por_id` (FK a `usuario`, `ON DELETE SET NULL`; null en los existentes y en los de `DatosIniciales`) y `activo` (true por defecto). Crean ejercicios el ENTRENADOR y el ADMIN (sección 5); un jugador recibe 403. `PUT /api/ejercicios/{id}` recibe `{nombre, tipo}` (los dos obligatorios, 400; nombre único sin distinguir mayúsculas y sin contar el propio, 409) y devuelve 200 con el ejercicio; lo editan su creador o el ADMIN, también usado o desactivado. `DELETE` (204) lo hacen su creador o el ADMIN si no está usado (20); usado da 409. Está usado si aparece en una plantilla o un plan asignado (como ejercicio o como ejercicio base de una serie), en un resultado del plan o en un `RegistroRM`. `POST …/desactivar` y `…/reactivar` (200 con el ejercicio, idempotentes) los hace solo el ADMIN. Otro entrenador y un jugador reciben 403; un ejercicio inexistente, 404. `EjercicioResponse` suma `activo` y `creadoPorId`. `GET /api/ejercicios` lista solo los activos (18), salvo con `?incluirInactivos=true`; `GET /api/ejercicios/{id}` lee también uno desactivado. Un ejercicio desactivado no se agrega a plantillas ni a planes (21): da 409 si su id llega como ejercicio o ejercicio base al crear una plantilla, agregar un ejercicio o una serie o reemplazar una serie, en plantillas y en planes asignados, y al asignar una plantilla que lo contiene. Lo que ya existe no cambia y lo sigue mostrando, y su RM se sigue cargando. El borrado, la desactivación y la reactivación quedan en la auditoría (`BORRADO_EJERCICIO`, `DESACTIVACION_EJERCICIO`, `REACTIVACION_EJERCICIO`; detalle con el id y el nombre del ejercicio; el afectado es el propio actor); V17 los suma al `CHECK`. La edición no se audita. Aprobada en T35 (2026-11-27).
81. **Unificar ejercicios.** `POST /api/ejercicios/{id}/unificar` recibe `{ejercicioId}` del ejercicio que queda (`{id}` es el duplicado) y devuelve 200 con el ejercicio que queda y cuántas filas cambiaron en ejercicios y series de plantillas, ejercicios y series de planes asignados, resultados del plan y `RegistroRM`. Solo el ADMIN (19); otro rol recibe 403. Falta `ejercicioId` o es el mismo ejercicio: 400; uno inexistente: 404; el que queda desactivado: 409. El duplicado puede estar ya desactivado. Las seis referencias de "usado" (80) pasan al que queda con `UPDATE` en una sola transacción; peso, repeticiones y fechas no cambian. Los RM de los dos ejercicios se juntan en un solo historial y el vigente sigue la decisión 28. El duplicado queda desactivado, no se borra y conserva su nombre; el que queda conserva nombre, tipo y creador. Queda en la auditoría como `UNIFICACION_EJERCICIO` (afectado: el propio actor; detalle con ids y nombres de los dos ejercicios, sin emails ni nombres de personas (66)); V18 lo suma al `CHECK`. Aprobada en T36 (2026-11-27).
82. **Desactivar y reactivar jugadores.** `POST /api/jugadores/{id}/desactivar` y `…/reactivar` devuelven 200 con el jugador y son idempotentes (repetir no cambia nada ni deja evento). Los hacen su entrenador o el ADMIN (10); otro entrenador, un jugador u otro rol reciben 403; un id inexistente o que no es de un jugador, 404. V19 suma `usuario.fecha_desactivacion` (null en los activos; la reactivación la vuelve a null) y los tipos `DESACTIVACION_JUGADOR` y `REACTIVACION_JUGADOR` al `CHECK`. Al desactivar se revocan sus refresh tokens; el access token sigue hasta vencer. Un desactivado no loguea ni renueva (sección 3). Modo lectura (14): su entrenador y el ADMIN lo siguen leyendo, y toda escritura sobre él (plan, días, asignación, resultados, RM y comentarios) da 409 desde `AccesoJugadorService`. `UsuarioResponse` suma `activo` y `GET /api/jugadores` lista también a los desactivados. Auditoría: actor, el jugador como afectado y sin detalle. Aprobada en T37 (2026-11-28).
83. **Baja de entrenador y reasignación.** `POST /api/jugadores/{id}/reasignar` con `{entrenadorId}` (solo ADMIN, 200 con el jugador) cambia su entrenador; el historial sigue con el jugador, el nuevo lo lee y escribe y el anterior recibe 403; un jugador desactivado también se reasigna. `POST /api/entrenadores/{id}/desactivar` y `…/reactivar` (solo ADMIN, 200, idempotentes) dan de baja y reactivan; con jugadores activos, 409; los desactivados quedan con él. La baja guarda `fechaDesactivacion` y revoca sus refresh tokens y sus códigos pendientes. Una plantilla está inactiva si su entrenador está dado de baja (`PlantillaResponse.activa`); `POST /api/plantillas/{id}/transferir` con `{entrenadorId}` (solo ADMIN) la pasa a un entrenador activo si la suya está inactiva (409 si no), sin tocar los planes ya asignados. 404 de ids inexistentes o de otro rol; 400 sin `entrenadorId` o con el mismo; 409 con destino dado de baja. Auditoría (V20): `DESACTIVACION_ENTRENADOR`, `REACTIVACION_ENTRENADOR` y `REASIGNACION_JUGADOR`, este con los dos entrenadores en el detalle. `UsuarioResponse` suma `entrenadorId`. Aprobada en T38 (2026-11-28).
84. **Borrado programado y retención de la auditoría.** Una tarea `@Scheduled` diaria (`app.borrado.cron`, por defecto a las 04:00 en `app.zona-horaria`; sin endpoint) borra las cuentas con `activo=false` y `fechaDesactivacion` de hace más de 1 año según el `Clock` (sin fecha, no se borran), una transacción por cuenta. Del jugador borra planes asignados, resultados, RM, refresh tokens y el código que usó; del entrenador, plantillas, códigos y refresh tokens, y sus ejercicios quedan en el catálogo. Un entrenador con jugadores asignados no se borra hasta que no le quede ninguno. Sus eventos de auditoría quedan con actor y afectado en null (V21 vuelve nullable `afectado_id`) y los `REASIGNACION_JUGADOR` que lo nombran pierden los nombres. Cada borrado deja `BORRADO_CUENTA` (sistema, con el rol en el detalle). La misma corrida borra los eventos de más de 2 años. Aprobada en T39.
85. **Paquete `controller`.** Los `@RestController` y el `ApiExceptionHandler` pasan del paquete `api` al paquete `controller`, en `main` y en `test`, para que el nombre coincida con la capa (`controller → service → repository`). `api` se había elegido en T2 para separarlos de los controllers de Thymeleaf, que se borraron en T13. Las URLs siguen bajo `/api/**` y ArchUnit aplica las mismas reglas al paquete nuevo. Aprobada el 2026-11-28.

### Paso 8: web

Tomadas al definir el paso 8 en T41 (2026-11-28).

86. **Framework de la web.** React + Vite + TypeScript, como SPA estática (sin servidor Node en producción). Usa React Router para las rutas, TanStack Query para los pedidos a la API y Mantine para los componentes (con Mantine Charts para los gráficos del progreso). El tema sigue al del celular, con un botón para cambiarlo. La interfaz está en español rioplatense y se diseña para celular (44). En pantallas grandes se aprovecha el ancho, sobre todo en el editor de plantillas. Es una PWA instalable (manifest e íconos) sin modo offline. Aprobada el 2026-11-28.
87. **Dónde vive y cómo se construye.** La web vive en la carpeta `web/` de este repo. El backend sigue siendo un solo módulo Maven (67). `frontend-maven-plugin` baja una versión fija de Node, y en `prepare-package` corre `npm ci` y `npm run build` y copia `web/dist` a `target/classes/static`. Así, `./mvnw test` no compila la web y `./mvnw package` (el que corre `actualizar.sh`) mete la web en el jar. Spring sirve la SPA desde el mismo origen que la API, y una ruta que no es de `/api/**` ni un archivo estático devuelve `index.html`. `deploy.yml` y `actualizar.sh` no cambian. En desarrollo, Vite levanta la web y redirige `/api` a `localhost:8080`. No hace falta CORS ni en producción ni en desarrollo. Aprobada el 2026-11-28.
88. **Tokens en el navegador.** El access token vive solo en memoria. El refresh token viaja únicamente en una cookie `HttpOnly`, `Secure` y `SameSite=Strict`, con `Path=/api/auth` y `Max-Age` de 7 días. La crean `login`, `refresh` y `POST /api/yo/password`, y la leen `refresh` y `logout`, que además la borra. El cuerpo de las respuestas es `{accessToken, tipo, expiraEn}`: ya no lleva `refreshToken`, y `refresh` y `logout` ya no lo reciben en el cuerpo. Esto reemplaza el formato de las decisiones 60, 61 y 64; las reglas de rotación, reutilización y revocación siguen iguales. Al recargar la página, la web recupera la sesión con `refresh`. No hay token CSRF: alcanzan `SameSite=Strict`, la ruta limitada y el mismo origen. Se aplica en T43. Aprobada el 2026-11-28.
89. **Tests y tipos de la web.** Los tests de la web usan Vitest y Testing Library, con la API simulada con MSW. Corren con `npm test` dentro de `web/` y con `./mvnw verify`. Se amplía la decisión 43: una tarea que toca la web pasa `./mvnw test` y también `./mvnw verify`. Los tipos de los DTOs se generan desde `/v3/api-docs` con `openapi-typescript`, a un archivo que se versiona y se regenera cuando cambia un DTO. Aprobada el 2026-11-28.
90. **Listados del ADMIN.** Amplía la decisión 63: se suman listados de solo lectura para el ADMIN (entrenadores, y usuarios o los jugadores de un entrenador), porque en producción Swagger está apagado y la web necesita listas para resetear, bloquear y reasignar. Las rutas se acuerdan en su tarea (T59). Aprobada el 2026-11-28.
91. **Publicación del paso 8.** `desarrollo` se mergea a `main` una sola vez, al cerrar el paso 8, con la web completa para los tres roles (como la decisión 42). Antes hay que confirmar que el servidor tiene dominio y HTTPS, porque la cookie `Secure` y la PWA lo necesitan. Aprobada el 2026-11-28.
92. **Detalle de la cookie del refresh token.** La cookie se llama `refresh_token`, siempre lleva `Secure` y la arma `controller/RefreshTokenCookie` con `ResponseCookie`; `LoginService` devuelve el token aparte de `LoginResponse`. `refresh` y `logout` ignoran el cuerpo. Un `refresh` que da 401 y todo `logout` devuelven la cookie borrada (`Max-Age=0`, misma ruta). El reset del ADMIN no toca cookies. Swagger documenta `Set-Cookie` sin declarar la cookie como parámetro. Amplía la decisión 88. Aplicada en T43. Aprobada el 2026-11-28.
93. **Cliente HTTP de la web.** Los tipos se generan con `openapi-typescript` desde la API levantada (`npm run tipos`) a `web/src/api/esquema.ts`, que se versiona, y se usan con `openapi-fetch`. El access token vive en una variable del módulo `api/sesion.ts`. Ante un 401 fuera de `/api/auth/*`, el cliente hace un solo refresh compartido por todos los pedidos en curso y repite cada pedido una vez; si el refresh falla, borra el token y avisa que la sesión terminó. Todo error se convierte en un `ErrorApi` con `status`, `titulo` y `detalle`, tomados del `ProblemDetail` cuando lo hay. Amplía las decisiones 88 y 89. Aprobada el 2026-11-28 (con /acordar); se aplica en T44.
94. **Sesión en la web.** La web saca el rol y `debeCambiarPassword` del payload del access token, sin verificar la firma, solo para decidir qué muestra; la API sigue siendo la que autoriza. Al cargar la página recupera la sesión con un único refresh compartido. Con `debeCambiarPassword` todas las rutas llevan a `/cambiar-password`. Una ruta de otro rol lleva a `/sin-permiso`, y una sesión terminada, a `/login` con un aviso. El logout borra el token y la caché de pedidos aunque la API falle. El menú sale de una lista por rol que cada tarea amplía. Amplía la decisión 88. Aprobada el 2026-11-28 (con /acordar); se aplica en T45.
95. **Nombres de los schemas OpenAPI.** Los records anidados de los DTO se publican en OpenAPI con el nombre de su clase de afuera seguido del suyo (`PlanAsignadoResponseDia`); los de primer nivel conservan su nombre. Evita que springdoc junte en un schema records distintos con el mismo nombre simple (los `Dia`, `Semana`, `Ejercicio`, `Serie`, `Resultado` e `Item` de varios DTO quedaban en uno solo y `esquema.ts` tenía tipos equivocados desde T44). Lo hace un `ModelConverter` de `OpenApiConfig`. Aprobada en T47 (2026-11-29).
96. **Plan del jugador en la web.** El jugador ve su plan activo en `/plan` (el día elegido va en `?dia=`), y para él `/` redirige ahí. La web calcula "hoy" en la zona de la API (Buenos Aires), no en la del celular. Se abre el día de hoy; si no hay, el próximo con un aviso, y si el plan terminó, el último. Los días se agrupan por semana del plan y se ordenan por `fechaActual`. Una serie en % con kilos muestra los kilos con el % al lado; sin RM, el % y un aviso por ejercicio. Sin plan activo (404), un mensaje sin error. Aprobada el 2026-11-29 (con /acordar); se aplica en T48.
97. **Resultados en la web.** El jugador registra, edita y borra el resultado de una serie desde un cajón con lo planificado ya cargado. En una serie por tiempo pide peso y segundos y manda `repeticiones: 0`, así no sube el RM. Un día futuro no deja cargar, y una serie con resultado deja editar y borrar solo dentro de los 7 días desde su carga (32), calculados en el cliente; la API sigue siendo la que decide. Un RM que sube se avisa con una notificación (`@mantine/notifications`). Después de cada cambio se vuelve a pedir el plan. Aprobada el 2026-11-29 (con /acordar); se aplica en T49.
98. **Mover días y comentarios en la web.** El jugador mueve un día con el selector de fecha nativo del navegador (sin `@mantine/dates`), con mínimo en hoy y un atajo para volver a su fecha original. El botón solo aparece si el día no lo movió el entrenador, no es pasado y no tiene series hechas (74). El comentario va al final del día: se escribe si el día no es futuro, y se edita y borra sin plazo (77). Aprobada el 2026-11-29 (con /acordar); se aplica en T50.
99. **RM en la web.** El jugador ve sus RM en `/rm`: una fila por ejercicio con el vigente, y el historial desplegable con edición y borrado sin plazo (79). El alta elige el ejercicio entre los activos del catálogo y la fecha con el selector nativo (hoy por defecto, nunca futura). El aviso "cargá tu RM" del plan abre el alta con el ejercicio base ya elegido (`/rm?cargar=<id>`). Cada cambio vuelve a pedir el plan, porque cambia los kilos. Aprobada el 2026-11-29 (con /acordar); se aplica en T51.
100. **Progreso en la web.** El jugador ve su progreso en `/progreso`, con un selector de planes (el activo por defecto). Para el plan muestra el cumplimiento total y, por semana ISO, el cumplimiento y el volumen en gráficos de barras de Mantine Charts, cada uno con su tabla. El historial por ejercicio muestra el peso máximo (35), un gráfico de línea con el peso más alto por fecha y la lista de resultados. Los ejercicios del plan elegido aparecen primero. Las secciones reciben el `jugadorId` para que el entrenador las reuse en T57. Aprobada el 2026-11-29 (con /acordar); se aplica en T52.
101. **HTTPS del servidor con Tailscale Funnel.** La app se publica en `https://erreme.tail7a67d4.ts.net`. Funnel termina el HTTPS con un certificado de Let's Encrypt que Tailscale renueva, y pasa el tráfico a `127.0.0.1:8081`, que no se expone de otra forma. No hace falta dominio, abrir puertos del router ni cambiar el código. Cumple el requisito de HTTPS de la decisión 91. Un dominio propio con Cloudflare Tunnel queda como opción si más adelante hace falta otro nombre. Aprobada el 2026-11-29.
102. **Nombre de la app: Erreme.** La app se llama Erreme, escrito con mayúscula inicial. En la web se ve en la pestaña del navegador (`<title>` de `index.html`), en el encabezado de las páginas con sesión (en lugar de "App de Entrenamiento"), arriba del título del login y del registro, y en el `name` y `short_name` del manifest de la PWA (T63). También lo llevan el título del README y el de Swagger. No cambian el paquete Java, el `artifactId`, la carpeta del repo, la base de datos ni la dirección del servidor, que ya es `erreme.tail7a67d4.ts.net` (101). Se aplica en T64. Aprobada el 2026-11-29.
103. **Jugadores e invitaciones en la web.** El entrenador ve sus jugadores en `/jugadores` y, para él, `/` redirige ahí. Los activos van primero y los desactivados aparte, con desactivar y reactivar desde cada tarjeta, previa confirmación. El alta directa va en un cajón; el 409 se muestra en el email y el jugador queda con cambio obligatorio de contraseña. En `/codigos` genera, comparte y revoca códigos. El link `/registro?codigo=…` se arma con el origen de la página y se comparte con la Web Share API, o se copia al portapapeles si no está. Aprobada el 2026-11-29 (con /acordar); se aplica en T53.
104. **Catálogo de ejercicios en la web.** El entrenador ve el catálogo activo en `/ejercicios`, con búsqueda sin mayúsculas ni tildes y filtros por tipo y por los propios, filtrados en el cliente sobre un único pedido, mostrando 50 por vez. Crea ejercicios y edita y borra los suyos desde un cajón. El tipo se elige entre P, WU y PLIO, y conserva otro valor que ya tenga. El 409 del nombre se muestra en el campo, y el de un borrado de uno usado, en la confirmación. Desactivar queda para el ADMIN (T61). Aprobada el 2026-11-29 (con /acordar); se aplica en T54.
105. **Editor de plantillas en la web.** El entrenador ve sus plantillas en `/plantillas` y las edita en `/plantillas/:id`, con la semana en `?semana=`. Cada cambio se manda enseguida a su endpoint y la respuesta reemplaza la caché, sin un "Guardar". Las partes se mueven con "Subir" y "Bajar", sin arrastrar, y un día cambia de número. Un ejercicio se agrega con N series iguales armadas de una vez; "+ Serie" copia la última y una semana se duplica con `POST …/semanas`. En la PC los días van en grilla. El editor recibe los datos y las operaciones desde afuera, para que T58 lo reuse con el plan asignado. Aprobada el 2026-11-29 (con /acordar); se aplica en T55.
106. **Asignación de plantillas en la web.** El entrenador asigna una plantilla desde su editor o desde la lista de plantillas, en un cajón: elige entre sus jugadores activos (con "Todos") y la fecha de inicio con el selector nativo, por defecto el próximo lunes en Buenos Aires y sin mínimo, con un aviso si es pasada. Se muestra el rango de fechas que va a cubrir y el aviso de que reemplaza al plan activo, que se conserva. Los errores van en el cajón y nada se asigna (todo o nada, 72). Aprobada el 2026-11-29 (con /acordar); se aplica en T56.
107. **Plan y progreso de un jugador en la web.** El entrenador llega desde la tarjeta del jugador en `/jugadores` a `/jugadores/:id/plan` (el día en `?dia=`), con su nombre arriba y las pestañas Plan y Progreso (`/jugadores/:id/progreso`). Arriba, un selector con todos sus planes, el activo por defecto, y el elegido en `?plan=`. El plan usa la vista del jugador en modo lectura: sin el cajón del resultado y sin mover días ni comentar. El resultado se ve junto a la serie y el comentario del jugador en su propia sección. Un jugador desactivado se ve igual, con la etiqueta (14). Sin planes, un mensaje con el link a Plantillas; sin plan activo, se abre el más nuevo con un aviso. Asignar desde la tarjeta queda afuera. Aprobada el 2026-11-29; se aplica en T57.
108. **Edición del plan asignado en la web.** El entrenador edita el plan activo de un jugador activo en `/jugadores/:id/planes/:planId/editar` (con la semana en `?semana=`), al que llega con "Editar plan" desde la vista del plan. Reusa el editor de plantillas (105) con las operaciones del plan (73). Los días no cambian de número: se mueven a otra fecha con el selector nativo, sin mínimo y con un atajo a la fecha original (74). Quitar algo con series hechas avisa que los resultados quedan en el historial (75), y un día o una semana con comentario, que el comentario se borra (77). Un plan inactivo o un jugador desactivado no se editan: el 409 vuelve a la vista en lectura. Aprobada el 2026-11-29 (con /acordar); se aplica en T58.
109. **Listados del ADMIN.** `GET /api/usuarios` (solo ADMIN; 403 al resto) lista todas las cuentas, también las desactivadas, ordenadas por nombre, con los filtros opcionales `?rol=` y `?entrenadorId=` (400 si el rol no existe, 404 si el id no es de un entrenador). Devuelve `UsuarioAdminResponse`: los datos de `UsuarioResponse` más `debeCambiarPassword`, `bloqueado` (manual, o automático vigente según el `Clock`), `bloqueoManual`, `bloqueadoHasta` y `fechaDesactivacion`. `PlantillaResumenResponse` suma `activa` (83). Concreta la decisión 90. Aprobada el 2026-11-29 (con /acordar); se aplica en T59.
110. **Usuarios del ADMIN en la web.** El ADMIN ve las cuentas en `/usuarios`, que es su inicio, con pestañas de entrenadores, jugadores y administradores sobre un único `GET /api/usuarios` (109), y con los badges de desactivado, bloqueado y cambio de contraseña pendiente. Desde cada tarjeta da de baja y reactiva entrenadores (la baja con jugadores activos no se puede confirmar), desactiva, reactiva y reasigna jugadores, y resetea, bloquea y desbloquea cualquier cuenta, salvo bloquearse a sí mismo. El alta de entrenadores y el reset usan una contraseña temporal que se puede generar y queda a la vista para copiarla. Aprobada el 2026-11-29 (con /acordar); se aplica en T60.
