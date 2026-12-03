import { describe, expect, it } from 'vitest'

import { conNombre, EJEMPLO_DIA, escribirDia, leerEscritura, separarRenglon } from './escrituraDia'
import { seriesDeNotacion } from './notacionSeries'

function nombresYBloques(texto: string) {
  return leerEscritura(texto).map((r) => [r.nombre, r.combinadoConAnterior])
}

function cantidadDeSeries(texto: string) {
  return leerEscritura(texto).map((r) => ('notacion' in r.lectura ? seriesDeNotacion(r.lectura.notacion).length : -1))
}

describe('leerEscritura', () => {
  it('lee el ejemplo de la decisión 139 con sus bloques y series', () => {
    expect(nombresYBloques(EJEMPLO_DIA)).toEqual([
      ['Arranque', false],
      ['Envión', false],
      ['Clean pull', false],
      ['Sentadilla', false],
      ['Remo con barra', true],
      ['Plancha', true],
      ['Saltos al cajón', false],
      ['Abdominales', true],
    ])
    expect(cantidadDeSeries(EJEMPLO_DIA)).toEqual([5, 2, 1, 5, 3, 3, 4, 4])
  })

  it('cierra el bloque en una línea en blanco o en el siguiente "Bloque" e ignora las líneas en blanco sueltas', () => {
    const texto = '\n\nPress 3x5\n\nBLOQUE\nRemo 3x8\nDominadas 3x6\nbloque\nPlancha 3x30s\nAbdominales 4x15\n\nSentadilla 5x5 75%'
    expect(nombresYBloques(texto)).toEqual([
      ['Press', false],
      ['Remo', false],
      ['Dominadas', true],
      ['Plancha', false],
      ['Abdominales', true],
      ['Sentadilla', false],
    ])
    expect(leerEscritura(texto).map((r) => r.linea)).toEqual([2, 5, 6, 8, 9, 11])
  })

  it('el texto vacío no tiene renglones', () => {
    expect(leerEscritura('  \n\n')).toEqual([])
  })
})

describe('separarRenglon', () => {
  it('el nombre llega hasta el primer punto desde el cual el resto es una notación válida', () => {
    const renglon = separarRenglon('Press 2 manos 3x5 60kg')
    expect(renglon.nombre).toBe('Press 2 manos')
    expect(renglon.resto).toBe('3x5 60kg')
  })

  it('separa la observación entre comillas', () => {
    const renglon = separarRenglon('Sentadilla 5x5 75% "pausa abajo 2s"')
    expect(renglon.nombre).toBe('Sentadilla')
    expect('notacion' in renglon.lectura && renglon.lectura.notacion.observacion).toBe('pausa abajo 2s')
  })

  it('sin un corte que se lea, da el error del corte en el primer número', () => {
    expect(separarRenglon('Sentadilla 3x2 80').lectura).toEqual({ error: '“3x2 80” sin %: ¿falta el %?' })
    expect(separarRenglon('Sentadilla').lectura).toEqual({ error: 'Faltan las series, por ejemplo 3x5 75%' })
  })
})

describe('conNombre', () => {
  it('cambia el nombre de la línea y conserva sus series', () => {
    expect(conNombre('Sentadila 5x5 75%\nRemo 3x8', 0, 'Sentadilla')).toBe('Sentadilla 5x5 75%\nRemo 3x8')
  })
})

describe('escribirDia', () => {
  const serie = (porcentaje: number) => ({ tipoCarga: 'PORCENTAJE_RM' as const, repeticiones: 5, porcentaje })

  it('pasa el día a texto con bloques entre líneas en blanco y la observación entre comillas', () => {
    const texto = escribirDia([
      { ejercicioNombre: 'Arranque', series: [serie(50), serie(50)], observacion: 'pausa' },
      { ejercicioNombre: 'Sentadilla', series: [serie(75)] },
      { ejercicioNombre: 'Remo', combinadoConAnterior: true, series: [{ tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 40 }] },
      { ejercicioNombre: 'Plancha', series: [{ tipoCarga: 'SIN_CARGA', segundos: 30 }] },
      { ejercicioNombre: 'Bici', series: [{ tipoCarga: 'SIN_CARGA', segundos: 300 }] },
    ])
    expect(texto).toBe('Arranque 2x5 50% "pausa"\n\nBloque\nSentadilla 5x75%\nRemo 8x40kg\n\nPlancha 30s\nBici 5m')
    expect(nombresYBloques(texto)).toEqual([
      ['Arranque', false],
      ['Sentadilla', false],
      ['Remo', true],
      ['Plancha', false],
      ['Bici', false],
    ])
  })

  it('un día vacío queda vacío', () => {
    expect(escribirDia([])).toBe('')
  })
})
