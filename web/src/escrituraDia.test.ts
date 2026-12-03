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

  it('lee el ejemplo de la decisión 151 con Bloque X3 y arma 3 series iguales por ejercicio', () => {
    const texto = `Bloque X3
Sentadilla de arranque 4x20kg
Abdominales con disco 10x10kg
Activación escapular con mancuernas 6x3kg`
    const renglones = leerEscritura(texto)
    expect(renglones.map((r) => [r.nombre, r.combinadoConAnterior, r.vueltas])).toEqual([
      ['Sentadilla de arranque', false, 3],
      ['Abdominales con disco', true, 3],
      ['Activación escapular con mancuernas', true, 3],
    ])
    expect(
      renglones.map((r) => ('notacion' in r.lectura ? seriesDeNotacion(r.lectura.notacion) : [])),
    ).toEqual([
      [
        { repeticiones: 4, kilos: 20 },
        { repeticiones: 4, kilos: 20 },
        { repeticiones: 4, kilos: 20 },
      ],
      [
        { repeticiones: 10, kilos: 10 },
        { repeticiones: 10, kilos: 10 },
        { repeticiones: 10, kilos: 10 },
      ],
      [
        { repeticiones: 6, kilos: 3 },
        { repeticiones: 6, kilos: 3 },
        { repeticiones: 6, kilos: 3 },
      ],
    ])
  })

  it('acepta x3, X 3, ×3 y distintos formatos de una serie dentro de Bloque X', () => {
    for (const encabezado of ['Bloque X3', 'Bloque x3', 'Bloque X 3', 'BLOQUE x 3', 'bloque ×3']) {
      const texto = `${encabezado}
Press 2 manos 10
Remo 10 "pausa"
Bici 5m
Plancha 1m30s
Puente 30s
Clean pull max 70%
Envión 3+1 50%
Dominadas 1x5`
      const renglones = leerEscritura(texto)
      expect(renglones).toHaveLength(8)
      expect(renglones[0].nombre).toBe('Press 2 manos')
      expect(renglones.map((r) => ('notacion' in r.lectura ? seriesDeNotacion(r.lectura.notacion) : []))).toEqual([
        [{ repeticiones: 10 }, { repeticiones: 10 }, { repeticiones: 10 }],
        [{ repeticiones: 10 }, { repeticiones: 10 }, { repeticiones: 10 }],
        [{ segundos: 300 }, { segundos: 300 }, { segundos: 300 }],
        [{ segundos: 90 }, { segundos: 90 }, { segundos: 90 }],
        [{ segundos: 30 }, { segundos: 30 }, { segundos: 30 }],
        [
          { alMaximo: true, porcentaje: 70 },
          { alMaximo: true, porcentaje: 70 },
          { alMaximo: true, porcentaje: 70 },
        ],
        [
          { repeticiones: 3, repeticionesParte2: 1, porcentaje: 50 },
          { repeticiones: 3, repeticionesParte2: 1, porcentaje: 50 },
          { repeticiones: 3, repeticionesParte2: 1, porcentaje: 50 },
        ],
        [{ repeticiones: 5 }, { repeticiones: 5 }, { repeticiones: 5 }],
      ])
      expect('notacion' in renglones[1].lectura && renglones[1].lectura.notacion.observacion).toBe('pausa')
    }
  })

  it('da error si un renglón de Bloque X3 tiene más de una serie o si falta el %', () => {
    const conMasSeries = `Bloque X3
Sentadilla 3x5 60%
Remo 4x50% 3x60%
Plancha 3x30s`
    expect(leerEscritura(conMasSeries).map((r) => r.lectura)).toEqual([
      { error: 'Dentro de un Bloque X3 va una serie por renglón' },
      { error: 'Dentro de un Bloque X3 va una serie por renglón' },
      { error: 'Dentro de un Bloque X3 va una serie por renglón' },
    ])

    expect(leerEscritura('Bloque X3\nSentadilla 3x2 80').map((r) => r.lectura)).toEqual([
      { error: '“3x2 80” sin %: ¿falta el %?' },
    ])
  })

  it('da error si las vueltas de Bloque X están fuera de rango y Bloque sin X sigue igual incluso después de Bloque X3', () => {
    expect(leerEscritura('Bloque X0\nSentadilla 4x20kg').map((r) => r.lectura)).toEqual([
      { error: 'Las vueltas de un Bloque X van de 1 a 20' },
      { notacion: { partes: [{ cantidad: 1, serie: { repeticiones: 4, kilos: 20 } }] } },
    ])
    expect(leerEscritura('Bloque X21')[0].lectura).toEqual({
      error: 'Las vueltas de un Bloque X van de 1 a 20',
    })

    const mixto = `Bloque X3
Sentadilla 4x20kg
Remo 10
Bloque
Plancha 3x30s
Abdominales 4x15`
    const renglones = leerEscritura(mixto)
    expect(renglones.map((r) => [r.nombre, r.combinadoConAnterior, r.vueltas])).toEqual([
      ['Sentadilla', false, 3],
      ['Remo', true, 3],
      ['Plancha', false, undefined],
      ['Abdominales', true, undefined],
    ])
    expect(cantidadDeSeries(mixto)).toEqual([3, 3, 3, 4])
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

  it('conserva las repeticiones sueltas al cambiar el nombre con número dentro de Bloque X3', () => {
    expect(conNombre('Bloque X3\nPress 2 mano 10', 1, 'Press 2 manos')).toBe('Bloque X3\nPress 2 manos 10')
  })
})

