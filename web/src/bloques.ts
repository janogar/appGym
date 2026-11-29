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
