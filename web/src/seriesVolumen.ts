// El campo "series × volumen" del editor (decisión 120): `3x6` son 3 series de 6 repeticiones,
// `3x30s` son 3 series de 30 segundos y `4x3+1`, 4 series de 3 + 1 repeticiones. Con
// "Por tiempo" elegido, el volumen son segundos aunque no lleve la `s`: `3x30`.

/** Lo que se entendió del campo: la cantidad de series y el volumen de cada una. */
export interface SeriesVolumen {
  series: number
  repeticiones?: number
  repeticionesParte2?: number
  segundos?: number
}

export const SERIES_MAXIMAS = 20

export const AYUDA_SERIES_VOLUMEN = 'Escribí series × volumen, por ejemplo 3x6, 3x30s o 4x3+1'

export const AYUDA_SERIES_SEGUNDOS = 'Escribí series × segundos, por ejemplo 3x30'

// Las series, una x (`x`, `X` o `×`) y el volumen: repeticiones, repeticiones + parte 2 o
// segundos. Con espacios o sin ellos.
const FORMATO = /^(\d+)\s*[xX×]\s*(\d+)\s*(?:([sS])|\+\s*(\d+))?$/

/** El campo leído, o el mensaje de error si no se entiende. porTiempo: el volumen son segundos. */
export function leerSeriesVolumen(
  texto: string,
  porTiempo = false,
): { valor: SeriesVolumen } | { error: string } {
  const ayuda = porTiempo ? AYUDA_SERIES_SEGUNDOS : AYUDA_SERIES_VOLUMEN
  const partes = FORMATO.exec(texto.trim())
  if (partes === null) {
    return { error: ayuda }
  }
  const [, series, volumen, segundos, parte2] = partes
  if (porTiempo && parte2 !== undefined) {
    return { error: ayuda }
  }
  const valor: SeriesVolumen = { series: Number(series) }
  if (segundos !== undefined || porTiempo) {
    valor.segundos = Number(volumen)
  } else {
    valor.repeticiones = Number(volumen)
    if (parte2 !== undefined) {
      valor.repeticionesParte2 = Number(parte2)
    }
  }
  if ([volumen, parte2].some((numero) => numero !== undefined && Number(numero) === 0)) {
    return { error: ayuda }
  }
  if (valor.series < 1 || valor.series > SERIES_MAXIMAS) {
    return { error: `Las series van de 1 a ${SERIES_MAXIMAS}` }
  }
  return { valor }
}

/** "3 series de 6 repeticiones", "1 serie de 30 segundos" o "4 series de 3 + 1 repeticiones". */
export function describirSeriesVolumen({ series, repeticiones, repeticionesParte2, segundos }: SeriesVolumen): string {
  const cuantas = `${series} ${series === 1 ? 'serie' : 'series'}`
  if (segundos !== undefined) {
    return `${cuantas} de ${segundos} ${segundos === 1 ? 'segundo' : 'segundos'}`
  }
  const repes = repeticionesParte2 !== undefined ? `${repeticiones} + ${repeticionesParte2}` : String(repeticiones)
  return `${cuantas} de ${repes} ${repes === '1' ? 'repetición' : 'repeticiones'}`
}

/**
 * El campo escrito para una cantidad de series con el volumen de una serie: "1x6", "1x30s" o "1x3+1".
 * Con "Por tiempo" elegido, los segundos van sin la `s`: "1x30".
 */
export function textoSeriesVolumen(
  series: number,
  volumen: { repeticiones?: number | null; repeticionesParte2?: number | null; segundos?: number | null },
  porTiempo = false,
): string {
  if (volumen.segundos != null) {
    return `${series}x${volumen.segundos}${porTiempo ? '' : 's'}`
  }
  const parte2 = volumen.repeticionesParte2 != null ? `+${volumen.repeticionesParte2}` : ''
  return `${series}x${volumen.repeticiones ?? ''}${parte2}`
}
