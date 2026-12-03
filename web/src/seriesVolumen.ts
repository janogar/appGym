// El campo "series × volumen" del editor (decisiones 120 y 150): `3x6` son 3 series de 6
// repeticiones, `3x30s` son 3 series de 30 segundos, `3x5m` / `3x5min` son 3 series de 5 minutos,
// `3x1m30s` son 3 series de 1 min 30 s y `4x3+1`, 4 series de 3 + 1 repeticiones. Con "Por tiempo"
// elegido, el volumen son segundos aunque no lleve la `s`: `3x30`.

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

// Las series, una x (`x`, `X` o `×`) y el volumen: tiempo (30s, 5m, 5min, 1m30s), repeticiones
// o repeticiones + parte 2. Con espacios o sin ellos.
const FORMATO = /^(\d+)\s*[xX×]\s*(?:(\d+)\s*(?:(min|m)(?:\s*(\d+)\s*s)?|(s))|(\d+)(?:\s*\+\s*(\d+))?)$/i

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
  const [, series, valorTiempo, minutos, segundosDeMinutos, segundosSolos, volumen, parte2] = partes
  if (porTiempo && parte2 !== undefined) {
    return { error: ayuda }
  }
  if (
    [valorTiempo, segundosDeMinutos, volumen, parte2].some((numero) => numero !== undefined && Number(numero) === 0)
  ) {
    return { error: ayuda }
  }
  const valor: SeriesVolumen = { series: Number(series) }
  if (minutos !== undefined) {
    valor.segundos = Number(valorTiempo) * 60 + (segundosDeMinutos === undefined ? 0 : Number(segundosDeMinutos))
  } else if (segundosSolos !== undefined) {
    valor.segundos = Number(valorTiempo)
  } else if (porTiempo) {
    valor.segundos = Number(volumen)
  } else {
    valor.repeticiones = Number(volumen)
    if (parte2 !== undefined) {
      valor.repeticionesParte2 = Number(parte2)
    }
  }
  if (valor.series < 1 || valor.series > SERIES_MAXIMAS) {
    return { error: `Las series van de 1 a ${SERIES_MAXIMAS}` }
  }
  return { valor }
}

/** "3 series de 6 repeticiones", "1 serie de 30 segundos", "1 serie de 5 minutos" o "4 series de 3 + 1 repeticiones". */
export function describirSeriesVolumen({ series, repeticiones, repeticionesParte2, segundos }: SeriesVolumen): string {
  const cuantas = `${series} ${series === 1 ? 'serie' : 'series'}`
  if (segundos !== undefined) {
    if (segundos < 60) {
      return `${cuantas} de ${segundos} ${segundos === 1 ? 'segundo' : 'segundos'}`
    }
    const minutos = Math.floor(segundos / 60)
    const resto = segundos % 60
    const textoMinutos = `${minutos} ${minutos === 1 ? 'minuto' : 'minutos'}`
    if (resto === 0) {
      return `${cuantas} de ${textoMinutos}`
    }
    return `${cuantas} de ${textoMinutos} y ${resto} ${resto === 1 ? 'segundo' : 'segundos'}`
  }
  const repes = repeticionesParte2 !== undefined ? `${repeticiones} + ${repeticionesParte2}` : String(repeticiones)
  return `${cuantas} de ${repes} ${repes === '1' ? 'repetición' : 'repeticiones'}`
}

/**
 * El campo escrito para una cantidad de series con el volumen de una serie: "1x6", "1x30s",
 * "1x5m", "1x1m30s" o "1x3+1". Con "Por tiempo" elegido, los segundos debajo de 60 van sin la `s`: "1x30".
 */
export function textoSeriesVolumen(
  series: number,
  volumen: { repeticiones?: number | null; repeticionesParte2?: number | null; segundos?: number | null },
  porTiempo = false,
): string {
  if (volumen.segundos != null) {
    if (volumen.segundos >= 60) {
      const minutos = Math.floor(volumen.segundos / 60)
      const resto = volumen.segundos % 60
      return resto === 0 ? `${series}x${minutos}m` : `${series}x${minutos}m${resto}s`
    }
    return `${series}x${volumen.segundos}${porTiempo ? '' : 's'}`
  }
  const parte2 = volumen.repeticionesParte2 != null ? `+${volumen.repeticionesParte2}` : ''
  return `${series}x${volumen.repeticiones ?? ''}${parte2}`
}
