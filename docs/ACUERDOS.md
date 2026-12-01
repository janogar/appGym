# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## T95. Series a repeticiones máximas ("calidad"), V29 — acordado el 2026-12-01

Decisión 136 (ya aprobada en `DECISIONS.md`). Riesgo medio. Backend (con migración) y web.

- **Supuesto sobre tarea previa (validar contra el código tras T94):** `EditorPlantilla.tsx` y `EditorPlanAsignado.tsx` ya tendrán el flujo de bloques de T94; T95 agrega el volumen `"Máximas"` en el formulario de series sin alterar la lógica de bloques.
- **Migración `V29__series_al_maximo.sql`:**
  - Agrega `al_maximo boolean NOT NULL DEFAULT false` a `plantilla_serie` y `plan_asignado_serie`.
  - Reemplaza `ck_plantilla_serie_volumen` y `ck_plan_asignado_serie_volumen` por tres modos mutuamente excluyentes:
    `(NOT al_maximo AND repeticiones IS NOT NULL AND segundos IS NULL) OR (NOT al_maximo AND repeticiones IS NULL AND segundos IS NOT NULL) OR (al_maximo AND repeticiones IS NULL AND segundos IS NULL)`.
  - `ck_*_serie_parte2` ya exige `repeticiones_parte2 IS NULL OR repeticiones IS NOT NULL` (bloquea `parte2` con `al_maximo = true`). `ck_*_serie_carga` no cambia.
- **Backend:**
  - `PlantillaSerie` y `PlanAsignadoSerie`: campo `boolean alMaximo` (`al_maximo`), getter `isAlMaximo()`, constructor y `reemplazar(...)`. Actualizar `PlantillaEjercicio.agregarSerie`, `PlanAsignadoEjercicio.agregarSerie` y `PlanAsignado.desdePlantilla` (copia `alMaximo` al asignar).
  - `CrearPlantillaRequest.Serie`: agrega `Boolean alMaximo` opcional (`null` = `false`; mantener constructor sobrecargado de 7 args para compatibilidad con tests).
  - `PlantillaService.validar`: exige exactamente uno de `repeticiones`, `segundos` o `alMaximo = true` (si hay 0 o > 1, `400`); `repeticionesParte2` con `alMaximo = true` da `400`; carga igual que hoy.
  - `PlantillaResponse.Serie` y `PlanAsignadoResponse.Serie` (y `PlantillaMapper` / `PlanAsignadoMapper`): agregan `boolean alMaximo`.
  - `ResultadoPlanService`: sin cambios (el jugador registra peso y repeticiones hechas; el RM sigue subiendo solo con exactamente 1 repetición sin `repeticionesParte2`, decisiones 68 y 75).
- **Web (`esquema.ts`, `EditorPlantilla.tsx`, `EditorPlanAsignado.tsx`, `formatoPlan.ts`, `HechoRapido.ts`, `Plan.tsx`, `pdfDia.ts`):**
  - `esquema.ts`: suma `alMaximo?: boolean` a `CrearPlantillaRequestSerie`, `PlantillaResponseSerie` y `PlanAsignadoResponseSerie`.
  - Editor: `ElegirVolumen` ofrece `"Por repeticiones"`, `"Por tiempo"` y `"Máximas"`. En `+ Ejercicio` y `+ Varias`, al elegir `"Máximas"` el campo de series pasa a un campo numérico `"Cantidad de series"` (1 a 20, descripción `"N serie(s) al máximo"`, precargado con `"1"` en `+ Varias` si la última serie era al máximo), respetando la cadena de Enter y `"Agregar y seguir"` (T93). Al editar una serie (`FormularioSerie`) con `"Máximas"`, solo se muestra la carga. En la tarjeta se lee `"máx. reps · <carga>"`. `+ Serie` (copiar última) y `"Duplicar"` semana preservan `alMaximo: true` aplicando la progresión de `%` o `kg` normalmente (126).
  - Plan del jugador y PDF: `volumen(serie)` en `formatoPlan.ts` devuelve `"máx. reps"` cuando `alMaximo` es `true`; tanto `Planificado` en `Plan.tsx` como `pdfDia.ts` evitan concatenar `" rep"` cuando `alMaximo` es `true`.
  - `"Hecho"` rápido y resultados: `cuerpoPlanificado(serie)` devuelve `null` si `alMaximo` es `true`. En `/plan`, la fila de una serie al máximo pendiente (en plan activo, día hoy o pasado) **muestra** el botón `"Hecho"`, pero al tocarlo abre el cajón del resultado sin guardar (literal a decisión 136). `"Ejercicio hecho"` y `"Bloque terminado"` saltean las series al máximo y lo avisan en el modal de confirmación separado del aviso de `% sin RM` (`"1 serie al máximo queda sin marcar: cargala desde la serie."` / `"N series al máximo quedan sin marcar: cargalas desde la serie."`). En `ResultadoSerie.tsx`, el cajón precarga el peso planificado y deja `"Repeticiones"` vacío.
