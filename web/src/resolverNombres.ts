// El ejercicio del catálogo que corresponde a un nombre escrito (decisión 139):
//   encontrado  el nombre coincide sin tildes ni mayúsculas, o la búsqueda por palabras de la
//               116 da uno solo;
//   parecidos   hay ejercicios con 1 o 2 letras de diferencia (o varios por palabras); si uno
//               solo es muy parecido, viene elegido y se confirma;
//   ninguno     no hay nada parecido en el catálogo activo.

import { coincide, normalizar } from './busqueda'

export interface EjercicioCatalogo {
  id: number
  nombre: string
}

export type Resolucion<E extends EjercicioCatalogo> =
  | { estado: 'encontrado'; ejercicio: E }
  | { estado: 'parecidos'; candidatos: E[]; elegido: E | null }
  | { estado: 'ninguno' }

/** Cuántos parecidos se ofrecen. */
export const MAXIMO_PARECIDOS = 5

/** Hasta cuántas letras de diferencia en todo el nombre es "muy parecido". */
const MUY_PARECIDO = 2

/** Sin tildes, mayúsculas ni signos, y con un solo espacio entre palabras. */
function clave(texto: string): string {
  return normalizar(texto)
    .replace(/[^\p{L}\p{N}+]+/gu, ' ')
    .trim()
}

/** Cuántas letras hay que cambiar, agregar o sacar para pasar de a a b. */
export function distancia(a: string, b: string): number {
  let anterior = Array.from({ length: b.length + 1 }, (_, j) => j)
  for (let i = 1; i <= a.length; i++) {
    const actual = [i]
    for (let j = 1; j <= b.length; j++) {
      actual[j] = Math.min(anterior[j] + 1, actual[j - 1] + 1, anterior[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1))
    }
    anterior = actual
  }
  return anterior[b.length]
}

/** Los errores de tipeo que se toleran en una palabra: ninguno hasta 3 letras, 1 hasta 6 y 2 desde 7. */
function tolerancia(palabra: string): number {
  if (palabra.length <= 3) {
    return 0
  }
  return palabra.length <= 6 ? 1 : 2
}

/**
 * Cuánto se aleja lo buscado del nombre palabra por palabra: cada palabra buscada tiene que
 * estar en una del nombre (dentro de ella, como en la 116) o a pocas letras de ella. null si
 * alguna no está.
 */
function distanciaPorPalabras(buscado: string, nombre: string): number | null {
  const delNombre = nombre.split(' ')
  let total = 0
  for (const palabra of buscado.split(' ')) {
    let mejor: number | null = null
    for (const otra of delNombre) {
      const d = otra.includes(palabra)
        ? 0
        : Math.min(distancia(palabra, otra), distancia(palabra, otra.slice(0, palabra.length)))
      if (d <= tolerancia(palabra) && (mejor === null || d < mejor)) {
        mejor = d
      }
    }
    if (mejor === null) {
      return null
    }
    total += mejor
  }
  return total
}

export function resolverNombre<E extends EjercicioCatalogo>(nombre: string, catalogo: E[]): Resolucion<E> {
  const buscado = clave(nombre)
  if (buscado === '') {
    return { estado: 'ninguno' }
  }
  const exacto = catalogo.find((ejercicio) => clave(ejercicio.nombre) === buscado)
  if (exacto !== undefined) {
    return { estado: 'encontrado', ejercicio: exacto }
  }
  const porPalabras = catalogo.filter((ejercicio) => coincide(ejercicio.nombre, nombre))
  if (porPalabras.length === 1) {
    return { estado: 'encontrado', ejercicio: porPalabras[0] }
  }

  const puntuados: { ejercicio: E; puntaje: number; entero: number }[] = []
  for (const ejercicio of catalogo) {
    const delNombre = clave(ejercicio.nombre)
    const entero = distancia(buscado, delNombre)
    const porPalabra = distanciaPorPalabras(buscado, delNombre)
    if (entero <= MUY_PARECIDO || porPalabra !== null) {
      puntuados.push({ ejercicio, puntaje: Math.min(entero, porPalabra ?? entero), entero })
    }
  }
  if (puntuados.length === 0) {
    return { estado: 'ninguno' }
  }
  puntuados.sort(
    (a, b) => a.puntaje - b.puntaje || a.entero - b.entero || a.ejercicio.nombre.localeCompare(b.ejercicio.nombre, 'es'),
  )
  const muyParecidos = puntuados.filter((p) => p.entero <= MUY_PARECIDO)
  const elegido = muyParecidos.length === 1 ? muyParecidos[0].ejercicio : null
  // El elegido va primero, aunque otros se parezcan más palabra por palabra.
  const candidatos = puntuados.map((p) => p.ejercicio).filter((ejercicio) => ejercicio !== elegido)
  return {
    estado: 'parecidos',
    candidatos: (elegido === null ? candidatos : [elegido, ...candidatos]).slice(0, MAXIMO_PARECIDOS),
    elegido,
  }
}
