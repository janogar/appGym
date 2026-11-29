import { describe, expect, it } from 'vitest'

import {
  AYUDA_SERIES_SEGUNDOS,
  AYUDA_SERIES_VOLUMEN,
  describirSeriesVolumen,
  leerSeriesVolumen,
  textoSeriesVolumen,
} from './seriesVolumen'

describe('leerSeriesVolumen', () => {
  it('lee series de repeticiones con x, X o ×, con espacios o sin ellos', () => {
    for (const texto of ['3x6', '3X6', '3 × 6', ' 3 x 6 ']) {
      expect(leerSeriesVolumen(texto)).toEqual({ valor: { series: 3, repeticiones: 6 } })
    }
  })

  it('lee series de segundos', () => {
    expect(leerSeriesVolumen('3x30s')).toEqual({ valor: { series: 3, segundos: 30 } })
    expect(leerSeriesVolumen('3 x 30 S')).toEqual({ valor: { series: 3, segundos: 30 } })
  })

  it('por tiempo, el volumen son segundos con la s o sin ella', () => {
    expect(leerSeriesVolumen('3x30', true)).toEqual({ valor: { series: 3, segundos: 30 } })
    expect(leerSeriesVolumen('3 x 30s', true)).toEqual({ valor: { series: 3, segundos: 30 } })
    for (const texto of ['3x3+1', '3x0', '3x', '']) {
      expect(leerSeriesVolumen(texto, true)).toEqual({ error: AYUDA_SERIES_SEGUNDOS })
    }
  })

  it('lee series de repeticiones combinadas', () => {
    expect(leerSeriesVolumen('4x3+1')).toEqual({ valor: { series: 4, repeticiones: 3, repeticionesParte2: 1 } })
    expect(leerSeriesVolumen('4 × 3 + 1')).toEqual({ valor: { series: 4, repeticiones: 3, repeticionesParte2: 1 } })
  })

  it('las series van de 1 a 20', () => {
    expect(leerSeriesVolumen('1x6')).toEqual({ valor: { series: 1, repeticiones: 6 } })
    expect(leerSeriesVolumen('20x6')).toEqual({ valor: { series: 20, repeticiones: 6 } })
    expect(leerSeriesVolumen('0x6')).toEqual({ error: 'Las series van de 1 a 20' })
    expect(leerSeriesVolumen('21x6')).toEqual({ error: 'Las series van de 1 a 20' })
  })

  it('no entiende un volumen de 0, sin volumen, sin series ni texto suelto', () => {
    for (const texto of ['3x0', '3x0s', '3x3+0', '3x', 'x6', '6', '', 'tres por seis', '3x6 reps', '3x6s+1']) {
      expect(leerSeriesVolumen(texto)).toEqual({ error: AYUDA_SERIES_VOLUMEN })
    }
  })
})

describe('describirSeriesVolumen', () => {
  it('dice lo que entendió', () => {
    expect(describirSeriesVolumen({ series: 3, repeticiones: 6 })).toBe('3 series de 6 repeticiones')
    expect(describirSeriesVolumen({ series: 3, segundos: 30 })).toBe('3 series de 30 segundos')
    expect(describirSeriesVolumen({ series: 4, repeticiones: 3, repeticionesParte2: 1 })).toBe(
      '4 series de 3 + 1 repeticiones',
    )
    expect(describirSeriesVolumen({ series: 1, repeticiones: 1 })).toBe('1 serie de 1 repetición')
  })
})

describe('textoSeriesVolumen', () => {
  it('escribe el campo desde el volumen de una serie', () => {
    expect(textoSeriesVolumen(1, { repeticiones: 6 })).toBe('1x6')
    expect(textoSeriesVolumen(1, { segundos: 30, repeticiones: null })).toBe('1x30s')
    expect(textoSeriesVolumen(2, { repeticiones: 3, repeticionesParte2: 1 })).toBe('2x3+1')
    expect(textoSeriesVolumen(1, { segundos: 30 }, true)).toBe('1x30')
  })
})
