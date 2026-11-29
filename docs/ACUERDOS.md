# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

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
