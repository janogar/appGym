# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## T149. Sensación al terminar el día: API — acordado el 2026-12-07

Preguntas 14–17 y 20 del paso 20, con lo recomendado:

- **Qué se pregunta (14):** cansancio de 1 a 5, esfuerzo de la sesión de 1 a 10 y dolor de 1 a 5 con zonas.
- **Zonas (15):** lista fija para tocar: cuello, hombro, codo, muñeca, espalda alta, espalda baja, cadera, rodilla, tobillo, otra (enum `ZonaDolor` en Java).
- **Cómo se guardan las zonas:** tabla `sensacion_dia_zona` (`sensacion_id`, `zona`, con `CHECK` sobre la lista y `ON DELETE CASCADE`), no `text[]`: el proyecto no usa columnas de lista y así se pueden contar después.
- **Función (16):** `usa_rpe`, la misma de "¿Cómo llegás hoy?".
- **Nota propia (17):** no; el texto sigue yendo al comentario del día.
- **Gráfico en el progreso (20):** no en este paso; los datos quedan guardados.
- **Migración V38:** `sensacion_dia` (`dia_id` FK a `plan_asignado_dia` con `ON DELETE CASCADE` y `UNIQUE`; `cansancio`, `esfuerzo` y `dolor` con su `CHECK`; `creado_en`, `editado_en`, `leido_en`) y `sensacion_dia_zona`. `leido_en` nace acá y se usa en T151.
- **Rutas y reglas** (molde de `EstadoDiaService`, con `Clock`): `POST`/`PUT`/`DELETE /api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/sensacion`, solo el propio jugador (403). Alta solo en días de hoy o pasados (día futuro 400); edición y borrado sin plazo. Zonas con dolor 1: 400. Ya existe: 409 (también si salta el `UNIQUE`). Plan inactivo, jugador desactivado o `usa_rpe` apagada: 409. Día o sensación inexistente: 404.
- **Lectura:** `PlanAsignadoResponse.Dia.sensacion` (null si no hay), con las zonas; la leen el jugador, su entrenador y el ADMIN, y se conserva con la función apagada.
- **Borrado:** en cascada con el día y con la cuenta (84). Al mover un día, la sensación va con él (mismo `dia_id`).
- **Terminado cuando:** `./mvnw clean test` en verde con tests de migración (`UNIQUE`, rangos, cascada, zonas), unitarios del service (alta, edición, borrado, día futuro 400, zonas con dolor 1 400, duplicado 409, función apagada 409, plan inactivo 409, 403, 404), de API (los tres verbos; lectura con el plan del jugador, su entrenador y el ADMIN) y del mapper; `OpenApiTest` con 3 operaciones más; `esquema.ts` regenerado con `npm run tipos`.

### Decisión nueva

160. **Sensación al terminar el día.** Amplía la 128 y la 159. Tabla `sensacion_dia` (V38: `dia_id` FK a `plan_asignado_dia` con `ON DELETE CASCADE` y `UNIQUE`; `cansancio` de 1 a 5; `esfuerzo` de 1 a 10, el RPE de la sesión entera; `dolor` de 1 a 5; `creado_en`, `editado_en`, `leido_en`) y `sensacion_dia_zona` con las zonas de una lista fija (cuello, hombro, codo, muñeca, espalda alta, espalda baja, cadera, rodilla, tobillo, otra), vacía si `dolor` es 1. La escribe, edita y borra solo el propio jugador con `POST`/`PUT`/`DELETE /api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/sensacion` (alta solo en días de hoy o pasados; edición y borrado sin plazo; plan inactivo, jugador desactivado o función `usa_rpe` apagada dan 409; zonas con `dolor` 1 da 400). Sin nota propia: el texto va al comentario del día. La lectura va embebida en el plan (`PlanAsignadoResponse.Dia.sensacion`) y se conserva con la función apagada. En la web, "¿Cómo terminaste?" va abajo de los ejercicios del día en `/plan` (hoy o pasados; destacada cuando el día queda completo o se tocó "Día terminado", y tocar "Día terminado" baja hasta ella abierta) y en lectura ("Cómo terminó") en `/jugadores/:id/plan`. En `/hoy`, cada jugador muestra "Dolor alto" (dolor 4 o 5, sin leer, de la semana) con día, valor y zonas, link al día y "Leído" con `POST …/sensacion/leido` (solo su entrenador). Aviso push `DOLOR_ALTO` para el entrenador (sexto tipo, apagable), al guardar con dolor ≥ 4 en el alta o en una edición que lo sube desde menos de 4, una vez por día como máximo; esa edición también vuelve `leido_en` a null. Sin gráfico en el progreso por ahora. Se borra con el día y con la cuenta (84). Acordada el 2026-12-07 con /acordar.

