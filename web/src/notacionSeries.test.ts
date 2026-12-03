import { describe, expect, it } from 'vitest'

import {
  describirParte,
  escribirNotacion,
  leerNotacion,
  seriesDeNotacion,
  type Notacion,
  type SerieParaEscribir,
} from './notacionSeries'

function leer(texto: string): Notacion {
  const leido = leerNotacion(texto)
  if ('error' in leido) {
    throw new Error(leido.error)
  }
  return leido.valor
}

function error(texto: string): string {
  const leido = leerNotacion(texto)
  if (!('error' in leido)) {
    throw new Error(`Se esperaba un error para ${texto}`)
  }
  return leido.error
}

describe('leerNotacion', () => {
  it('lee los ejemplos de la decisión 138', () => {
    expect(leer('4x50%').partes).toEqual([{ cantidad: 1, serie: { repeticiones: 4, porcentaje: 50 } }])
    expect(leer('3x2 80%').partes).toEqual([{ cantidad: 3, serie: { repeticiones: 2, porcentaje: 80 } }])
    expect(leer('3+1 50%').partes).toEqual([
      { cantidad: 1, serie: { repeticiones: 3, repeticionesParte2: 1, porcentaje: 50 } },
    ])
    expect(leer('2x2+1 70%').partes).toEqual([
      { cantidad: 2, serie: { repeticiones: 2, repeticionesParte2: 1, porcentaje: 70 } },
    ])
    expect(leer('max 70%').partes).toEqual([{ cantidad: 1, serie: { alMaximo: true, porcentaje: 70 } }])
    expect(leer('3xmax 60%').partes).toEqual([{ cantidad: 3, serie: { alMaximo: true, porcentaje: 60 } }])
    expect(leer('4x40kg').partes).toEqual([{ cantidad: 1, serie: { repeticiones: 4, kilos: 40 } }])
    expect(leer('3x5 60kg').partes).toEqual([{ cantidad: 3, serie: { repeticiones: 5, kilos: 60 } }])
    expect(leer('3x30s').partes).toEqual([{ cantidad: 3, serie: { segundos: 30 } }])
    expect(leer('3x6').partes).toEqual([{ cantidad: 3, serie: { repeticiones: 6 } }])
  })

  it('lee minutos en la notación escrita (decisión 150)', () => {
    expect(leer('5m').partes).toEqual([{ cantidad: 1, serie: { segundos: 300 } }])
    expect(leer('5min').partes).toEqual([{ cantidad: 1, serie: { segundos: 300 } }])
    expect(leer('5 min').partes).toEqual([{ cantidad: 1, serie: { segundos: 300 } }])
    expect(leer('1m30s').partes).toEqual([{ cantidad: 1, serie: { segundos: 90 } }])
    expect(leer('3x5m 20kg').partes).toEqual([{ cantidad: 3, serie: { segundos: 300, kilos: 20 } }])
    expect(leer('3X1MIN30S').partes).toEqual([{ cantidad: 3, serie: { segundos: 90 } }])
  })

  it('suma las partes en orden: 4x50% 3x60% 2x70% 2x2 80% son 5 series', () => {
    const series = seriesDeNotacion(leer('4x50% 3x60% 2x70% 2x2 80%'))
    expect(series).toEqual([
      { repeticiones: 4, porcentaje: 50 },
      { repeticiones: 3, porcentaje: 60 },
      { repeticiones: 2, porcentaje: 70 },
      { repeticiones: 2, porcentaje: 80 },
      { repeticiones: 2, porcentaje: 80 },
    ])
  })

  it('lee 3+1 50% 2+2 60% y la observación entre comillas al final', () => {
    expect(seriesDeNotacion(leer('3+1 50% 2+2 60%'))).toEqual([
      { repeticiones: 3, repeticionesParte2: 1, porcentaje: 50 },
      { repeticiones: 2, repeticionesParte2: 2, porcentaje: 60 },
    ])
    const conObservacion = leer('4x40kg "pausa"')
    expect(seriesDeNotacion(conObservacion)).toEqual([{ repeticiones: 4, kilos: 40 }])
    expect(conObservacion.observacion).toBe('pausa')
    expect(leer('3x6 “pausa abajo 2s”').observacion).toBe('pausa abajo 2s')
    expect(leer('3x6 ""').observacion).toBe('')
    expect(leer('3x6').observacion).toBeUndefined()
  })

  it('acepta mayúsculas, ×, espacios de más y coma decimal', () => {
    expect(leer('  3 X 2   80 %  4 × 22,5 KG  MAX 70%  3 x MAX  1X30 S ').partes).toEqual([
      { cantidad: 3, serie: { repeticiones: 2, porcentaje: 80 } },
      { cantidad: 1, serie: { repeticiones: 4, kilos: 22.5 } },
      { cantidad: 1, serie: { alMaximo: true, porcentaje: 70 } },
      { cantidad: 3, serie: { alMaximo: true } },
      { cantidad: 1, serie: { segundos: 30 } },
    ])
    expect(leer('2x2 72,5%').partes).toEqual([{ cantidad: 2, serie: { repeticiones: 2, porcentaje: 72.5 } }])
  })

  it('dice qué no entendió', () => {
    expect(error('3x2 80')).toBe('“3x2 80” sin %: ¿falta el %?')
    expect(error('max 70')).toBe('“max 70” sin %: ¿falta el %?')
    expect(error('')).toMatch(/^Escribí las series/)
    expect(error('"pausa"')).toMatch(/^Escribí las series/)
    expect(error('5')).toMatch(/^“5” solo no se entiende/)
    expect(error('60%')).toMatch(/^“60%” sin series antes/)
    expect(error('3x2 80% 90%')).toMatch(/^“90%” sin series antes/)
    expect(error('3x2 lento')).toMatch(/^No entendí “lento”/)
    expect(error('3x6 "pausa')).toBe('Faltan las comillas que cierran la observación')
    expect(error('3x6 "pausa" 2x5')).toMatch(/^La observación va al final/)
    expect(error('0x6')).toMatch(/0 series/)
    expect(error('3x0')).toMatch(/tiene un 0/)
    expect(error('0m')).toMatch(/tiene un 0/)
    expect(error('1m0s')).toMatch(/tiene un 0/)
    expect(error('0m30s')).toMatch(/tiene un 0/)
    expect(error('3x30s+1')).toMatch(/^No entendí/)
    expect(error('5m+1')).toMatch(/^No entendí/)
    expect(error('3x2 120%')).toMatch(/el % va de más de 0 a 115/)
    expect(error('4x0kg')).toMatch(/los kilos van desde más de 0/)
    expect(error('15x5 6x5')).toBe('Son 21 series: van hasta 20')
  })
})

