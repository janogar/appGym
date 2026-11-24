# Arquitectura de la aplicación

Este documento registra decisiones ya tomadas. No se modifican ni se amplían sin una decisión explícita. Las dudas sin resolver están en [Preguntas abiertas](#preguntas-abiertas).

## 1. Objetivo

App de entrenamiento de levantamiento olímpico. El entrenador arma planes con % del RM y la app calcula los kilos de cada jugador.

## 2. Arquitectura

- **Backend:** Spring Boot, API REST pura (JSON).
  - Capas `controller -> service -> repository`.
  - Los controllers no tienen lógica de negocio.
  - DTOs de entrada y salida; nunca se exponen entidades.
- **Cliente de consola:** proyecto/módulo aparte, con menús numerados, que consume la API por HTTP.
- **Web futura** (framework a definir): consume la misma API.
- **Thymeleaf se elimina**, pero recién después de migrar su lógica a services y tener la API equivalente.
- **Base de datos:** PostgreSQL + Flyway para migraciones (no `ddl-auto=update`).

## 3. Seguridad

- JWT de acceso (15 min) + refresh token guardado en la base, revocable y con rotación.
- Contraseñas con BCrypt. API stateless.
- Sin token o con token inválido: `401`. Sin permiso: `403`.
- Los usuarios bloqueados o desactivados no pueden loguearse ni renovar tokens.
- Además del rol, cada consulta verifica la propiedad:
  - un entrenador no accede a jugadores de otro entrenador;
  - un jugador no accede a datos ajenos aunque cambie el id en la URL.

## 4. Roles y permisos

| Rol | Permisos |
|---|---|
| **ADMIN** | Alta y baja de entrenadores. Bloquear usuarios. Resetear contraseñas. Gestionar el catálogo de ejercicios. Lectura de todo. |
| **ENTRENADOR** | Generar códigos de invitación. Gestionar solo a sus jugadores. Crear ejercicios. Crear plantillas y asignarlas. Editar planes asignados. Ver RM, resultados, progreso y comentarios de sus jugadores. Desactivar y reactivar a sus jugadores. |
| **JUGADOR** | Registrarse con código de invitación. Ver solo su plan. Mover días sueltos de su plan. Cargar sus RM. Registrar resultados. Ver su progreso. Dejar comentarios. |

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
- Un ejercicio usado en planes o resultados no se borra: se desactiva.

### Planes

- Estructura: `Plantilla > Semana > Día > EjercicioDelDía > Serie`.
- Tipo de carga por serie: `PORCENTAJE_RM`, `KILOS_FIJOS` o `SIN_CARGA` (solo repeticiones o tiempo).
- Al asignar una plantilla se crea una **copia independiente** (`PlanAsignado`). Editar la plantilla no cambia los planes ya asignados.
- El plan asignado tiene fecha de inicio; las fechas de cada día se calculan desde ahí.
- El jugador puede mover días sueltos y el cambio queda visible para el entrenador.

### Kilos y RM

- El jugador carga sus RM, con historial (`RegistroRM`: jugador, ejercicio, kg, fecha).
- Los kilos se calculan en el momento con el RM vigente y se redondean a 0,5 kg.
- Si el RM cambia, los kilos futuros se recalculan; los resultados ya registrados no cambian.
- Si falta el RM para una serie en %, se muestra el % con el aviso "cargá tu RM para ver los kilos".
- Solo kilogramos.

### Resultados, progreso y comentarios

- `ResultadoSerie`: peso y repeticiones reales.
- Progreso:
  - historial de RM;
  - volumen (peso × repeticiones por semana);
  - cumplimiento (% de series hechas sobre planificadas);
  - peso máximo por ejercicio.
- Comentario por día del plan: lo escribe el jugador y lo lee el entrenador, sin respuestas.

### Auditoría

- Registro de acciones sensibles: quién, qué, sobre quién y cuándo.
- Incluye: logins fallidos, resets de contraseña, bloqueos, desactivaciones, reactivaciones, borrados y cambios de RM.

## 6. Fuera de la v1

Pagos, libras, notificaciones, videos y fotos.

## 7. Orden de trabajo

1. Este documento.
2. PostgreSQL + Flyway.
3. Migrar la lógica de los controllers a services, con tests.
4. Seguridad: JWT, refresh, roles, invitaciones, contraseñas temporales, auditoría.
5. Endpoints REST por recurso.
6. Eliminar Thymeleaf.
7. Cliente de consola.
8. Web con framework (futuro).

## Preguntas abiertas

Contradicciones o huecos detectados al redactar este documento. No tienen respuesta todavía.

### Transición y entorno

1. **Thymeleaf vs. API stateless durante la transición.** La seguridad JWT stateless llega en el paso 4, pero Thymeleaf (que hoy depende de sesión/formulario) se elimina recién en el paso 6. ¿Conviven dos cadenas de seguridad (sesión para las vistas, JWT para `/api`) durante los pasos 4 y 5?
2. **Datos existentes.** Hoy la app usa SQLite (`entrenamiento.db` y backups). ¿Se migran esos datos a PostgreSQL o se arranca con la base vacía?
3. **Base para tests.** ¿Los tests usan PostgreSQL real (por ejemplo, Testcontainers) u otra base?
4. **Cliente de consola.** ¿Es un repositorio aparte o un módulo Maven dentro de este proyecto?
5. **Zona horaria** para las fechas del plan y para la tarea diaria de borrado.

### Usuarios y seguridad

6. **Primer admin.** ¿Cómo se crea el primer usuario ADMIN?
7. **Identificador de login.** ¿Usuario, email u otro? ¿Qué datos pide el registro del jugador?
8. **Duración del refresh token** y si la rotación detecta reutilización (revocar toda la familia). ¿Hay endpoint de logout?
9. **Bloqueo vs. desactivación.** ¿En qué se diferencian? ¿Quién desbloquea y cómo? ¿Hay bloqueo automático tras N logins fallidos o solo manual?
10. **Quién da de baja a un jugador.** ¿Solo el entrenador, o también el propio jugador o el admin? ¿El admin puede reactivar?
11. **Baja de entrenador.** ¿Es la misma desactivación con borrado al año? ¿Qué pasa con sus jugadores (la FK es obligatoria), sus plantillas, sus códigos de invitación y los ejercicios con `creadoPor` apuntando a él?
12. **Cambio de entrenador.** ¿Un jugador puede pasar de un entrenador a otro? ¿Quién lo hace y qué pasa con su historial?
13. **Propiedad para el ADMIN.** Se asume que "lectura de todo" lo exime de la verificación de propiedad en lecturas. ¿Y en escrituras sobre datos de jugadores?
14. **Jugador desactivado.** ¿Su entrenador sigue viendo sus datos durante el año de gracia?
15. **`debeCambiarPassword`.** ¿Qué puede hacer el usuario antes de cambiarla? ¿Solo el endpoint de cambio de contraseña?
16. **Códigos de invitación.** ¿Son de un solo uso? ¿Cuánto duran? ¿El entrenador puede revocarlos?
17. **Borrado al año.** ¿Qué pasa con los registros de auditoría que referencian a la cuenta borrada? ¿Se borran también refresh tokens y códigos de invitación? ¿Cuánto se conserva la auditoría y quién puede leerla?

### Ejercicios

18. **Nombre único global.** Si el catálogo es general, un entrenador puede "ocupar" un nombre para todos. ¿Todos los entrenadores ven y pueden usar los ejercicios creados por otros?
19. **Unificar ejercicios.** ¿Qué pasa con los RM, resultados y series que apuntan al ejercicio absorbido? ¿Cómo se resuelven dos historiales de RM?
20. **Borrar ejercicios no usados.** ¿Quién puede hacerlo (el entrenador creador, el admin)?
21. **Ejercicio desactivado.** ¿Se oculta solo para nuevas plantillas o también afecta a planes ya asignados?

### Planes

22. **Mapeo de días a fechas.** ¿Cada `Día` tiene un día de la semana fijo o un índice dentro de la semana? ¿Cómo se calcula la fecha a partir de la fecha de inicio?
23. **Mover días.** ¿Hay restricciones (fuera del rango del plan, días pasados, dos días en la misma fecha, días con resultados ya cargados)? ¿Se guarda la fecha original para que el entrenador vea el cambio?
24. **Edición del entrenador vs. movimientos del jugador.** Si el entrenador edita un día que el jugador movió, ¿qué prevalece? ¿Se pueden editar series que ya tienen `ResultadoSerie`?
25. **Planes simultáneos.** ¿Un jugador puede tener más de un `PlanAsignado` activo o superpuesto? ¿Una plantilla se asigna a varios jugadores en una sola operación?
26. **Gestión de plantillas.** ¿Son privadas de cada entrenador? ¿Se pueden editar, borrar o compartir? ¿El admin las ve?

### Kilos, RM y resultados

27. **% de qué RM.** ¿Una serie en `PORCENTAJE_RM` siempre usa el RM del mismo ejercicio, o puede referenciar el RM de otro (por ejemplo, % del arranque para un arranque de potencia)?
28. **RM vigente.** ¿Es el de fecha más reciente o el último cargado? ¿Se permite cargar un RM con fecha pasada?
29. **Días pasados sin resultados.** ¿Muestran kilos con el RM actual o con el RM vigente en esa fecha?
30. **Redondeo a 0,5 kg.** ¿Al más cercano (y cómo se desempata), hacia abajo o hacia arriba?
31. **`SIN_CARGA` con tiempo vs. `ResultadoSerie`.** La serie puede planificarse por tiempo, pero `ResultadoSerie` solo guarda peso y repeticiones. ¿Cómo se registra el resultado de una serie por tiempo?
32. **Edición de resultados.** ¿El jugador puede editar o borrar un `ResultadoSerie`? ¿Puede cargar resultados de días futuros?

### Progreso y comentarios

33. **Serie "hecha".** ¿Cuenta cualquier `ResultadoSerie` o solo si se completan las repeticiones planificadas?
34. **Semana del volumen.** ¿Semana calendario o semana del plan? ¿Las series `SIN_CARGA` cuentan?
35. **Peso máximo por ejercicio.** ¿Se toma de los resultados, del historial de RM o de ambos?
36. **Comentarios.** ¿Uno por día o varios? ¿El jugador puede editarlos o borrarlos?
37. **Auditoría de cambios de RM.** El RM ya tiene historial; ¿la auditoría registra además altas, ediciones y borrados de `RegistroRM`?
