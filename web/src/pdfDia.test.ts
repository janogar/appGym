import { beforeEach, describe, expect, it, vi } from 'vitest'

import type { components } from './api/esquema'

import { contenidoPdfDia, descargarPdfDia } from './pdfDia'

const guardado = vi.hoisted(() => ({ nombres: [] as string[], tablas: [] as unknown[], textos: [] as string[] }))

vi.mock('jspdf', () => ({
  jsPDF: class {
    internal = { pageSize: { getHeight: () => 297, getWidth: () => 210 } }
    lastAutoTable = { finalY: 40 }
    setFont() {}
    setFontSize() {}
    setTextColor() {}
    splitTextToSize(texto: string) {
      return [texto]
    }
    text(lineas: string | string[]) {
      if (Array.isArray(lineas)) {
        guardado.textos.push(...lineas)
      } else {
        guardado.textos.push(lineas)
      }
    }
    setFillColor() {}
    setDrawColor() {}
    setLineWidth() {}
    rect() {}
    roundedRect() {}
    circle() {}
    triangle() {}
    lines() {}
    line() {}
    getTextWidth(texto: string) {
      return texto.length * 2
    }
    getNumberOfPages() {
      return 1
    }
    setPage() {}
    addPage() {}
    save(nombre: string) {
      guardado.nombres.push(nombre)
    }
  },
}))

vi.mock('jspdf-autotable', () => ({
  autoTable: (_doc: unknown, opciones: { body: unknown }) => {
    guardado.tablas.push(opciones.body)
  },
}))

beforeEach(() => {
  guardado.nombres = []
  guardado.tablas = []
  guardado.textos = []
})

function serie(id: number, campos: Record<string, unknown>) {
  return { id, orden: id, hecha: false, resultado: null, ...campos }
}

const DIA = {
  id: 11,
  numero: 1,
  nombre: 'Piernas y core',
  fechaActual: '2026-11-30',
  ejercicios: [
    {
      id: 112,
      orden: 2,
      ejercicioId: 4,
      ejercicioNombre: 'Hip thrust',
      series: [
        serie(2, {
          tipoCarga: 'PORCENTAJE_RM',
          repeticiones: 10,
          porcentaje: 72.5,
          ejercicioBaseId: 4,
          ejercicioBaseNombre: 'Hip thrust',
          kilos: null,
        }),
      ],
    },
    {
      id: 110,
      orden: 1,
      ejercicioId: 1,
      ejercicioNombre: 'Sentadilla',
      observacion: 'Bajar controlado',
      series: [
        serie(2, { tipoCarga: 'PORCENTAJE_RM', repeticiones: 5, repeticionesParte2: 3, porcentaje: 80, ejercicioBaseId: 1, kilos: 88 }),
        serie(1, {
          tipoCarga: 'PORCENTAJE_RM',
          repeticiones: 5,
          porcentaje: 75,
          ejercicioBaseId: 1,
          kilos: 82.5,
          hecha: true,
          resultado: { id: 9, peso: 80, repeticiones: 5 },
        }),
      ],
    },
    {
      id: 113,
      orden: 3,
      ejercicioId: 5,
      ejercicioNombre: 'Peso muerto',
      combinadoConAnterior: true,
      series: [
        serie(1, { tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 60 }),
        serie(2, { tipoCarga: 'PORCENTAJE_RM', alMaximo: true, porcentaje: 70, ejercicioBaseId: 5, kilos: 70 }),
      ],
    },
    {
      id: 114,
      orden: 4,
      ejercicioId: 6,
      ejercicioNombre: 'Plancha',
      series: [
        serie(1, { tipoCarga: 'SIN_CARGA', segundos: 30 }),
        serie(2, {
          tipoCarga: 'SIN_CARGA',
          segundos: 300,
          hecha: true,
          resultado: { id: 12, peso: 0, repeticiones: 0, duracionSegundos: 300 },
        }),
        serie(3, {
          tipoCarga: 'SIN_CARGA',
          segundos: 90,
          hecha: true,
          resultado: { id: 13, peso: 0, repeticiones: 0, duracionSegundos: 90 },
        }),
      ],
    },
  ],
} as unknown as components['schemas']['PlanAsignadoResponseDia']

