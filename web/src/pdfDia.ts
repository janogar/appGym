// PDF de un día del plan para entrenar fuera de la app (T91, decisión 132). jsPDF se carga
// recién al descargar, así queda en su propio chunk (decisión 119).
import type { components } from './api/esquema'
import { agruparEnBloques } from './bloques'
import { normalizar } from './busqueda'
import {
  cargaEnTexto,
  etiquetaVueltasCircuito,
  formatoCronometro,
  hecho,
  nombreDelBase,
  resumenCircuito,
  tituloDia,
  volumenConUnidad,
} from './paginas/formatoPlan'

type Dia = components['schemas']['PlanAsignadoResponseDia']
type Ejercicio = components['schemas']['PlanAsignadoResponseEjercicio']

export interface EjercicioPdf {
  nombre: string
  observacion: string | null
  /** "Falta el RM de Hip thrust para los kilos", uno por ejercicio base sin RM. */
  avisos: string[]
  /** Serie, reps, carga y lo hecho (vacío para anotarlo a mano). */
  filas: string[][]
}

export interface CircuitoPdf {
  titulo: string
  /** "5 vueltas en 18:32" si ya se registró resultado; si no, null. */
  resultado: string | null
  /** Vueltas para anotar a mano o tiempos registrados por vuelta. */
  filasResultado: string[][]
}

export interface BloquePdf {
  combinados: boolean
  circuito: CircuitoPdf | null
  ejercicios: EjercicioPdf[]
}

export interface ContenidoPdf {
  titulo: string
  subtitulo: string
  /** Los ejercicios combinados y circuitos van en un mismo bloque (decisiones 121 y 153). */
  bloques: BloquePdf[]
  nombreArchivo: string
}

export const ENCABEZADO = ['Serie', 'Reps', 'Carga', 'Hecho']
const ENCABEZADO_CIRCUITO = ['Ejercicio', 'Reps', 'Carga']
const ENCABEZADO_RESULTADO_CIRCUITO = ['Circuito', 'Hecho']

function ejercicioPdf(ejercicio: Ejercicio): EjercicioPdf {
  const series = [...(ejercicio.series ?? [])].sort((a, b) => (a.orden ?? 0) - (b.orden ?? 0))
  const sinRm = new Set(
    series
      .filter((serie) => serie.tipoCarga === 'PORCENTAJE_RM' && serie.kilos == null)
      .map((serie) => nombreDelBase(serie, ejercicio)),
  )
  const estimados = new Set(
    series
      .filter((serie) => serie.tipoCarga === 'PORCENTAJE_RM' && serie.kilos != null && serie.kilosEstimados)
      .map((serie) => nombreDelBase(serie, ejercicio)),
  )
  return {
    nombre: ejercicio.ejercicioNombre ?? '',
    observacion: ejercicio.observacion || null,
    avisos: [
      ...[...sinRm].map((base) => `Falta el RM de ${base} para los kilos`),
      ...[...estimados].map((base) => `Kilos estimados: falta el RM de ${base}`),
    ],
    filas: series.map((serie, indice) => [
      String(indice + 1),
      volumenConUnidad(serie),
      cargaEnTexto(serie, ejercicio) || '-',
      serie.resultado ? hecho(serie.resultado).replace(/^Hecho: /, '') : '',
    ]),
  }
}

/** "erreme-2026-12-08-piernas-y-core.pdf". */
function nombreArchivo(dia: Dia): string {
  const nombre = normalizar(dia.nombre ?? '')
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-|-$/g, '')
  return `erreme-${dia.fechaActual ?? ''}${nombre === '' ? '' : `-${nombre}`}.pdf`
}

function circuitoPdf(bloque: Ejercicio[]): CircuitoPdf {
  const primero = bloque[0]
  const vueltasObjetivo = primero.vueltas ?? null
  const resultado = primero.resultadoCircuito ?? null
  const titulo = `Circuito · ${etiquetaVueltasCircuito(vueltasObjetivo)}`
  if (resultado !== null) {
    const completadas = resultado.vueltasCompletadas ?? 0
    const duracion = resultado.duracionSegundos ?? 0
    const tiempos = resultado.tiemposVueltas ?? []
    const filasResultado =
      tiempos.length > 0
        ? [
            ...tiempos.map((seg, i) => [`Vuelta ${i + 1}`, formatoCronometro(seg)]),
            ['Tiempo total', formatoCronometro(duracion)],
          ]
        : [
            ['Vueltas completadas', String(completadas)],
            ['Tiempo total', formatoCronometro(duracion)],
          ]
    return {
      titulo,
      resultado: resumenCircuito(completadas, duracion),
      filasResultado,
    }
  }
  const filasResultado =
    vueltasObjetivo !== null
      ? [
          ...Array.from({ length: vueltasObjetivo }, (_, i) => [`Vuelta ${i + 1}`, '']),
          ['Tiempo total', ''],
        ]
      : [
          ['Vueltas completadas', ''],
          ['Tiempo total', ''],
        ]
  return {
    titulo,
    resultado: null,
    filasResultado,
  }
}

