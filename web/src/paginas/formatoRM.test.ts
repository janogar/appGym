import { afterEach, describe, expect, it, vi } from 'vitest'

import { inicioDelRango, puntosEvolucion, recortarAlRango } from './formatoRM'

const HOY = '2026-12-06'

describe('puntosEvolucion', () => {
  it('ordena del más viejo al más nuevo', () => {
    const puntos = puntosEvolucion([
      { id: 3, peso: 120, fecha: '2026-11-12' },
      { id: 1, peso: 100, fecha: '2026-03-01' },
      { id: 2, peso: 110, fecha: '2026-08-20' },
    ])
    expect(puntos.map((p) => p.id)).toEqual([1, 2, 3])
    expect(puntos[2]).toEqual({ id: 3, fecha: '2026-11-12', peso: 120 })
  })

  it('con dos RM el mismo día pone al de id mayor después, el vigente (decisión 28)', () => {
    const puntos = puntosEvolucion([
      { id: 9, peso: 130, fecha: '2026-11-12' },
      { id: 4, peso: 125, fecha: '2026-11-12' },
      { id: 2, peso: 100, fecha: '2026-10-01' },
    ])
    expect(puntos.map((p) => p.id)).toEqual([2, 4, 9])
  })

  it('con un solo RM devuelve un solo punto', () => {
    expect(puntosEvolucion([{ id: 1, peso: 100, fecha: '2026-11-12' }])).toEqual([
      { id: 1, fecha: '2026-11-12', peso: 100 },
    ])
  })

  it('sin historial o con registros incompletos no devuelve puntos', () => {
    expect(puntosEvolucion(undefined)).toEqual([])
    expect(puntosEvolucion([])).toEqual([])
    expect(puntosEvolucion([{ id: 1, peso: 100 }])).toEqual([])
  })

  it('no modifica el historial recibido', () => {
    const historial = [
      { id: 2, peso: 110, fecha: '2026-08-20' },
      { id: 1, peso: 100, fecha: '2026-03-01' },
    ]
    puntosEvolucion(historial)
    expect(historial.map((r) => r.id)).toEqual([2, 1])
  })
})

describe('inicioDelRango', () => {
  it('3 meses y 1 año hacia atrás desde hoy', () => {
    expect(inicioDelRango('3m', HOY)).toBe('2026-09-06')
    expect(inicioDelRango('1a', HOY)).toBe('2025-12-06')
  })

  it('cruza el año y deja el último día de un mes más corto', () => {
    expect(inicioDelRango('3m', '2026-02-10')).toBe('2025-11-10')
    expect(inicioDelRango('3m', '2026-05-31')).toBe('2026-02-28')
    expect(inicioDelRango('1a', '2024-02-29')).toBe('2023-02-28')
  })

  it('todo no tiene inicio', () => {
    expect(inicioDelRango('todo', HOY)).toBeNull()
  })
})

