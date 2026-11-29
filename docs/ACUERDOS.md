# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## T67. Instalar la web en Android — acordado el 2026-11-29

El usuario comprobó que la sesión ya se recupera al reabrir la web en el celular. La prueba de "Instalar app" en Chrome de Android y el `sw.js` mínimo quedan para una versión futura: T67 sale del paso 9 y pasa a "Sin paso asignado" de `CURRENT_STATE.md`, sin código. No hay tarea que la implemente: el próximo `/cierre` hace ese cambio en `CURRENT_STATE.md`, suma la decisión 118 a `DECISIONS.md` y borra esta sección.

Decisión nueva:

> 118. **Instalar en Android queda para después.** T67 sale del paso 9: la sesión ya se recupera al reabrir la web en el celular, y la prueba de "Instalar app" en Chrome de Android, con el `sw.js` mínimo si hace falta (113), pasa a "Sin paso asignado". Aprobada el 2026-11-29 (con /acordar).

## T68. Ejercicios iniciales con nombre y tipo rotos — acordado el 2026-11-29

Hoy `DatosIniciales` corta cada línea de `ejercicios.csv` por coma, sin entender las comillas. De las 530 filas, 27 tienen comillas y quedan mal: las que tienen comas dentro del nombre quedan con el nombre cortado, un tipo que es un pedazo del nombre y un `video` que es otro pedazo; las que tienen `""` conservan las comillas sobrantes.

1. **Lector del CSV:** uno chico propio en `init/` (comillas, `""`, comas dentro de comillas, BOM), con tests unitarios. Sin dependencias nuevas.
2. **Carga en una sola transacción:** `@Transactional` y `saveAll`. Si una fila falla, no se carga nada y el error queda en el log. Se mantiene la condición de arranque (`count() > 3` → no carga).
3. **Migración `V22__corregir_ejercicios_iniciales.sql`:** SQL fijo, generado una vez desde el CSV, con 27 `UPDATE`. Cada uno pone `nombre`, `tipo` y `video` correctos (`video` en `NULL` si el CSV no lo trae), con el filtro `WHERE creado_por_id IS NULL AND nombre = '<roto>' AND tipo = '<roto>'`. Solo toca las filas que siguen tal como las dejó la carga rota; no cambia ids, planes, resultados ni RM.
4. **Nombres duplicados:** `ejercicio.nombre` no tiene `UNIQUE`; si queda un duplicado, el entrenador lo unifica con la herramienta que ya existe (V18). Nada especial en la migración.
5. **Tests:**
   - Lector: comas dentro de comillas, `""`, campo vacío, BOM.
   - `DatosInicialesTest`: ningún nombre con `"`, todos los tipos en `{WU, P, PLIO}`, 530 ejercicios.
   - `MigracionCorregirEjerciciosInicialesTest`: base hasta V21 con 2 o 3 filas rotas (una referida por un plan y un RM); en V22 quedan corregidas con el mismo id y las referencias intactas; una fila rota que alguien ya editó no se toca.
   - `./mvnw test` en verde.
6. **Terminado cuando:** ningún ejercicio inicial tiene comillas sobrantes ni un tipo que sea un pedazo del nombre; el filtro por tipo los encuentra; la migración pasa en una base con los datos rotos. En el servidor se comprueba después del próximo merge (T74 o uno aparte con permiso, decisión 114).

Sin decisión nueva (la 115 la cubre).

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
