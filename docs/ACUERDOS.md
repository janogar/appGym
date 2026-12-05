# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## Unificación de RM por familias de ejercicios (después del paso 16) — acordado el 2026-12-04

- **Decisión asociada:** 155 (en `docs/DECISIONS.md`).
- **Alcance:** preconfigurar `rmBase` y `rmEstimado` en el catálogo inicial, limpiar duplicados/renglones basura restantes de `ejercicios.csv`, desactivar el 1RM automático en variantes con `rmBase` y ocultar variantes con `rmBase` en el selector manual de `/rm` (salvo `?cargar=<id>`).

### Mapa exacto de las 10 familias (`ejercicios.csv`)

1. **`ARRANQUE`** (RM propio; 31 variantes con `rmBase = ARRANQUE`):
   - `ARRANQUE COLGADO`, `ARRANQUE COLG. BAJO RODILLAS`, `ARRANQUE COLGADO SIN DESPLAZAMIENTO`, `ARRANQUE COLGADO DE POTENCIA`, `ARRANQUE COLG. POTENCIA SIN DESPLAZAMIENTO`, `ARRANQUE CABALLETES BAJOS`, `ARRANQUE CABALLETES ALTOS`, `ARRANQUE CAB BAJ. POT`, `ARRANQUE FZA CABALLETES BAJOS`, `ARRANQUE C/PAUSA RODILLAS`, `ARRANQUE C/PAUSA 2" EN LA RODILLA`, `ARRANQUE DE POTENCIA`, `ARRANQUE DE FUERZA`, `ARRANQUE ESTRICTO`, `ARRANQUE ESTRICTO (BARRA SOLA)`, `ARRANQUE INGLE`, `TIRON DE ARRANQUE`, `TIRON ARRANQUE CAB. ALTOS`, `TIRON DE ARRANQUE CABALLETES BAJOS`, `SALIDA DE ARRANQUE`, `SALIDA ARRANQUE CAB. BAJOS`, `TIRON + ARRANQUE`, `TIRON + ARRANQUE CABALLETES BAJOS`, `SALIDA + ARRANQUE`, `ARRANQUE + ARRANQUE COLGADO`, `ARRANQUE COLGADO +ARRANQUE`, `ARRANQUE DE POTENCIA + SENTADILLA DE ARRANQUE`, `ARRANQUE DE FUERZA + SENTADILLA DE ARRANQUE`, `METIDAS ARRANQUE`, `SENTADILLA DE ARRANQUE`, `SENTADILLA DE ARRANQUE + METIDAS DE ARRANQUE`.
2. **`ENVION`** (RM propio; 13 variantes con `rmBase = ENVION`):
   - `ENVION DE POTENCIA`, `ENVION COLGADO`, `ENVION COLGADO DE POTENCIA`, `ENVION CABALLETES ALTOS`, `ENVION CABALLETES BAJOS`, `CONEJITOS + ENVION`, `SALIDA DE ENVION`, `TIRON DE ENVION`, `SALIDA + TIRON DE ENVION`, `TIRON DE ENV CAB BAJO (SIN BRAZOS):`, `CARGADA + SENTADILLA + 2T`, `CARGADA DE POT. + 2T`, `CARGADAS CAB BAJOS + SENT+2T:`.
3. **`CARGADA`** (RM propio; `rmEstimado = 100 %` de `ENVION`; 9 variantes con `rmBase = CARGADA`):
   - `CARGADA DE POTENCIA`, `CARGADA COLGADO`, `CARGADA COLGADO DE POTENCIA`, `CARGADA CABALLETES ALTOS`, `CARGADA CABALLETES BAJOS`, `CARGADA CAB BAJOS POT`, `CARGADAS DE FUERZA`, `CARGADA + SENTADILLA`, `CARGADA CABALLETES BAJOS + SENTADILLA`.
4. **`2T`** (RM propio; `rmEstimado = 100 %` de `ENVION`; 1 variante con `rmBase = 2T`):
   - `2T POTENCIA`.
5. **`FUERZA C/IMPULSO`** (RM propio; 4 variantes con `rmBase = FUERZA C/IMPULSO`):
   - `CARGADA + FZA C/IMPUSLO`, `CARGADA DE FZA + FZA C/IMPULSO`, `CARGADAS COLG POT + FZA C/IMPULSO`, `FZA C/IMPULSO + 2T`.
6. **`FUERZA ESTRICTA`** (RM propio; 3 variantes con `rmBase = FUERZA ESTRICTA`):
   - `FUERZA ESTRICTA + FZA C/IMPULSO`, `FZA POS ESTOCADA`, `FZA TRAS NUCA TOMA DE ARRANQUE`.
