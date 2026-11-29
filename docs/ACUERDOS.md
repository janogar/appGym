# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## T73. Dividir el bundle por rutas — acordado el 2026-11-29

- **Cómo:** `lazy` de React Router en cada página de `rutas.tsx`, para que cada una sea su propio chunk. `ProveedorSesion`, `RequiereSesion`, `Marco`, `Login` y `NoEncontrada` se cargan desde el inicio. `recharts` y `@mantine/charts` quedan solo en el chunk del progreso.
- **Si el chunk principal sigue pasando los 500 kB:** sacar React y Mantine a chunks aparte con la opción de Vite 8. No se sube `chunkSizeWarningLimit`.
- **Chunk viejo después de un deploy:** `main.tsx` escucha `vite:preloadError` y recarga la página una vez (`index.html` tiene `no-store`). Una marca en `sessionStorage` evita el bucle: si vuelve a fallar, se muestra el error.
- **Sin indicador nuevo** mientras baja un chunk: React Router mantiene la página anterior hasta que la nueva está lista.
- **Tests:** los que renderizan con `rutas` pueden pasar a esperar la página (`findBy…`), sin cambiar lo que comprueban. Un test nuevo de `vite:preloadError` comprueba que recarga una vez y no dos.
- **Terminado cuando:** `./mvnw verify` en verde y el log de `vite build` sin el aviso de 500 kB. El tamaño del chunk principal y el del progreso quedan anotados en `CURRENT_STATE.md`. Se prueba a mano con la app compilada que el login, el plan, el progreso con gráficos y el editor cargan.
- **Fuera de alcance:** `SpaConfig` y la caché de T75.
- **Decisión nueva 119. Bundle dividido por páginas.** "La web carga cada página en su propio chunk (`lazy` de React Router), y React y Mantine van en chunks aparte, así que los gráficos solo bajan en el progreso. No se sube el límite de 500 kB de Vite. Si un chunk ya no existe porque hubo un deploy con la app abierta, la web recarga la página una vez para traer el `index.html` nuevo."

## T77. Buscador de ejercicios por palabras — acordado el 2026-11-29

- **Filtro compartido en `web/src/busqueda.ts`:**
  - `normalizar(texto)`: sin tildes ni mayúsculas.
  - `coincide(texto, busqueda)`: parte la búsqueda en palabras y exige todas, en cualquier orden y dentro de las palabras ("caj" encuentra "cajón").
  - `filtroEjercicios`: el `filter` de Mantine que usa `coincide` y respeta los grupos del historial.
- **Busca solo en el nombre**, no en el tipo.
- **Dónde:**
  - Los `Select` de ejercicios: alta de RM (`CajonRM`), historial (`HistorialEjercicio`), y ejercicio y ejercicio base del editor (`EditorPlantilla`, también en el plan asignado).
  - El buscador de `/ejercicios`: `Ejercicios.tsx` usa el `normalizar` y el `coincide` compartidos.
  - `Usuarios`, `Auditoria` y `AsignarPlantilla` no se tocan (limpieza interna, 115).
- **Hasta 20 resultados** (`limit` de Mantine sobre lo ya filtrado). Con la búsqueda vacía, se muestran los primeros por orden alfabético.
- **El tipo al lado:** las opciones suman `tipo` y un `renderOption` compartido muestra el tipo atenuado a la derecha del nombre. Sin tipo, solo el nombre. El valor elegido muestra solo el nombre.
- **Orden:** el alfabético de hoy, sin ranking.
- **Terminado cuando:**
  - `busqueda.test.ts` cubre tildes y mayúsculas, el orden de las palabras ("activacion cajon" y "cajon activacion"), una palabra que falta, espacios de más y la búsqueda vacía.
  - Un test de Vitest por lugar (alta de RM, historial, editor de plantilla, editor del plan asignado y `/ejercicios`) escribe "cajon activacion" y ve solo los ejercicios con las dos palabras y su tipo al lado. También comprueba el límite de 20.
  - `./mvnw verify` en verde.
  - La API no cambia.
- Sin decisión nueva: la regla es la de la 116.

## T78. Varias series de una vez — acordado el 2026-11-29

- **El campo "Series × volumen":**
  - `3x6` son 3 series de 6 repeticiones, `3x30s` son 3 series de 30 segundos y `4x3+1` son 4 series de 3 + 1.
  - Acepta `x`, `X` o `×`, con espacios o sin ellos. Las series van de 1 a 20, y el número de series es obligatorio (`6` solo da error).
  - Debajo se lee lo que entendió ("3 series de 6 repeticiones").
  - Si no lo entiende: "Escribí series × volumen, por ejemplo 3x6, 3x30s o 4x3+1".
- **"+ Ejercicio":** el campo reemplaza a "Cantidad de series" y a los campos de volumen. La carga queda igual y vale para todas. Se sigue mandando en el mismo POST.
- **Ejercicio existente:**
  - "+ Serie" sigue copiando la última serie con un clic.
  - Al lado se suma "+ Varias", que abre un cajón con el campo y la carga, precargados con la última serie (por ejemplo `1x6` al 75 %).
  - Si el ejercicio no tiene series, "+ Serie" abre ese mismo cajón.
  - Editar una serie sigue con el formulario de una serie.
- **API:** endpoints nuevos.
  - `POST /api/plantillas/{id}/ejercicios/{ejercicioId}/series/varias`
  - `POST /api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/series/varias`

  Cada uno:
  - Recibe `{series: [Serie…]}`, de 1 a 20, cada una con las reglas de carga del alta (70).
  - Las agrega al final, todas o ninguna, y devuelve 201 con la plantilla o el plan completo.
  - Tiene los permisos y errores del POST de una serie: 400, 403, 404 y 409.
  - Una lista vacía o de más de 20 da 400.

  El POST de una serie no cambia.
- **Terminado cuando:**
  - `seriesVolumen.test.ts` cubre `3x6`, `3X6`, `3 × 6`, `3x30s`, `4x3+1`, `0x6`, `21x6`, `3x0`, `3x`, `x6` y texto suelto.
  - Tests de Vitest prueban que `3x6` crea 3 series de 6 en "+ Ejercicio" y en "+ Varias", en la plantilla y en el plan asignado, y que "+ Serie" sigue copiando la última con un clic.
  - Tests de API y de servicio de los dos endpoints: 201 con las series al final; 400 con 0 o 21 series o con una serie inválida (y no se agrega ninguna); 403, 404 y 409 como el POST de una serie.
  - `esquema.ts` se regenera.
  - `./mvnw verify` en verde.
- **Decisión nueva 120. Varias series de una vez.** "En el editor de plantillas y del plan asignado, un campo 'series × volumen' (`3x6`, `3x30s`, `4x3+1`, de 1 a 20 series) reemplaza a la cantidad y al volumen al agregar un ejercicio, y '+ Varias' agrega series iguales a un ejercicio existente, precargadas con la última; '+ Serie' sigue copiando la última. `POST …/ejercicios/{ejercicioId}/series/varias`, en la plantilla y en el plan asignado, recibe `{series}` (1 a 20, con las reglas de carga del alta), las agrega al final todas o ninguna y devuelve 201 con el recurso completo, con los permisos y errores del POST de una serie."