- **Archivos:** `V29__series_al_maximo.sql`, `PlantillaSerie.java`, `PlanAsignadoSerie.java`, `PlantillaEjercicio.java`, `PlanAsignadoEjercicio.java`, `PlanAsignado.java`, `CrearPlantillaRequest.java`, `PlantillaResponse.java`, `PlanAsignadoResponse.java`, `PlantillaService.java`, `EdicionPlantillaService.java`, `EdicionPlanAsignadoService.java`, `PlantillaMapper.java`, `PlanAsignadoMapper.java`, `esquema.ts`, `EditorPlantilla.tsx`, `EditorPlanAsignado.tsx`, `formatoPlan.ts`, `HechoRapido.ts`, `Plan.tsx`, `pdfDia.ts`, más sus tests.
- **Verificación:** `MigracionTest` para V29, unitarios y de API (alta/edición en plantilla y plan, validaciones 400, asignación y resultado/RM), Vitest en editor, plan (`"máx. reps"`, `"Hecho"` abre cajón, confirmación de `"Ejercicio hecho"` / `"Bloque terminado"`) y `pdfDia.test.ts`; `./mvnw clean verify`.
- **Fuera de alcance:** notación escrita `max 70%` / `3xmax` (T97), RM base/estimado (T96).
- **Decisión nueva:** ninguna (implementa la decisión 136).

## T96. RM base y RM estimado en el catálogo, V30 — acordado el 2026-12-01

Decisión 137 (ya aprobada en `DECISIONS.md`). Riesgo medio. Backend (con migración) y web.

- **Supuesto sobre tareas previas (validar contra el código tras T94–T95):** V30 corre después de V29; `PlanAsignadoResponse.Serie` ya incluye `alMaximo` de T95 y suma `kilosEstimados`; `EditorPlantilla.tsx` ya tiene bloques de T94 y `"Máximas"` de T95.
- **Migración `V30__rm_base_y_estimado.sql`:**
  - Agrega a `ejercicio`: `rm_base_id integer` (FK a `ejercicio(id)`), `rm_estimado_de_id integer` (FK a `ejercicio(id)`), `rm_estimado_porcentaje double precision`.
  - Restricciones `CHECK`:
    - `rm_base_id IS NULL OR rm_base_id <> id`
    - `rm_estimado_de_id IS NULL OR rm_estimado_de_id <> id`
    - `(rm_estimado_de_id IS NULL) = (rm_estimado_porcentaje IS NULL)`
    - `rm_estimado_porcentaje IS NULL OR (rm_estimado_porcentaje > 0 AND rm_estimado_porcentaje <= 200)`
  - Índices en `rm_base_id` y `rm_estimado_de_id`.
- **Backend — Catálogo (`Ejercicio`, `CrearEjercicioRequest`, `EjercicioResponse`, `EjercicioMapper`, `EjercicioRepository`, `EjercicioService`, `UnificacionEjercicioService`):**
  - `CrearEjercicioRequest` agrega opcionales `rmBaseId`, `rmEstimadoDeId`, `rmEstimadoPorcentaje` (`null` = sin configurar / borra al editar; conservar constructor de 3 args para tests).
  - `EjercicioResponse` agrega `rmBaseId`, `rmBaseNombre`, `rmEstimadoDeId`, `rmEstimadoDeNombre`, `rmEstimadoPorcentaje`.
  - Permisos iguales a la decisión 80 (crean ENTRENADOR y ADMIN; editan creador o ADMIN).
  - Validaciones: auto-referencia (`rmBaseId == id` o `rmEstimadoDeId == id`), par incompleto o porcentaje fuera de `(0, 200]` → `400`; referenciado inexistente → `404`; referenciado desactivado → `409` (en `PUT`, se permite conservar el mismo id desactivado que ya tenía guardado).
  - `EjercicioRepository.estaUsado(id)`: incluir `EXISTS (SELECT 1 FROM ejercicio WHERE rm_base_id = :id OR rm_estimado_de_id = :id)` (impide borrar un ejercicio referenciado: `409`).
  - `UnificacionEjercicioService`: en la misma transacción pasa `rm_base_id` y `rm_estimado_de_id` que apuntaban al duplicado hacia el ejercicio que queda (`WHERE id <> :quedaId`); si el que queda apuntaba al duplicado, limpia su referencia (`NULL`, y `rm_estimado_porcentaje = NULL` si correspondía) para no violar el `CHECK` de auto-referencia.
