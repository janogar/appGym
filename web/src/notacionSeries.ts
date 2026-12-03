// La notación escrita de las series de un ejercicio (decisión 138): partes que se suman en orden.
//
//   4x50%        1 serie de 4 repeticiones al 50 % (repeticiones × carga, pegados)
//   3x2 80%      3 series de 2 al 80 % (series × repeticiones, y después la carga)
//   3+1 50%      1 serie combinada 3 + 1 al 50 %
//   2x2+1 70%    2 series de 2 + 1 al 70 %
//   max 70%      1 serie al máximo de repeticiones; 3xmax 60%, 3
//   4x40kg       1 serie de 4 con 40 kg; 3x5 60kg, 3 series de 5 con 60 kg
//   3x30s        3 series de 30 segundos
//   5m / 5min    1 serie de 5 minutos; 1m30s, 1 serie de 1 min 30 s; 3x5m, 3 series de 5 min
//   3x6          3 series de 6 sin carga
//   "pausa"      al final, entre comillas: la observación del ejercicio
//
// El % es obligatorio para el porcentaje. Se aceptan mayúsculas, espacios de más y coma decimal.

import { describirSeriesVolumen, SERIES_MAXIMAS } from './seriesVolumen'

export const PORCENTAJE_MAXIMO = 115

export const EJEMPLO_NOTACION = '4x50% 3x60% 2x70% 2x2 80%'

/** Una serie leída de la notación; sin porcentaje ni kilos, va sin carga. */
export interface SerieNotada {
  repeticiones?: number
  repeticionesParte2?: number
  segundos?: number
  alMaximo?: boolean
  porcentaje?: number
  kilos?: number
}

/** Una parte de la línea: cuántas series iguales y cómo es cada una. */
export interface ParteNotada {
  cantidad: number
  serie: SerieNotada
}

export interface Notacion {
  partes: ParteNotada[]
  /** Lo que estaba entre comillas; vacío si las comillas estaban vacías. Sin comillas, no está. */
  observacion?: string
}

/** Las series de la línea, una por una y en orden. */
export function seriesDeNotacion(notacion: Notacion): SerieNotada[] {
  return notacion.partes.flatMap((parte) => Array.from({ length: parte.cantidad }, () => ({ ...parte.serie })))
}

