import {
  type ComboboxItem,
  type ComboboxLikeRenderOptionInput,
  type ComboboxParsedItem,
  Group,
  isOptionsGroup,
  type OptionsFilter,
} from '@mantine/core'
import { createElement, type ReactNode } from 'react'

/** Sin mayúsculas ni tildes, para buscar "press" en "Prés banca" o "sentadilla" en "SENTADILLA". */
export function normalizar(texto: string): string {
  return texto.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase()
}

/**
 * Si el texto tiene todas las palabras de la búsqueda, en cualquier orden y aunque estén dentro
 * de otra palabra: "caj activacion" encuentra "Salto al cajón (activación)" (decisión 116).
 * La búsqueda vacía coincide con todo.
 */
export function coincide(texto: string, busqueda: string): boolean {
  const normalizado = normalizar(texto)
  return normalizar(busqueda)
    .split(/\s+/)
    .filter((palabra) => palabra !== '')
    .every((palabra) => normalizado.includes(palabra))
}

// Las abreviaturas del gimnasio completas, como `NombresEjercicio` del backend (decisión 124).
// "C" es "C/", "con": después se saca como palabra de unión.
const ABREVIATURAS: Record<string, string> = {
  ABD: 'ABDOMINAL',
  ACT: 'ACTIVACION',
  C: 'CON',
  CAB: 'CABALLETE',
  COLG: 'COLGADO',
  EXT: 'EXTENSION',
  FZA: 'FUERZA',
  ISO: 'ISOMETRICO',
  LANZ: 'LANZAMIENTO',
  LAT: 'LATERAL',
  MANC: 'MANCUERNA',
  POS: 'POSICION',
  POST: 'POSTERIOR',
  POT: 'POTENCIA',
  ROT: 'ROTACION',
}

const DE_UNION = new Set(['DE', 'DEL', 'CON', 'AL', 'EL', 'LA', 'LOS', 'LAS'])

// Consonantes tras las que el plural es "-es" (ABDOMINALES, FLEXIONES).
const PLURAL_ES = 'LNRDJ'

function singular(palabra: string): string {
  if (palabra.length <= 3 || !palabra.endsWith('S') || palabra.endsWith('SS')) {
    return palabra
  }
  if (palabra.endsWith('ES') && PLURAL_ES.includes(palabra.charAt(palabra.length - 3))) {
    return palabra.slice(0, -2)
  }
  return palabra.slice(0, -1)
}

/**
 * El nombre normalizado como en `NombresEjercicio.normalizar` del backend (decisión 124): sin tildes
 * ni mayúsculas, los signos como espacios salvo el "+", las abreviaturas completas, el plural en
 * singular y sin palabras de unión. "Saltos al cajón" y "SALTO AL CAJON" dan "SALTO CAJON".
 */
export function normalizarNombre(nombre: string): string {
  const conEspacios = nombre
    .normalize('NFD')
    .replace(/\p{M}/gu, '')
    .toUpperCase()
    .replaceAll('+', ' + ')
    .replace(/[^A-Z0-9+]+/g, ' ')
    .trim()
  const palabras: string[] = []
  for (const palabra of conEspacios.split(' ')) {
    if (palabra === '') {
      continue
    }
    let completa = singular(ABREVIATURAS[palabra] ?? palabra)
    completa = ABREVIATURAS[completa] ?? completa
    if (!DE_UNION.has(completa)) {
      palabras.push(completa)
    }
  }
  return palabras.join(' ')
}

/** Sin tildes, mayúsculas ni espacios de más, para ver si un nombre empieza con lo escrito a medias. */
function sinEspaciosDeMas(texto: string): string {
  return normalizar(texto).trim().replace(/\s+/g, ' ')
}

/**
 * Dónde va un nombre en los resultados (decisión 145): 0 si es igual a lo escrito, 1 si empieza
 * con lo escrito y 2 el resto. Compara normalizado como la 124 y, para lo escrito a medias
 * ("sentadilla bu"), también solo sin tildes ni mayúsculas.
 */
