import type { ComboboxParsedItem } from '@mantine/core'
import { describe, expect, it } from 'vitest'

import { coincide, filtroEjercicios, normalizar } from './busqueda'

const SALTO = 'Salto al cajón (activación)'

describe('normalizar', () => {
  it('saca tildes y mayúsculas', () => {
    expect(normalizar('SALTO AL CAJÓN')).toBe('salto al cajon')
    expect(normalizar('Prés banca')).toBe('pres banca')
  })
})

describe('coincide', () => {
  it('no distingue tildes ni mayúsculas', () => {
    expect(coincide(SALTO, 'CAJON')).toBe(true)
    expect(coincide('salto al cajon', 'Cajón')).toBe(true)
  })

  it('encuentra las palabras en cualquier orden', () => {
    expect(coincide(SALTO, 'activacion cajon')).toBe(true)
    expect(coincide(SALTO, 'cajon activacion')).toBe(true)
  })

  it('encuentra una palabra dentro de otra', () => {
    expect(coincide(SALTO, 'caj')).toBe(true)
  })

  it('exige todas las palabras', () => {
    expect(coincide(SALTO, 'cajon sentadilla')).toBe(false)
    expect(coincide('Salto al cajón', 'cajon activacion')).toBe(false)
  })

  it('ignora los espacios de más', () => {
    expect(coincide(SALTO, '  cajon    activacion  ')).toBe(true)
  })

  it('con la búsqueda vacía coincide con todo', () => {
    expect(coincide(SALTO, '')).toBe(true)
    expect(coincide(SALTO, '   ')).toBe(true)
  })
})

describe('filtroEjercicios', () => {
  const opcion = (label: string) => ({ value: label, label })

  it('filtra con coincide y corta en el límite', () => {
    const opciones = Array.from({ length: 30 }, (_, i) => opcion(`Cajón activación ${i}`))
    const filtradas = filtroEjercicios({
      options: [...opciones, opcion('Sentadilla')],
      search: 'activacion cajon',
      limit: 20,
    })
    expect(filtradas).toHaveLength(20)
    expect(filtradas[0]).toEqual(opciones[0])
  })

  it('respeta los grupos y cuenta el límite entre todos', () => {
    const opciones: ComboboxParsedItem[] = [
      {
        group: 'De este plan',
        items: [opcion('Cajón activación'), opcion('Sentadilla')],
      },
      {
        group: 'Otros',
        items: [opcion('Salto al cajón activación'), opcion('Activación cajón alto'), opcion('Remo')],
      },
      { group: 'Vacío', items: [opcion('Press')] },
    ]
    expect(
      filtroEjercicios({
        options: opciones,
        search: 'cajon activacion',
        limit: 2,
      }),
    ).toEqual([
      { group: 'De este plan', items: [opcion('Cajón activación')] },
      { group: 'Otros', items: [opcion('Salto al cajón activación')] },
    ])
  })

  it('con la búsqueda vacía devuelve las primeras', () => {
    const opciones = Array.from({ length: 25 }, (_, i) => opcion(`Ejercicio ${i}`))
    expect(filtroEjercicios({ options: opciones, search: '', limit: 20 })).toEqual(opciones.slice(0, 20))
  })
})