const COMILLAS_ABREN = /["“]/
const COMILLAS_CIERRAN = /["”]/

// Volumen, con o sin cantidad de series: max, 6, 3+1, 30s, 5m, 5min, 1m30s, 3xmax, 3x6, 2x2+1, 3x30s, 3x5m.
const VOLUMEN = /^(?:(\d+)x)?(?:(max)|(\d+)(?:min|m)(?:(\d+)s)?|(\d+)s|(\d+)(?:\+(\d+))?)$/
// Repeticiones × carga pegadas: 4x50%, 4x40kg.
const PEGADO = /^(\d+)x(\d+(?:\.\d+)?)(%|kg)$/
// Una carga suelta: 80%, 60kg.
const CARGA = /^(\d+(?:\.\d+)?)(%|kg)$/
// Un número sin unidad: 80 o 80.5.
const NUMERO_SOLO = /^\d+(?:\.\d+)?$/

type Leido<T> = { valor: T } | { error: string }

/** La línea leída, o el mensaje de error que dice qué no entendió. */
export function leerNotacion(texto: string): Leido<Notacion> {
  let series = texto.trim()
  let observacion: string | undefined
  const abre = series.search(COMILLAS_ABREN)
  if (abre >= 0) {
    const resto = series.slice(abre + 1)
    const cierra = resto.search(COMILLAS_CIERRAN)
    if (cierra < 0) {
      return { error: 'Faltan las comillas que cierran la observación' }
    }
    if (resto.slice(cierra + 1).trim() !== '') {
      return { error: 'La observación va al final: después de las comillas no puede ir nada' }
    }
    observacion = resto.slice(0, cierra).trim()
    series = series.slice(0, abre).trim()
  }
  if (series === '') {
    return { error: `Escribí las series, por ejemplo ${EJEMPLO_NOTACION}` }
  }

  const fichas = normalizar(series).split(' ')
  const partes: ParteNotada[] = []
  // Texto de la última parte y si ya tiene carga, para pegarle la que venga después.
  let anterior: { texto: string; conCarga: boolean } | null = null
  for (const ficha of fichas) {
    const pegado = PEGADO.exec(ficha)
    if (pegado !== null) {
      const [, repeticiones, valor, unidad] = pegado
      const serie: SerieNotada = { repeticiones: Number(repeticiones) }
      const error = conCarga(serie, Number(valor), unidad, ficha)
      if (error !== null) {
        return { error }
      }
      partes.push({ cantidad: 1, serie })
      anterior = { texto: ficha, conCarga: true }
      continue
    }
    const carga = CARGA.exec(ficha)
    if (carga !== null) {
      if (anterior === null || anterior.conCarga) {
        return { error: `“${ficha}” sin series antes: ¿qué series van con esa carga?` }
      }
      const [, valor, unidad] = carga
      const error = conCarga(partes[partes.length - 1].serie, Number(valor), unidad, `${anterior.texto} ${ficha}`)
      if (error !== null) {
        return { error }
      }
      anterior = { texto: `${anterior.texto} ${ficha}`, conCarga: true }
      continue
    }
    if (NUMERO_SOLO.test(ficha)) {
      if (anterior !== null && !anterior.conCarga) {
        return { error: `“${anterior.texto} ${ficha}” sin %: ¿falta el %?` }
      }
      return { error: `“${ficha}” solo no se entiende: escribí series x repeticiones, por ejemplo 1x${ficha}` }
    }
    const volumen = VOLUMEN.exec(ficha)
    if (volumen === null) {
      return { error: `No entendí “${ficha}”: escribí, por ejemplo, 3x2 80%, 4x40kg, 3x30s o max 70%` }
    }
    const [, cantidadTexto, maximo, minutos, segundosMin, segundos, repeticiones, parte2] = volumen
    const cantidad = cantidadTexto === undefined ? 1 : Number(cantidadTexto)
    if (cantidad < 1) {
      return { error: `“${ficha}” tiene 0 series` }
    }
    if ([minutos, segundosMin].some((n) => n !== undefined && Number(n) === 0)) {
      return { error: `“${ficha}” tiene un 0: las repeticiones, los minutos y los segundos van desde 1` }
    }
    const serie: SerieNotada = {}
    if (maximo !== undefined) {
      serie.alMaximo = true
    } else if (minutos !== undefined) {
      serie.segundos = Number(minutos) * 60 + (segundosMin === undefined ? 0 : Number(segundosMin))
    } else if (segundos !== undefined) {
      serie.segundos = Number(segundos)
    } else {
      serie.repeticiones = Number(repeticiones)
      if (parte2 !== undefined) {
        serie.repeticionesParte2 = Number(parte2)
      }
    }
    if ([serie.repeticiones, serie.repeticionesParte2, serie.segundos].some((n) => n === 0)) {
      return { error: `“${ficha}” tiene un 0: las repeticiones y los segundos van desde 1` }
    }
    partes.push({ cantidad, serie })
    anterior = { texto: ficha, conCarga: false }
  }

  const total = partes.reduce((suma, parte) => suma + parte.cantidad, 0)
  if (total > SERIES_MAXIMAS) {
    return { error: `Son ${total} series: van hasta ${SERIES_MAXIMAS}` }
  }
  return { valor: observacion === undefined ? { partes } : { partes, observacion } }
}

// Minúsculas, × como x, coma decimal como punto, y sin los espacios de más alrededor de x y +
// ni entre el número y su unidad, para que cada parte quede en una sola ficha.
function normalizar(texto: string): string {
  return texto
    .toLowerCase()
    .replace(/×/g, 'x')
    .replace(/(\d),(\d)/g, '$1.$2')
    .replace(/(\d)\s*x\s*(?=\d|max)/g, '$1x')
    .replace(/\s*\+\s*/g, '+')
    .replace(/(\d)\s+(%|kg|min|m|s)(?=\s|$)/g, '$1$2')
    .replace(/\s+/g, ' ')
    .trim()
}

function conCarga(serie: SerieNotada, valor: number, unidad: string, texto: string): string | null {
  if (unidad === '%') {
    if (valor <= 0 || valor > PORCENTAJE_MAXIMO) {
      return `“${texto}”: el % va de más de 0 a ${PORCENTAJE_MAXIMO}`
    }
    serie.porcentaje = valor
  } else {
    if (valor <= 0) {
      return `“${texto}”: los kilos van desde más de 0`
    }
    serie.kilos = valor
  }
  return null
}

const DECIMAL = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2, useGrouping: false })

