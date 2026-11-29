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
 * respeta los grupos (como el del historial) y corta en `limit` opciones contando las de todos.
 */
export const filtroEjercicios: OptionsFilter = ({ options, search, limit }) => {
  const resultado: ComboboxParsedItem[] = []
  let quedan = limit
  for (const opcion of options) {
    if (quedan <= 0) {
      break
    }
    if (isOptionsGroup(opcion)) {
      const items = opcion.items.filter((item) => coincide(item.label, search)).slice(0, quedan)
      if (items.length > 0) {
        resultado.push({ group: opcion.group, items })
        quedan -= items.length
      }
    } else if (coincide(opcion.label, search)) {
      resultado.push(opcion)
      quedan -= 1
    }
  }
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
