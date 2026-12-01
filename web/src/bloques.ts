// Los bloques de ejercicios combinados (decisión 121): los ejercicios seguidos que van
// combinados con el anterior se hacen juntos y se ven dentro de un mismo recuadro.

/** Los ejercicios del día agrupados en bloques, en orden: [[1, 2], [3], …]. */
export function agruparEnBloques<T extends { combinadoConAnterior?: boolean | null }>(ejercicios: T[]): T[][] {
  const bloques: T[][] = []
  ejercicios.forEach((ejercicio, i) => {
    const anterior = bloques.at(-1)
    if (i === 0 || !ejercicio.combinadoConAnterior || anterior === undefined) {
      bloques.push([ejercicio])
    } else {
      anterior.push(ejercicio)
    }
  })
  return bloques
}

/**
 * Posición destino (1..N) al subir o bajar un ejercicio desde su bloque: dentro del bloque
 * avanza de a uno; en el borde o suelto salta el bloque vecino entero (decisión 135).
 */
export function destinosAlMover<T>(
  bloques: T[][],
  indiceBloque: number,
  indiceEnBloque: number,
): { subir: number | null; bajar: number | null } {
  let inicio = 0
  for (let i = 0; i < indiceBloque; i++) {
    inicio += bloques[i].length
  }
  const bloque = bloques[indiceBloque]
  const pos = inicio + indiceEnBloque + 1

  let subir: number | null = null
  if (indiceEnBloque > 0) {
    subir = pos - 1
  } else if (indiceBloque > 0) {
    subir = inicio - bloques[indiceBloque - 1].length + 1
  }

  let bajar: number | null = null
  if (indiceEnBloque < bloque.length - 1) {
    bajar = pos + 1
  } else if (indiceBloque < bloques.length - 1) {
    const finBloqueSiguiente = inicio + bloque.length - 1 + bloques[indiceBloque + 1].length
    bajar = finBloqueSiguiente + 1
  }

  return { subir, bajar }
}