function numero(valor: number): string {
  return DECIMAL.format(valor)
}

/** "1 serie de 4 repeticiones al 50 %", "3 series al máximo con 40 kg" o "3 series de 6 repeticiones sin carga". */
export function describirParte({ cantidad, serie }: ParteNotada): string {
  let volumen: string
  if (serie.alMaximo) {
    volumen = `${cantidad} ${cantidad === 1 ? 'serie' : 'series'} al máximo`
  } else {
    volumen = describirSeriesVolumen({
      series: cantidad,
      repeticiones: serie.repeticiones,
      repeticionesParte2: serie.repeticionesParte2,
      segundos: serie.segundos,
    })
  }
  if (serie.porcentaje !== undefined) {
    return `${volumen} al ${numero(serie.porcentaje)} %`
  }
  if (serie.kilos !== undefined) {
    return `${volumen} con ${numero(serie.kilos)} kg`
  }
  return `${volumen} sin carga`
}

/** Lo que una serie guardada tiene de notación (sin ejercicio base). */
export interface SerieParaEscribir {
  tipoCarga: 'PORCENTAJE_RM' | 'KILOS_FIJOS' | 'SIN_CARGA'
  repeticiones?: number | null
  repeticionesParte2?: number | null
  segundos?: number | null
  alMaximo?: boolean
  porcentaje?: number | null
  kilos?: number | null
}

/**
 * La línea ya escrita de unas series: junta las seguidas iguales (`3x2 80%`) y pega la carga a
 * una serie sola de repeticiones (`4x50%`). Leerla de vuelta da las mismas series.
 */
export function escribirNotacion(series: SerieParaEscribir[]): string {
  const grupos: { cantidad: number; clave: string; serie: SerieParaEscribir }[] = []
  for (const serie of series) {
    const clave = claveDe(serie)
    const ultimo = grupos.at(-1)
    if (ultimo !== undefined && ultimo.clave === clave) {
      ultimo.cantidad++
    } else {
      grupos.push({ cantidad: 1, clave, serie })
    }
  }
  return grupos.map(({ cantidad, serie }) => escribirParte(cantidad, serie)).join(' ')
}

function cargaDe(serie: SerieParaEscribir): string {
  if (serie.tipoCarga === 'PORCENTAJE_RM' && serie.porcentaje != null) {
    return `${numero(serie.porcentaje)}%`
  }
  if (serie.tipoCarga === 'KILOS_FIJOS' && serie.kilos != null) {
    return `${numero(serie.kilos)}kg`
  }
  return ''
}

function volumenDe(serie: SerieParaEscribir): string {
  if (serie.alMaximo) {
    return 'max'
  }
  if (serie.segundos != null) {
    return serie.segundos > 0 && serie.segundos % 60 === 0 ? `${serie.segundos / 60}m` : `${serie.segundos}s`
  }
  return `${serie.repeticiones ?? ''}${serie.repeticionesParte2 != null ? `+${serie.repeticionesParte2}` : ''}`
}

function claveDe(serie: SerieParaEscribir): string {
  return `${volumenDe(serie)} ${cargaDe(serie)}`
}

function escribirParte(cantidad: number, serie: SerieParaEscribir): string {
  const volumen = volumenDe(serie)
  const carga = cargaDe(serie)
  const simple = !serie.alMaximo && serie.segundos == null && serie.repeticionesParte2 == null
  if (cantidad === 1 && simple && carga !== '') {
    return `${volumen}x${carga}`
  }
  // Un número solo no se lee como serie: una sola de repeticiones va con 1x.
  const conCantidad = cantidad > 1 || (simple && !serie.alMaximo)
  const parte = conCantidad ? `${cantidad}x${volumen}` : volumen
  return carga === '' ? parte : `${parte} ${carga}`
}
