// "Importar escritura" de un día (decisión 139): un ejercicio por renglón, con su nombre y sus
// series en la notación de la 138. Un renglón "Bloque" abre un bloque, y los siguientes entran
// en él hasta una línea en blanco o el siguiente "Bloque". Fuera de un bloque, las líneas en
// blanco no cuentan.

import { agruparEnBloques } from './bloques'
import { normalizar } from './busqueda'
import { escribirNotacion, leerNotacion, type Notacion, type SerieParaEscribir } from './notacionSeries'

export const EJEMPLO_DIA = `Arranque 4x50% 3x60% 2x70% 2x2 80%
Envión 3+1 50% 2+2 60%
Clean pull max 70%

Bloque
Sentadilla 5x5 75%
Remo con barra 3x8 40kg
Plancha 3x30s

Bloque
Saltos al cajón 4x5
Abdominales 4x15`

/** Un renglón de ejercicio del texto, ya separado en nombre y series. */
export interface RenglonEscrito {
  /** Índice de la línea en el texto (desde 0), para pasarle al texto lo que se elija. */
  linea: number
  nombre: string
  /** Lo que sigue al nombre tal como se escribió: las series y la observación. */
  resto: string
  /** Va en el mismo bloque que el renglón anterior. */
  combinadoConAnterior: boolean
  lectura: { notacion: Notacion } | { error: string }
}

const BLOQUE = 'bloque'
const COMILLAS = /["“]/
// El primer número o "max" de un renglón, donde suelen empezar las series.
const PRIMER_NUMERO = /^(?:\d|max)/i

function esBloque(linea: string): boolean {
  return normalizar(linea.trim()) === BLOQUE
}

/**
 * El nombre y las series de un renglón: el nombre es lo anterior al primer punto desde el cual
 * el resto es una notación válida ("Press 2 manos 3x5 60kg" da "Press 2 manos"). Si ningún corte
 * se lee, el error es el del corte en el primer número o "max".
 */
export function separarRenglon(linea: string): Omit<RenglonEscrito, 'linea' | 'combinadoConAnterior'> {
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
  for (const corte of cortes) {
    const leido = leerNotacion(texto.slice(corte))
    if ('valor' in leido) {
      return { nombre: texto.slice(0, corte).trim(), resto: texto.slice(corte), lectura: { notacion: leido.valor } }
    }
  }
  const enNumero = cortes.find((corte) => PRIMER_NUMERO.test(texto.slice(corte)))
  if (enNumero === undefined) {
    return { nombre: texto, resto: '', lectura: { error: 'Faltan las series, por ejemplo 3x5 75%' } }
  }
  const leido = leerNotacion(texto.slice(enNumero))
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
  texto.split('\n').forEach((linea, indice) => {
    if (linea.trim() === '') {
      enBloque = false
      return
    }
    if (esBloque(linea)) {
      enBloque = true
      primeroDelBloque = true
      return
    }
    renglones.push({
      linea: indice,
      combinadoConAnterior: enBloque && !primeroDelBloque,
      ...separarRenglon(linea),
    })
    primeroDelBloque = false
  })
  return renglones
}

/** El texto con otro nombre en la línea dada, conservando sus series como se escribieron. */
export function conNombre(texto: string, linea: number, nombre: string): string {
  const lineas = texto.split('\n')
  const { resto } = separarRenglon(lineas[linea] ?? '')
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

function renglonDe(ejercicio: EjercicioParaEscribir): string {
  const partes = [ejercicio.ejercicioNombre, escribirNotacion(ejercicio.series)]
  if (ejercicio.observacion != null && ejercicio.observacion !== '') {
    partes.push(`"${ejercicio.observacion}"`)
  }
  return partes.filter((parte) => parte !== '').join(' ')
}

/**
 * El día pasado a texto: cada ejercicio en su renglón (nombre, series y observación entre
 * comillas) y cada bloque con su renglón "Bloque", entre líneas en blanco.
 */
export function escribirDia(ejercicios: EjercicioParaEscribir[]): string {
  const lineas: string[] = []
  let anteriorEnBloque = false
  for (const bloque of agruparEnBloques(ejercicios)) {
    const enBloque = bloque.length >= 2
    if (lineas.length > 0 && (enBloque || anteriorEnBloque)) {
      lineas.push('')
    }
    if (enBloque) {
      lineas.push('Bloque')
    }
    lineas.push(...bloque.map(renglonDe))
    anteriorEnBloque = enBloque
  }
  return lineas.join('\n')
}
