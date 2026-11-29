# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## T70. No reintentar los 4xx — acordado el 2026-11-29

Hoy `main.tsx` crea `new QueryClient()` sin opciones: TanStack reintenta 3 veces con espera creciente cualquier error.

1. **Qué se reintenta:** `reintentar(fallos, error)` en `web/src/api/errores.ts`. Un `ErrorApi` con status 400–499 → `false`; el status 0 (sin red), los 5xx y cualquier otro error, hasta 3 veces como hoy. El 408 y el 429 no tienen excepción (la API no los devuelve).
2. **Dónde:** `crearQueryClient()` en `web/src/api/`, con `defaultOptions.queries.retry: reintentar`; la usa `main.tsx`. Las mutaciones quedan como están (sin reintentos). Los tests que ya ponen `retry: false` no se tocan.
3. **El 401:** sin cambios. `cliente.ts` ya hace el refresh antes; si falla, el 401 que queda no se reintenta.
4. **Tests de Vitest:**
   - `reintentar`: 400, 403 y 404 → `false`; 0, 500 y 503 → `true` mientras `fallos < 3`, `false` en el cuarto.
   - Con `crearQueryClient()` y un `fetch` simulado: un 403 queda en error después de un solo pedido; un 503 vuelve a pedir.
   - `./mvnw verify` en verde.
5. **Terminado cuando:** un 403 o un 404 se muestra sin esperar reintentos, con test.

Sin decisión nueva (la 115 la cubre).
