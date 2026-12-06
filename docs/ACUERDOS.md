# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## Paso 17: RM con gráfico (T135–T138) — acordado el 2026-12-05

- **Decisión asociada:** 157 (texto en "Decisiones propuestas" de `docs/CURRENT_STATE.md`, pasos 17 a 19). Entra a `DECISIONS.md` al cerrar el paso (T138), con lo acordado acá.
- **Respuestas del usuario a las preguntas 1–4:**
  1. **Dónde va el gráfico:** dentro de cada fila de `/rm`: al abrir el ejercicio se ve el gráfico arriba de su historial.
  2. **Rango:** el jugador lo elige ("3 meses / 1 año / Todo"); por defecto, "1 año". Se recuerda en `?rango=`.
  3. **Entrenador:** pestaña nueva "RM" en `/jugadores/:id` (Plan, Progreso, RM), en solo lectura; el link de "RM nuevos" del panel `/hoy` lleva ahí.
  4. **Peso máximo de resultados en el gráfico:** no, por ahora; el gráfico muestra solo el RM.
- **Sin cambios en la API:** el gráfico sale de `GET /api/jugadores/{id}/rm` tal como está.

### T136. Gráfico en `/rm`

- `GraficoRM` (`LineChart` escalonado, `curveType="stepAfter"`, kg y fecha en el tooltip) y `SegmentedControl` de rango con `?rango=` (por defecto `1a`), dentro de cada fila abierta, arriba del historial. Con un solo RM: el punto y "Cargá otro RM para ver la evolución". Carga con el chunk `graficos` (decisión 119).
- **Terminado cuando:** tests de Vitest en `rutas.test.tsx` (gráfico al abrir, cambio de rango en la URL, un solo RM).

### T137. Pestaña "RM" del entrenador

- `/jugadores/:id/rm` en `JugadorEntrenador.tsx`: la misma lista con el gráfico, sin "Cargar RM", "Editar" ni "Borrar". El link de "RM nuevos" de `/hoy` lleva ahí.
- **Terminado cuando:** tests de Vitest en `JugadorEntrenador.test.tsx` y `PanelEntrenador.test.tsx`.