## T150. Tarjeta "¿Cómo terminaste?" en la web — acordado el 2026-12-07

Depende de T149 según su acuerdo.

- **Dónde:** `SensacionDia.tsx` (molde de `EstadoDia.tsx`), abajo de todos los ejercicios del día en `/plan`.
- **Cuándo (18):** siempre en días de hoy o pasados, nunca en días futuros; destacada (borde de color y "¡Día completo! ¿Cómo terminaste?") cuando el día está completo (`estadoDia` de `Plan.tsx`) o tiene `terminadoEn`.
- **Con "Día terminado":** al tocarlo, la página baja hasta la tarjeta y la deja abierta para cargar.
- **Carga:** botones de 1 a 5 para cansancio y dolor, y de 1 a 10 para esfuerzo; zonas como chips solo con dolor > 1 (si vuelve a 1, se limpian); "Guardar", después "Cambiar" y "Borrar" con confirmación; link "Escribirle al entrenador" al comentario del día.
- **Función apagada:** sin datos no aparece; con datos previos, solo lectura (como `EstadoDia`).
- **Entrenador:** "Cómo terminó" en lectura en `/jugadores/:id/plan`, con las zonas en texto ("Dolor 4 · rodilla, tobillo") y "editado el d/m".
- **Terminado cuando:** Vitest de `SensacionDia.test.tsx` y `Plan.test.tsx` (carga, edición, borrado, zonas ocultas con dolor 1, destacada con el día completo o terminado, salto desde "Día terminado", función apagada con datos previos, vista del entrenador) y `./mvnw verify` en verde.
- Sin decisión nueva: entra en la 160.

## T151. "Dolor alto" en `/hoy` y aviso `DOLOR_ALTO` — acordado el 2026-12-07

Depende de T149 y del paso 19 (ya en `main`).

- **En `/hoy` (19):** chip "Dolor alto" en la tarjeta de cada jugador, como "RM nuevos" y "comentarios sin leer", con una fila por día (día, valor y zonas, "Mar 8/12 · dolor 4 · rodilla"), "Leído" y link a `/jugadores/:id/plan?plan=…&dia=…`. Lista nueva en `PanelEntrenadorResponse.Jugador`.
- **Umbral (19):** dolor 4 o 5. Entran los días de la semana actual sin leer.
- **Leído:** `POST /api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/sensacion/leido`, solo su entrenador (403; 404 si no hay sensación).
- **Aviso push (19):** tipo `DOLOR_ALTO` para el entrenador, apagable en "Avisos" (seis interruptores). Sale al guardar con dolor ≥ 4 en el alta o en una edición que lo sube desde menos de 4, una vez por día como máximo, en la misma transacción (`AvisoService`). Texto: "<nombre y apellido> terminó con dolor 4 (rodilla)". Tocarlo abre el día, como `DIA_TERMINADO` (ruta en `sw.js`).
- **Edición:** si sube de menos de 4 a 4 o más, `leido_en` vuelve a null y reaparece; si baja de 4, sale de la lista.
- **Migración V39:** suma `DOLOR_ALTO` a los `CHECK` de `aviso.tipo` y `aviso_apagado.tipo`.
- **Terminado cuando:** tests de service y API del panel, de "leído" (permisos), de que el aviso se registra una sola vez por día y de que no se manda con el tipo apagado; Vitest de `PanelEntrenador.test.tsx` y `Avisos.test.tsx` con el interruptor nuevo; `./mvnw verify` en verde.
- Sin decisión nueva: entra en la 160 (el tipo `DOLOR_ALTO` amplía la 159).