describe('describirParte', () => {
  it('dice lo que entendió de cada parte', () => {
    expect(leer('4x50% 3+1 50% 3xmax 4x40kg 3x30s 5m 1m30s 3x6').partes.map(describirParte)).toEqual([
      '1 serie de 4 repeticiones al 50 %',
      '1 serie de 3 + 1 repeticiones al 50 %',
      '3 series al máximo sin carga',
      '1 serie de 4 repeticiones con 40 kg',
      '3 series de 30 segundos sin carga',
      '1 serie de 5 minutos sin carga',
      '1 serie de 1 minuto y 30 segundos sin carga',
      '3 series de 6 repeticiones sin carga',
    ])
    expect(describirParte({ cantidad: 1, serie: { repeticiones: 5, kilos: 22.5 } })).toBe(
      '1 serie de 5 repeticiones con 22,5 kg',
    )
  })
})

describe('escribirNotacion', () => {
  const pct = (repeticiones: number, porcentaje: number): SerieParaEscribir => ({
    tipoCarga: 'PORCENTAJE_RM',
    repeticiones,
    porcentaje,
  })

  it('junta las series seguidas iguales y pega la carga a una sola', () => {
    expect(escribirNotacion([pct(4, 50), pct(3, 60), pct(2, 70), pct(2, 70), pct(2, 80), pct(2, 80)])).toBe(
      '4x50% 3x60% 2x2 70% 2x2 80%',
    )
    expect(
      escribirNotacion([
        { tipoCarga: 'PORCENTAJE_RM', repeticiones: 3, repeticionesParte2: 1, porcentaje: 50 },
        { tipoCarga: 'KILOS_FIJOS', repeticiones: 4, kilos: 22.5 },
        { tipoCarga: 'SIN_CARGA', segundos: 30 },
        { tipoCarga: 'SIN_CARGA', segundos: 300 },
        { tipoCarga: 'SIN_CARGA', segundos: 300 },
        { tipoCarga: 'SIN_CARGA', segundos: 300 },
        { tipoCarga: 'SIN_CARGA', segundos: 90 },
        { tipoCarga: 'SIN_CARGA', repeticiones: 6 },
        { tipoCarga: 'PORCENTAJE_RM', alMaximo: true, porcentaje: 70 },
        { tipoCarga: 'SIN_CARGA', alMaximo: true },
        { tipoCarga: 'SIN_CARGA', alMaximo: true },
      ]),
    ).toBe('3+1 50% 4x22,5kg 30s 3x5m 90s 1x6 max 70% 2xmax')
    expect(escribirNotacion([{ tipoCarga: 'SIN_CARGA', segundos: 300 }])).toBe('5m')
  })

  it('leer lo escrito da las mismas series', () => {
    const series: SerieParaEscribir[] = [
      pct(4, 50),
      { tipoCarga: 'PORCENTAJE_RM', repeticiones: 2, repeticionesParte2: 1, porcentaje: 70 },
      { tipoCarga: 'PORCENTAJE_RM', repeticiones: 2, repeticionesParte2: 1, porcentaje: 70 },
      { tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 60 },
      { tipoCarga: 'KILOS_FIJOS', segundos: 30, kilos: 20 },
      { tipoCarga: 'SIN_CARGA', segundos: 300 },
      { tipoCarga: 'SIN_CARGA', segundos: 90 },
      { tipoCarga: 'SIN_CARGA', repeticiones: 3, repeticionesParte2: 1 },
      { tipoCarga: 'SIN_CARGA', alMaximo: true },
    ]
    expect(seriesDeNotacion(leer(escribirNotacion(series)))).toEqual([
      { repeticiones: 4, porcentaje: 50 },
      { repeticiones: 2, repeticionesParte2: 1, porcentaje: 70 },
      { repeticiones: 2, repeticionesParte2: 1, porcentaje: 70 },
      { repeticiones: 5, kilos: 60 },
      { segundos: 30, kilos: 20 },
      { segundos: 300 },
      { segundos: 90 },
      { repeticiones: 3, repeticionesParte2: 1 },
      { alMaximo: true },
    ])
  })
})
