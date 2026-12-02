import type { ComboboxParsedItem } from '@mantine/core'
import { describe, expect, it } from 'vitest'

import { coincide, filtroEjercicios, normalizar, normalizarNombre } from './busqueda'

const SALTO = 'Salto al cajón (activación)'

describe('normalizar', () => {
  it('saca tildes y mayúsculas', () => {
    expect(normalizar('SALTO AL CAJÓN')).toBe('salto al cajon')
    expect(normalizar('Prés banca')).toBe('pres banca')
  })
})

describe('normalizarNombre', () => {
  it('normaliza como el backend: abreviaturas, plural y sin palabras de unión (decisión 124)', () => {
    expect(normalizarNombre('Saltos al cajón')).toBe('SALTO CAJON')
    expect(normalizarNombre('CARGADA DE POT. COLG')).toBe('CARGADA POTENCIA COLGADO')
    expect(normalizarNombre('Abdominales c/ manc')).toBe('ABDOMINAL MANCUERNA')
    expect(normalizarNombre('Press + remo')).toBe('PRESS + REMO')
    expect(normalizarNombre('  de la  ')).toBe('')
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

  it('primero el nombre igual, después los que empiezan con lo escrito y después el resto (decisión 145)', () => {
    const nombres = (search: string, labels: string[]) =>
      filtroEjercicios({ options: labels.map(opcion), search, limit: 20 }).map((o) => ('label' in o ? o.label : ''))

    expect(
      nombres('sentadilla', ['Media sentadilla', 'Sentadilla búlgara', 'Sentadilla frontal', 'SENTADILLA', 'Remo']),
    ).toEqual(['SENTADILLA', 'Sentadilla búlgara', 'Sentadilla frontal', 'Media sentadilla'])
    expect(
      nombres('cargada de potencia', ['Arranque y cargada de potencia', 'CARGADA DE POTENCIA COLG', 'CARGADA DE POTENCIA']),
    ).toEqual(['CARGADA DE POTENCIA', 'CARGADA DE POTENCIA COLG', 'Arranque y cargada de potencia'])
    expect(
      nombres('saltos al cajon', ['Saltos al cajón con contramovimiento', 'SALTOS AL CAJÓN', 'Activación saltos al cajón']),
    ).toEqual(['SALTOS AL CAJÓN', 'Saltos al cajón con contramovimiento', 'Activación saltos al cajón'])
    // Lo escrito a medias también cuenta como "empieza con".
    expect(nombres('sentadilla bu', ['Media sentadilla búlgara', 'Sentadilla búlgara'])).toEqual([
      'Sentadilla búlgara',
      'Media sentadilla búlgara',
    ])
  })

  it('encuentra el igual normalizado aunque no tenga las palabras escritas', () => {
    const opciones = ['CARGADA DE POT', 'Salto al cajón', 'Remo'].map(opcion)
    expect(filtroEjercicios({ options: opciones, search: 'cargada de potencia', limit: 20 })).toEqual([
      opcion('CARGADA DE POT'),
    ])
    expect(filtroEjercicios({ options: opciones, search: 'saltos al cajon', limit: 20 })).toEqual([
      opcion('Salto al cajón'),
    ])
  })

  it('ordena antes de cortar en el límite', () => {
    const opciones = [...Array.from({ length: 25 }, (_, i) => opcion(`Media sentadilla ${i}`)), opcion('Sentadilla')]
    const filtradas = filtroEjercicios({ options: opciones, search: 'sentadilla', limit: 20 })
    expect(filtradas).toHaveLength(20)
    expect(filtradas[0]).toEqual(opcion('Sentadilla'))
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
      { group: 'Otros', items: [opcion('Activación cajón alto')] },
    ])
  })

  it('con la búsqueda vacía devuelve las primeras', () => {
    const opciones = Array.from({ length: 25 }, (_, i) => opcion(`Ejercicio ${i}`))
    expect(filtroEjercicios({ options: opciones, search: '', limit: 20 })).toEqual(opciones.slice(0, 20))
  })
})