7. **`SENTADILLA`** (RM propio; 0 variantes limpias aparte).
8. **`SENTADILLA X DELANTE`** (RM propio; `rmEstimado = 85 %` de `SENTADILLA`; 2 variantes con `rmBase = SENTADILLA X DELANTE`):
   - `SENTADILLA ZOMBIE`, `ACT ESCAPULAR CON BARRA + SENTADILLA X DEL`.
9. **`PESO MUERTO`** (RM propio; 2 variantes con `rmBase = PESO MUERTO`):
   - `DESPEGUE CON BARRA`, `DESPEGUE SUMO`.
10. **`BANCO PLANO`** (RM propio; 1 variante con `rmBase = BANCO PLANO`):
   - `BANCO PLANO CON COLCHON, BODOQUE, ROLO EN EL PECHO`.

### Exclusiones explícitas (quedan sin `rmBase`)

- `SENTADILLA DE ARRANQUE + FZA TRAS NUCA`, `SENTADILLA DE ARRANQUE +FZA (LA FUERZA EN SENTADILLA PROFUNDA )`
- Variantes con mancuernas: `ARRANQUE 1 BRAZO C/MANCUERNA (ALTERNADO)`, `CARGADA + FZA ARRODILLADO C/MANCUERNAS`, `CARGADA + FZA CON MANCUERNAS POS ESTOCADA`, `CARGADA + FZA POS ESTOCADA SIN APOYO`, `CARGADAS + FZA C/MANC`, `FZA 1 BRAZO POS ESTOCADA`, `FZA CON MANCUERNAS POS ESTOCADA`, `FZA ENTRE BANCOS`, `PRESS HOMBRO C/MANCUERNAS`, `FZA ACOSTADO C/MANC`
- Unilaterales: `PESO MUERTO 1 PIERNA`, `PESO MUERTO 1 PIERNA CON BARRA`, `CARGADAS COLGADO DE POT 1 PIERNA 4/4 3/3 2/2 (PESO CONTROLABLE)`
- Glúteo / pelvis: `ENVION CADERA ROLLER`, `ENVION DE CADERA C/ROLLER 1 PIERNA`, `ENVION DE PELVIS CON M.B`, `ENVION PELVIS CARRITO`, `ENVION PELVIS CON PELOTA SUIZA`, `PATADA AL CIELO +ENVION DE CADERA`
- Planchas: `PLANCHA LATERAL G.MEDIO + ARRANQUES`, `PLANCHA LATERAL PARA ADUCTORES + ARRANQUES`, `PLANCHA LATERAL X ADUCTORES EN CAJON + ARRANQUES`
- Estabilidad y accesorios: `ESTABILIDAD UNIPODAL TOMA DE ARRANQUE`, `REMO AL MENTON TOMA DE ARRANQUE`, desplantes, dominadas, remos, bíceps, sentadillas iso/cinturón ruso/pistolas/kosako
- Tipo `WU`: `PRES TRAS NUCA`, `PRESS ARRANQUE TRAS NUCA`, `FZA SENTADO C/BARRA`
- Ambiguos sin disciplina: `TIRONES CAB ALTOS`, `SALIDAS CABALLETES BAJOS`

### Duplicados literales (5) y renglones basura (10)

Se quitan de `ejercicios.csv` y en la migración se borran solo si son iniciales (`creado_por_id IS NULL`) y no están en uso (igual que V24, chequeando también `rm_base_id`, `rm_estimado_de_id` y `vocabulario_entrenador`); si están en uso en una base existente, se les asigna el `rmBase` indicado:

- **Duplicados literales (5):**
  - `ARRANQUE DE FZA + SENTADILLA` → `ARRANQUE DE FUERZA + SENTADILLA DE ARRANQUE` (si usado: `rmBase = ARRANQUE`)
  - `CARGADA POT CAB BAJOS` → `CARGADA CAB BAJOS POT` (si usado: `rmBase = CARGADA`)
  - `SALIDA DE ENVION + TIRON` → `SALIDA + TIRON DE ENVION` (si usado: `rmBase = ENVION`)
  - `PRES TRAS NUCA TOMA DE ARRANQUE` → `FZA TRAS NUCA TOMA DE ARRANQUE` (si usado: `rmBase = FUERZA ESTRICTA`)
  - `SENTADILLA X DEL` → `SENTADILLA X DELANTE` (si usado: `rmBase = SENTADILLA X DELANTE`)
- **Renglones con series o notas pegadas (10):**
  - `ENVION : 50%/2+2 60%/2+2 70%/2+1 80%1+1 90%/1+1×3` (si usado: `rmBase = ENVION`)
  - `ENVION:60%/3` (si usado: `rmBase = ENVION`)
  - `TIRON DE ARR :100%/3` (si usado: `rmBase = ARRANQUE`)
  - `TIRON DE ENV:` (si usado: `rmBase = ENVION`)
  - `SENTADILLA 4/3/3/2/2 (REGULA EL PESO SEGUN TE DUELA LA RODILLA)` (si usado: `rmBase = SENTADILLA`)
  - `EL BANCO PLANO HACELO ASI` (si usado: `rmBase = BANCO PLANO`)
  - Sin `rmBase`: `CARGADAS COLGADO DE POT 1 PIERNA 4/4 3/3 2/2 (PESO CONTROLABLE)`, `RECOMENDACION: DOMINADAS Y REMO EN MAQUINA AGARRE CERRADO O "V"`, `SI SOBRA TIEMPO BICEPS CON POLEA`, `Y EN VEZ DE FZA POS ESTOCADA HACE FZA CON IMPULSO`