describe('escribirDia', () => {
  const serie = (porcentaje: number) => ({ tipoCarga: 'PORCENTAJE_RM' as const, repeticiones: 5, porcentaje })
  const veces = <T,>(n: number, item: T) => Array.from({ length: n }, () => ({ ...item }))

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

  it('escribe Bloque XN cuando todos los ejercicios del bloque tienen N>=2 series iguales y vuelve a leerse igual', () => {
    const texto = escribirDia([
      {
        ejercicioNombre: 'Sentadilla de arranque',
        series: veces(3, { tipoCarga: 'KILOS_FIJOS', repeticiones: 4, kilos: 20 }),
      },
      {
        ejercicioNombre: 'Abdominales con disco',
        combinadoConAnterior: true,
        series: veces(3, { tipoCarga: 'KILOS_FIJOS', repeticiones: 10, kilos: 10 }),
      },
      {
        ejercicioNombre: 'Bici',
        combinadoConAnterior: true,
        observacion: 'suave',
        series: veces(3, { tipoCarga: 'SIN_CARGA', segundos: 300 }),
      },
      {
        ejercicioNombre: 'Saltos al cajón',
        combinadoConAnterior: true,
        series: veces(3, { tipoCarga: 'SIN_CARGA', repeticiones: 5 }),
      },
      {
        ejercicioNombre: 'Clean pull',
        combinadoConAnterior: true,
        series: veces(3, { tipoCarga: 'PORCENTAJE_RM', alMaximo: true, porcentaje: 70 }),
      },
    ])
    expect(texto).toBe(
      'Bloque X3\nSentadilla de arranque 4x20kg\nAbdominales con disco 10x10kg\nBici 5m "suave"\nSaltos al cajón 5\nClean pull max 70%',
    )
    expect(cantidadDeSeries(texto)).toEqual([3, 3, 3, 3, 3])
    expect(nombresYBloques(texto)).toEqual([
      ['Sentadilla de arranque', false],
      ['Abdominales con disco', true],
      ['Bici', true],
      ['Saltos al cajón', true],
      ['Clean pull', true],
    ])
  })

  it('usa Bloque sin X cuando no son N>=2 series iguales por ejercicio y nunca para un ejercicio suelto', () => {
    const texto = escribirDia([
      { ejercicioNombre: 'Arranque', series: [serie(50), serie(50), serie(50)] },
      { ejercicioNombre: 'Sentadilla', series: [serie(75), serie(75)] },
      { ejercicioNombre: 'Remo', combinadoConAnterior: true, series: [serie(75), serie(80)] },
      { ejercicioNombre: 'Plancha', series: [{ tipoCarga: 'SIN_CARGA', segundos: 30 }, { tipoCarga: 'SIN_CARGA', segundos: 30 }] },
      { ejercicioNombre: 'Abdominales', combinadoConAnterior: true, series: [{ tipoCarga: 'SIN_CARGA', repeticiones: 15 }] },
    ])
    expect(texto).toBe(
      'Arranque 3x5 50%\n\nBloque\nSentadilla 2x5 75%\nRemo 5x75% 5x80%\n\nBloque\nPlancha 2x30s\nAbdominales 1x15',
    )
  })

  it('un día vacío queda vacío', () => {
    expect(escribirDia([])).toBe('')
  })
})