describe('recortarAlRango', () => {
  const puntos = puntosEvolucion([
    { id: 1, peso: 100, fecha: '2025-06-01' },
    { id: 2, peso: 110, fecha: '2026-02-15' },
    { id: 3, peso: 120, fecha: '2026-10-20' },
    { id: 4, peso: 125, fecha: '2026-11-30' },
  ])

  it('todo deja todos los puntos', () => {
    expect(recortarAlRango(puntos, 'todo', HOY)).toEqual(puntos)
  })

  it('1 año arranca con el RM vigente al comienzo del rango', () => {
    // El rango empieza el 2025-12-06: el vigente ese día es el de 100 kg (2025-06-01).
    expect(recortarAlRango(puntos, '1a', HOY)).toEqual([
      { id: 1, fecha: '2025-12-06', peso: 100 },
      { id: 2, fecha: '2026-02-15', peso: 110 },
      { id: 3, fecha: '2026-10-20', peso: 120 },
      { id: 4, fecha: '2026-11-30', peso: 125 },
    ])
  })

  it('3 meses arranca con el RM vigente, que es el último anterior al inicio', () => {
    // El rango empieza el 2026-09-06: el vigente ese día es el de 110 kg (2026-02-15).
    expect(recortarAlRango(puntos, '3m', HOY)).toEqual([
      { id: 2, fecha: '2026-09-06', peso: 110 },
      { id: 3, fecha: '2026-10-20', peso: 120 },
      { id: 4, fecha: '2026-11-30', peso: 125 },
    ])
  })

  it('no suma un punto de arranque si el primer RM del rango cae justo el día de inicio', () => {
    const justo = puntosEvolucion([
      { id: 1, peso: 100, fecha: '2026-01-01' },
      { id: 2, peso: 110, fecha: '2026-09-06' },
    ])
    expect(recortarAlRango(justo, '3m', HOY)).toEqual([{ id: 2, fecha: '2026-09-06', peso: 110 }])
  })

  it('no suma un punto de arranque si todo el historial entra en el rango', () => {
    const recientes = puntosEvolucion([
      { id: 1, peso: 100, fecha: '2026-10-01' },
      { id: 2, peso: 110, fecha: '2026-11-01' },
    ])
    expect(recortarAlRango(recientes, '3m', HOY)).toEqual(recientes)
    expect(recortarAlRango(recientes, '1a', HOY)).toEqual(recientes)
  })

  it('con un solo RM anterior al rango, el punto es el RM vigente al inicio', () => {
    const uno = puntosEvolucion([{ id: 7, peso: 100, fecha: '2025-01-10' }])
    expect(recortarAlRango(uno, '3m', HOY)).toEqual([{ id: 7, fecha: '2026-09-06', peso: 100 }])
    expect(recortarAlRango(uno, 'todo', HOY)).toEqual(uno)
  })

  it('con un solo RM dentro del rango deja ese punto', () => {
    const uno = puntosEvolucion([{ id: 7, peso: 100, fecha: '2026-11-12' }])
    expect(recortarAlRango(uno, '3m', HOY)).toEqual(uno)
  })

  it('con dos RM el mismo día antes del inicio, el vigente es el de id mayor (decisión 28)', () => {
    const dos = puntosEvolucion([
      { id: 9, peso: 130, fecha: '2026-05-01' },
      { id: 4, peso: 125, fecha: '2026-05-01' },
      { id: 12, peso: 135, fecha: '2026-11-01' },
    ])
    expect(recortarAlRango(dos, '3m', HOY)).toEqual([
      { id: 9, fecha: '2026-09-06', peso: 130 },
      { id: 12, fecha: '2026-11-01', peso: 135 },
    ])
  })

  it('con dos RM el mismo día dentro del rango conserva a los dos, el de id mayor al final', () => {
    const dos = puntosEvolucion([
      { id: 9, peso: 130, fecha: '2026-11-01' },
      { id: 4, peso: 125, fecha: '2026-11-01' },
    ])
    expect(recortarAlRango(dos, '3m', HOY).map((p) => p.id)).toEqual([4, 9])
  })

  it('sin puntos devuelve una lista vacía', () => {
    expect(recortarAlRango([], '3m', HOY)).toEqual([])
    expect(recortarAlRango([], 'todo', HOY)).toEqual([])
  })
})

describe('hoy por defecto', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  it('es el de la zona de la API, no el del celular', () => {
    vi.useFakeTimers()
    // 01:30 UTC del 7/12 son las 22:30 del 6/12 en Buenos Aires.
    vi.setSystemTime(new Date('2026-12-07T01:30:00Z'))
    expect(inicioDelRango('3m')).toBe('2026-09-06')
    const uno = puntosEvolucion([{ id: 1, peso: 100, fecha: '2026-01-01' }])
    expect(recortarAlRango(uno, '3m')).toEqual([{ id: 1, fecha: '2026-09-06', peso: 100 }])
  })
})