### Qué cambia al implementar

- **Migración Flyway nueva** (correlativa después de V32/V33 del paso 16):
  - Setea `rm_base_id` solo cuando `rm_base_id IS NULL` (para no pisar personalizaciones manuales del ADMIN).
  - Setea `rm_estimado_de_id` y `rm_estimado_porcentaje` solo cuando `rm_estimado_de_id IS NULL`.
  - Borra los 15 duplicados/basura solo si `creado_por_id IS NULL` y sin uso (incluyendo referencias en `rm_base_id`, `rm_estimado_de_id` y `vocabulario_entrenador`), y asigna `rm_base_id` a los que sigan existiendo por estar en uso.
- **`src/main/resources/ejercicios.csv` y `DatosIniciales.java`:** quitar los 15 duplicados/basura del CSV y cargar los `rmBase` / `rmEstimado` en bases nuevas (en una segunda pasada tras guardar los ejercicios, o mediante columnas opcionales en `ejercicios.csv`).
- **`ResultadoPlanService.subirRM`:** si `ejercicio.getRmBase() != null`, devolver `false` sin crear `RegistroRM` ni evento `ALTA_RM`.
- **Web (`RM.tsx` / `CajonRM.tsx`):** en el selector de carga manual de `/rm`, filtrar fuera los ejercicios con `rmBaseId != null` salvo que su `id` coincida con `?cargar=<id>`.

### Verificación al implementar

- Test de migración (conservación de personalizaciones previas y casos en uso vs sin uso).
- Test de `DatosIniciales`.
- Test de API/servicio de `ResultadoPlanService` (1 rep en variante con `rmBase` no crea RM; 1 rep en principal sí).
- Tests de Vitest en `/rm` (oculta variantes con `rmBase`, mantiene excepción de `?cargar=<id>`).
- `./mvnw clean verify` en verde.

## Paso 17: RM con gráfico (T135–T138) — acordado el 2026-12-05

- **Decisión asociada:** 157 (texto en "Decisiones propuestas" de `docs/CURRENT_STATE.md`, pasos 17 a 19). Entra a `DECISIONS.md` al cerrar el paso (T138), con lo acordado acá.
- **Respuestas del usuario a las preguntas 1–4:**
  1. **Dónde va el gráfico:** dentro de cada fila de `/rm`: al abrir el ejercicio se ve el gráfico arriba de su historial.
  2. **Rango:** el jugador lo elige ("3 meses / 1 año / Todo"); por defecto, "1 año". Se recuerda en `?rango=`.
  3. **Entrenador:** pestaña nueva "RM" en `/jugadores/:id` (Plan, Progreso, RM), en solo lectura; el link de "RM nuevos" del panel `/hoy` lleva ahí.
  4. **Peso máximo de resultados en el gráfico:** no, por ahora; el gráfico muestra solo el RM.
- **Sin cambios en la API:** el gráfico sale de `GET /api/jugadores/{id}/rm` tal como está.

### T135. Funciones de rango

- `puntosEvolucion` y `recortarAlRango` (`3m`, `1a`, `todo`) en `web/src/paginas/formatoRM.ts`; la línea arranca con el RM vigente al comienzo del rango; los RM estimados no se dibujan; fechas en la zona de la API.
- **Terminado cuando:** tests de Vitest de los rangos, del punto de arranque, de un solo RM y de dos RM el mismo día.

### T136. Gráfico en `/rm`

- `GraficoRM` (`LineChart` escalonado, `curveType="stepAfter"`, kg y fecha en el tooltip) y `SegmentedControl` de rango con `?rango=` (por defecto `1a`), dentro de cada fila abierta, arriba del historial. Con un solo RM: el punto y "Cargá otro RM para ver la evolución". Carga con el chunk `graficos` (decisión 119).
- **Terminado cuando:** tests de Vitest en `rutas.test.tsx` (gráfico al abrir, cambio de rango en la URL, un solo RM).

### T137. Pestaña "RM" del entrenador

- `/jugadores/:id/rm` en `JugadorEntrenador.tsx`: la misma lista con el gráfico, sin "Cargar RM", "Editar" ni "Borrar". El link de "RM nuevos" de `/hoy` lleva ahí.
- **Terminado cuando:** tests de Vitest en `JugadorEntrenador.test.tsx` y `PanelEntrenador.test.tsx`.