- **Backend — Default de RM base y cálculo de RM estimado:**
  - `PlantillaService` y `EdicionPlanAsignadoService`: en series `PORCENTAJE_RM` con `ejercicioBaseId == null`, si el ejercicio del día tiene `rmBase` configurado usa ese `rmBase` (validando que esté activo → `409` si está desactivado); si se manda explícitamente `ejercicioBaseId = delDia.ejercicio.id`, respeta el propio ejercicio. En `reemplazarEjercicio`, las series en `%` que tomaban el RM del ejercicio reemplazado pasan al nuevo (o a su `rmBase` si tiene uno activo).
  - `PlanAsignadoMapper` y `PlanAsignadoResponse.Serie`: suma `boolean kilosEstimados`. Para `PORCENTAJE_RM` con `base = serie.ejercicioBase`: (1) busca RM propio de `base` vigente según fecha del día y `hoy` (decisión 29); si hay, calcula `kilos` normal y `kilosEstimados = false`. (2) Si no hay y `base.rmEstimadoDe != null`, busca RM propio de `base.rmEstimadoDe` vigente en la misma fecha (**un solo salto**, sin recursión); si hay, `kilos = redondear05((rmOrigen * rmEstimadoPorcentaje / 100.0) * porcentaje / 100.0)` (decisión 30) y `kilosEstimados = true`. (3) Si no hay ninguno, `kilos = null`, `kilosEstimados = false`.
  - No guarda `RegistroRM` ni modifica `RMService`, `ProgresoPlanService` ni `ResumenEntrenadorService`.
- **Web (`esquema.ts`, `Ejercicios.tsx`, `EditorPlantilla.tsx`, `formatoPlan.ts`, `Plan.tsx`, `pdfDia.ts`):**
  - `esquema.ts`: actualiza `CrearEjercicioRequest`, `EjercicioResponse` y `PlanAsignadoResponseSerie` (`kilosEstimados?: boolean`).
  - `Ejercicios.tsx`: el formulario de alta/edición suma `"Su % sale del RM de (opcional)"` (`Select` buscable excluyendo el propio, `clearable`, placeholder `"El mismo ejercicio"`) y `"RM estimado (opcional)"` (`Select` `"Estimar desde el RM de"` + `"Porcentaje (%)"` en `(0, 200]`), conservando un referenciado desactivado en las opciones si ya estaba guardado. La lista muestra de forma compacta si están configurados. El alta rápida inline en `EditorPlantilla.tsx` sigue pidiendo solo nombre y tipo (122).
  - `EditorPlantilla.tsx`: al elegir un ejercicio en `+ Ejercicio` con `rmBaseId`, precarga `"RM de"` con ese `rmBaseId`; si el entrenador elige el propio ejercicio cuando el catálogo tiene `rmBaseId`, envía explícitamente `ejercicioBaseId: ejercicioId` para que el backend no aplique el default.
  - `Plan.tsx`, `formatoPlan.ts`, `pdfDia.ts`: cuando `serie.kilos != null && serie.kilosEstimados`, muestran los kilos con `"estimado"` (`60 kg (75 %, estimado)`). En `TarjetaEjercicio` y en el PDF se muestra el aviso para cargar RM propio (`"Kilos estimados: cargá tu RM de <base>"` con link a `/rm?cargar=<baseId>`, o `"Kilos estimados: falta su RM de <base>"` en `soloLectura` / `"Kilos estimados: falta el RM de <base>"` en PDF). `"Hecho"` rápido **sí** se habilita en series con kilos estimados (usa los kilos estimados que ve el jugador).
- **Archivos:** `V30__rm_base_y_estimado.sql`, `Ejercicio.java`, `CrearEjercicioRequest.java`, `EjercicioResponse.java`, `EjercicioMapper.java`, `EjercicioRepository.java`, `EjercicioService.java`, `UnificacionEjercicioService.java`, `PlantillaService.java`, `EdicionPlantillaService.java`, `EdicionPlanAsignadoService.java`, `PlanAsignadoResponse.java`, `PlanAsignadoMapper.java`, `esquema.ts`, `Ejercicios.tsx`, `EditorPlantilla.tsx`, `formatoPlan.ts`, `Plan.tsx`, `pdfDia.ts`, más sus tests.
- **Verificación:** `MigracionTest` para V30, unitarios y API (catálogo, 400/404/409, `estaUsado`, unificar con y sin auto-referencia, default de `rmBase` y override al propio, cálculo de `kilosEstimados` en 1 salto y reemplazo al cargar RM propio), Vitest en `Ejercicios.test.tsx`, `EditorPlantilla.test.tsx`, `Plan`/`rutas.test.tsx` y `pdfDia.test.ts`; `./mvnw clean verify`.
- **Fuera de alcance:** cadenas recursivas de RM estimado, notación escrita (T97), importar día (T98), vocabulario aprendido (T99).
- **Decisión nueva:** ninguna (implementa la decisión 137).
