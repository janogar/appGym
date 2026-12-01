// El ejercicio del catálogo que corresponde a un nombre escrito (decisiones 139 y 140):
//   encontrado  el nombre coincide sin tildes ni mayúsculas, la búsqueda por palabras de la
//               116 da uno solo, o es una palabra aprendida con 2+ confirmaciones claras;
//   parecidos   hay ejercicios con 1 o 2 letras de diferencia (o varios por palabras), o una
//               palabra aprendida con 1 confirmación o con empate/corrección reciente;
//   ninguno     no hay nada parecido en el catálogo activo ni en el vocabulario.

import { coincide, normalizar } from './busqueda'

export interface EjercicioCatalogo {
  id: number
  nombre: string
}

export interface EntradaVocabulario {
  texto: string
  ejercicioId: number
  confirmaciones: number
  actualizadoEn?: string
}

export type Resolucion<E extends EjercicioCatalogo> =
  | { estado: 'encontrado'; ejercicio: E; aprendido?: boolean }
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

/** Sin tildes, en minúscula y sin espacios de más, como guarda el vocabulario (decisión 140). */
export function normalizarVocabulario(texto: string): string {
  return normalizar(texto).trim().replace(/\s+/g, ' ')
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

export function resolverNombre<E extends EjercicioCatalogo>(
  nombre: string,
  catalogo: E[],
  vocabulario: EntradaVocabulario[] = [],
): Resolucion<E> {
  const buscado = clave(nombre)
  const textoVocab = normalizarVocabulario(nombre)
  if (buscado === '' && textoVocab === '') {
    return { estado: 'ninguno' }
  }
  if (buscado !== '') {
    const exacto = catalogo.find((ejercicio) => clave(ejercicio.nombre) === buscado)
    if (exacto !== undefined) {
      return { estado: 'encontrado', ejercicio: exacto }
    }
  }

  const porId = new Map(catalogo.map((ejercicio) => [ejercicio.id, ejercicio]))
  const porEjercicio = new Map<number, { ejercicio: E; confirmaciones: number; actualizadoEn: string }>()
  for (const entrada of vocabulario) {
    if (normalizarVocabulario(entrada.texto) !== textoVocab) {
      continue
    }
    const ejercicio = porId.get(entrada.ejercicioId)
    if (ejercicio === undefined) {
      continue
    }
    const fecha = entrada.actualizadoEn ?? ''
    const previo = porEjercicio.get(ejercicio.id)
    if (previo === undefined) {
      porEjercicio.set(ejercicio.id, { ejercicio, confirmaciones: entrada.confirmaciones, actualizadoEn: fecha })
    } else {
      porEjercicio.set(ejercicio.id, {
        ejercicio,
        confirmaciones: previo.confirmaciones + entrada.confirmaciones,
        actualizadoEn: fecha > previo.actualizadoEn ? fecha : previo.actualizadoEn,
      })
    }
  }
  const aprendidas = [...porEjercicio.values()].sort(
    (a, b) =>
      b.confirmaciones - a.confirmaciones ||
      b.actualizadoEn.localeCompare(a.actualizadoEn) ||
      a.ejercicio.nombre.localeCompare(b.ejercicio.nombre, 'es'),
  )
  const fechas = aprendidas.map((a) => a.actualizadoEn).filter((f) => f !== '')
  const masReciente = fechas.length > 0 ? fechas.reduce((max, f) => (f > max ? f : max)) : undefined

  if (aprendidas.length === 1 && aprendidas[0].confirmaciones >= 2) {
    return { estado: 'encontrado', ejercicio: aprendidas[0].ejercicio, aprendido: true }
  }
  if (aprendidas.length >= 2) {
    const [primero, segundo] = aprendidas
    const esClaro =
      primero.confirmaciones >= 2 &&
      primero.confirmaciones >= segundo.confirmaciones * 2 &&
      primero.confirmaciones - segundo.confirmaciones >= 2 &&
      (masReciente === undefined || primero.actualizadoEn >= masReciente)
    if (esClaro) {
      return { estado: 'encontrado', ejercicio: primero.ejercicio, aprendido: true }
    }
  }

  const porPalabras = buscado === '' ? [] : catalogo.filter((ejercicio) => coincide(ejercicio.nombre, nombre))
  if (porPalabras.length === 1 && aprendidas.every((a) => a.ejercicio.id === porPalabras[0].id)) {
    return { estado: 'encontrado', ejercicio: porPalabras[0] }
  }

  const puntuados: { ejercicio: E; puntaje: number; entero: number }[] = []
  if (buscado !== '') {
    for (const ejercicio of catalogo) {
      const delNombre = clave(ejercicio.nombre)
      const entero = distancia(buscado, delNombre)
      const porPalabra = distanciaPorPalabras(buscado, delNombre)
      if (entero <= MUY_PARECIDO || porPalabra !== null) {
        puntuados.push({ ejercicio, puntaje: Math.min(entero, porPalabra ?? entero), entero })
      }
    }
    puntuados.sort(
      (a, b) => a.puntaje - b.puntaje || a.entero - b.entero || a.ejercicio.nombre.localeCompare(b.ejercicio.nombre, 'es'),
    )
  }

  if (aprendidas.length === 1) {
    const elegido = aprendidas[0].ejercicio
    const otros = puntuados.map((p) => p.ejercicio).filter((ejercicio) => ejercicio.id !== elegido.id)
    return {
      estado: 'parecidos',
      candidatos: [elegido, ...otros].slice(0, MAXIMO_PARECIDOS),
      elegido,
    }
  }

  if (aprendidas.length >= 2) {
    const ordenadas = [...aprendidas]
    if (masReciente !== undefined) {
      const idxReciente = ordenadas.findIndex((a) => a.actualizadoEn === masReciente)
      if (idxReciente > 1) {
        const [reciente] = ordenadas.splice(idxReciente, 1)
        ordenadas.splice(1, 0, reciente)
      }
    }
    const aprendidosEjercicios = ordenadas.map((a) => a.ejercicio)
    const idsAprendidos = new Set(aprendidosEjercicios.map((e) => e.id))
    const otros = puntuados.map((p) => p.ejercicio).filter((ejercicio) => !idsAprendidos.has(ejercicio.id))
    return {
      estado: 'parecidos',
      candidatos: [...aprendidosEjercicios, ...otros].slice(0, MAXIMO_PARECIDOS),
      elegido: null,
    }
  }

  if (puntuados.length === 0) {
    return { estado: 'ninguno' }
  }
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
