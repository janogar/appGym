// "Importar escritura" de un día (decisiones 139 y 151): un ejercicio por renglón, con su nombre y
// sus series en la notación de la 138. Un renglón "Bloque" abre un bloque; "Bloque X3" abre uno
// de 3 vueltas con una sola serie por renglón. Los siguientes entran en él hasta una línea en
// blanco o el siguiente "Bloque". Fuera de un bloque, las líneas en blanco no cuentan.

import { agruparEnBloques } from './bloques'
import { normalizar } from './busqueda'
import { escribirNotacion, leerNotacion, type Notacion, type SerieParaEscribir } from './notacionSeries'
import { SERIES_MAXIMAS } from './seriesVolumen'

export const EJEMPLO_DIA = `Arranque 4x50% 3x60% 2x70% 2x2 80%
Envión 3+1 50% 2+2 60%
Clean pull max 70%

Bloque
Sentadilla 5x5 75%
Remo con barra 3x8 40kg
Plancha 3x30s

Bloque X4
Saltos al cajón 5
Abdominales 15`

/** Un renglón de ejercicio del texto, ya separado en nombre y series. */
export interface RenglonEscrito {
  /** Índice de la línea en el texto (desde 0), para pasarle al texto lo que se elija. */
  linea: number
  nombre: string
  /** Lo que sigue al nombre tal como se escribió: las series y la observación. */
  resto: string
  /** Va en el mismo bloque que el renglón anterior. */
  combinadoConAnterior: boolean
  /** Vueltas del bloque cuando se escribió con `Bloque XN`. */
  vueltas?: number
  lectura: { notacion: Notacion } | { error: string }
}