/** Lo que va en el PDF, sin dibujar (se prueba sin jsPDF). */
export function contenidoPdfDia(planNombre: string, dia: Dia): ContenidoPdf {
  const ejercicios = [...(dia.ejercicios ?? [])].sort((a, b) => (a.orden ?? 0) - (b.orden ?? 0))
  return {
    titulo: tituloDia(dia),
    subtitulo: planNombre,
    bloques: agruparEnBloques(ejercicios).map((bloque) => {
      const esCircuito = Boolean(bloque[0]?.circuito)
      return {
        combinados: !esCircuito && bloque.length > 1,
        circuito: esCircuito ? circuitoPdf(bloque) : null,
        ejercicios: bloque.map(ejercicioPdf),
      }
    }),
    nombreArchivo: nombreArchivo(dia),
  }
}

const MARGEN = 14
const AZUL: [number, number, number] = [34, 139, 230]
const GRIS: [number, number, number] = [80, 80, 80]

/** Arma el PDF del día (A4, Helvetica) y lo descarga. */
export async function descargarPdfDia(planNombre: string, dia: Dia): Promise<void> {
  const contenido = contenidoPdfDia(planNombre, dia)
  const [{ jsPDF }, { autoTable }] = await Promise.all([import('jspdf'), import('jspdf-autotable')])
  const doc = new jsPDF({ unit: 'mm', format: 'a4' })
  const alto = doc.internal.pageSize.getHeight()
  const ancho = doc.internal.pageSize.getWidth() - 2 * MARGEN
  let y = MARGEN + 4

  /** Pasa de página si lo que sigue no entra. */
  function lugar(necesario: number) {
    if (y + necesario > alto - MARGEN) {
      doc.addPage()
      y = MARGEN + 4
    }
  }

  function texto(linea: string, tamano: number, estilo: 'normal' | 'bold' | 'italic' = 'normal') {
    doc.setFont('helvetica', estilo)
    doc.setFontSize(tamano)
    const lineas: string[] = doc.splitTextToSize(linea, ancho)
    const altoLinea = tamano * 0.45
    lugar(altoLinea * lineas.length)
    doc.text(lineas, MARGEN, y)
    y += altoLinea * lineas.length
  }

  function tabla(
    head: string[],
    body: string[][],
    fillColor: [number, number, number],
    columnStyles?: Record<number, { cellWidth: number }>,
    espacio = 6,
  ) {
    autoTable(doc, {
      startY: y + 1,
      margin: { left: MARGEN, right: MARGEN },
      head: [head],
      body,
      theme: 'grid',
      styles: { font: 'helvetica', fontSize: 10, cellPadding: 2 },
      headStyles: { fillColor },
      columnStyles,
    })
    y = (doc as unknown as { lastAutoTable: { finalY: number } }).lastAutoTable.finalY + espacio
  }

  texto(contenido.titulo, 16, 'bold')
  doc.setTextColor(100)
  texto(contenido.subtitulo, 10)
  doc.setTextColor(0)
  y += 3

  for (const bloque of contenido.bloques) {
    if (bloque.circuito !== null) {
      lugar(25)
      doc.setTextColor(...AZUL)
      texto(bloque.circuito.titulo, 9, 'bold')
      doc.setTextColor(0)
      for (const aviso of new Set(bloque.ejercicios.flatMap((e) => e.avisos))) {
        texto(aviso, 9)
      }
      const filasEjercicios = bloque.ejercicios.flatMap((ejercicio) => {
        const nombre = ejercicio.observacion !== null ? `${ejercicio.nombre}\n${ejercicio.observacion}` : ejercicio.nombre
        return ejercicio.filas.length > 0 ? ejercicio.filas.map((fila) => [nombre, fila[1], fila[2]]) : [[nombre, '-', '-']]
      })
      tabla(ENCABEZADO_CIRCUITO, filasEjercicios, AZUL, undefined, 3)
      if (bloque.circuito.resultado !== null) {
        texto(bloque.circuito.resultado, 10, 'bold')
      }
      tabla(ENCABEZADO_RESULTADO_CIRCUITO, bloque.circuito.filasResultado, AZUL, { 1: { cellWidth: 55 } })
      continue
    }
    if (bloque.combinados) {
      lugar(25)
      doc.setTextColor(...AZUL)
      texto(`Combinados: ${bloque.ejercicios.map((e) => e.nombre).join(' + ')}`, 9, 'bold')
      doc.setTextColor(0)
    }
    for (const ejercicio of bloque.ejercicios) {
      lugar(20)
      texto(ejercicio.nombre, 12, 'bold')
      if (ejercicio.observacion !== null) {
        texto(ejercicio.observacion, 9, 'italic')
      }
      for (const aviso of ejercicio.avisos) {
        texto(aviso, 9)
      }
      tabla(ENCABEZADO, ejercicio.filas, bloque.combinados ? AZUL : GRIS, { 0: { cellWidth: 14 }, 3: { cellWidth: 55 } })
    }
  }

  doc.save(contenido.nombreArchivo)
}
