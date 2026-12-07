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

type Rgb = [number, number, number]

/** Los colores del PDF, tomados de volt.css (tema claro y oscuro de la app). */
interface Paleta {
  /** null: la página queda blanca, sin pintar (para imprimir). */
  pagina: Rgb | null
  banda: Rgb
  bandaTitulo: Rgb
  bandaSubtitulo: Rgb
  filo: Rgb
  texto: Rgb
  textoSuave: Rgb
  fila: Rgb
  filaAlterna: Rgb
  borde: Rgb
  encabezado: { fondo: Rgb; texto: Rgb }
  encabezadoCian: { fondo: Rgb; texto: Rgb }
  numero: { fondo: Rgb; texto: Rgb }
  numeroCian: { fondo: Rgb; texto: Rgb }
  cian: Rgb
  cianSuave: Rgb
  hecho: Rgb
  hechoSuave: Rgb
  paraAnotar: Rgb
  peligro: Rgb
  marca: Rgb
}

const LIMA: Rgb = [198, 249, 31]
const CIAN_LOGO: Rgb = [34, 211, 238]
const NOCHE_PROFUNDO: Rgb = [11, 15, 20]

const PALETAS: Record<'claro' | 'oscuro', Paleta> = {
  claro: {
    pagina: null,
    banda: [15, 23, 42],
    bandaTitulo: [255, 255, 255],
    bandaSubtitulo: [148, 163, 184],
    filo: LIMA,
    texto: [15, 23, 42],
    textoSuave: [100, 116, 139],
    fila: [255, 255, 255],
    filaAlterna: [244, 247, 250],
    borde: [213, 222, 232],
    encabezado: { fondo: [15, 23, 42], texto: LIMA },
    encabezadoCian: { fondo: [14, 116, 144], texto: [255, 255, 255] },
    numero: { fondo: [15, 23, 42], texto: LIMA },
    numeroCian: { fondo: [14, 116, 144], texto: [255, 255, 255] },
    cian: [14, 116, 144],
    cianSuave: [236, 254, 255],
    hecho: [5, 150, 105],
    hechoSuave: [209, 250, 229],
    paraAnotar: [255, 255, 255],
    peligro: [190, 18, 60],
    marca: [63, 98, 18],
  },
  oscuro: {
    pagina: NOCHE_PROFUNDO,
    banda: [18, 24, 32],
    bandaTitulo: [244, 247, 250],
    bandaSubtitulo: [148, 163, 184],
    filo: LIMA,
    texto: [244, 247, 250],
    textoSuave: [148, 163, 184],
    fila: [18, 24, 32],
    filaAlterna: [22, 30, 41],
    borde: [39, 52, 69],
    encabezado: { fondo: [28, 38, 52], texto: LIMA },
    encabezadoCian: { fondo: [8, 51, 68], texto: CIAN_LOGO },
    numero: { fondo: LIMA, texto: NOCHE_PROFUNDO },
    numeroCian: { fondo: CIAN_LOGO, texto: NOCHE_PROFUNDO },
    cian: CIAN_LOGO,
    cianSuave: [14, 37, 44],
    hecho: [16, 185, 129],
    hechoSuave: [18, 50, 48],
    paraAnotar: NOCHE_PROFUNDO,
    peligro: [251, 113, 133],
    marca: LIMA,
  },
}

const MARGEN = 14
const ALTO_BANDA = 34
const ALTO_PIE = 10

/** El logo de la app (favicon.svg), dibujado en un cuadrado de `lado` mm. */
function dibujarLogo(doc: import('jspdf').jsPDF, x: number, y: number, lado: number) {
  const k = lado / 512
  doc.setFillColor(...NOCHE_PROFUNDO)
  doc.setDrawColor(...LIMA)
  doc.setLineWidth(lado * 0.035)
  doc.roundedRect(x, y, lado, lado, lado * 0.2, lado * 0.2, 'FD')
  const puntos: [number, number][] = [
    [136, 128], [376, 128], [344, 192], [208, 192], [208, 224], [328, 224],
    [304, 280], [208, 280], [208, 320], [360, 320], [328, 384], [136, 384],
  ]
  const trazos = puntos.slice(1).map(([px, py], i) => [(px - puntos[i][0]) * k, (py - puntos[i][1]) * k])
  doc.setFillColor(...LIMA)
  doc.lines(trazos, x + puntos[0][0] * k, y + puntos[0][1] * k, [1, 1], 'F', true)
  doc.setFillColor(...CIAN_LOGO)
  doc.triangle(x + 368 * k, y + 128 * k, x + 416 * k, y + 192 * k, x + 360 * k, y + 192 * k, 'F')
}