describe('PDF del día', () => {
  it('arma el título, los bloques y las filas de cada ejercicio', () => {
    const contenido = contenidoPdfDia('Fuerza de base', DIA)

    expect(contenido.titulo).toBe('lun 30/11 · Piernas y core')
    expect(contenido.subtitulo).toBe('Fuerza de base')
    expect(contenido.nombreArchivo).toBe('erreme-2026-11-30-piernas-y-core.pdf')
    expect(contenido.bloques.map((b) => [b.combinados, b.ejercicios.map((e) => e.nombre)])).toEqual([
      [false, ['Sentadilla']],
      [true, ['Hip thrust', 'Peso muerto']],
      [false, ['Plancha']],
    ])

    const [sentadilla] = contenido.bloques[0].ejercicios
    expect(sentadilla.observacion).toBe('Bajar controlado')
    expect(sentadilla.avisos).toEqual([])
    expect(sentadilla.filas).toEqual([
      ['1', '5 reps', '82,5 kg (75 %)', '80 kg × 5'],
      ['2', '5 + 3 reps', '88 kg (80 %)', ''],
    ])

    const [hip, pesoMuerto] = contenido.bloques[1].ejercicios
    expect(hip.avisos).toEqual(['Falta el RM de Hip thrust para los kilos'])
    expect(hip.filas).toEqual([['1', '10 reps', '72,5 %', '']])
    expect(pesoMuerto.filas).toEqual([
      ['1', '5 reps', '60 kg', ''],
      ['2', 'máx. reps', '70 kg (70 %)', ''],
    ])
    expect(contenido.bloques[2].ejercicios[0].filas).toEqual([
      ['1', '30 s', '-', ''],
      ['2', '5 min', '-', '5 min'],
      ['3', '1 min 30 s', '-', '1 min 30 s'],
    ])
  })

  it('descarga el PDF con una tabla por ejercicio', async () => {
    await descargarPdfDia('Fuerza de base', DIA)

    expect(guardado.nombres).toEqual(['erreme-2026-11-30-piernas-y-core.pdf'])
    expect(guardado.tablas).toHaveLength(4)
  })

  it('marca kilos estimados y avisa para cargar el RM propio', () => {
    const conEstimado = {
      id: 12,
      numero: 2,
      nombre: 'Piernas',
      fechaActual: '2026-12-01',
      ejercicios: [
        {
          id: 201,
          orden: 1,
          ejercicioId: 8,
          ejercicioNombre: 'Sentadilla frontal',
          series: [
            serie(1, {
              tipoCarga: 'PORCENTAJE_RM',
              repeticiones: 5,
              porcentaje: 75,
              ejercicioBaseId: 8,
              ejercicioBaseNombre: 'Sentadilla frontal',
              kilos: 60,
              kilosEstimados: true,
            }),
          ],
        },
      ],
    } as unknown as components['schemas']['PlanAsignadoResponseDia']

    const contenido = contenidoPdfDia('Fuerza', conEstimado)
    const [frontal] = contenido.bloques[0].ejercicios
    expect(frontal.avisos).toEqual(['Kilos estimados: falta el RM de Sentadilla frontal'])
    expect(frontal.filas).toEqual([['1', '5 reps', '60 kg (75 %, estimado)', '']])
  })

  it('distingue singular "rep" y plural "reps" en lo planificado y en lo hecho sin peso', () => {
    const conSingularYPlural = {
      id: 13,
      numero: 3,
      nombre: 'Movilidad',
      fechaActual: '2026-12-02',
      ejercicios: [
        {
          id: 301,
          orden: 1,
          ejercicioId: 9,
          ejercicioNombre: 'Dominadas',
          series: [
            serie(1, {
              tipoCarga: 'SIN_CARGA',
              repeticiones: 1,
              hecha: true,
              resultado: { id: 10, peso: 0, repeticiones: 1 },
            }),
            serie(2, {
              tipoCarga: 'SIN_CARGA',
              repeticiones: 8,
              hecha: true,
              resultado: { id: 11, peso: 0, repeticiones: 8 },
            }),
            serie(3, {
              tipoCarga: 'SIN_CARGA',
              repeticiones: 1,
              repeticionesParte2: 1,
            }),
          ],
        },
      ],
    } as unknown as components['schemas']['PlanAsignadoResponseDia']

    const contenido = contenidoPdfDia('Fuerza', conSingularYPlural)
    expect(contenido.bloques[0].ejercicios[0].filas).toEqual([
      ['1', '1 rep', '-', '1 rep'],
      ['2', '8 reps', '-', '8 reps'],
      ['3', '1 + 1 reps', '-', ''],
    ])
  })

  it('arma el título sin "·" colgado cuando el día no tiene nombre', () => {
    const sinNombreVacio = { ...DIA, nombre: '' } as unknown as components['schemas']['PlanAsignadoResponseDia']
    const sinNombreFaltante = { ...DIA, nombre: undefined } as unknown as components['schemas']['PlanAsignadoResponseDia']

    expect(contenidoPdfDia('Fuerza de base', sinNombreVacio).titulo).toBe('lun 30/11')
    expect(contenidoPdfDia('Fuerza de base', sinNombreFaltante).titulo).toBe('lun 30/11')
  })

  it('arma circuito con vueltas fijas y lugar para anotar en el PDF', async () => {
    const conCircuitoFijo = {
      id: 14,
      numero: 4,
      nombre: 'Metabólico',
      fechaActual: '2026-12-03',
      ejercicios: [
        {
          id: 401,
          orden: 1,
          ejercicioId: 12,
          ejercicioNombre: 'Burpees',
          observacion: 'Pecho al piso',
          circuito: true,
          vueltas: 3,
          series: [serie(1, { tipoCarga: 'SIN_CARGA', repeticiones: 10 })],
        },
        {
          id: 402,
          orden: 2,
          ejercicioId: 13,
          ejercicioNombre: 'Kettlebell swing',
          combinadoConAnterior: true,
          series: [serie(1, { tipoCarga: 'KILOS_FIJOS', repeticiones: 15, kilos: 16 })],
        },
      ],
    } as unknown as components['schemas']['PlanAsignadoResponseDia']

    const contenido = contenidoPdfDia('Fuerza', conCircuitoFijo)
    expect(contenido.bloques).toHaveLength(1)
    expect(contenido.bloques[0].combinados).toBe(false)
    expect(contenido.bloques[0].circuito).toEqual({
      titulo: 'Circuito · 3 vueltas',
      resultado: null,
      filasResultado: [
        ['Vuelta 1', ''],
        ['Vuelta 2', ''],
        ['Vuelta 3', ''],
        ['Tiempo total', ''],
      ],
    })

    await descargarPdfDia('Fuerza', conCircuitoFijo)
    expect(guardado.textos).toContain('Circuito · 3 vueltas')
    expect(guardado.tablas).toEqual([
      [
        ['Burpees\nPecho al piso', '10 reps', '-'],
        ['Kettlebell swing', '15 reps', '16 kg'],
      ],
      [
        ['Vuelta 1', ''],
        ['Vuelta 2', ''],
        ['Vuelta 3', ''],
        ['Tiempo total', ''],
      ],
    ])
  })

  it('arma circuito con vueltas libres y lugar para anotar', () => {
    const conCircuitoLibre = {
      id: 15,
      numero: 5,
      nombre: 'Libre',
      fechaActual: '2026-12-04',
      ejercicios: [
        {
          id: 403,
          orden: 1,
          ejercicioId: 14,
          ejercicioNombre: 'Remo',
          circuito: true,
          vueltas: null,
          series: [serie(1, { tipoCarga: 'KILOS_FIJOS', repeticiones: 12, kilos: 40 })],
        },
      ],
    } as unknown as components['schemas']['PlanAsignadoResponseDia']

    const contenido = contenidoPdfDia('Fuerza', conCircuitoLibre)
    expect(contenido.bloques[0].circuito).toEqual({
      titulo: 'Circuito · Vueltas libres',
      resultado: null,
      filasResultado: [
        ['Vueltas completadas', ''],
        ['Tiempo total', ''],
      ],
    })
  })

  it('incluye el resultado y los tiempos por vuelta del circuito cuando ya está cargado', async () => {
    const conResultado = {
      id: 16,
      numero: 6,
      nombre: 'Hecho',
      fechaActual: '2026-12-05',
      ejercicios: [
        {
          id: 404,
          orden: 1,
          ejercicioId: 12,
          ejercicioNombre: 'Burpees',
          circuito: true,
          vueltas: 5,
          resultadoCircuito: {
            id: 95,
            vueltasCompletadas: 5,
            duracionSegundos: 1112,
            tiemposVueltas: [220, 225, 222, 223, 222],
          },
          series: [serie(1, { tipoCarga: 'SIN_CARGA', repeticiones: 10, hecha: true })],
        },
      ],
    } as unknown as components['schemas']['PlanAsignadoResponseDia']

    const contenido = contenidoPdfDia('Fuerza', conResultado)
    expect(contenido.bloques[0].circuito).toEqual({
      titulo: 'Circuito · 5 vueltas',
      resultado: '5 vueltas en 18:32',
      filasResultado: [
        ['Vuelta 1', '03:40'],
        ['Vuelta 2', '03:45'],
        ['Vuelta 3', '03:42'],
        ['Vuelta 4', '03:43'],
        ['Vuelta 5', '03:42'],
        ['Tiempo total', '18:32'],
      ],
    })

    await descargarPdfDia('Fuerza', conResultado)
    expect(guardado.textos).toContain('5 vueltas en 18:32')
  })
})