const ENCABEZADO_BLOQUE = /^bloque(?:\s+[x×]\s*(\d+))?$/
// Una sola serie escrita con repeticiones sin "1x" dentro de Bloque XN: 10, 10 "pausa", 10 20kg, 5 75%.
const REPES_SOLAS = /^\d+(?:\s+\d+(?:[.,]\d+)?\s*(?:%|kg))?(?:\s*["“].*)?$/i
const COMILLAS = /["“]/
// El primer número o "max" de un renglón, donde suelen empezar las series.
const PRIMER_NUMERO = /^(?:\d|max)/i

type EncabezadoBloque = { vueltas?: number } | { error: string }

function leerEncabezadoBloque(linea: string): EncabezadoBloque | null {
  const match = ENCABEZADO_BLOQUE.exec(normalizar(linea.trim()))
  if (match === null) {
    return null
  }
  if (match[1] === undefined) {
    return {}
  }
  const vueltas = Number(match[1])
  if (vueltas < 1 || vueltas > SERIES_MAXIMAS) {
    return { error: `Las vueltas de un Bloque X van de 1 a ${SERIES_MAXIMAS}` }
  }
  return { vueltas }
}

function leerCorte(texto: string, conVueltas: boolean) {
  const leido = leerNotacion(texto)
  if ('valor' in leido) {
    return leido
  }
  if (conVueltas && REPES_SOLAS.test(texto)) {
    const conUnaSerie = leerNotacion(`1x${texto}`)
    if ('valor' in conUnaSerie) {
      return conUnaSerie
    }
    return { error: conUnaSerie.error.replace('“1x', '“') }
  }
  return leido
}

/**
 * El nombre y las series de un renglón: el nombre es lo anterior al primer punto desde el cual
 * el resto es una notación válida ("Press 2 manos 3x5 60kg" da "Press 2 manos"). Si ningún corte
 * se lee, el error es el del corte en el primer número o "max".
 */
export function separarRenglon(
  linea: string,
  vueltas?: number,
): Omit<RenglonEscrito, 'linea' | 'combinadoConAnterior'> {
  const texto = linea.trim()
  const comillas = texto.search(COMILLAS)
  const hasta = comillas < 0 ? texto.length : comillas
  // Los cortes posibles: el comienzo de cada palabra después de la primera, antes de las comillas.
  const cortes: number[] = []
  for (let i = 1; i <= hasta && i < texto.length; i++) {
    if (/\s/.test(texto[i - 1]) && !/\s/.test(texto[i])) {
      cortes.push(i)
    }
  }
  const conVueltas = vueltas !== undefined
  for (const corte of cortes) {
    const resto = texto.slice(corte)
    const leido = leerCorte(resto, conVueltas)
    if ('valor' in leido) {
      if (conVueltas) {
        const total = leido.valor.partes.reduce((suma, parte) => suma + parte.cantidad, 0)
        if (total !== 1) {
          return {
            nombre: texto.slice(0, corte).trim(),
            resto,
            lectura: { error: `Dentro de un Bloque X${vueltas} va una serie por renglón` },
          }
        }
        return {
          nombre: texto.slice(0, corte).trim(),
          resto,
          lectura: {
            notacion: { ...leido.valor, partes: [{ cantidad: vueltas, serie: leido.valor.partes[0].serie }] },
          },
        }
      }
      return { nombre: texto.slice(0, corte).trim(), resto, lectura: { notacion: leido.valor } }
    }
    if (conVueltas && leido.error.includes('sin %')) {
      break
    }
  }
  const enNumero = cortes.find((corte) => PRIMER_NUMERO.test(texto.slice(corte)))
  if (enNumero === undefined) {
    return { nombre: texto, resto: '', lectura: { error: 'Faltan las series, por ejemplo 3x5 75%' } }
  }
  const leido = leerCorte(texto.slice(enNumero), conVueltas)
  return {
    nombre: texto.slice(0, enNumero).trim(),
    resto: texto.slice(enNumero),
    lectura: { error: 'error' in leido ? leido.error : 'No se entienden las series' },
  }
}

/** Los renglones de ejercicio del texto, en orden, con su bloque. */
export function leerEscritura(texto: string): RenglonEscrito[] {
  const renglones: RenglonEscrito[] = []
  let enBloque = false
  // Si el próximo renglón del bloque es el primero (no va combinado con el anterior).
  let primeroDelBloque = false
  let vueltasBloque: number | undefined = undefined
  texto.split('\n').forEach((linea, indice) => {
    if (linea.trim() === '') {
      enBloque = false
      vueltasBloque = undefined
      return
    }
    const encabezado = leerEncabezadoBloque(linea)
    if (encabezado !== null) {
      if ('error' in encabezado) {
        renglones.push({
          linea: indice,
          nombre: linea.trim(),
          resto: '',
          combinadoConAnterior: false,
          lectura: { error: encabezado.error },
        })
        enBloque = false
        vueltasBloque = undefined
        return
      }
      enBloque = true
      primeroDelBloque = true
      vueltasBloque = encabezado.vueltas
      return
    }
    renglones.push({
      linea: indice,
      combinadoConAnterior: enBloque && !primeroDelBloque,
      ...(vueltasBloque !== undefined ? { vueltas: vueltasBloque } : {}),
      ...separarRenglon(linea, vueltasBloque),
    })
    primeroDelBloque = false
  })
  return renglones
}

/** El texto con otro nombre en la línea dada, conservando sus series como se escribieron. */
export function conNombre(texto: string, linea: number, nombre: string): string {
  const lineas = texto.split('\n')
  const resto =
    leerEscritura(texto).find((renglon) => renglon.linea === linea)?.resto ??
    separarRenglon(lineas[linea] ?? '').resto
  lineas[linea] = resto === '' ? nombre : `${nombre} ${resto}`
  return lineas.join('\n')
}

/** Lo que un ejercicio del día tiene de escritura. */
export interface EjercicioParaEscribir {
  ejercicioNombre: string
  observacion?: string | null
  combinadoConAnterior?: boolean
  series: SerieParaEscribir[]
}

function escribirUnaSerie(serie: SerieParaEscribir): string {
  return escribirNotacion([serie]).replace(/^1x(\d+)$/, '$1')
}

export function vueltasDeBloque(bloque: EjercicioParaEscribir[]): number | null {
  if (bloque.length < 2) {
    return null
  }
  const vueltas = bloque[0].series.length
  if (vueltas < 2) {
    return null
  }
  const todasIguales = bloque.every((ejercicio) => {
    if (ejercicio.series.length !== vueltas) {
      return false
    }
    const primera = escribirUnaSerie(ejercicio.series[0])
    return ejercicio.series.every((serie) => escribirUnaSerie(serie) === primera)
  })
  return todasIguales ? vueltas : null
}

function renglonDe(ejercicio: EjercicioParaEscribir, unaSerie = false): string {
  const seriesTexto = unaSerie ? escribirUnaSerie(ejercicio.series[0]) : escribirNotacion(ejercicio.series)
  const partes = [ejercicio.ejercicioNombre, seriesTexto]
  if (ejercicio.observacion != null && ejercicio.observacion !== '') {
    partes.push(`"${ejercicio.observacion}"`)
  }
  return partes.filter((parte) => parte !== '').join(' ')
}

/**
 * El día pasado a texto: cada ejercicio en su renglón (nombre, series y observación entre
 * comillas) y cada bloque con su renglón "Bloque" (o "Bloque XN" si tienen N series iguales),
 * entre líneas en blanco.
 */
export function escribirDia(ejercicios: EjercicioParaEscribir[]): string {
  const lineas: string[] = []
  let anteriorEnBloque = false
  for (const bloque of agruparEnBloques(ejercicios)) {
    const enBloque = bloque.length >= 2
    if (lineas.length > 0 && (enBloque || anteriorEnBloque)) {
      lineas.push('')
    }
    const vueltas = vueltasDeBloque(bloque)
    if (vueltas !== null) {
      lineas.push(`Bloque X${vueltas}`)
      lineas.push(...bloque.map((ejercicio) => renglonDe(ejercicio, true)))
    } else {
      if (enBloque) {
        lineas.push('Bloque')
      }
      lineas.push(...bloque.map((ejercicio) => renglonDe(ejercicio)))
    }
    anteriorEnBloque = enBloque
  }
  return lineas.join('\n')
}