/** Arma el PDF del día (A4, Helvetica, con los colores de la app) y lo descarga. */
export async function descargarPdfDia(planNombre: string, dia: Dia, modo: 'claro' | 'oscuro' = 'claro'): Promise<void> {
  const contenido = contenidoPdfDia(planNombre, dia)
  const c = PALETAS[modo]
  const [{ jsPDF }, { autoTable }] = await Promise.all([import('jspdf'), import('jspdf-autotable')])
  const doc = new jsPDF({ unit: 'mm', format: 'a4' })
  const altoPagina = doc.internal.pageSize.getHeight()
  const anchoPagina = doc.internal.pageSize.getWidth()
  const ancho = anchoPagina - 2 * MARGEN
  const limite = altoPagina - MARGEN - ALTO_PIE
  let y = MARGEN

  /** Pinta el fondo de la página actual (solo en modo oscuro), antes que todo lo demás. */
  function pintarFondo() {
    if (c.pagina !== null) {
      doc.setFillColor(...c.pagina)
      doc.rect(0, 0, anchoPagina, altoPagina, 'F')
    }
  }
  pintarFondo()

  /** Pasa de página si lo que sigue no entra (y entraría en una página nueva). */
  function lugar(necesario: number) {
    if (y + necesario > limite && MARGEN + necesario <= limite) {
      doc.addPage()
      pintarFondo()
      y = MARGEN
    }
  }

  function texto(linea: string, tamano: number, color: Rgb, estilo: 'normal' | 'bold' | 'italic' = 'normal', x = MARGEN) {
    doc.setFont('helvetica', estilo)
    doc.setFontSize(tamano)
    doc.setTextColor(...color)
    const lineas: string[] = doc.splitTextToSize(linea, ancho - (x - MARGEN))
    const altoLinea = tamano * 0.42
    lugar(altoLinea * lineas.length)
    doc.text(lineas, x, y + tamano * 0.3)
    y += altoLinea * lineas.length
  }

  /** Etiqueta con fondo suave ("Combinados", "Circuito · 3 vueltas"). */
  function etiqueta(linea: string) {
    doc.setFont('helvetica', 'bold')
    doc.setFontSize(8.5)
    lugar(8)
    const anchoTexto = Math.min(doc.getTextWidth(linea), ancho - 6)
    doc.setFillColor(...c.cianSuave)
    doc.roundedRect(MARGEN, y, anchoTexto + 6, 6, 1.5, 1.5, 'F')
    doc.setTextColor(...c.cian)
    doc.text(linea, MARGEN + 3, y + 4.1)
    y += 8
  }

  function tabla(
    head: string[],
    body: string[][],
    encabezado: { fondo: Rgb; texto: Rgb },
    columnaHecho: number,
    columnStyles: Record<number, { cellWidth?: number; halign?: 'center'; textColor?: Rgb }> = {},
    espacio = 7,
  ) {
    autoTable(doc, {
      startY: y + 1,
      margin: { left: MARGEN, right: MARGEN, top: MARGEN, bottom: MARGEN + ALTO_PIE },
      head: [head],
      body,
      theme: 'plain',
      styles: {
        font: 'helvetica',
        fontSize: 9.5,
        textColor: c.texto,
        fillColor: c.fila,
        cellPadding: { top: 2.4, bottom: 2.4, left: 3, right: 3 },
        lineColor: c.borde,
        lineWidth: { bottom: 0.2 },
        valign: 'middle',
      },
      headStyles: {
        fillColor: encabezado.fondo,
        textColor: encabezado.texto,
        fontStyle: 'bold',
        fontSize: 8,
        lineWidth: 0,
      },
      alternateRowStyles: { fillColor: c.filaAlterna },
      columnStyles,
      // Si la tabla pasa de página, la nueva también lleva el fondo.
      willDrawPage: (datos) => {
        if (datos.pageNumber > 1) {
          pintarFondo()
        }
      },
      didParseCell: (celda) => {
        if (celda.section !== 'body' || celda.column.index !== columnaHecho) {
          return
        }
        if (String(celda.cell.raw ?? '') !== '') {
          celda.cell.styles.textColor = c.hecho
          celda.cell.styles.fontStyle = 'bold'
          celda.cell.styles.fillColor = c.hechoSuave
        } else {
          // Liso, para anotar con birome.
          celda.cell.styles.fillColor = c.paraAnotar
        }
      },
    })
    y = (doc as unknown as { lastAutoTable: { finalY: number } }).lastAutoTable.finalY + espacio
  }

  /** Barra cian a la izquierda de un bloque, aunque pase de página. */
  function barraBloque(desdePagina: number, desdeY: number) {
    const hastaPagina = doc.getNumberOfPages()
    const hastaY = y - 4
    for (let pagina = desdePagina; pagina <= hastaPagina; pagina++) {
      doc.setPage(pagina)
      doc.setFillColor(...c.cian)
      const inicio = pagina === desdePagina ? desdeY : MARGEN
      const fin = pagina === hastaPagina ? hastaY : limite
      doc.rect(MARGEN - 5, inicio, 1.2, Math.max(fin - inicio, 0), 'F')
    }
    doc.setPage(hastaPagina)
  }

  // Encabezado: banda con el logo, el título y el plan, y un filo lima.
  doc.setFillColor(...c.banda)
  doc.rect(0, 0, anchoPagina, ALTO_BANDA, 'F')
  doc.setFillColor(...c.filo)
  doc.rect(0, ALTO_BANDA, anchoPagina, 1.2, 'F')
  dibujarLogo(doc, MARGEN, 9, 16)
  doc.setFont('helvetica', 'bold')
  doc.setFontSize(7.5)
  doc.setTextColor(...LIMA)
  doc.text('ERREME · PLAN DEL DÍA', MARGEN + 21, 12.5, { charSpace: 0.6 })
  doc.setFontSize(17)
  doc.setTextColor(...c.bandaTitulo)
  doc.text(doc.splitTextToSize(contenido.titulo, ancho - 21)[0], MARGEN + 21, 20.5)
  doc.setFont('helvetica', 'normal')
  doc.setFontSize(10)
  doc.setTextColor(...c.bandaSubtitulo)
  doc.text(doc.splitTextToSize(contenido.subtitulo, ancho - 21)[0], MARGEN + 21, 26.5)
  y = ALTO_BANDA + 9

  let numero = 0
  for (const bloque of contenido.bloques) {
    if (bloque.circuito !== null) {
      const filas = bloque.ejercicios.reduce((total, e) => total + Math.max(e.filas.length, 1), 0)
      lugar(30 + (filas + bloque.circuito.filasResultado.length + 2) * 9.5)
    } else {
      lugar(28)
    }
    const desdePagina = doc.getNumberOfPages()
    const desdeY = y
    if (bloque.circuito !== null) {
      etiqueta(bloque.circuito.titulo)
      for (const aviso of new Set(bloque.ejercicios.flatMap((e) => e.avisos))) {
        texto(`! ${aviso}`, 8.5, c.peligro)
      }
      const filasEjercicios = bloque.ejercicios.flatMap((ejercicio) => {
        const nombre = ejercicio.observacion !== null ? `${ejercicio.nombre}\n${ejercicio.observacion}` : ejercicio.nombre
        return ejercicio.filas.length > 0 ? ejercicio.filas.map((fila) => [nombre, fila[1], fila[2]]) : [[nombre, '-', '-']]
      })
      tabla(ENCABEZADO_CIRCUITO, filasEjercicios, c.encabezadoCian, -1, { 1: { cellWidth: 38 }, 2: { cellWidth: 55 } }, 3)
      if (bloque.circuito.resultado !== null) {
        texto(bloque.circuito.resultado, 10, c.hecho, 'bold')
        y += 1
      }
      tabla(ENCABEZADO_RESULTADO_CIRCUITO, bloque.circuito.filasResultado, c.encabezadoCian, 1, { 1: { cellWidth: 55 } })
      barraBloque(desdePagina, desdeY)
      continue
    }
    if (bloque.combinados) {
      etiqueta(`Combinados: ${bloque.ejercicios.map((e) => e.nombre).join(' + ')}`)
    }
    for (const ejercicio of bloque.ejercicios) {
      numero += 1
      lugar(16 + (ejercicio.filas.length + 1) * 9.5)
      // Número en un círculo y el nombre al lado.
      const colorNumero = bloque.combinados ? c.numeroCian : c.numero
      doc.setFillColor(...colorNumero.fondo)
      doc.circle(MARGEN + 3, y + 2.6, 3, 'F')
      doc.setFont('helvetica', 'bold')
      doc.setFontSize(8.5)
      doc.setTextColor(...colorNumero.texto)
      doc.text(String(numero), MARGEN + 3, y + 3.6, { align: 'center' })
      texto(ejercicio.nombre, 12.5, c.texto, 'bold', MARGEN + 8)
      y += 1
      if (ejercicio.observacion !== null) {
        texto(ejercicio.observacion, 9, c.textoSuave, 'italic', MARGEN + 8)
      }
      for (const aviso of ejercicio.avisos) {
        texto(`! ${aviso}`, 8.5, c.peligro, 'normal', MARGEN + 8)
      }
      tabla(ENCABEZADO, ejercicio.filas, bloque.combinados ? c.encabezadoCian : c.encabezado, 3, {
        0: { cellWidth: 16, halign: 'center', textColor: c.textoSuave },
        1: { cellWidth: 38 },
        3: { cellWidth: 55 },
      })
    }
    if (bloque.combinados) {
      barraBloque(desdePagina, desdeY)
    }
  }

  // Pie en cada página: filo lima, la marca y el número de página.
  const paginas = doc.getNumberOfPages()
  for (let pagina = 1; pagina <= paginas; pagina++) {
    doc.setPage(pagina)
    const yPie = altoPagina - MARGEN + 2
    doc.setDrawColor(...c.borde)
    doc.setLineWidth(0.3)
    doc.line(MARGEN, yPie - 5, anchoPagina - MARGEN, yPie - 5)
    doc.setFillColor(...LIMA)
    doc.rect(MARGEN, yPie - 5.6, 12, 1.2, 'F')
    doc.setFont('helvetica', 'bold')
    doc.setFontSize(8)
    doc.setTextColor(...c.marca)
    doc.text('Erreme', MARGEN, yPie)
    doc.setFont('helvetica', 'normal')
    doc.setTextColor(...c.textoSuave)
    doc.text(`${contenido.subtitulo} · Página ${pagina} de ${paginas}`, anchoPagina - MARGEN, yPie, { align: 'right' })
  }

  doc.save(contenido.nombreArchivo)
}
