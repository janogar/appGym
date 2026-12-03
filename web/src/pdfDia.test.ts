import { describe, expect, it, vi } from 'vitest'

import type { components } from './api/esquema'

import { contenidoPdfDia, descargarPdfDia } from './pdfDia'

const guardado = vi.hoisted(() => ({ nombres: [] as string[], tablas: [] as unknown[] }))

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
    text() {}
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
})