function prioridad(nombre: string, busqueda: { clave: string; texto: string }): number {
  const clave = normalizarNombre(nombre)
  if (busqueda.clave !== '' && clave === busqueda.clave) {
    return 0
  }
  if ((busqueda.clave !== '' && clave.startsWith(busqueda.clave)) || sinEspaciosDeMas(nombre).startsWith(busqueda.texto)) {
    return 1
  }
  return 2
}

/** Una opción de los `Select` de ejercicios: el tipo va al lado del nombre. */
export interface OpcionEjercicio {
  value: string
  label: string
  tipo?: string
}

/** Un ejercicio del catálogo como opción de un `Select`. */
export function opcionEjercicio(ejercicio: { id?: number; nombre?: string; tipo?: string }): OpcionEjercicio {
  return {
    value: String(ejercicio.id),
    label: ejercicio.nombre ?? '',
    tipo: ejercicio.tipo,
  }
}

/** Por nombre, sin distinguir tildes ni mayúsculas. */
export function porNombre(a: { label: string }, b: { label: string }): number {
  return a.label.localeCompare(b.label, 'es', { sensitivity: 'base' })
}

/** Los resultados de los `Select` de ejercicios, sobre lo ya filtrado. */
export const LIMITE_EJERCICIOS = 20

/**
 * El `filter` de Mantine para los `Select` de ejercicios: busca solo en el nombre con `coincide`,
 * ordena con `prioridad` y por nombre (decisión 145), respeta los grupos (como el del historial) y
 * corta en `limit` opciones contando las de todos. Entran también los iguales o que empiezan con lo
 * escrito normalizado ("cargada de potencia" encuentra "CARGADA DE POT"). Con la búsqueda vacía
 * quedan todas en el orden que llegan.
 */
export const filtroEjercicios: OptionsFilter = ({ options, search, limit }) => {
  const busqueda = { clave: normalizarNombre(search), texto: sinEspaciosDeMas(search) }
  const encontrar = (items: ComboboxItem[]): ComboboxItem[] => {
    const encontrados = items
      .map((item) => ({ item, prioridad: prioridad(item.label, busqueda) }))
      .filter(({ item, prioridad }) => prioridad < 2 || coincide(item.label, search))
    if (busqueda.texto !== '') {
      encontrados.sort((a, b) => a.prioridad - b.prioridad || porNombre(a.item, b.item))
    }
    return encontrados.map(({ item }) => item)
  }

  const resultado: ComboboxParsedItem[] = []
  let quedan = limit
  // Las opciones sin grupo seguidas se ordenan juntas.
  let sueltas: ComboboxItem[] = []
  const agregarSueltas = () => {
    const items = encontrar(sueltas).slice(0, Math.max(quedan, 0))
    resultado.push(...items)
    quedan -= items.length
    sueltas = []
  }
  for (const opcion of options) {
    if (isOptionsGroup(opcion)) {
      agregarSueltas()
      const items = encontrar(opcion.items).slice(0, Math.max(quedan, 0))
      if (items.length > 0) {
        resultado.push({ group: opcion.group, items })
        quedan -= items.length
      }
    } else {
      sueltas.push(opcion)
    }
  }
  agregarSueltas()
  return resultado
}

/**
 * El nombre y, si lo tiene, el tipo atenuado a la derecha. El valor elegido muestra solo el nombre.
 * El espacio entre los dos no se ve (el `Group` es flex), pero el lector de pantalla lee "Sentadilla P".
 */
export function opcionConTipo({ option }: ComboboxLikeRenderOptionInput<ComboboxItem>): ReactNode {
  const tipo = (option as OpcionEjercicio).tipo
  return createElement(
    Group,
    { justify: 'space-between', wrap: 'nowrap', gap: 'xs', w: '100%' },
    createElement('span', null, option.label),
    tipo ? ' ' : null,
    tipo
      ? createElement(
          'span',
          { style: { color: 'var(--mantine-color-dimmed)', fontSize: 'var(--mantine-font-size-sm)' } },
          tipo,
        )
      : null,
  )
}
