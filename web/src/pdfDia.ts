// PDF de un día del plan para entrenar fuera de la app (T91, decisión 132). jsPDF se carga
// recién al descargar, así queda en su propio chunk (decisión 119).
import type { components } from './api/esquema'
import { agruparEnBloques } from './bloques'
import { normalizar } from './busqueda'
import { cargaEnTexto, fechaCorta, hecho, nombreDelBase, volumen } from './paginas/formatoPlan'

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

export interface ContenidoPdf {
  titulo: string
  subtitulo: string
  /** Los ejercicios combinados van en un mismo bloque (decisión 121). */
  bloques: { combinados: boolean; ejercicios: EjercicioPdf[] }[]
  nombreArchivo: string
}

export const ENCABEZADO = ['Serie', 'Reps', 'Carga', 'Hecho']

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
      !serie.alMaximo && serie.segundos == null ? `${volumen(serie)} rep` : volumen(serie),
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

/** Lo que va en el PDF, sin dibujar (se prueba sin jsPDF). */
export function contenidoPdfDia(planNombre: string, dia: Dia): ContenidoPdf {
  const ejercicios = [...(dia.ejercicios ?? [])].sort((a, b) => (a.orden ?? 0) - (b.orden ?? 0))
  return {
    titulo: `${fechaCorta(dia.fechaActual)} · ${dia.nombre ?? ''}`,
    subtitulo: planNombre,
    bloques: agruparEnBloques(ejercicios).map((bloque) => ({
      combinados: bloque.length > 1,
      ejercicios: bloque.map(ejercicioPdf),
    })),
    nombreArchivo: nombreArchivo(dia),
  }
}

const MARGEN = 14
const AZUL: [number, number, number] = [34, 139, 230]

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

  texto(contenido.titulo, 16, 'bold')
  doc.setTextColor(100)
  texto(contenido.subtitulo, 10)
  doc.setTextColor(0)
  y += 3

  for (const bloque of contenido.bloques) {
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
      autoTable(doc, {
        startY: y + 1,
        margin: { left: MARGEN, right: MARGEN },
        head: [ENCABEZADO],
        body: ejercicio.filas,
        theme: 'grid',
        styles: { font: 'helvetica', fontSize: 10, cellPadding: 2 },
        headStyles: { fillColor: bloque.combinados ? AZUL : [80, 80, 80] },
        columnStyles: { 0: { cellWidth: 14 }, 3: { cellWidth: 55 } },
      })
      y = (doc as unknown as { lastAutoTable: { finalY: number } }).lastAutoTable.finalY + 6
    }
  }

  doc.save(contenido.nombreArchivo)
}
