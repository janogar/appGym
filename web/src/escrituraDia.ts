// "Importar escritura" de un día (decisiones 139, 151 y 153): un ejercicio por renglón, con su
// nombre y sus series en la notación de la 138. Un renglón "Bloque" abre un bloque; "Bloque X3"
// abre uno de 3 vueltas con una sola serie por renglón; "Circuito X5" o "Circuito" (vueltas
// libres) abren un circuito con una sola serie por renglón. Los siguientes entran en él hasta una
// línea en blanco o el siguiente encabezado. Fuera de un bloque, las líneas en blanco no cuentan.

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
  /** Vueltas del bloque (`Bloque XN`) o del circuito (`Circuito XN`, o `null` si son libres). */
  vueltas?: number | null
  /** Pertenece a un circuito (`Circuito` o `Circuito XN`, decisión 153). */
  circuito?: boolean
  lectura: { notacion: Notacion } | { error: string }
}

const ENCABEZADO_BLOQUE = /^(bloque|circuito)(?:\s+[x×]\s*(\d+))?$/
// Una sola serie escrita con repeticiones sin "1x" dentro de Bloque XN o Circuito: 10, 10 "pausa", 10 20kg, 5 75%.
const REPES_SOLAS = /^\d+(?:\s+\d+(?:[.,]\d+)?\s*(?:%|kg))?(?:\s*["“].*)?$/i
const COMILLAS = /["“]/
// El primer número o "max" de un renglón, donde suelen empezar las series.
const PRIMER_NUMERO = /^(?:\d|max)/i

type EncabezadoBloque = { circuito: boolean; vueltas?: number | null } | { error: string }

function leerEncabezadoBloque(linea: string): EncabezadoBloque | null {
  const match = ENCABEZADO_BLOQUE.exec(normalizar(linea.trim()))
  if (match === null) {
    return null
  }
  const circuito = match[1] === 'circuito'
  if (match[2] === undefined) {
    return circuito ? { circuito: true, vueltas: null } : { circuito: false }
  }
  const vueltas = Number(match[2])
  if (circuito) {
    if (vueltas < 1) {
      return { error: 'Las vueltas de un Circuito X deben ser al menos 1' }
    }
    return { circuito: true, vueltas }
  }
  if (vueltas < 1 || vueltas > SERIES_MAXIMAS) {
    return { error: `Las vueltas de un Bloque X van de 1 a ${SERIES_MAXIMAS}` }
  }
  return { circuito: false, vueltas }
}

function leerCorte(texto: string, conUnaSerie: boolean) {
  const leido = leerNotacion(texto)
  if ('valor' in leido) {
    return leido
  }
  if (conUnaSerie && REPES_SOLAS.test(texto)) {
    const conUna = leerNotacion(`1x${texto}`)
    if ('valor' in conUna) {
      return conUna
    }
    return { error: conUna.error.replace('“1x', '“') }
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
  vueltas?: number | null,
  circuito = false,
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
  const conUnaSerie = circuito || vueltas != null
  for (const corte of cortes) {
    const resto = texto.slice(corte)
    const leido = leerCorte(resto, conUnaSerie)
    if ('valor' in leido) {
      if (conUnaSerie) {
        const total = leido.valor.partes.reduce((suma, parte) => suma + parte.cantidad, 0)
        if (total !== 1) {
          const encabezado = circuito ? (vueltas != null ? `Circuito X${vueltas}` : 'Circuito') : `Bloque X${vueltas}`
          return {
            nombre: texto.slice(0, corte).trim(),
            resto,
            lectura: { error: `Dentro de un ${encabezado} va una serie por renglón` },
          }
        }
        const cantidad = circuito ? 1 : vueltas!
        return {
          nombre: texto.slice(0, corte).trim(),
          resto,
          lectura: {
            notacion: { ...leido.valor, partes: [{ cantidad, serie: leido.valor.partes[0].serie }] },
          },
        }
      }
      return { nombre: texto.slice(0, corte).trim(), resto, lectura: { notacion: leido.valor } }
    }
    if (conUnaSerie && leido.error.includes('sin %')) {
      break
    }
  }
  const enNumero = cortes.find((corte) => PRIMER_NUMERO.test(texto.slice(corte)))
  if (enNumero === undefined) {
    return { nombre: texto, resto: '', lectura: { error: 'Faltan las series, por ejemplo 3x5 75%' } }
  }
  const leido = leerCorte(texto.slice(enNumero), conUnaSerie)
  return {
    nombre: texto.slice(0, enNumero).trim(),
    resto: texto.slice(enNumero),
    lectura: { error: 'error' in leido ? leido.error : 'No se entienden las series' },
  }
}

/** Los renglones de ejercicio del texto, en orden, con su bloque o circuito. */
export function leerEscritura(texto: string): RenglonEscrito[] {
  const renglones: RenglonEscrito[] = []
  let enBloque = false
  // Si el próximo renglón del grupo es el primero (no va combinado con el anterior).
  let primeroDelBloque = false
  let enCircuito = false
  let vueltasBloque: number | null | undefined = undefined
  texto.split('\n').forEach((linea, indice) => {
    if (linea.trim() === '') {
      enBloque = false
      enCircuito = false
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
        enCircuito = false
        vueltasBloque = undefined
        return
      }
      enBloque = true
      primeroDelBloque = true
      enCircuito = encabezado.circuito
      vueltasBloque = encabezado.vueltas
      return
    }
    renglones.push({
      linea: indice,
      combinadoConAnterior: enBloque && !primeroDelBloque,
      ...(enCircuito ? { circuito: true } : {}),
      ...(vueltasBloque !== undefined ? { vueltas: vueltasBloque } : {}),
      ...separarRenglon(linea, vueltasBloque, enCircuito),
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
  circuito?: boolean
  vueltas?: number | null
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
 * comillas) y cada bloque o circuito con su encabezado (`Bloque`, `Bloque XN`, `Circuito` o
 * `Circuito XN`), entre líneas en blanco.
 */
export function escribirDia(ejercicios: EjercicioParaEscribir[]): string {
  const lineas: string[] = []
  let anteriorEnGrupo = false
  for (const bloque of agruparEnBloques(ejercicios)) {
    const esCircuito = Boolean(bloque[0].circuito)
    const enGrupo = esCircuito || bloque.length >= 2
    if (lineas.length > 0 && (enGrupo || anteriorEnGrupo)) {
      lineas.push('')
    }
    if (esCircuito) {
      const vueltas = bloque[0].vueltas
      lineas.push(vueltas != null ? `Circuito X${vueltas}` : 'Circuito')
      lineas.push(...bloque.map((ejercicio) => renglonDe(ejercicio, ejercicio.series.length === 1)))
    } else {
      const vueltas = vueltasDeBloque(bloque)
      if (vueltas !== null) {
        lineas.push(`Bloque X${vueltas}`)
        lineas.push(...bloque.map((ejercicio) => renglonDe(ejercicio, true)))
      } else {
        if (enGrupo) {
          lineas.push('Bloque')
        }
        lineas.push(...bloque.map((ejercicio) => renglonDe(ejercicio)))
      }
    }
    anteriorEnGrupo = enGrupo
  }
  return lineas.join('\n')
}
