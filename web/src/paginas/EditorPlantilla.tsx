import {
  ActionIcon,
  Alert,
  Badge,
  Button,
  Card,
  Code,
  type ComboboxParsedItem,
  Drawer,
  Group,
  Loader,
  Menu,
  Modal,
  type OptionsFilter,
  ScrollArea,
  SegmentedControl,
  Select,
  SimpleGrid,
  Stack,
  Anchor,
  Text,
  Textarea,
  TextInput,
  Title,
  UnstyledButton,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useIsMutating, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, type KeyboardEvent, type ReactNode, type RefObject, useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import {
  filtroEjercicios,
  LIMITE_EJERCICIOS,
  type OpcionEjercicio,
  opcionConTipo,
  opcionEjercicio,
  porNombre,
} from '../busqueda'
import { agruparEnBloques, destinosAlMover } from '../bloques'
import { conNombre, EJEMPLO_DIA, escribirDia, leerEscritura, type RenglonEscrito, vueltasDeBloque } from '../escrituraDia'
import {
  describirParte,
  EJEMPLO_NOTACION,
  escribirNotacion,
  leerNotacion,
  type Notacion,
  type SerieNotada,
  seriesDeNotacion,
} from '../notacionSeries'
import {
  describirSeriesVolumen,
  leerSeriesVolumen,
  SERIES_MAXIMAS,
  type SeriesVolumen,
  textoSeriesVolumen,
} from '../seriesVolumen'
import {
  type EntradaVocabulario,
  normalizarVocabulario,
  type Resolucion,
  resolverNombre,
} from '../resolverNombres'
import { useSesion } from '../sesion/contexto'
import { AsignarPlantilla } from './AsignarPlantilla'
import { Confirmacion } from './Jugadores'
import { FormularioMoverDia } from './MoverDia'
import { nombreDeUsuario, useEntrenadores } from './entrenadores'
import { fechaCorta, formatoTiempo } from './formatoPlan'
import { PasarPlantilla } from './PasarPlantilla'
import { BotonVideo, ModalVideo, type VideoAbierto } from './ModalVideo'
import { RecuadroBloque } from './RecuadroBloque'
import { TIPOS } from './tiposEjercicio'

type Plantilla = components['schemas']['PlantillaResponse']
type Ejercicio = components['schemas']['EjercicioResponse']

// ---------------------------------------------------------------------------
// La forma común del editor (decisión 105): T55 la arma desde la plantilla y T58,
// desde el plan asignado. Lo que se manda al agregar usa los cuerpos de la decisión 70.

export type TipoCarga = 'PORCENTAJE_RM' | 'KILOS_FIJOS' | 'SIN_CARGA'

export interface SerieEditable {
  id: number
  tipoCarga: TipoCarga
  repeticiones?: number | null
  repeticionesParte2?: number | null
  segundos?: number | null
  alMaximo?: boolean
  porcentaje?: number | null
  kilos?: number | null
  ejercicioBaseId?: number | null
  ejercicioBaseNombre?: string | null
  /** Solo en el plan asignado: la serie tiene resultado (decisión 75). */
  hecha?: boolean
}

export interface EjercicioEditable {
  id: number
  ejercicioId: number
  ejercicioNombre: string
  ejercicioVideo?: string | null
  observacion?: string | null
  /** Va en el mismo bloque que el ejercicio anterior del día (decisión 121). */
  combinadoConAnterior?: boolean
  /** Inicio de un circuito (decisión 153); `vueltas` es null si son libres. */
  circuito?: boolean
  vueltas?: number | null
  series: SerieEditable[]
}

export interface DiaEditable {
  id: number
  numero: number
  nombre?: string | null
  ejercicios: EjercicioEditable[]
  // Solo en el plan asignado (decisiones 73, 74 y 77): con fechaActual, el día se mueve
  // a otra fecha en lugar de cambiar de número.
  fechaActual?: string
  fechaOriginal?: string
  movidoPorEntrenador?: boolean
  tieneComentario?: boolean
}

export interface SemanaEditable {
  id: number
  numero: number
  dias: DiaEditable[]
}

export type NuevaSerie = components['schemas']['CrearPlantillaRequestSerie']
export type NuevoEjercicio = components['schemas']['CrearPlantillaRequestEjercicio']
export type NuevoDia = components['schemas']['CrearPlantillaRequestDia']
export type NuevaSemana = components['schemas']['CrearPlantillaRequestSemana']

/** A dónde va un día: otro número en la plantilla u otra fecha en el plan asignado (74). */
export type DestinoDia = { porNumero: number } | { porFecha: string }

/**
 * Las operaciones del editor. Cada una devuelve true si se guardó; el error ya lo
 * avisó quien las implementa.
 */
export interface Operaciones {
  agregarSemana: (semana: NuevaSemana) => Promise<boolean>
  moverSemana: (semanaId: number, posicion: number) => Promise<boolean>
  quitarSemana: (semanaId: number) => Promise<boolean>
  agregarDia: (semanaId: number, dia: NuevoDia) => Promise<boolean>
  renombrarDia: (diaId: number, nombre: string) => Promise<boolean>
  moverDia: (diaId: number, destino: DestinoDia) => Promise<boolean>
  quitarDia: (diaId: number) => Promise<boolean>
  agregarEjercicio: (diaId: number, ejercicio: NuevoEjercicio) => Promise<boolean>
  agregarEjercicioAlBloque: (ejercicioId: number, ejercicio: NuevoEjercicio) => Promise<boolean>
  cambiarObservacion: (ejercicioId: number, observacion: string) => Promise<boolean>
  moverEjercicio: (ejercicioId: number, posicion: number) => Promise<boolean>
  quitarEjercicio: (ejercicioId: number) => Promise<boolean>
  /** Otro ejercicio del catálogo en su lugar, con las mismas series. */
  reemplazarEjercicio: (ejercicioId: number, nuevoId: number) => Promise<boolean>
  /** Mueve el bloque entero, lo deshace o saca un ejercicio del bloque (decisión 135). */
  moverBloque: (ejercicioId: number, posicion: number) => Promise<boolean>
  deshacerBloque: (ejercicioId: number) => Promise<boolean>
  sacarDelBloque: (ejercicioId: number) => Promise<boolean>
  /** Cambia las vueltas de un circuito (`null` las deja libres) o lo deshace (decisión 153). */
  cambiarVueltasCircuito: (ejercicioId: number, vueltas: number | null) => Promise<boolean>
  deshacerCircuito: (ejercicioId: number) => Promise<boolean>
  /**
   * Une un ejercicio suelto con lo de arriba (decisión 143): con un suelto forma un bloque
   * nuevo; con un bloque, entra al final de ese bloque.
   */
  unirConElDeArriba: (ejercicioId: number) => Promise<boolean>
  agregarSerie: (ejercicioId: number, serie: NuevaSerie) => Promise<boolean>
  /** Varias series al final del ejercicio, en un solo pedido (decisión 120). */
  agregarSeries: (ejercicioId: number, series: NuevaSerie[]) => Promise<boolean>
  reemplazarSerie: (serieId: number, serie: NuevaSerie) => Promise<boolean>
  /**
   * Todas las series del ejercicio por las nuevas, todo o nada (decisión 138). observacion
   * undefined deja la que tiene; vacía la borra.
   */
  reemplazarSeries: (ejercicioId: number, series: NuevaSerie[], observacion?: string) => Promise<boolean>
  moverSerie: (serieId: number, posicion: number) => Promise<boolean>
  quitarSerie: (serieId: number) => Promise<boolean>
  /**
   * Todo el contenido del día por los ejercicios nuevos, con sus bloques y series, todo o nada
   * ("Importar escritura", decisión 139).
   */
  reemplazarDia: (diaId: number, ejercicios: NuevoEjercicio[]) => Promise<boolean>
}

// ---------------------------------------------------------------------------
// Formato

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const NUMERO = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2 })
const ENTERO = /^\d+$/
const DECIMAL = /^\d+([.,]\d+)?$/
const AJUSTE = /^[+-]?\d+([.,]\d+)?$/
const DIAS_POSIBLES = [1, 2, 3, 4, 5, 6, 7]
const CAJON = { content: { flex: '0 0 auto', width: '100%', height: 'auto', maxHeight: '90dvh' } } as const

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

function numero(valor: number): string {
  return NUMERO.format(valor)
}

/** "su día" o "sus 3 días". */
function conSus(cantidad: number, singular: string, plural: string): string {
  return cantidad === 1 ? `con su ${singular}` : `con sus ${cantidad} ${plural}`
}

/** Las series con resultado de un ejercicio, un día o una semana del plan asignado. */
function hechasDe(ejercicios: EjercicioEditable[]): number {
  return ejercicios.reduce((total, ejercicio) => total + ejercicio.series.filter((s) => s.hecha).length, 0)
}

/**
 * Lo que se pierde al quitar algo del plan asignado: los resultados quedan en el historial
 * (decisión 75) y los comentarios se borran con su día (77). null si no hay nada.
 */
function avisoAlQuitar(hechas: number, comentarios: number): string | null {
  const partes: string[] = []
  if (hechas === 1) {
    partes.push('Tiene 1 serie hecha: su resultado queda en el historial del jugador, pero no en el plan.')
  } else if (hechas > 1) {
    partes.push(`Tiene ${hechas} series hechas: sus resultados quedan en el historial del jugador, pero no en el plan.`)
  }
  if (comentarios === 1) {
    partes.push('El comentario del jugador se borra.')
  } else if (comentarios > 1) {
    partes.push(`Los ${comentarios} comentarios del jugador se borran.`)
  }
  return partes.length === 0 ? null : partes.join(' ')
}

/** El base se nombra solo si es otro ejercicio. */
function baseEsOtro(serie: SerieEditable, ejercicioId: number): boolean {
  return serie.ejercicioBaseId != null && serie.ejercicioBaseId !== ejercicioId
}

/** "8 reps · 75 % de SENTADILLA", "8+4 reps · 20 kg", "30 s · sin carga" o "máx. reps · 75 %". */
function textoSerie(serie: SerieEditable, ejercicio: EjercicioEditable): string {
  let volumen: string
  if (serie.alMaximo) {
    volumen = 'máx. reps'
  } else if (serie.segundos != null) {
    volumen = formatoTiempo(serie.segundos)
  } else {
    const repes = `${serie.repeticiones ?? ''}${serie.repeticionesParte2 != null ? `+${serie.repeticionesParte2}` : ''}`
    volumen = `${repes} ${repes === '1' ? 'rep' : 'reps'}`
  }
  let carga = 'sin carga'
  if (serie.tipoCarga === 'KILOS_FIJOS' && serie.kilos != null) {
    carga = `${numero(serie.kilos)} kg`
  } else if (serie.tipoCarga === 'PORCENTAJE_RM' && serie.porcentaje != null) {
    carga = `${numero(serie.porcentaje)} %`
    if (baseEsOtro(serie, ejercicio.ejercicioId)) {
      carga += ` de ${serie.ejercicioBaseNombre ?? ''}`
    }
  }
  return `${volumen} · ${carga}`
}

interface Progresion {
  porcentaje: number
  kilos: number
}

/** Redondeo a 2 decimales para evitar ruido de punto flotante (ej. 70.1 + 0.2). */
function redondear(valor: number): number {
  const resultado = Math.round(valor * 100) / 100
  return resultado === 0 ? 0 : resultado
}

/** Vacío devuelve 0; número válido (positivo, negativo o 0, con coma o punto) devuelve su valor; inválido devuelve null. */
function ajusteDecimal(texto: string): number | null {
  const limpio = texto.trim()
  if (limpio === '') {
    return 0
  }
  if (!AJUSTE.test(limpio)) {
    return null
  }
  const valor = Number(limpio.replace(',', '.'))
  return valor === 0 ? 0 : valor
}

/** Los campos de una serie que pide su tipo de carga, para copiarla o duplicar su semana. */
function camposDeSerie(serie: SerieEditable, ejercicioId: number, progresion?: Progresion): NuevaSerie {
  const campos: NuevaSerie = { tipoCarga: serie.tipoCarga }
  if (serie.alMaximo) {
    campos.alMaximo = true
  } else if (serie.segundos != null) {
    campos.segundos = serie.segundos
  } else {
    campos.repeticiones = serie.repeticiones ?? undefined
    if (serie.repeticionesParte2 != null) {
      campos.repeticionesParte2 = serie.repeticionesParte2
    }
  }
  if (serie.tipoCarga === 'PORCENTAJE_RM') {
    const base = serie.porcentaje
    campos.porcentaje =
      base == null
        ? undefined
        : progresion !== undefined && progresion.porcentaje !== 0
          ? redondear(base + progresion.porcentaje)
          : base
    if (baseEsOtro(serie, ejercicioId)) {
      campos.ejercicioBaseId = serie.ejercicioBaseId ?? undefined
    }
  }
  if (serie.tipoCarga === 'KILOS_FIJOS') {
    const base = serie.kilos
    campos.kilos =
      base == null
        ? undefined
        : progresion !== undefined && progresion.kilos !== 0
          ? redondear(base + progresion.kilos)
          : base
  }
  return campos
}

/** Una copia completa de la semana, para "Duplicar". */
function copiaDeSemana(semana: SemanaEditable, progresion?: Progresion): NuevaSemana {
  return {
    dias: semana.dias.map((dia) => ({
      numero: dia.numero,
      nombre: dia.nombre ?? undefined,
      ejercicios: dia.ejercicios.map((ejercicio) => ({
        ejercicioId: ejercicio.ejercicioId,
        observacion: ejercicio.observacion ?? undefined,
        combinadoConAnterior: ejercicio.combinadoConAnterior ?? false,
        series: ejercicio.series.map((serie) => camposDeSerie(serie, ejercicio.ejercicioId, progresion)),
      })),
    })),
  }
}

/** Cantidad de series cuya carga queda fuera de los límites de la API (% en (0, 115], kg > 0). */
function seriesFueraDeRango(copia: NuevaSemana): number {
  let fuera = 0
  for (const dia of copia.dias ?? []) {
    for (const ejercicio of dia.ejercicios ?? []) {
      for (const serie of ejercicio.series ?? []) {
        if (
          serie.tipoCarga === 'PORCENTAJE_RM' &&
          serie.porcentaje !== undefined &&
          (serie.porcentaje <= 0 || serie.porcentaje > 115)
        ) {
          fuera++
        }
        if (serie.tipoCarga === 'KILOS_FIJOS' && serie.kilos !== undefined && serie.kilos <= 0) {
          fuera++
        }
      }
    }
  }
  return fuera
}

function avisoFueraDeRango(cantidad: number): string {
  const sujeto = cantidad === 1 ? '1 serie queda' : `${cantidad} series quedan`
  return `${sujeto} fuera de los límites (% mayor que 0 hasta 115, kg mayor que 0). Ajustá los valores para duplicar.`
}

// ---------------------------------------------------------------------------
// El formulario de una serie (decisión 70)

type Volumen = 'reps' | 'tiempo' | 'maximo'

interface ValoresSerie {
  volumen: Volumen
  repeticiones: string
  parte2: string
  segundos: string
  carga: TipoCarga
  porcentaje: string
  kilos: string
  /** null: el mismo ejercicio. */
  baseId: string | null
}

interface ErroresSerie {
  repeticiones?: string
  parte2?: string
  segundos?: string
  porcentaje?: string
  kilos?: string
}

const SERIE_NUEVA: ValoresSerie = {
  volumen: 'reps',
  repeticiones: '',
  parte2: '',
  segundos: '',
  carga: 'PORCENTAJE_RM',
  porcentaje: '',
  kilos: '',
  baseId: null,
}

const ENTERO_INVALIDO = 'Ingresá un número entero mayor que 0'

function entero(texto: string): number | null {
  const limpio = texto.trim()
  return ENTERO.test(limpio) && Number(limpio) > 0 ? Number(limpio) : null
}

function decimal(texto: string): number | null {
  const limpio = texto.trim()
  if (!DECIMAL.test(limpio)) {
    return null
  }
  const valor = Number(limpio.replace(',', '.'))
  return valor > 0 ? valor : null
}

/** 82.5 → "82,5". */
function conComa(valor: number | null | undefined): string {
  return valor == null ? '' : String(valor).replace('.', ',')
}

function desdeSerie(serie: SerieEditable, ejercicioId: number): ValoresSerie {
  return {
    volumen: serie.alMaximo ? 'maximo' : serie.segundos != null ? 'tiempo' : 'reps',
    repeticiones: serie.repeticiones != null ? String(serie.repeticiones) : '',
    parte2: serie.repeticionesParte2 != null ? String(serie.repeticionesParte2) : '',
    segundos: serie.segundos != null ? String(serie.segundos) : '',
    carga: serie.tipoCarga,
    porcentaje: conComa(serie.porcentaje),
    kilos: conComa(serie.kilos),
    baseId: baseEsOtro(serie, ejercicioId) ? String(serie.ejercicioBaseId) : null,
  }
}

function validarSerie(valores: ValoresSerie): ErroresSerie {
  const errores: ErroresSerie = {}
  if (valores.volumen === 'reps') {
    if (entero(valores.repeticiones) === null) {
      errores.repeticiones = ENTERO_INVALIDO
    }
    if (valores.parte2.trim() !== '' && entero(valores.parte2) === null) {
      errores.parte2 = ENTERO_INVALIDO
    }
  } else if (valores.volumen === 'tiempo' && entero(valores.segundos) === null) {
    errores.segundos = ENTERO_INVALIDO
  }
  return { ...errores, ...validarCarga(valores) }
}

/** Solo la carga: en "series × volumen" el volumen sale del campo. */
function validarCarga(valores: ValoresSerie): ErroresSerie {
  const errores: ErroresSerie = {}
  if (valores.carga === 'PORCENTAJE_RM') {
    const porcentaje = decimal(valores.porcentaje)
    if (porcentaje === null || porcentaje > 115) {
      errores.porcentaje = 'Ingresá un porcentaje mayor que 0 y hasta 115'
    }
  }
  if (valores.carga === 'KILOS_FIJOS' && decimal(valores.kilos) === null) {
    errores.kilos = 'Ingresá kilos mayores que 0 (con coma decimal)'
  }
  return errores
}

/** Solo los campos del volumen y del tipo de carga elegidos. */
function aSerie(valores: ValoresSerie, ejercicioId: number | null, tieneRmBaseDefault = false): NuevaSerie {
  const serie: NuevaSerie = { tipoCarga: valores.carga }
  if (valores.volumen === 'maximo') {
    serie.alMaximo = true
  } else if (valores.volumen === 'reps') {
    serie.repeticiones = entero(valores.repeticiones) ?? undefined
    if (valores.parte2.trim() !== '') {
      serie.repeticionesParte2 = entero(valores.parte2) ?? undefined
    }
  } else {
    serie.segundos = entero(valores.segundos) ?? undefined
  }
  if (valores.carga === 'PORCENTAJE_RM') {
    serie.porcentaje = decimal(valores.porcentaje) ?? undefined
    if (valores.baseId !== null && (tieneRmBaseDefault || Number(valores.baseId) !== ejercicioId)) {
      serie.ejercicioBaseId = Number(valores.baseId)
    } else if (valores.baseId === null && tieneRmBaseDefault && ejercicioId !== null) {
      serie.ejercicioBaseId = ejercicioId
    }
  }
  if (valores.carga === 'KILOS_FIJOS') {
    serie.kilos = decimal(valores.kilos) ?? undefined
  }
  return serie
}

/** Los valores con el volumen leído del campo "series × volumen". */
function conVolumen(valores: ValoresSerie, leido: SeriesVolumen): ValoresSerie {
  return {
    ...valores,
    volumen: leido.segundos !== undefined ? 'tiempo' : 'reps',
    repeticiones: leido.repeticiones !== undefined ? String(leido.repeticiones) : '',
    parte2: leido.repeticionesParte2 !== undefined ? String(leido.repeticionesParte2) : '',
    segundos: leido.segundos !== undefined ? String(leido.segundos) : '',
  }
}

interface ErroresVarias extends ErroresSerie {
  seriesVolumen?: string
}

function leerCantidadSeries(texto: string): { valor: number } | { error: string } {
  const cantidad = entero(texto)
  if (cantidad === null || cantidad > SERIES_MAXIMAS) {
    return { error: `Las series van de 1 a ${SERIES_MAXIMAS}` }
  }
  return { valor: cantidad }
}

/**
 * Las series iguales de "series × volumen" (o cantidad de series al máximo) con la carga elegida,
 * o null y los errores. Con "Por tiempo" elegido (valores.volumen), el volumen son segundos.
 */
function seriesIguales(
  texto: string,
  cantidadTexto: string,
  valores: ValoresSerie,
  ejercicioId: number | null,
  tieneRmBaseDefault = false,
): { series: NuevaSerie[] | null; errores: ErroresVarias } {
  const errores: ErroresVarias = validarCarga(valores)
  if (valores.volumen === 'maximo') {
    const leido = leerCantidadSeries(cantidadTexto)
    if ('error' in leido) {
      errores.seriesVolumen = leido.error
    }
    if ('error' in leido || Object.keys(errores).length > 0) {
      return { series: null, errores }
    }
    const serie = aSerie(valores, ejercicioId, tieneRmBaseDefault)
    return { series: Array.from({ length: leido.valor }, () => ({ ...serie })), errores }
  }
  const leido = leerSeriesVolumen(texto, valores.volumen === 'tiempo')
  if ('error' in leido) {
    errores.seriesVolumen = leido.error
  }
  if ('error' in leido || Object.keys(errores).length > 0) {
    return { series: null, errores }
  }
  const serie = aSerie(conVolumen(valores, leido.valor), ejercicioId, tieneRmBaseDefault)
  return { series: Array.from({ length: leido.valor.series }, () => ({ ...serie })), errores }
}

type Opcion = OpcionEjercicio

function conOpcionSiFalta(opciones: Opcion[], id: number | null | undefined, nombre: string | null | undefined): Opcion[] {
  if (id == null || opciones.some((o) => o.value === String(id))) {
    return opciones
  }
  return [...opciones, { value: String(id), label: nombre ?? '' }]
}

/** Un base desactivado no está entre las opciones: se suma para que se vea. */
function conBaseDesactivado(
  opciones: Opcion[],
  serie: SerieEditable | null,
  ejercicioId: number,
  baseId: string | null,
): Opcion[] {
  return serie !== null && baseEsOtro(serie, ejercicioId) && baseId !== null
    ? conOpcionSiFalta(opciones, serie.ejercicioBaseId, serie.ejercicioBaseNombre)
    : opciones
}

/** Por repeticiones, por tiempo o al máximo de repeticiones. */
function ElegirVolumen({ valor, alCambiar }: { valor: Volumen; alCambiar: (volumen: Volumen) => void }) {
  return (
    <SegmentedControl
      aria-label="Volumen"
      fullWidth
      value={valor}
      onChange={(elegido) => alCambiar(elegido as Volumen)}
      data={[
        { value: 'reps', label: 'Por repeticiones' },
        { value: 'tiempo', label: 'Por tiempo' },
        { value: 'maximo', label: 'Máximas' },
      ]}
    />
  )
}

function manejarEnter(evento: KeyboardEvent<HTMLElement>, accion?: () => void) {
  if (accion !== undefined && evento.key === 'Enter' && !evento.nativeEvent.isComposing) {
    evento.preventDefault()
    accion()
  }
}

/**
 * Una serie de la notación escrita como cuerpo de la API. Sin ejercicio base: las series en %
 * toman el RM base del catálogo (decisión 137), que la API pone sola.
 */
function nuevaDeNotada(serie: SerieNotada): NuevaSerie {
  const nueva: NuevaSerie = {
    tipoCarga: serie.porcentaje !== undefined ? 'PORCENTAJE_RM' : serie.kilos !== undefined ? 'KILOS_FIJOS' : 'SIN_CARGA',
  }
  if (serie.alMaximo) {
    nueva.alMaximo = true
  }
  if (serie.repeticiones !== undefined) {
    nueva.repeticiones = serie.repeticiones
  }
  if (serie.repeticionesParte2 !== undefined) {
    nueva.repeticionesParte2 = serie.repeticionesParte2
  }
  if (serie.segundos !== undefined) {
    nueva.segundos = serie.segundos
  }
  if (serie.porcentaje !== undefined) {
    nueva.porcentaje = serie.porcentaje
  }
  if (serie.kilos !== undefined) {
    nueva.kilos = serie.kilos
  }
  return nueva
}

/** La línea leída con sus series como cuerpos de la API, o el error que dice qué no entendió. */
function leerLinea(texto: string): { notacion: Notacion; series: NuevaSerie[] } | { error: string } {
  const leido = leerNotacion(texto)
  if ('error' in leido) {
    return leido
  }
  return { notacion: leido.valor, series: seriesDeNotacion(leido.valor).map(nuevaDeNotada) }
}

/** El campo de la notación escrita (decisión 138), con lo que entendió debajo. */
function CampoNotacion({
  valor,
  error,
  inputRef,
  autoFocus,
  alCambiar,
  alGuardar,
}: {
  valor: string
  error?: string
  inputRef?: RefObject<HTMLInputElement | null>
  autoFocus?: boolean
  alCambiar: (valor: string) => void
  alGuardar: () => void
}) {
  const leido = leerNotacion(valor)
  const entendido =
    'valor' in leido ? (
      <Stack gap={0} component="span">
        {leido.valor.partes.map((parte, i) => (
          <span key={i}>{describirParte(parte)}</span>
        ))}
        {leido.valor.observacion !== undefined && leido.valor.observacion !== '' && (
          <span>Observación: {leido.valor.observacion}</span>
        )}
      </Stack>
    ) : undefined
  return (
    <TextInput
      ref={inputRef}
      label="Series"
      required
      placeholder={EJEMPLO_NOTACION}
      autoComplete="off"
      autoCapitalize="off"
      autoCorrect="off"
      spellCheck={false}
      data-autofocus={autoFocus || undefined}
      enterKeyHint="done"
      value={valor}
      description={entendido}
      error={error}
      inputWrapperOrder={['label', 'input', 'description', 'error']}
      onChange={(evento) => alCambiar(evento.currentTarget.value)}
      onKeyDown={(evento) => manejarEnter(evento, alGuardar)}
    />
  )
}

/**
 * "Series × repeticiones" o "Series × segundos" (por tiempo), con lo que entendió debajo
 * (decisión 120).
 */
function CampoSeriesVolumen({
  valor,
  porTiempo,
  error,
  inputRef,
  autoFocus,
  teclaEnter = 'next',
  alCambiar,
  alSiguiente,
}: {
  valor: string
  porTiempo: boolean
  error?: string
  inputRef?: RefObject<HTMLInputElement | null>
  autoFocus?: boolean
  teclaEnter?: 'next' | 'done'
  alCambiar: (valor: string) => void
  alSiguiente?: () => void
}) {
  const leido = leerSeriesVolumen(valor, porTiempo)
  return (
    <TextInput
      ref={inputRef}
      label={porTiempo ? 'Series × segundos' : 'Series × repeticiones'}
      required
      placeholder={porTiempo ? '3x30' : '3x6'}
      autoComplete="off"
      data-autofocus={autoFocus || undefined}
      enterKeyHint={alSiguiente !== undefined ? teclaEnter : undefined}
      value={valor}
      description={'valor' in leido ? describirSeriesVolumen(leido.valor) : undefined}
      error={'valor' in leido ? undefined : error}
      inputWrapperOrder={['label', 'input', 'description', 'error']}
      onChange={(evento) => alCambiar(evento.currentTarget.value)}
      onKeyDown={alSiguiente === undefined ? undefined : (evento) => manejarEnter(evento, alSiguiente)}
    />
  )
}

function CampoCantidadSeries({
  valor,
  error,
  inputRef,
  autoFocus,
  teclaEnter = 'next',
  alCambiar,
  alSiguiente,
}: {
  valor: string
  error?: string
  inputRef?: RefObject<HTMLInputElement | null>
  autoFocus?: boolean
  teclaEnter?: 'next' | 'done'
  alCambiar: (valor: string) => void
  alSiguiente?: () => void
}) {
  const leido = leerCantidadSeries(valor)
  return (
    <TextInput
      ref={inputRef}
      label="Cantidad de series"
      required
      inputMode="numeric"
      placeholder="1"
      autoComplete="off"
      data-autofocus={autoFocus || undefined}
      enterKeyHint={alSiguiente !== undefined ? teclaEnter : undefined}
      value={valor}
      description={
        'valor' in leido ? `${leido.valor} ${leido.valor === 1 ? 'serie' : 'series'} al máximo` : undefined
      }
      error={'valor' in leido ? undefined : error}
      inputWrapperOrder={['label', 'input', 'description', 'error']}
      onChange={(evento) => alCambiar(evento.currentTarget.value)}
      onKeyDown={alSiguiente === undefined ? undefined : (evento) => manejarEnter(evento, alSiguiente)}
    />
  )
}

/** Los campos de "series × volumen": por repeticiones, por tiempo o cantidad de series al máximo. */
function CamposSeriesVolumen({
  texto,
  cantidad,
  valores,
  error,
  inputRef,
  autoFocus,
  alCambiarTexto,
  alCambiarCantidad,
  alCambiarValores,
  alSiguiente,
}: {
  texto: string
  cantidad: string
  valores: ValoresSerie
  error?: string
  inputRef?: RefObject<HTMLInputElement | null>
  autoFocus?: boolean
  alCambiarTexto: (texto: string) => void
  alCambiarCantidad: (cantidad: string) => void
  alCambiarValores: (valores: ValoresSerie) => void
  alSiguiente?: () => void
}) {
  const teclaEnter = valores.carga === 'SIN_CARGA' ? 'done' : 'next'
  return (
    <>
      <ElegirVolumen valor={valores.volumen} alCambiar={(volumen) => alCambiarValores({ ...valores, volumen })} />
      {valores.volumen === 'maximo' ? (
        <CampoCantidadSeries
          valor={cantidad}
          error={error}
          inputRef={inputRef}
          autoFocus={autoFocus}
          teclaEnter={teclaEnter}
          alCambiar={alCambiarCantidad}
          alSiguiente={alSiguiente}
        />
      ) : (
        <CampoSeriesVolumen
          valor={texto}
          porTiempo={valores.volumen === 'tiempo'}
          error={error}
          inputRef={inputRef}
          autoFocus={autoFocus}
          teclaEnter={teclaEnter}
          alCambiar={alCambiarTexto}
          alSiguiente={alSiguiente}
        />
      )}
    </>
  )
}

/**
 * El buscador de ejercicios del catálogo, con el alta rápida de uno nuevo (nombre y tipo) sin
 * salir del editor: el nuevo queda elegido.
 */
function filtroConVocabulario(vocabulario: EntradaVocabulario[]): OptionsFilter {
  if (vocabulario.length === 0) {
    return filtroEjercicios
  }
  return ({ options, search, limit }) => {
    const base = filtroEjercicios({ options, search, limit })
    const buscado = normalizarVocabulario(search)
    if (buscado === '' || base.length >= limit) {
      return base
    }
    const yaEstan = new Set(base.map((o) => ('value' in o ? o.value : '')))
    const idsVocab = new Set(
      vocabulario
        .filter((v) => normalizarVocabulario(v.texto).includes(buscado))
        .map((v) => String(v.ejercicioId)),
    )
    if (idsVocab.size === 0) {
      return base
    }
    const extras: ComboboxParsedItem[] = []
    for (const opcion of options) {
      if (base.length + extras.length >= limit) {
        break
      }
      if ('value' in opcion && !yaEstan.has(opcion.value) && idsVocab.has(opcion.value)) {
        extras.push(opcion)
      }
    }
    return [...base, ...extras]
  }
}

function SelectorEjercicio({
  opciones,
  vocabulario = [],
  valor,
  error,
  label = 'Ejercicio',
  posicionLista = 'abajo',
  inputRef,
  siguienteRef,
  autoFocus,
  alCambiar,
}: {
  opciones: Opcion[]
  vocabulario?: EntradaVocabulario[]
  valor: string | null
  error?: string
  label?: string
  posicionLista?: 'abajo' | 'arriba'
  inputRef?: RefObject<HTMLInputElement | null>
  siguienteRef?: RefObject<HTMLInputElement | null>
  autoFocus?: boolean
  alCambiar: (valor: string | null, textoBuscado?: string) => void
}) {
  // Lo que tipeó la persona: el evento input no llega cuando el Select borra la búsqueda al
  // perder el foco (por ejemplo, al tocar "+ Crear"), así que el nombre no se pierde.
  const [escrito, setEscrito] = useState('')
  const [creando, setCreando] = useState<string | null>(null)
  const [saltar, setSaltar] = useState(0)
  // Sin un ejercicio elegido, lo escrito es el nombre del nuevo.
  const nombreBuscado = valor === null ? escrito.trim() : ''

  useEffect(() => {
    if (saltar > 0) {
      siguienteRef?.current?.focus()
    }
  }, [saltar, siguienteRef])

  return (
    <Stack gap={4}>
      <Select
        ref={inputRef}
        label={label}
        placeholder="Buscá un ejercicio"
        searchable
        required
        allowDeselect={false}
        selectFirstOptionOnChange
        data-autofocus={autoFocus || undefined}
        enterKeyHint={siguienteRef !== undefined ? 'next' : undefined}
        filter={filtroConVocabulario(vocabulario)}
        limit={LIMITE_EJERCICIOS}
        maxDropdownHeight={200}
        comboboxProps={
          posicionLista === 'arriba'
            ? { position: 'top-start', offset: 28, middlewares: { flip: false, shift: true } }
            : { position: 'bottom-start', middlewares: { flip: false, shift: true } }
        }
        renderOption={opcionConTipo}
        nothingFoundMessage="No hay ejercicios con ese nombre"
        data={opciones}
        value={valor}
        error={error}
        onInput={(evento) => setEscrito(evento.currentTarget.value)}
        onChange={(nuevoValor) => {
          const buscado = escrito.trim()
          setEscrito('')
          alCambiar(nuevoValor, buscado)
        }}
        onOptionSubmit={siguienteRef === undefined ? undefined : () => setSaltar((n) => n + 1)}
        onKeyDown={
          siguienteRef === undefined
            ? undefined
            : (evento) => {
                if (evento.key === 'Enter' && !evento.nativeEvent.isComposing) {
                  evento.preventDefault()
                  const listaId = evento.currentTarget.getAttribute('aria-controls')
                  const resaltada = listaId
                    ? document.getElementById(listaId)?.querySelector('[data-combobox-selected]')
                    : null
                  if (resaltada === null && valor !== null) {
                    siguienteRef.current?.focus()
                  }
                }
              }
        }
      />
      {creando === null ? (
        <Group>
          <Button variant="subtle" size="compact-sm" onClick={() => setCreando(nombreBuscado)}>
            {nombreBuscado === '' ? '+ Crear ejercicio nuevo' : `+ Crear "${nombreBuscado}"`}
          </Button>
        </Group>
      ) : (
        <AltaRapidaEjercicio
          nombreInicial={creando}
          alCrear={(id) => {
            setCreando(null)
            alCambiar(String(id))
            if (siguienteRef !== undefined) {
              setSaltar((n) => n + 1)
            }
          }}
          alCancelar={() => setCreando(null)}
        />
      )}
    </Stack>
  )
}

/**
 * El alta de un ejercicio del catálogo dentro de un formulario del editor: nombre y tipo, con
 * P elegido. No es un <form> porque va dentro de otro; Enter en el nombre lo crea.
 */
function AltaRapidaEjercicio({
  nombreInicial,
  alCrear,
  alCancelar,
}: {
  nombreInicial: string
  alCrear: (id: number) => void
  alCancelar: () => void
}) {
  const queryClient = useQueryClient()
  const [nombre, setNombre] = useState(nombreInicial)
  const [tipo, setTipo] = useState(TIPOS[0])
  const [error, setError] = useState<string | null>(null)

  const crear = useMutation({
    mutationFn: (body: { nombre: string; tipo: string }) => pedir(cliente.POST('/api/ejercicios', { body })),
    onSuccess: (nuevo) => {
      // El nuevo entra ya en las opciones, para que el buscador lo muestre elegido.
      queryClient.setQueryData<Ejercicio[]>(['ejercicios'], (lista) => (lista === undefined ? lista : [...lista, nuevo]))
      void queryClient.invalidateQueries({ queryKey: ['ejercicios'] })
      notifications.show({ color: 'green', message: `Creaste ${nuevo.nombre ?? ''}` })
      alCrear(nuevo.id ?? 0)
    },
    onError: (e) =>
      setError(e instanceof ErrorApi && e.status === 409 ? 'Ya existe un ejercicio con ese nombre' : mensajeDeError(e)),
  })

  function enviar() {
    if (nombre.trim() === '') {
      setError('Ingresá el nombre')
      return
    }
    setError(null)
    crear.mutate({ nombre: nombre.trim(), tipo })
  }

  return (
    <Card withBorder padding="xs" role="group" aria-label="Ejercicio nuevo">
      <Stack gap="xs">
        <TextInput
          label="Nombre del ejercicio nuevo"
          required
          autoFocus
          value={nombre}
          error={error}
          onChange={(evento) => setNombre(evento.currentTarget.value)}
          onKeyDown={(evento) => {
            if (evento.key === 'Enter') {
              evento.preventDefault()
              enviar()
            }
          }}
        />
        <SegmentedControl aria-label="Tipo del ejercicio nuevo" data={TIPOS} value={tipo} onChange={setTipo} fullWidth />
        <Group grow>
          <Button variant="default" size="compact-sm" onClick={alCancelar}>
            Cancelar
          </Button>
          <Button size="compact-sm" loading={crear.isPending} onClick={enviar}>
            Crear
          </Button>
        </Group>
      </Stack>
    </Card>
  )
}

function CamposSerie({
  valores,
  errores,
  opciones,
  inputRef,
  autoFocus = true,
  alCambiar,
  alGuardar,
}: {
  valores: ValoresSerie
  errores: ErroresSerie
  opciones: Opcion[]
  inputRef?: RefObject<HTMLInputElement | null>
  autoFocus?: boolean
  alCambiar: (valores: ValoresSerie) => void
  alGuardar: () => void
}) {
  const valorCargaRef = useRef<HTMLInputElement>(null)
  const cambiar = (parcial: Partial<ValoresSerie>) => alCambiar({ ...valores, ...parcial })
  const alEnterSeries = () => (valores.carga === 'SIN_CARGA' ? alGuardar() : valorCargaRef.current?.focus())
  const teclaEnterSeries = valores.carga === 'SIN_CARGA' ? 'done' : 'next'
  const segundosEnteros = entero(valores.segundos)
  return (
    <>
      <ElegirVolumen valor={valores.volumen} alCambiar={(volumen) => cambiar({ volumen })} />
      {valores.volumen === 'reps' && (
        <Group grow align="flex-start">
          <TextInput
            ref={inputRef}
            label="Repeticiones"
            required
            data-autofocus={autoFocus || undefined}
            inputMode="numeric"
            enterKeyHint={teclaEnterSeries}
            value={valores.repeticiones}
            error={errores.repeticiones}
            onChange={(evento) => cambiar({ repeticiones: evento.currentTarget.value })}
            onKeyDown={(evento) => manejarEnter(evento, alEnterSeries)}
          />
          <TextInput
            label="Parte 2 (opcional)"
            inputMode="numeric"
            value={valores.parte2}
            error={errores.parte2}
            onChange={(evento) => cambiar({ parte2: evento.currentTarget.value })}
          />
        </Group>
      )}
      {valores.volumen === 'tiempo' && (
        <TextInput
          ref={inputRef}
          label="Segundos"
          required
          data-autofocus={autoFocus || undefined}
          inputMode="numeric"
          enterKeyHint={teclaEnterSeries}
          value={valores.segundos}
          description={segundosEnteros !== null && segundosEnteros >= 60 ? formatoTiempo(segundosEnteros) : undefined}
          error={errores.segundos}
          onChange={(evento) => cambiar({ segundos: evento.currentTarget.value })}
          onKeyDown={(evento) => manejarEnter(evento, alEnterSeries)}
        />
      )}
      <CamposCarga
        valores={valores}
        errores={errores}
        opciones={opciones}
        valorRef={valorCargaRef}
        alCambiar={alCambiar}
        alGuardar={alGuardar}
      />
    </>
  )
}

/** El tipo de carga y sus campos. */
function CamposCarga({
  valores,
  errores,
  opciones,
  valorRef,
  alCambiar,
  alGuardar,
}: {
  valores: ValoresSerie
  errores: ErroresSerie
  opciones: Opcion[]
  valorRef: RefObject<HTMLInputElement | null>
  alCambiar: (valores: ValoresSerie) => void
  alGuardar: () => void
}) {
  const cambiar = (parcial: Partial<ValoresSerie>) => alCambiar({ ...valores, ...parcial })
  return (
    <>
      <SegmentedControl
        aria-label="Carga"
        fullWidth
        value={valores.carga}
        onChange={(valor) => cambiar({ carga: valor as TipoCarga })}
        data={[
          { value: 'PORCENTAJE_RM', label: '% del RM' },
          { value: 'KILOS_FIJOS', label: 'Kilos fijos' },
          { value: 'SIN_CARGA', label: 'Sin carga' },
        ]}
      />
      {valores.carga === 'PORCENTAJE_RM' && (
        <Group grow align="flex-start">
          <TextInput
            ref={valorRef}
            label="Porcentaje"
            required
            inputMode="decimal"
            enterKeyHint="done"
            rightSection={<Text size="sm">%</Text>}
            value={valores.porcentaje}
            error={errores.porcentaje}
            onChange={(evento) => cambiar({ porcentaje: evento.currentTarget.value })}
            onKeyDown={(evento) => manejarEnter(evento, alGuardar)}
          />
          <Select
            label="Ejercicio base"
            placeholder="El mismo ejercicio"
            searchable
            clearable
            filter={filtroEjercicios}
            limit={LIMITE_EJERCICIOS}
            renderOption={opcionConTipo}
            nothingFoundMessage="No hay ejercicios con ese nombre"
            data={opciones}
            value={valores.baseId}
            onChange={(valor) => cambiar({ baseId: valor })}
          />
        </Group>
      )}
      {valores.carga === 'KILOS_FIJOS' && (
        <TextInput
          ref={valorRef}
          label="Kilos"
          required
          inputMode="decimal"
          enterKeyHint="done"
          value={valores.kilos}
          error={errores.kilos}
          onChange={(evento) => cambiar({ kilos: evento.currentTarget.value })}
          onKeyDown={(evento) => manejarEnter(evento, alGuardar)}
        />
      )}
    </>
  )
}

/** Cancelar y el botón de enviar, al pie de los cajones. */
function Botones({ enviando, boton, alCerrar }: { enviando: boolean; boton: string; alCerrar: () => void }) {
  return (
    <Group grow>
      <Button variant="default" onClick={alCerrar}>
        Cancelar
      </Button>
      <Button type="submit" loading={enviando}>
        {boton}
      </Button>
    </Group>
  )
}

type ModoAgregarEjercicio = 'ejercicio' | 'bloque' | 'alBloque' | 'circuito' | 'alCircuito'

type TipoVueltas = 'fijas' | 'libres'

/** Selector de vueltas para "+ Circuito" y "Cambiar vueltas" (decisión 153). */
function ElegirVueltas({
  tipo,
  vueltas,
  error,
  autoFocus,
  alCambiarTipo,
  alCambiarVueltas,
}: {
  tipo: TipoVueltas
  vueltas: string
  error?: string
  autoFocus?: boolean
  alCambiarTipo: (tipo: TipoVueltas) => void
  alCambiarVueltas: (vueltas: string) => void
}) {
  return (
    <>
      <SegmentedControl
        aria-label="Vueltas"
        fullWidth
        value={tipo}
        onChange={(elegido) => alCambiarTipo(elegido as TipoVueltas)}
        data={[
          { value: 'fijas', label: 'Vueltas fijas' },
          { value: 'libres', label: 'Vueltas libres' },
        ]}
      />
      {tipo === 'fijas' && (
        <TextInput
          label="Cantidad de vueltas"
          required
          inputMode="numeric"
          placeholder="3"
          autoComplete="off"
          data-autofocus={autoFocus || undefined}
          value={vueltas}
          error={error}
          onChange={(evento) => alCambiarVueltas(evento.currentTarget.value)}
        />
      )}
    </>
  )
}

type RmBaseDefault = { id: number; nombre: string }

const CLAVE_MODO_EJERCICIO = 'editor:modo-ejercicio'

function leerModoEscrito(): boolean {
  try {
    return localStorage.getItem(CLAVE_MODO_EJERCICIO) !== 'controles'
  } catch {
    return true
  }
}

function guardarModoEscrito(escrito: boolean) {
  try {
    localStorage.setItem(CLAVE_MODO_EJERCICIO, escrito ? 'escrito' : 'controles')
  } catch {
    // Sin localStorage no se recuerda el modo.
  }
}

/** "+ Ejercicio", "+ Bloque", "+ Circuito" o agregar a uno existente: ejercicio, observación y series en un POST. */
function FormularioEjercicio({
  opciones,
  vocabulario,
  rmBasePorEjercicio,
  modo,
  alEnviar,
  alCerrar,
}: {
  opciones: Opcion[]
  vocabulario: EntradaVocabulario[]
  rmBasePorEjercicio: Map<number, RmBaseDefault>
  modo: ModoAgregarEjercicio
  alEnviar: (ejercicio: NuevoEjercicio) => Promise<boolean>
  alCerrar: () => void
}) {
  const queryClient = useQueryClient()
  const ejercicioRef = useRef<HTMLInputElement>(null)
  const seriesRef = useRef<HTMLInputElement>(null)
  const valorCargaRef = useRef<HTMLInputElement>(null)
  const [ejercicioId, setEjercicioId] = useState<string | null>(null)
  const [textoBuscado, setTextoBuscado] = useState('')
  const [observacion, setObservacion] = useState('')
  const [escrito, setEscrito] = useState(leerModoEscrito)

  function cambiarModoEscrito(nuevo: boolean) {
    setEscrito(nuevo)
    guardarModoEscrito(nuevo)
  }
  const [tipoVueltas, setTipoVueltas] = useState<TipoVueltas>('fijas')
  const [vueltasTexto, setVueltasTexto] = useState('')
  const [linea, setLinea] = useState('')
  const [seriesVolumen, setSeriesVolumen] = useState('')
  const [cantidadSeries, setCantidadSeries] = useState('')
  const [valores, setValores] = useState(SERIE_NUEVA)
  const [errores, setErrores] = useState<ErroresVarias & { ejercicio?: string; vueltas?: string }>({})
  const [enviando, setEnviando] = useState<'cerrar' | 'seguir' | null>(null)
  const [ciclo, setCiclo] = useState(0)
  const [agregadosEnBloque, setAgregadosEnBloque] = useState(0)

  const enGrupo = modo === 'bloque' || modo === 'circuito'
  const enCircuito = modo === 'circuito' || modo === 'alCircuito'
  const rmBaseElegido = ejercicioId !== null ? rmBasePorEjercicio.get(Number(ejercicioId)) : undefined

  function elegirEjercicio(nuevoId: string | null, buscado = '') {
    setEjercicioId(nuevoId)
    const elegido = nuevoId === null ? undefined : opciones.find((o) => o.value === nuevoId)
    const limpio = buscado.trim()
    if (
      nuevoId !== null &&
      elegido !== undefined &&
      normalizarVocabulario(limpio) !== '' &&
      normalizarVocabulario(limpio) !== normalizarVocabulario(elegido.label)
    ) {
      setTextoBuscado(limpio)
    } else {
      setTextoBuscado('')
    }
    const rmBase = nuevoId !== null ? rmBasePorEjercicio.get(Number(nuevoId)) : undefined
    setValores((actual) => ({ ...actual, baseId: rmBase !== undefined ? String(rmBase.id) : null }))
  }

  useEffect(() => {
    if (ciclo > 0) {
      ejercicioRef.current?.focus()
    }
  }, [ciclo])

  const formularioVacio =
    ejercicioId === null &&
    observacion.trim() === '' &&
    linea.trim() === '' &&
    seriesVolumen.trim() === '' &&
    cantidadSeries.trim() === '' &&
    valores.repeticiones.trim() === '' &&
    valores.parte2.trim() === '' &&
    valores.segundos.trim() === '' &&
    valores.porcentaje.trim() === '' &&
    valores.kilos.trim() === '' &&
    valores.baseId === null

  async function guardar(seguir: boolean) {
    if (enviando !== null) {
      return
    }
    if (enGrupo && !seguir && agregadosEnBloque >= 1 && formularioVacio) {
      alCerrar()
      return
    }
    const id = ejercicioId === null ? null : Number(ejercicioId)
    let vueltas: number | null = null
    let errorVueltas: string | undefined
    if (modo === 'circuito' && agregadosEnBloque === 0 && tipoVueltas === 'fijas') {
      vueltas = entero(vueltasTexto)
      if (vueltas === null) {
        errorVueltas = ENTERO_INVALIDO
      }
    }
    let series: NuevaSerie[] | null
    let encontrados: ErroresVarias
    let observacionEscrita: string | undefined
    if (escrito) {
      const leida = leerLinea(linea)
      if ('error' in leida) {
        series = null
        encontrados = { seriesVolumen: leida.error }
      } else if (enCircuito && leida.series.length > 1) {
        series = null
        encontrados = { seriesVolumen: 'Cada ejercicio de un circuito lleva una sola serie' }
      } else {
        series = leida.series
        encontrados = {}
        observacionEscrita = leida.notacion.observacion
        if (observacionEscrita !== undefined && observacionEscrita !== '' && observacion.trim() !== '') {
          series = null
          encontrados = {
            seriesVolumen: 'Escribiste la observación dos veces: dejala en la línea o en el campo',
          }
        }
      }
    } else if (enCircuito) {
      encontrados = validarSerie(valores)
      if (Object.keys(encontrados).length > 0) {
        series = null
      } else {
        series = [aSerie(valores, id, rmBaseElegido !== undefined)]
      }
    } else {
      ;({ series, errores: encontrados } = seriesIguales(
        seriesVolumen,
        cantidadSeries,
        valores,
        id,
        rmBaseElegido !== undefined,
      ))
    }
    setErrores({
      ...encontrados,
      ...(id === null ? { ejercicio: 'Elegí un ejercicio' } : {}),
      ...(errorVueltas !== undefined ? { vueltas: errorVueltas } : {}),
    })
    if (id === null || series === null || errorVueltas !== undefined) {
      return
    }
    const cuerpo: NuevoEjercicio = { ejercicioId: id, series }
    const textoObservacion = observacionEscrita !== undefined && observacionEscrita !== '' ? observacionEscrita : observacion.trim()
    if (textoObservacion !== '') {
      cuerpo.observacion = textoObservacion
    }
    if (enGrupo) {
      cuerpo.combinadoConAnterior = agregadosEnBloque > 0
    }
    if (modo === 'circuito' && agregadosEnBloque === 0) {
      cuerpo.circuito = true
      if (vueltas !== null) {
        cuerpo.vueltas = vueltas
      }
    }
    if (textoBuscado !== '') {
      cuerpo.textoConfirmado = textoBuscado
    }
    setEnviando(seguir ? 'seguir' : 'cerrar')
    const guardado = await alEnviar(cuerpo)
    setEnviando(null)
    if (guardado) {
      if (textoBuscado !== '') {
        void queryClient.invalidateQueries({ queryKey: ['vocabulario'] })
      }
      if (seguir) {
        if (enGrupo) {
          setAgregadosEnBloque((n) => n + 1)
        }
        setEjercicioId(null)
        setTextoBuscado('')
        setObservacion('')
        setLinea('')
        setSeriesVolumen('')
        setCantidadSeries('')
        setValores((actual) => ({ ...SERIE_NUEVA, volumen: actual.volumen, carga: actual.carga }))
        setErrores({})
        setCiclo((n) => n + 1)
      } else {
        alCerrar()
      }
    }
  }

  return (
    <form
      onSubmit={(evento) => {
        evento.preventDefault()
        void guardar(false)
      }}
      noValidate
    >
      <Stack gap="sm">
        {modo === 'bloque' && (
          <Text size="sm" c="dimmed">
            Ejercicios en el bloque: {agregadosEnBloque}
          </Text>
        )}
        {modo === 'circuito' && (
          <>
            {agregadosEnBloque === 0 && (
              <ElegirVueltas
                tipo={tipoVueltas}
                vueltas={vueltasTexto}
                error={errores.vueltas}
                alCambiarTipo={(nuevo) => {
                  setTipoVueltas(nuevo)
                  setErrores((actual) => ({ ...actual, vueltas: undefined }))
                }}
                alCambiarVueltas={(texto) => {
                  setVueltasTexto(texto)
                  setErrores((actual) => ({ ...actual, vueltas: undefined }))
                }}
              />
            )}
            <Text size="sm" c="dimmed">
              Ejercicios en el circuito: {agregadosEnBloque}
              {agregadosEnBloque > 0
                ? ` · ${
                    tipoVueltas === 'libres'
                      ? 'vueltas libres'
                      : `${vueltasTexto} ${Number(vueltasTexto) === 1 ? 'vuelta' : 'vueltas'}`
                  }`
                : ''}
            </Text>
          </>
        )}
        <SelectorEjercicio
          key={ciclo}
          opciones={opciones}
          vocabulario={vocabulario}
          valor={ejercicioId}
          error={errores.ejercicio}
          inputRef={ejercicioRef}
          siguienteRef={seriesRef}
          autoFocus
          alCambiar={elegirEjercicio}
        />
        <TextInput
          label="Observación (opcional)"
          value={observacion}
          onChange={(evento) => {
            setObservacion(evento.currentTarget.value)
            setErrores((actual) => (escrito ? { ...actual, seriesVolumen: undefined } : actual))
          }}
        />
        {escrito ? (
          <>
            <CampoNotacion
              valor={linea}
              error={errores.seriesVolumen}
              inputRef={seriesRef}
              alCambiar={(texto) => {
                setLinea(texto)
                setErrores((actual) => ({ ...actual, seriesVolumen: undefined }))
              }}
              alGuardar={() => void guardar(false)}
            />
            <Anchor component="button" type="button" size="sm" ta="left" onClick={() => cambiarModoEscrito(false)}>
              Usar los controles
            </Anchor>
          </>
        ) : (
          <>
            {enCircuito ? (
              <CamposSerie
                valores={valores}
                errores={errores}
                opciones={conOpcionSiFalta(opciones, rmBaseElegido?.id, rmBaseElegido?.nombre)}
                inputRef={seriesRef}
                autoFocus={false}
                alCambiar={setValores}
                alGuardar={() => void guardar(false)}
              />
            ) : (
              <>
                <CamposSeriesVolumen
                  texto={seriesVolumen}
                  cantidad={cantidadSeries}
                  valores={valores}
                  error={errores.seriesVolumen}
                  inputRef={seriesRef}
                  alCambiarTexto={setSeriesVolumen}
                  alCambiarCantidad={setCantidadSeries}
                  alCambiarValores={setValores}
                  alSiguiente={() => (valores.carga === 'SIN_CARGA' ? void guardar(false) : valorCargaRef.current?.focus())}
                />
                <CamposCarga
                  valores={valores}
                  errores={errores}
                  opciones={conOpcionSiFalta(opciones, rmBaseElegido?.id, rmBaseElegido?.nombre)}
                  valorRef={valorCargaRef}
                  alCambiar={setValores}
                  alGuardar={() => void guardar(false)}
                />
              </>
            )}
            <Anchor component="button" type="button" size="sm" ta="left" onClick={() => cambiarModoEscrito(true)}>
              Escribir las series
            </Anchor>
          </>
        )}
        <Button
          variant="light"
          loading={enviando === 'seguir'}
          disabled={enviando === 'cerrar'}
          onClick={() => void guardar(true)}
        >
          Agregar y seguir
        </Button>
        <Group grow>
          <Button variant="default" disabled={enviando !== null} onClick={alCerrar}>
            Cancelar
          </Button>
          <Button type="submit" loading={enviando === 'cerrar'} disabled={enviando === 'seguir'}>
            {modo === 'bloque' ? 'Terminar bloque' : modo === 'circuito' ? 'Terminar circuito' : 'Agregar'}
          </Button>
        </Group>
      </Stack>
    </form>
  )
}

/** "+ Varias": series iguales al final de un ejercicio, precargadas con la última (decisión 120). */
function FormularioVarias({
  ejercicio,
  opciones,
  rmBase,
  operaciones,
  alCerrar,
}: {
  ejercicio: EjercicioEditable
  opciones: Opcion[]
  rmBase?: RmBaseDefault
  operaciones: Operaciones
  alCerrar: () => void
}) {
  const valorCargaRef = useRef<HTMLInputElement>(null)
  const ultima = ejercicio.series.at(-1) ?? null
  const [seriesVolumen, setSeriesVolumen] = useState(
    ultima === null || ultima.alMaximo ? '' : textoSeriesVolumen(1, ultima, true),
  )
  const [cantidadSeries, setCantidadSeries] = useState(ultima?.alMaximo ? '1' : '')
  const [valores, setValores] = useState(
    ultima === null
      ? { ...SERIE_NUEVA, baseId: rmBase !== undefined ? String(rmBase.id) : null }
      : desdeSerie(ultima, ejercicio.ejercicioId),
  )
  const [errores, setErrores] = useState<ErroresVarias>({})
  const [enviando, setEnviando] = useState(false)

  async function guardar() {
    if (enviando) {
      return
    }
    const { series, errores: encontrados } = seriesIguales(
      seriesVolumen,
      cantidadSeries,
      valores,
      ejercicio.ejercicioId,
      rmBase !== undefined,
    )
    setErrores(encontrados)
    if (series === null) {
      return
    }
    setEnviando(true)
    const guardado = await operaciones.agregarSeries(ejercicio.id, series)
    setEnviando(false)
    if (guardado) {
      alCerrar()
    }
  }

  return (
    <form
      onSubmit={(evento) => {
        evento.preventDefault()
        void guardar()
      }}
      noValidate
    >
      <Stack gap="sm">
        <CamposSeriesVolumen
          texto={seriesVolumen}
          cantidad={cantidadSeries}
          valores={valores}
          error={errores.seriesVolumen}
          autoFocus
          alCambiarTexto={setSeriesVolumen}
          alCambiarCantidad={setCantidadSeries}
          alCambiarValores={setValores}
          alSiguiente={() => (valores.carga === 'SIN_CARGA' ? void guardar() : valorCargaRef.current?.focus())}
        />
        <CamposCarga
          valores={valores}
          errores={errores}
          opciones={conBaseDesactivado(opciones, ultima, ejercicio.ejercicioId, valores.baseId)}
          valorRef={valorCargaRef}
          alCambiar={setValores}
          alGuardar={() => void guardar()}
        />
        <Botones enviando={enviando} boton="Agregar" alCerrar={alCerrar} />
      </Stack>
    </form>
  )
}

/**
 * "Editar series": la línea ya escrita de las series del ejercicio para corregirla (decisión 138).
 * Al guardar se reemplazan todas, todo o nada. La observación solo cambia si va entre comillas.
 */
function FormularioEditarSeries({
  ejercicio,
  enCircuito = false,
  rmBase,
  operaciones,
  alCerrar,
}: {
  ejercicio: EjercicioEditable
  enCircuito?: boolean
  rmBase?: RmBaseDefault
  operaciones: Operaciones
  alCerrar: () => void
}) {
  const [linea, setLinea] = useState(() => escribirNotacion(ejercicio.series))
  const [error, setError] = useState<string>()
  const [enviando, setEnviando] = useState(false)
  // La línea no escribe el ejercicio base: las series en % toman el del catálogo (decisión 137).
  const baseDelCatalogo = rmBase?.id ?? ejercicio.ejercicioId
  const conOtraBase = ejercicio.series.some(
    (serie) => serie.tipoCarga === 'PORCENTAJE_RM' && serie.ejercicioBaseId != null && serie.ejercicioBaseId !== baseDelCatalogo,
  )

  async function guardar() {
    if (enviando) {
      return
    }
    const leida = leerLinea(linea)
    if ('error' in leida) {
      setError(leida.error)
      return
    }
    if (enCircuito && leida.series.length > 1) {
      setError('Cada ejercicio de un circuito lleva una sola serie')
      return
    }
    setError(undefined)
    setEnviando(true)
    const guardado = await operaciones.reemplazarSeries(ejercicio.id, leida.series, leida.notacion.observacion)
    setEnviando(false)
    if (guardado) {
      alCerrar()
    }
  }

  return (
    <form
      onSubmit={(evento) => {
        evento.preventDefault()
        void guardar()
      }}
      noValidate
    >
      <Stack gap="sm">
        <CampoNotacion
          valor={linea}
          error={error}
          autoFocus
          alCambiar={(texto) => {
            setLinea(texto)
            setError(undefined)
          }}
          alGuardar={() => void guardar()}
        />
        {conOtraBase && (
          <Alert color="yellow" role="note">
            Alguna serie en % toma el RM de otro ejercicio. Al guardar, todas toman el RM base del catálogo.
          </Alert>
        )}
        <Botones enviando={enviando} boton="Guardar" alCerrar={alCerrar} />
      </Stack>
    </form>
  )
}

/** "Cambiar vueltas" de un circuito existente (decisión 153). */
function FormularioCambiarVueltas({
  ejercicio,
  operaciones,
  alCerrar,
}: {
  ejercicio: EjercicioEditable
  operaciones: Operaciones
  alCerrar: () => void
}) {
  const [tipo, setTipo] = useState<TipoVueltas>(ejercicio.vueltas != null ? 'fijas' : 'libres')
  const [vueltasTexto, setVueltasTexto] = useState(ejercicio.vueltas != null ? String(ejercicio.vueltas) : '')
  const [error, setError] = useState<string>()
  const [enviando, setEnviando] = useState(false)

  async function guardar() {
    if (enviando) {
      return
    }
    let vueltas: number | null = null
    if (tipo === 'fijas') {
      vueltas = entero(vueltasTexto)
      if (vueltas === null) {
        setError(ENTERO_INVALIDO)
        return
      }
    }
    setError(undefined)
    setEnviando(true)
    const guardado = await operaciones.cambiarVueltasCircuito(ejercicio.id, vueltas)
    setEnviando(false)
    if (guardado) {
      alCerrar()
    }
  }

  return (
    <form
      onSubmit={(evento) => {
        evento.preventDefault()
        void guardar()
      }}
      noValidate
    >
      <Stack gap="sm">
        <ElegirVueltas
          tipo={tipo}
          vueltas={vueltasTexto}
          error={error}
          autoFocus
          alCambiarTipo={(nuevo) => {
            setTipo(nuevo)
            setError(undefined)
          }}
          alCambiarVueltas={(texto) => {
            setVueltasTexto(texto)
            setError(undefined)
          }}
        />
        <Botones enviando={enviando} boton="Guardar" alCerrar={alCerrar} />
      </Stack>
    </form>
  )
}

// ---------------------------------------------------------------------------
// "Importar escritura" de un día (decisión 139): Escribir, Revisar y Así queda.

type PasoEscritura = 'escribir' | 'revisar' | 'asiQueda'

const PASOS_ESCRITURA: Record<PasoEscritura, string> = {
  escribir: 'Paso 1 de 3 · Escribir',
  revisar: 'Paso 2 de 3 · Revisar',
  asiQueda: 'Paso 3 de 3 · Así queda',
}

interface EjercicioDelCatalogo {
  id: number
  nombre: string
}

/** Un renglón revisado: lo leído y, si las series se leen, el ejercicio que le corresponde. */
interface RenglonRevisado {
  renglon: RenglonEscrito
  resolucion: Resolucion<EjercicioDelCatalogo> | null
}

function revisar(
  texto: string,
  catalogo: EjercicioDelCatalogo[],
  vocabulario: EntradaVocabulario[] = [],
): RenglonRevisado[] {
  return leerEscritura(texto).map((renglon) => ({
    renglon,
    resolucion: 'error' in renglon.lectura ? null : resolverNombre(renglon.nombre, catalogo, vocabulario),
  }))
}

/** El ejercicio del catálogo de un renglón ya resuelto, o null si falta algo. */
function resuelto({ resolucion }: RenglonRevisado): EjercicioDelCatalogo | null {
  return resolucion?.estado === 'encontrado' ? resolucion.ejercicio : null
}

/** El día armado con lo escrito, como cuerpos de la API. Solo con todos los renglones resueltos. */
function ejerciciosDeEscritura(
  revisados: RenglonRevisado[],
  confirmados: Map<number, { texto: string; ejercicioId: number }>,
): NuevoEjercicio[] {
  return revisados.flatMap((revisado) => {
    const ejercicio = resuelto(revisado)
    const { linea, nombre, lectura, combinadoConAnterior, circuito, vueltas } = revisado.renglon
    if (ejercicio === null || 'error' in lectura) {
      return []
    }
    const nuevo: NuevoEjercicio = {
      ejercicioId: ejercicio.id,
      series: seriesDeNotacion(lectura.notacion).map(nuevaDeNotada),
      combinadoConAnterior,
    }
    if (circuito && !combinadoConAnterior) {
      nuevo.circuito = true
      if (vueltas != null) {
        nuevo.vueltas = vueltas
      }
    }
    if (lectura.notacion.observacion !== undefined && lectura.notacion.observacion !== '') {
      nuevo.observacion = lectura.notacion.observacion
    }
    const confirmado = confirmados.get(linea)
    if (confirmado !== undefined && confirmado.ejercicioId === ejercicio.id) {
      nuevo.textoConfirmado = confirmado.texto
    } else if (revisado.resolucion?.estado === 'encontrado' && revisado.resolucion.aprendido) {
      nuevo.textoConfirmado = nombre
    }
    return [nuevo]
  })
}

function ReglasEscritura() {
  return (
    <Stack gap={4} role="note" aria-label="Cómo se escribe">
      <Text size="sm">Un ejercicio por renglón: el nombre y después sus series.</Text>
      <Text size="sm">
        <Code>3x2 80%</Code> 3 series de 2 al 80 % · <Code>4x50%</Code> 1 serie de 4 al 50 % · <Code>3+1 50%</Code>{' '}
        combinada · <Code>max 70%</Code> al máximo · <Code>3x5 60kg</Code> con kilos · <Code>3x30s</Code> segundos ·{' '}
        <Code>3x6</Code> sin carga.
      </Text>
      <Text size="sm">
        El % va siempre. La observación va al final, entre comillas: <Code>"pausa abajo 2s"</Code>.
      </Text>
      <Text size="sm">
        Un renglón <Code>Bloque</Code> abre un bloque: los renglones siguientes entran en él hasta una línea en blanco o
        el siguiente <Code>Bloque</Code>. Con <Code>Bloque X3</Code>, cada renglón lleva una sola serie (<Code>4x20kg</Code>,{' '}
        <Code>10</Code>, <Code>5m</Code>) y se repite 3 veces.
      </Text>
      <Text size="sm">
        Un renglón <Code>Circuito X5</Code> (5 vueltas) o <Code>Circuito</Code> (vueltas libres) abre un circuito,
        también con una sola serie por renglón.
      </Text>
    </Stack>
  )
}

/** Lo que se puede hacer con un renglón de la revisión que no está resuelto. */
function ResolverRenglon({
  revisado,
  opciones,
  alElegir,
  alCorregir,
}: {
  revisado: RenglonRevisado
  opciones: Opcion[]
  alElegir: (ejercicioId: number) => void
  alCorregir: () => void
}) {
  const [buscando, setBuscando] = useState(false)
  const [creando, setCreando] = useState(false)
  const { renglon, resolucion } = revisado

  if (resolucion === null) {
    return (
      <Group>
        <Button variant="subtle" size="compact-sm" onClick={alCorregir}>
          Corregir el texto
        </Button>
      </Group>
    )
  }
  if (resolucion.estado === 'encontrado') {
    if (!resolucion.aprendido) {
      return null
    }
    return (
      <Stack gap={6}>
        {!buscando && (
          <Group>
            <Button size="compact-sm" variant="subtle" onClick={() => setBuscando(true)}>
              Cambiar
            </Button>
          </Group>
        )}
        {buscando && (
          <Select
            label={`Ejercicio para "${renglon.nombre}"`}
            placeholder="Buscá un ejercicio"
            searchable
            autoFocus
            filter={filtroEjercicios}
            limit={LIMITE_EJERCICIOS}
            maxDropdownHeight={200}
            comboboxProps={{ position: 'top-start', offset: 28, middlewares: { flip: false, shift: true } }}
            renderOption={opcionConTipo}
            nothingFoundMessage="No hay ejercicios con ese nombre"
            data={opciones}
            value={null}
            onChange={(valor) => {
              if (valor !== null) {
                alElegir(Number(valor))
              }
            }}
          />
        )}
      </Stack>
    )
  }
  return (
    <Stack gap={6}>
      <Group gap="xs">
        {resolucion.estado === 'parecidos' &&
          resolucion.candidatos.map((candidato) => (
            <Button
              key={candidato.id}
              size="compact-sm"
              variant={candidato === resolucion.elegido ? 'filled' : 'default'}
              onClick={() => alElegir(candidato.id)}
            >
              {candidato === resolucion.elegido ? `Confirmar ${candidato.nombre}` : candidato.nombre}
            </Button>
          ))}
        {resolucion.estado === 'ninguno' && !creando && (
          <Button size="compact-sm" variant="default" onClick={() => setCreando(true)}>
            Crear
          </Button>
        )}
        {!buscando && (
          <Button size="compact-sm" variant="subtle" onClick={() => setBuscando(true)}>
            Buscar otro
          </Button>
        )}
      </Group>
      {creando && (
        <AltaRapidaEjercicio nombreInicial={renglon.nombre} alCrear={alElegir} alCancelar={() => setCreando(false)} />
      )}
      {buscando && (
        <Select
          label={`Ejercicio para "${renglon.nombre}"`}
          placeholder="Buscá un ejercicio"
          searchable
          autoFocus
          filter={filtroEjercicios}
          limit={LIMITE_EJERCICIOS}
          maxDropdownHeight={200}
          comboboxProps={{ position: 'top-start', offset: 28, middlewares: { flip: false, shift: true } }}
          renderOption={opcionConTipo}
          nothingFoundMessage="No hay ejercicios con ese nombre"
          data={opciones}
          value={null}
          onChange={(valor) => {
            if (valor !== null) {
              alElegir(Number(valor))
            }
          }}
        />
      )}
    </Stack>
  )
}

/** La marca de un renglón en la revisión: ✓, ?, ✗ o ⚠, con lo que corresponde. */
function MarcaRenglon({ revisado }: { revisado: RenglonRevisado }) {
  const { renglon, resolucion } = revisado
  if (resolucion === null) {
    return (
      <Text size="sm" c="orange">
        ⚠ {'error' in renglon.lectura ? renglon.lectura.error : ''}
      </Text>
    )
  }
  switch (resolucion.estado) {
    case 'encontrado':
      return (
        <Group gap={6}>
          <Text size="sm" c="green">
            ✓ {resolucion.ejercicio.nombre}
          </Text>
          {resolucion.aprendido && (
            <Badge size="xs" variant="light">
              aprendido
            </Badge>
          )}
        </Group>
      )
    case 'parecidos':
      return (
        <Text size="sm" c="yellow.8">
          ? {resolucion.elegido === null ? '¿Cuál de estos es?' : `¿Es ${resolucion.elegido.nombre}?`}
        </Text>
      )
    case 'ninguno':
      return (
        <Text size="sm" c="red">
          ✗ No está en el catálogo o está desactivado
        </Text>
      )
  }
}

/** El día como quedaría, con el aspecto del editor: bloques y circuitos en recuadros y cada serie. */
function DiaAsiQueda({ revisados }: { revisados: RenglonRevisado[] }) {
  const ejercicios: EjercicioEditable[] = revisados.flatMap((revisado, i) => {
    const ejercicio = resuelto(revisado)
    const { lectura, combinadoConAnterior, circuito, vueltas } = revisado.renglon
    if (ejercicio === null || 'error' in lectura) {
      return []
    }
    return [
      {
        id: i,
        ejercicioId: ejercicio.id,
        ejercicioNombre: ejercicio.nombre,
        observacion: lectura.notacion.observacion,
        combinadoConAnterior,
        ...(circuito && !combinadoConAnterior ? { circuito: true, vueltas: vueltas ?? null } : {}),
        series: seriesDeNotacion(lectura.notacion).map((serie, j) => ({ id: j, ...nuevaDeNotada(serie) })),
      },
    ]
  })
  const tarjetas = (bloque: EjercicioEditable[]) =>
    bloque.map((ejercicio) => (
      <Card key={ejercicio.id} withBorder padding="xs" role="listitem" aria-label={ejercicio.ejercicioNombre}>
        <Text fw={500}>{ejercicio.ejercicioNombre}</Text>
        {ejercicio.observacion != null && ejercicio.observacion !== '' && (
          <Text size="sm" c="dimmed">
            {ejercicio.observacion}
          </Text>
        )}
        {ejercicio.series.map((serie, j) => (
          <Text key={serie.id} size="sm">
            {j + 1}. {textoSerie(serie, ejercicio)}
          </Text>
        ))}
      </Card>
    ))
  return (
    <Stack gap="md" role="list" aria-label="Así queda el día">
      {agruparEnBloques(ejercicios).map((bloque) => {
        const esCircuito = Boolean(bloque[0].circuito)
        return (
          <RecuadroBloque
            key={bloque[0].id}
            cantidad={bloque.length}
            circuito={esCircuito}
            vueltas={esCircuito ? bloque[0].vueltas : vueltasDeBloque(bloque)}
          >
            {tarjetas(bloque)}
          </RecuadroBloque>
        )
      })}
    </Stack>
  )
}

/** Índice de carácter en el texto donde empieza una línea (0-based). */
function inicioDeLinea(texto: string, linea: number): number {
  const lineas = texto.split('\n')
  let posicion = 0
  for (let i = 0; i < linea && i < lineas.length; i++) {
    posicion += lineas[i].length + 1
  }
  return posicion
}

function FormularioImportarEscritura({
  dia,
  catalogo,
  vocabulario,
  opciones,
  rmBasePorEjercicio,
  operaciones,
  alCerrar,
}: {
  dia: DiaEditable
  catalogo: Ejercicio[]
  vocabulario: EntradaVocabulario[]
  opciones: Opcion[]
  rmBasePorEjercicio: Map<number, RmBaseDefault>
  operaciones: Operaciones
  alCerrar: () => void
}) {
  const queryClient = useQueryClient()
  const textoRef = useRef<HTMLTextAreaElement>(null)
  const cursorPendiente = useRef<number | null>(null)
  const [texto, setTexto] = useState(() => escribirDia(dia.ejercicios))
  const [paso, setPaso] = useState<PasoEscritura>('escribir')
  const [conReglas, setConReglas] = useState(false)
  const [confirmados, setConfirmados] = useState(() => new Map<number, { texto: string; ejercicioId: number }>())
  const [error, setError] = useState<string>()
  const [enviando, setEnviando] = useState(false)

  useEffect(() => {
    if (paso === 'escribir' && cursorPendiente.current !== null && textoRef.current !== null) {
      const posicion = cursorPendiente.current
      cursorPendiente.current = null
      textoRef.current.focus()
      textoRef.current.setSelectionRange(posicion, posicion)
    }
  }, [paso])

  const delCatalogo: EjercicioDelCatalogo[] = catalogo.map((e) => ({ id: e.id ?? 0, nombre: e.nombre ?? '' }))
  const revisados = revisar(texto, delCatalogo, vocabulario)
  const faltan = revisados.filter((revisado) => resuelto(revisado) === null).length
  const tenia = dia.ejercicios.length
  // La escritura no lleva el ejercicio base: las series en % toman el del catálogo (decisión 137).
  const conOtraBase = dia.ejercicios.some((ejercicio) =>
    ejercicio.series.some(
      (serie) =>
        serie.tipoCarga === 'PORCENTAJE_RM' &&
        serie.ejercicioBaseId != null &&
        serie.ejercicioBaseId !== (rmBasePorEjercicio.get(ejercicio.ejercicioId)?.id ?? ejercicio.ejercicioId),
    ),
  )

  /** Lo elegido para un renglón pasa al texto con el nombre del catálogo y registra el texto confirmado si no coincidía exacto. */
  function elegir(linea: number, textoOriginal: string, ejercicioId: number) {
    const elegido =
      catalogo.find((e) => e.id === ejercicioId) ??
      queryClient.getQueryData<Ejercicio[]>(['ejercicios'])?.find((e) => e.id === ejercicioId)
    if (elegido?.nombre !== undefined) {
      const nombreCatalogo = elegido.nombre ?? ''
      setConfirmados((actual) => {
        const siguiente = new Map(actual)
        if (
          normalizarVocabulario(textoOriginal) !== '' &&
          normalizarVocabulario(textoOriginal) !== normalizarVocabulario(nombreCatalogo)
        ) {
          siguiente.set(linea, { texto: textoOriginal, ejercicioId })
        } else {
          siguiente.delete(linea)
        }
        return siguiente
      })
      setTexto((actual) => conNombre(actual, linea, nombreCatalogo))
    }
  }

  function aRevisar() {
    if (revisados.length === 0) {
      setError('Escribí al menos un ejercicio')
      return
    }
    setError(undefined)
    setPaso('revisar')
  }

  function corregir() {
    const primeroConError = revisados.find((revisado) => 'error' in revisado.renglon.lectura)
    if (primeroConError !== undefined) {
      cursorPendiente.current = inicioDeLinea(texto, primeroConError.renglon.linea)
    }
    setPaso('escribir')
  }

  async function guardar() {
    if (enviando || faltan > 0) {
      return
    }
    const ejercicios = ejerciciosDeEscritura(revisados, confirmados)
    setEnviando(true)
    const guardado = await operaciones.reemplazarDia(dia.id, ejercicios)
    setEnviando(false)
    if (guardado) {
      if (ejercicios.some((e) => e.textoConfirmado !== undefined)) {
        void queryClient.invalidateQueries({ queryKey: ['vocabulario'] })
      }
      alCerrar()
    }
  }

  return (
    <Stack gap="sm">
      <Text size="sm" c="dimmed">
        {PASOS_ESCRITURA[paso]}
      </Text>
      {paso === 'escribir' && (
        <>
          <Textarea
            ref={textoRef}
            label="Un ejercicio por renglón"
            placeholder={EJEMPLO_DIA}
            rows={11}
            resize="vertical"
            autoComplete="off"
            autoCorrect="off"
            spellCheck={false}
            data-autofocus
            value={texto}
            error={error}
            onChange={(evento) => {
              setTexto(evento.currentTarget.value)
              setConfirmados(new Map())
              setError(undefined)
            }}
          />
          <Group>
            <Anchor component="button" type="button" size="sm" aria-expanded={conReglas} onClick={() => setConReglas((v) => !v)}>
              ¿Cómo se escribe?
            </Anchor>
          </Group>
          {conReglas && <ReglasEscritura />}
          {conOtraBase && (
            <Alert color="yellow" role="note">
              Alguna serie en % toma el RM de otro ejercicio. Al guardar, todas toman el RM base del catálogo.
            </Alert>
          )}
          <Group grow>
            <Button variant="default" onClick={alCerrar}>
              Cancelar
            </Button>
            <Button onClick={aRevisar}>Revisar</Button>
          </Group>
        </>
      )}
      {paso === 'revisar' && (
        <>
          <Stack gap="xs" role="list" aria-label="Renglones">
            {revisados.map((revisado) => (
              <Card
                key={`${revisado.renglon.linea}-${revisado.renglon.nombre}`}
                withBorder
                padding="xs"
                role="listitem"
                aria-label={`Renglón ${revisado.renglon.linea + 1}`}
              >
                <Stack gap={4}>
                  <Group gap="xs" align="center">
                    <Text size="sm" ff="monospace" style={{ overflowWrap: 'anywhere' }}>
                      {revisado.renglon.combinadoConAnterior ? '↳ ' : ''}
                      {revisado.renglon.nombre} {revisado.renglon.resto}
                    </Text>
                    {!revisado.renglon.combinadoConAnterior &&
                      (revisado.renglon.circuito || revisado.renglon.vueltas != null) && (
                        <Badge size="xs" variant="light">
                          {revisado.renglon.circuito
                            ? revisado.renglon.vueltas != null
                              ? `Circuito · ${revisado.renglon.vueltas === 1 ? '1 vuelta' : `${revisado.renglon.vueltas} vueltas`}`
                              : 'Circuito · vueltas libres'
                            : revisado.renglon.vueltas === 1
                              ? '1 vuelta'
                              : `${revisado.renglon.vueltas} vueltas`}
                        </Badge>
                      )}
                  </Group>
                  <MarcaRenglon revisado={revisado} />
                  <ResolverRenglon
                    key={texto}
                    revisado={revisado}
                    opciones={opciones}
                    alElegir={(ejercicioId) => elegir(revisado.renglon.linea, revisado.renglon.nombre, ejercicioId)}
                    alCorregir={corregir}
                  />
                </Stack>
              </Card>
            ))}
          </Stack>
          {faltan > 0 && (
            <Text size="sm" c="dimmed">
              {faltan === 1 ? 'Falta 1 renglón' : `Faltan ${faltan} renglones`}
            </Text>
          )}
          <Group grow>
            <Button variant="default" onClick={() => setPaso('escribir')}>
              Volver a escribir
            </Button>
            <Button disabled={faltan > 0} onClick={() => setPaso('asiQueda')}>
              Guardar
            </Button>
          </Group>
        </>
      )}
      {paso === 'asiQueda' && (
        <>
          <DiaAsiQueda revisados={revisados} />
          {tenia > 0 && (
            <Alert color="yellow" role="note">
              {tenia === 1
                ? 'Reemplaza el ejercicio que tiene el día.'
                : `Reemplaza los ${tenia} ejercicios que tiene el día.`}
            </Alert>
          )}
          <Group grow>
            <Button variant="default" onClick={() => setPaso('escribir')}>
              Volver a cambiar
            </Button>
            <Button loading={enviando} onClick={() => void guardar()}>
              Confirmar y guardar
            </Button>
          </Group>
        </>
      )}
    </Stack>
  )
}

/** "Reemplazar…": otro ejercicio del catálogo en su lugar, con la observación, el bloque y las series. */
function FormularioReemplazo({
  ejercicio,
  opciones,
  operaciones,
  alCerrar,
}: {
  ejercicio: EjercicioEditable
  opciones: Opcion[]
  operaciones: Operaciones
  alCerrar: () => void
}) {
  const [nuevoId, setNuevoId] = useState<string | null>(null)
  const [error, setError] = useState<string | undefined>()
  const [enviando, setEnviando] = useState(false)

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (nuevoId === null || Number(nuevoId) === ejercicio.ejercicioId) {
      setError(nuevoId === null ? 'Elegí un ejercicio' : 'Elegí otro ejercicio')
      return
    }
    setEnviando(true)
    const guardado = await operaciones.reemplazarEjercicio(ejercicio.id, Number(nuevoId))
    setEnviando(false)
    if (guardado) {
      alCerrar()
    }
  }

  return (
    <form onSubmit={(evento) => void enviar(evento)} noValidate>
      <Stack gap="sm">
        <SelectorEjercicio
          label="Nuevo ejercicio"
          posicionLista="arriba"
          opciones={opciones.filter((opcion) => Number(opcion.value) !== ejercicio.ejercicioId)}
          valor={nuevoId}
          error={error}
          alCambiar={setNuevoId}
        />
        <Text size="sm" c="dimmed">
          Las series y la observación quedan igual. Las series en % del RM de {ejercicio.ejercicioNombre} pasan a
          usar el RM del nuevo.
        </Text>
        <Botones enviando={enviando} boton="Reemplazar" alCerrar={alCerrar} />
      </Stack>
    </form>
  )
}

/** "Duplicar": ajusta opcionalmente los porcentajes y kilos fijos antes de copiar la semana (decisión 126). */
function FormularioDuplicarSemana({
  semana,
  alDuplicar,
  alCerrar,
}: {
  semana: SemanaEditable
  alDuplicar: (copia: NuevaSemana) => Promise<boolean>
  alCerrar: () => void
}) {
  const [porcentaje, setPorcentaje] = useState('')
  const [kilos, setKilos] = useState('')
  const [errores, setErrores] = useState<{ porcentaje?: string; kilos?: string }>({})
  const [enviando, setEnviando] = useState(false)

  const ajustePorcentaje = ajusteDecimal(porcentaje)
  const ajusteKilos = ajusteDecimal(kilos)
  const fueraDeRango = seriesFueraDeRango(
    copiaDeSemana(semana, {
      porcentaje: ajustePorcentaje ?? 0,
      kilos: ajusteKilos ?? 0,
    }),
  )

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const encontrados: { porcentaje?: string; kilos?: string } = {}
    if (ajustePorcentaje === null) {
      encontrados.porcentaje = 'Ingresá un número (con coma decimal; puede ser negativo)'
    }
    if (ajusteKilos === null) {
      encontrados.kilos = 'Ingresá un número (con coma decimal; puede ser negativo)'
    }
    setErrores(encontrados)
    if (ajustePorcentaje === null || ajusteKilos === null) {
      return
    }
    const copia = copiaDeSemana(semana, { porcentaje: ajustePorcentaje, kilos: ajusteKilos })
    if (seriesFueraDeRango(copia) > 0) {
      return
    }
    setEnviando(true)
    const guardado = await alDuplicar(copia)
    setEnviando(false)
    if (guardado) {
      alCerrar()
    }
  }

  return (
    <form onSubmit={(evento) => void enviar(evento)} noValidate>
      <Stack gap="sm">
        <Text size="sm" c="dimmed">
          Dejá vacío o en 0 para copiar igual. Usá valores negativos para descarga.
        </Text>
        <Group grow align="flex-start">
          <TextInput
            label="Ajuste en % del RM"
            placeholder="0"
            rightSection={<Text size="sm">%</Text>}
            value={porcentaje}
            error={errores.porcentaje}
            onChange={(evento) => {
              setPorcentaje(evento.currentTarget.value)
              if (errores.porcentaje !== undefined) {
                setErrores((actual) => ({ ...actual, porcentaje: undefined }))
              }
            }}
          />
          <TextInput
            label="Ajuste en kilos fijos"
            placeholder="0"
            rightSection={<Text size="sm">kg</Text>}
            value={kilos}
            error={errores.kilos}
            onChange={(evento) => {
              setKilos(evento.currentTarget.value)
              if (errores.kilos !== undefined) {
                setErrores((actual) => ({ ...actual, kilos: undefined }))
              }
            }}
          />
        </Group>
        {fueraDeRango > 0 && (
          <Alert color="red" role="alert">
            {avisoFueraDeRango(fueraDeRango)}
          </Alert>
        )}
        <Botones enviando={enviando} boton="Duplicar" alCerrar={alCerrar} />
      </Stack>
    </form>
  )
}

/** Una serie: la edición (PUT y "Quitar") o, si el ejercicio no tiene, el alta de una. */
function FormularioSerie({
  ejercicio,
  serie,
  opciones,
  rmBase,
  operaciones,
  alCerrar,
  alConfirmar,
}: {
  ejercicio: EjercicioEditable
  serie: SerieEditable | null
  opciones: Opcion[]
  rmBase?: RmBaseDefault
  operaciones: Operaciones
  alCerrar: () => void
  alConfirmar: (confirmar: Confirmar) => void
}) {
  const [valores, setValores] = useState(
    serie === null
      ? { ...SERIE_NUEVA, baseId: rmBase !== undefined ? String(rmBase.id) : null }
      : desdeSerie(serie, ejercicio.ejercicioId),
  )
  const [errores, setErrores] = useState<ErroresSerie>({})
  const [enviando, setEnviando] = useState(false)

  const conBase = conOpcionSiFalta(
    conBaseDesactivado(opciones, serie, ejercicio.ejercicioId, valores.baseId),
    rmBase?.id,
    rmBase?.nombre,
  )

  async function hacer(pedido: () => Promise<boolean>) {
    setEnviando(true)
    const guardado = await pedido()
    setEnviando(false)
    if (guardado) {
      alCerrar()
    }
  }

  function guardar() {
    if (enviando) {
      return
    }
    const encontrados = validarSerie(valores)
    setErrores(encontrados)
    if (Object.keys(encontrados).length > 0) {
      return
    }
    const cuerpo = aSerie(valores, ejercicio.ejercicioId, rmBase !== undefined)
    void hacer(() =>
      serie === null ? operaciones.agregarSerie(ejercicio.id, cuerpo) : operaciones.reemplazarSerie(serie.id, cuerpo),
    )
  }

  // Una serie con resultado se quita después de confirmar (decisión 75).
  function quitar(elegida: SerieEditable) {
    if (!elegida.hecha) {
      void hacer(() => operaciones.quitarSerie(elegida.id))
      return
    }
    alCerrar()
    alConfirmar({
      titulo: 'Quitar serie',
      texto: `¿Quitar la serie ${ejercicio.series.indexOf(elegida) + 1} de ${ejercicio.ejercicioNombre}?`,
      aviso: avisoAlQuitar(1, 0),
      boton: 'Quitar',
      accion: () => operaciones.quitarSerie(elegida.id),
    })
  }

  return (
    <form
      onSubmit={(evento) => {
        evento.preventDefault()
        guardar()
      }}
      noValidate
    >
      <Stack gap="sm">
        <CamposSerie valores={valores} errores={errores} opciones={conBase} alCambiar={setValores} alGuardar={guardar} />
        <Botones enviando={enviando} boton={serie === null ? 'Agregar' : 'Guardar'} alCerrar={alCerrar} />
        {serie !== null && (
          <Button variant="subtle" color="red" disabled={enviando} onClick={() => quitar(serie)}>
            Quitar
          </Button>
        )}
      </Stack>
    </form>
  )
}

// ---------------------------------------------------------------------------
// Piezas del editor

/** El menú "⋯" de una parte (también el de las tarjetas de /plantillas). */
export function MenuAcciones({ etiqueta, children }: { etiqueta: string; children: ReactNode }) {
  return (
    <Menu position="bottom-end" withinPortal>
      <Menu.Target>
        <ActionIcon variant="subtle" color="gray" size="lg" aria-label={etiqueta} style={{ flexShrink: 0 }}>
          <span aria-hidden>⋯</span>
        </ActionIcon>
      </Menu.Target>
      <Menu.Dropdown>{children}</Menu.Dropdown>
    </Menu>
  )
}

/** Subir y Bajar, en el menú de semanas, ejercicios y series. */
function SubirBajar({ posicion, total, alMover }: { posicion: number; total: number; alMover: (a: number) => void }) {
  return (
    <>
      <Menu.Item disabled={posicion <= 1} onClick={() => alMover(posicion - 1)}>
        Subir
      </Menu.Item>
      <Menu.Item disabled={posicion >= total} onClick={() => alMover(posicion + 1)}>
        Bajar
      </Menu.Item>
    </>
  )
}

/**
 * Un texto que se edita en línea: al tocarlo se vuelve un campo, que guarda con Enter o
 * al salir y descarta con Escape. Vacío lo borra (decisión 71).
 */
function TextoEnLinea({
  valor,
  etiqueta,
  vacio,
  dimmed = false,
  alGuardar,
}: {
  valor: string
  etiqueta: string
  vacio: string
  dimmed?: boolean
  alGuardar: (texto: string) => void
}) {
  const [editando, setEditando] = useState(false)
  const [texto, setTexto] = useState(valor)
  const descartar = useRef(false)

  if (!editando) {
    return (
      <UnstyledButton
        aria-label={`Editar ${etiqueta}`}
        onClick={() => {
          setTexto(valor)
          descartar.current = false
          setEditando(true)
        }}
        style={{ minWidth: 0 }}
      >
        <Text size="sm" c={dimmed || valor === '' ? 'dimmed' : undefined} fs={valor === '' ? 'italic' : undefined} style={{ overflowWrap: 'anywhere' }}>
          {valor === '' ? vacio : valor}
        </Text>
      </UnstyledButton>
    )
  }

  function terminar() {
    setEditando(false)
    if (!descartar.current && texto.trim() !== valor) {
      alGuardar(texto.trim())
    }
  }

  return (
    <TextInput
      aria-label={etiqueta}
      size="xs"
      autoFocus
      value={texto}
      onChange={(evento) => setTexto(evento.currentTarget.value)}
      onBlur={terminar}
      onKeyDown={(evento) => {
        if (evento.key === 'Enter') {
          evento.preventDefault()
          evento.currentTarget.blur()
        } else if (evento.key === 'Escape') {
          descartar.current = true
          evento.currentTarget.blur()
        }
      }}
      style={{ flex: 1 }}
    />
  )
}

interface Confirmar {
  titulo: string
  texto: string
  /** Lo que se pierde en el plan asignado (avisoAlQuitar). */
  aviso?: string | null
  boton: string
  accion: () => Promise<boolean>
}

function TarjetaEjercicio({
  ejercicio,
  destinoSubir,
  destinoBajar,
  enBloque,
  enCircuito = false,
  puedeUnir,
  desactivado,
  soloLectura,
  operaciones,
  alAbrirSerie,
  alAbrirVarias,
  alEditarSeries,
  alReemplazar,
  alConfirmar,
  alVerVideo,
}: {
  ejercicio: EjercicioEditable
  destinoSubir: number | null
  destinoBajar: number | null
  enBloque: boolean
  enCircuito?: boolean
  /** Suelto y con algo arriba en el día: puede unirse (decisión 143). */
  puedeUnir: boolean
  desactivado: boolean
  soloLectura: boolean
  operaciones: Operaciones
  alAbrirSerie: (serieId: number | null) => void
  alAbrirVarias: () => void
  alEditarSeries: () => void
  alReemplazar: () => void
  alConfirmar: (confirmar: Confirmar) => void
  alVerVideo: (video: VideoAbierto) => void
}) {
  const nombre = ejercicio.ejercicioNombre
  const series = ejercicio.series
  const ultima = series.at(-1)

  function quitar() {
    if (series.length === 0) {
      void operaciones.quitarEjercicio(ejercicio.id)
      return
    }
    alConfirmar({
      titulo: 'Quitar ejercicio',
      texto: `¿Quitar ${nombre} ${conSus(series.length, 'serie', 'series')}?`,
      aviso: avisoAlQuitar(hechasDe([ejercicio]), 0),
      boton: 'Quitar',
      accion: () => operaciones.quitarEjercicio(ejercicio.id),
    })
  }

  return (
    <Stack gap={4} role="listitem" aria-label={nombre}>
      <Group justify="space-between" wrap="nowrap" gap="xs">
        <Group gap="xs" wrap="nowrap" style={{ minWidth: 0 }}>
          <Text fw={500} style={{ overflowWrap: 'anywhere' }}>
            {nombre}
          </Text>
          <BotonVideo nombre={nombre} video={ejercicio.ejercicioVideo} alAbrir={alVerVideo} />
          {desactivado && (
            <Badge color="gray" variant="light" style={{ flexShrink: 0 }}>
              Desactivado
            </Badge>
          )}
        </Group>
        {!soloLectura && (
          <MenuAcciones etiqueta={`Acciones de ${nombre}`}>
            <Menu.Item
              disabled={destinoSubir === null}
              onClick={() => destinoSubir !== null && void operaciones.moverEjercicio(ejercicio.id, destinoSubir)}
            >
              Subir
            </Menu.Item>
            <Menu.Item
              disabled={destinoBajar === null}
              onClick={() => destinoBajar !== null && void operaciones.moverEjercicio(ejercicio.id, destinoBajar)}
            >
              Bajar
            </Menu.Item>
            {/* Con series hechas, la API lo rechaza (el resultado es del ejercicio que hizo). */}
            {hechasDe([ejercicio]) > 0 ? (
              <Menu.Item disabled>Reemplazar… (tiene series hechas)</Menu.Item>
            ) : (
              <Menu.Item onClick={alReemplazar}>Reemplazar…</Menu.Item>
            )}
            {enBloque && (
              <Menu.Item onClick={() => void operaciones.sacarDelBloque(ejercicio.id)}>Sacar del bloque</Menu.Item>
            )}
            {puedeUnir && (
              <Menu.Item onClick={() => void operaciones.unirConElDeArriba(ejercicio.id)}>Unir con el de arriba</Menu.Item>
            )}
            <Menu.Item color="red" onClick={quitar}>
              Quitar
            </Menu.Item>
          </MenuAcciones>
        )}
      </Group>
      {soloLectura ? (
        ejercicio.observacion && (
          <Text size="sm" c="dimmed" style={{ overflowWrap: 'anywhere' }}>
            {ejercicio.observacion}
          </Text>
        )
      ) : (
        <TextoEnLinea
          valor={ejercicio.observacion ?? ''}
          etiqueta={`la observación de ${nombre}`}
          vacio="Agregar observación"
          dimmed
          alGuardar={(texto) => void operaciones.cambiarObservacion(ejercicio.id, texto)}
        />
      )}
      <Stack gap={0} role="list" aria-label={`Series de ${nombre}`}>
        {series.map((serie, i) => {
          const texto = (
            <Text size="sm">
              {i + 1}. {textoSerie(serie, ejercicio)}
              {serie.hecha && (
                <Text span c="green" fw={700} ml={6} role="img" aria-label="Hecha">
                  ✓
                </Text>
              )}
            </Text>
          )
          return (
            <Group key={serie.id} justify="space-between" wrap="nowrap" gap="xs" role="listitem">
              {soloLectura ? (
                texto
              ) : (
                <>
                  <UnstyledButton onClick={() => alAbrirSerie(serie.id)} style={{ flex: 1, minWidth: 0 }}>
                    {texto}
                  </UnstyledButton>
                  <MenuAcciones etiqueta={`Acciones de la serie ${i + 1} de ${nombre}`}>
                    <SubirBajar
                      posicion={i + 1}
                      total={series.length}
                      alMover={(a) => void operaciones.moverSerie(serie.id, a)}
                    />
                  </MenuAcciones>
                </>
              )}
            </Group>
          )
        })}
      </Stack>
      {!soloLectura && (
      <Group gap="xs">
        {!enCircuito ? (
          <>
            <Button
              variant="subtle"
              size="compact-sm"
              aria-label={`Agregar una serie a ${nombre}`}
              onClick={() =>
                ultima === undefined
                  ? alAbrirVarias()
                  : void operaciones.agregarSerie(ejercicio.id, camposDeSerie(ultima, ejercicio.ejercicioId))
              }
            >
              + Serie
            </Button>
            <Button variant="subtle" size="compact-sm" aria-label={`Agregar varias series a ${nombre}`} onClick={alAbrirVarias}>
              + Varias
            </Button>
          </>
        ) : (
          series.length === 0 && (
            <Button
              variant="subtle"
              size="compact-sm"
              aria-label={`Agregar una serie a ${nombre}`}
              onClick={() => alAbrirSerie(null)}
            >
              + Serie
            </Button>
          )
        )}
        {/* Con series hechas, la API lo rechaza: se edita serie por serie (decisión 138). */}
        <Button
          variant="subtle"
          size="compact-sm"
          aria-label={`Editar las series de ${nombre}`}
          disabled={hechasDe([ejercicio]) > 0}
          onClick={alEditarSeries}
        >
          {hechasDe([ejercicio]) > 0 ? 'Editar series (tiene series hechas)' : 'Editar series'}
        </Button>
      </Group>
      )}
    </Stack>
  )
}

function TarjetaDia({
  dia,
  activos,
  soloLectura,
  operaciones,
  alAgregarEjercicio,
  alAgregarBloque,
  alAgregarAlBloque,
  alAgregarCircuito,
  alAgregarAlCircuito,
  alCambiarVueltas,
  alAbrirSerie,
  alAbrirVarias,
  alEditarSeries,
  alReemplazar,
  alCambiarNumero,
  alImportar,
  alConfirmar,
  alVerVideo,
}: {
  dia: DiaEditable
  activos: Set<number> | null
  soloLectura: boolean
  operaciones: Operaciones
  alAgregarEjercicio: () => void
  alAgregarBloque: () => void
  alAgregarAlBloque: (ejercicioId: number) => void
  alAgregarCircuito: () => void
  alAgregarAlCircuito: (ejercicioId: number) => void
  alCambiarVueltas: (ejercicioId: number) => void
  alAbrirSerie: (ejercicioId: number, serieId: number | null) => void
  alAbrirVarias: (ejercicioId: number) => void
  alEditarSeries: (ejercicioId: number) => void
  alReemplazar: (ejercicioId: number) => void
  alCambiarNumero: () => void
  alImportar: () => void
  alConfirmar: (confirmar: Confirmar) => void
  alVerVideo: (video: VideoAbierto) => void
}) {
  const ejercicios = dia.ejercicios
  const bloques = agruparEnBloques(ejercicios)
  // En el plan asignado el número no cambia: el día se mueve a otra fecha (decisión 74).
  const conFecha = dia.fechaActual !== undefined
  const movido = conFecha && dia.fechaOriginal !== undefined && dia.fechaActual !== dia.fechaOriginal

  function quitar() {
    if (ejercicios.length === 0 && !dia.tieneComentario) {
      void operaciones.quitarDia(dia.id)
      return
    }
    alConfirmar({
      titulo: 'Quitar día',
      texto:
        ejercicios.length === 0
          ? `¿Quitar el día ${dia.numero}?`
          : `¿Quitar el día ${dia.numero} ${conSus(ejercicios.length, 'ejercicio', 'ejercicios')}?`,
      aviso: avisoAlQuitar(hechasDe(ejercicios), dia.tieneComentario ? 1 : 0),
      boton: 'Quitar',
      accion: () => operaciones.quitarDia(dia.id),
    })
  }

  const nombre = soloLectura ? (
    <Text size="sm" style={{ overflowWrap: 'anywhere' }}>
      {dia.nombre ?? ''}
    </Text>
  ) : (
    <TextoEnLinea
      valor={dia.nombre ?? ''}
      etiqueta={`el nombre del día ${dia.numero}`}
      vacio="Sin nombre"
      alGuardar={(texto) => void operaciones.renombrarDia(dia.id, texto)}
    />
  )

  return (
    <Card withBorder padding="sm" role="group" aria-label={`Día ${dia.numero}`}>
      <Stack gap="sm">
        <Group justify="space-between" wrap="wrap" gap="xs" align={conFecha ? 'flex-start' : undefined}>
          {conFecha ? (
            <Stack gap={2} style={{ minWidth: 0, flex: '1 1 12rem' }}>
              <Group gap="xs">
                <Text fw={700}>
                  Día {dia.numero} · {fechaCorta(dia.fechaActual ?? '')}
                </Text>
                {movido && (
                  <Badge color="gray" variant="light">
                    {dia.movidoPorEntrenador ? 'Movido por vos' : 'Movido por el jugador'}
                  </Badge>
                )}
              </Group>
              {nombre}
            </Stack>
          ) : (
            <Group gap={6} wrap="nowrap" style={{ minWidth: 0, flex: '1 1 12rem' }}>
              <Text fw={700} style={{ flexShrink: 0 }}>
                Día {dia.numero} ·
              </Text>
              {nombre}
            </Group>
          )}
          {!soloLectura && (
            <Group gap="xs" wrap="nowrap" ml="auto">
              {/* En el plan asignado, un día con alguna serie hecha no se reemplaza (decisión 139). */}
              {hechasDe(ejercicios) === 0 && (
                <Button
                  variant="subtle"
                  size="compact-sm"
                  aria-label={`Importar escritura al día ${dia.numero}`}
                  onClick={alImportar}
                >
                  Importar escritura
                </Button>
              )}
              <MenuAcciones etiqueta={`Acciones del día ${dia.numero}`}>
                <Menu.Item onClick={alCambiarNumero}>{conFecha ? 'Mover a otra fecha…' : 'Cambiar a día…'}</Menu.Item>
                <Menu.Item color="red" onClick={quitar}>
                  Quitar
                </Menu.Item>
              </MenuAcciones>
            </Group>
          )}
        </Group>
        {ejercicios.length > 0 && (
          <Stack gap="md" role="list" aria-label={`Ejercicios del día ${dia.numero}`}>
            {bloques.map((bloque, indiceBloque) => {
              const esCircuito = Boolean(bloque[0].circuito)
              const enBloque = bloque.length >= 2
              const primeroId = bloque[0].id
              return (
                <RecuadroBloque
                  key={primeroId}
                  cantidad={bloque.length}
                  circuito={esCircuito}
                  vueltas={esCircuito ? bloque[0].vueltas : vueltasDeBloque(bloque)}
                  acciones={
                    !soloLectura && (enBloque || esCircuito) ? (
                      <MenuAcciones etiqueta="Acciones del bloque">
                        <SubirBajar
                          posicion={indiceBloque + 1}
                          total={bloques.length}
                          alMover={(a) => void operaciones.moverBloque(primeroId, a)}
                        />
                        {esCircuito ? (
                          <>
                            <Menu.Item onClick={() => alCambiarVueltas(primeroId)}>Cambiar vueltas</Menu.Item>
                            <Menu.Item onClick={() => void operaciones.deshacerCircuito(primeroId)}>
                              Deshacer circuito
                            </Menu.Item>
                          </>
                        ) : (
                          <Menu.Item onClick={() => void operaciones.deshacerBloque(primeroId)}>Deshacer bloque</Menu.Item>
                        )}
                      </MenuAcciones>
                    ) : undefined
                  }
                  pie={
                    !soloLectura && (enBloque || esCircuito) ? (
                      <Group>
                        <Button
                          variant="subtle"
                          size="compact-sm"
                          onClick={() => (esCircuito ? alAgregarAlCircuito(primeroId) : alAgregarAlBloque(primeroId))}
                        >
                          {esCircuito ? '+ Ejercicio al circuito' : '+ Ejercicio al bloque'}
                        </Button>
                      </Group>
                    ) : undefined
                  }
                >
                  {bloque.map((ejercicio, indiceEnBloque) => {
                    const { subir, bajar } = destinosAlMover(bloques, indiceBloque, indiceEnBloque)
                    return (
                      <TarjetaEjercicio
                        key={ejercicio.id}
                        ejercicio={ejercicio}
                        destinoSubir={subir}
                        destinoBajar={bajar}
                        enBloque={enBloque}
                        enCircuito={esCircuito}
                        puedeUnir={!enBloque && !esCircuito && indiceBloque > 0}
                        desactivado={activos !== null && !activos.has(ejercicio.ejercicioId)}
                        soloLectura={soloLectura}
                        operaciones={operaciones}
                        alAbrirSerie={(serieId) => alAbrirSerie(ejercicio.id, serieId)}
                        alAbrirVarias={() => alAbrirVarias(ejercicio.id)}
                        alEditarSeries={() => alEditarSeries(ejercicio.id)}
                        alReemplazar={() => alReemplazar(ejercicio.id)}
                        alConfirmar={alConfirmar}
                        alVerVideo={alVerVideo}
                      />
                    )
                  })}
                </RecuadroBloque>
              )
            })}
          </Stack>
        )}
        {!soloLectura && (
          <Group gap="xs">
            <Button variant="light" size="compact-sm" aria-label={`Agregar un ejercicio al día ${dia.numero}`} onClick={alAgregarEjercicio}>
              + Ejercicio
            </Button>
            <Button variant="light" size="compact-sm" aria-label={`Agregar un bloque al día ${dia.numero}`} onClick={alAgregarBloque}>
              + Bloque
            </Button>
            <Button variant="light" size="compact-sm" aria-label={`Agregar un circuito al día ${dia.numero}`} onClick={alAgregarCircuito}>
              + Circuito
            </Button>
          </Group>
        )}
      </Stack>
    </Card>
  )
}

/** Las partes ordenadas por su número u orden, y los días por número. */
function ordenar(semanas: SemanaEditable[]): SemanaEditable[] {
  return [...semanas]
    .sort((a, b) => a.numero - b.numero)
    .map((semana) => ({ ...semana, dias: [...semana.dias].sort((a, b) => a.numero - b.numero) }))
}

/**
 * "Mover a otra fecha…" de un día del plan asignado: cualquier fecha, también pasada, y el
 * atajo a su fecha original si la cambió (decisión 74).
 */
function MoverDiaDelPlan({
  dia,
  operaciones,
  alCerrar,
}: {
  dia: DiaEditable
  operaciones: Operaciones
  alCerrar: () => void
}) {
  const [enviando, setEnviando] = useState(false)
  const actual = dia.fechaActual ?? ''
  const original = dia.fechaOriginal

  async function mover(fecha: string) {
    setEnviando(true)
    const guardado = await operaciones.moverDia(dia.id, { porFecha: fecha })
    setEnviando(false)
    if (guardado) {
      alCerrar()
    }
  }

  return (
    <FormularioMoverDia
      dia={{
        id: dia.id,
        titulo: `Día ${dia.numero} · ${fechaCorta(actual)}${dia.nombre ? ` · ${dia.nombre}` : ''}`,
        original:
          original !== undefined && original !== actual ? { fecha: original, etiqueta: fechaCorta(original) } : null,
      }}
      enviando={enviando}
      error={null}
      alMover={(fecha) => void mover(fecha)}
    />
  )
}

/**
 * El editor de semanas, días, ejercicios y series (decisión 105). Recibe los datos en la
 * forma común y las operaciones desde afuera; la semana elegida va en ?semana=.
 */
export function Editor({
  semanas: sinOrdenar,
  operaciones,
  sinSemanas = 'La plantilla no tiene semanas',
  soloLectura = false,
}: {
  semanas: SemanaEditable[]
  operaciones: Operaciones
  sinSemanas?: string
  /** Lo mismo sin botones de edición, "+" ni cajones (la lectura del ADMIN, decisión 111). */
  soloLectura?: boolean
}) {
  const semanas = ordenar(sinOrdenar)
  const [parametros, setParametros] = useSearchParams()
  const catalogo = useQuery({
    queryKey: ['ejercicios'],
    queryFn: () => pedir(cliente.GET('/api/ejercicios')),
  })
  const vocabulario = useQuery({
    queryKey: ['vocabulario'],
    queryFn: () => pedir(cliente.GET('/api/entrenador/vocabulario')),
    enabled: !soloLectura,
  })
  const [agregando, setAgregando] = useState<
    | { tipo: 'ejercicio'; diaId: number }
    | { tipo: 'bloque'; diaId: number }
    | { tipo: 'alBloque'; ejercicioId: number }
    | { tipo: 'circuito'; diaId: number }
    | { tipo: 'alCircuito'; ejercicioId: number }
    | null
  >(null)
  const [cambiandoVueltas, setCambiandoVueltas] = useState<number | null>(null)
  const [serieAbierta, setSerieAbierta] = useState<{ ejercicioId: number; serieId: number | null } | null>(null)
  const [variasEn, setVariasEn] = useState<number | null>(null)
  const [editandoSeriesEn, setEditandoSeriesEn] = useState<number | null>(null)
  const [reemplazandoEn, setReemplazandoEn] = useState<number | null>(null)
  const [cambiandoDia, setCambiandoDia] = useState<number | null>(null)
  const [importandoEn, setImportandoEn] = useState<number | null>(null)
  const [duplicando, setDuplicando] = useState<number | null>(null)
  const [aConfirmar, setAConfirmar] = useState<Confirmar | null>(null)
  const [confirmando, setConfirmando] = useState(false)
  const [videoAbierto, setVideoAbierto] = useState<VideoAbierto | null>(null)

  // Los activos del catálogo (decisión 80): los que no están, se muestran desactivados.
  const activos = catalogo.isSuccess ? new Set(catalogo.data.map((ejercicio) => ejercicio.id ?? 0)) : null
  const opciones: Opcion[] = (catalogo.data ?? []).map(opcionEjercicio).sort(porNombre)
  const rmBasePorEjercicio = new Map<number, RmBaseDefault>()
  for (const ejercicio of catalogo.data ?? []) {
    if (ejercicio.id !== undefined && ejercicio.rmBaseId != null) {
      rmBasePorEjercicio.set(ejercicio.id, { id: ejercicio.rmBaseId, nombre: ejercicio.rmBaseNombre ?? '' })
    }
  }

  const pedida = Number(parametros.get('semana'))
  const ultima = semanas.at(-1)
  const semana =
    semanas.find((s) => s.numero === pedida) ?? (ultima !== undefined && pedida > ultima.numero ? ultima : semanas[0])

  function irASemana(numeroSemana: number, reemplazar = false) {
    setParametros({ semana: String(numeroSemana) }, { replace: reemplazar })
  }

  async function despues(pedido: Promise<boolean>, semanaFinal: number) {
    if (await pedido) {
      irASemana(semanaFinal, true)
    }
  }

  async function duplicarSemana(copia: NuevaSemana): Promise<boolean> {
    const guardado = await operaciones.agregarSemana(copia)
    if (guardado) {
      irASemana(semanas.length + 1, true)
    }
    return guardado
  }

  function quitarSemana(elegida: SemanaEditable) {
    const quitar = async () => {
      const guardado = await operaciones.quitarSemana(elegida.id)
      if (guardado) {
        irASemana(Math.max(1, elegida.numero - 1), true)
      }
      return guardado
    }
    if (elegida.dias.length === 0) {
      void quitar()
      return
    }
    setAConfirmar({
      titulo: 'Quitar semana',
      texto: `¿Quitar la semana ${elegida.numero} ${conSus(elegida.dias.length, 'día', 'días')}?`,
      aviso: avisoAlQuitar(
        hechasDe(elegida.dias.flatMap((d) => d.ejercicios)),
        elegida.dias.filter((d) => d.tieneComentario).length,
      ),
      boton: 'Quitar',
      accion: quitar,
    })
  }

  async function confirmar() {
    if (aConfirmar === null) {
      return
    }
    setConfirmando(true)
    await aConfirmar.accion()
    setConfirmando(false)
    setAConfirmar(null)
  }

  const todosLosEjercicios = semanas.flatMap((s) => s.dias.flatMap((d) => d.ejercicios))
  const ejercicioDeLaSerie = todosLosEjercicios.find((e) => e.id === serieAbierta?.ejercicioId)
  const serieElegida =
    serieAbierta?.serieId == null ? null : (ejercicioDeLaSerie?.series.find((s) => s.id === serieAbierta.serieId) ?? null)
  const cajonSerieAbierto =
    ejercicioDeLaSerie !== undefined && (serieAbierta?.serieId == null || serieElegida !== null)
  const numeroSerie = serieElegida === null ? 0 : (ejercicioDeLaSerie?.series.indexOf(serieElegida) ?? 0) + 1
  const ejercicioDeVarias = todosLosEjercicios.find((e) => e.id === variasEn)
  const ejercicioConSeriesAEditar = todosLosEjercicios.find((e) => e.id === editandoSeriesEn)
  const enCircuitoEditarSeries =
    editandoSeriesEn !== null &&
    semanas.some((s) =>
      s.dias.some((d) =>
        agruparEnBloques(d.ejercicios).some(
          (bloque) => Boolean(bloque[0].circuito) && bloque.some((e) => e.id === editandoSeriesEn),
        ),
      ),
    )
  const ejercicioCambiandoVueltas = todosLosEjercicios.find((e) => e.id === cambiandoVueltas)
  const ejercicioAReemplazar = todosLosEjercicios.find((e) => e.id === reemplazandoEn)

  const diaACambiar = semana?.dias.find((d) => d.id === cambiandoDia && d.fechaActual === undefined)
  const diaAMover = semana?.dias.find((d) => d.id === cambiandoDia && d.fechaActual !== undefined)
  const semanaADuplicar = semanas.find((s) => s.id === duplicando)
  const diaAImportar = semana?.dias.find((d) => d.id === importandoEn)
  const libres = DIAS_POSIBLES.filter((n) => !semana?.dias.some((d) => d.numero === n))

  return (
    <Stack>
      {semanas.length > 0 && (
        <ScrollArea type="auto" offsetScrollbars scrollbarSize={6}>
          <SegmentedControl
            aria-label="Semana"
            value={String(semana?.numero)}
            onChange={(valor) => irASemana(Number(valor))}
            data={semanas.map((s) => ({ value: String(s.numero), label: `Sem ${s.numero}` }))}
          />
        </ScrollArea>
      )}
      {!soloLectura && (
      <Group gap="xs">
        <Button
          variant="default"
          onClick={() => void despues(operaciones.agregarSemana({ dias: [] }), semanas.length + 1)}
        >
          + Semana
        </Button>
        {semana !== undefined && (
          <MenuAcciones etiqueta={`Acciones de la semana ${semana.numero}`}>
            <SubirBajar
              posicion={semana.numero}
              total={semanas.length}
              alMover={(a) => void despues(operaciones.moverSemana(semana.id, a), a)}
            />
            <Menu.Item onClick={() => setDuplicando(semana.id)}>Duplicar</Menu.Item>
            <Menu.Item color="red" onClick={() => quitarSemana(semana)}>
              Quitar
            </Menu.Item>
          </MenuAcciones>
        )}
      </Group>
      )}
      {semana === undefined ? (
        <Text c="dimmed">{sinSemanas}</Text>
      ) : (
        <>
          {semana.dias.length === 0 && <Text c="dimmed">Esta semana no tiene días</Text>}
          <SimpleGrid cols={{ base: 1, md: 2, xl: 3 }} spacing="sm">
            {semana.dias.map((dia) => (
              <TarjetaDia
                key={dia.id}
                dia={dia}
                activos={activos}
                soloLectura={soloLectura}
                operaciones={operaciones}
                alAgregarEjercicio={() => setAgregando({ tipo: 'ejercicio', diaId: dia.id })}
                alAgregarBloque={() => setAgregando({ tipo: 'bloque', diaId: dia.id })}
                alAgregarAlBloque={(ejercicioId) => setAgregando({ tipo: 'alBloque', ejercicioId })}
                alAgregarCircuito={() => setAgregando({ tipo: 'circuito', diaId: dia.id })}
                alAgregarAlCircuito={(ejercicioId) => setAgregando({ tipo: 'alCircuito', ejercicioId })}
                alCambiarVueltas={setCambiandoVueltas}
                alAbrirSerie={(ejercicioId, serieId) => setSerieAbierta({ ejercicioId, serieId })}
                alAbrirVarias={setVariasEn}
                alEditarSeries={setEditandoSeriesEn}
                alReemplazar={setReemplazandoEn}
                alCambiarNumero={() => setCambiandoDia(dia.id)}
                alImportar={() => setImportandoEn(dia.id)}
                alConfirmar={setAConfirmar}
                alVerVideo={setVideoAbierto}
              />
            ))}
          </SimpleGrid>
          {!soloLectura && (
          <Group>
            <Menu position="bottom-start" withinPortal>
              <Menu.Target>
                <Button variant="default" disabled={libres.length === 0}>
                  + Día
                </Button>
              </Menu.Target>
              <Menu.Dropdown>
                {libres.map((n) => (
                  <Menu.Item key={n} onClick={() => void operaciones.agregarDia(semana.id, { numero: n, ejercicios: [] })}>
                    Día {n}
                  </Menu.Item>
                ))}
              </Menu.Dropdown>
            </Menu>
          </Group>
          )}
        </>
      )}

      <Drawer
        opened={agregando !== null}
        onClose={() => setAgregando(null)}
        position="bottom"
        styles={CAJON}
        title={
          agregando?.tipo === 'bloque'
            ? 'Nuevo bloque'
            : agregando?.tipo === 'alBloque'
              ? 'Agregar ejercicio al bloque'
              : agregando?.tipo === 'circuito'
                ? 'Nuevo circuito'
                : agregando?.tipo === 'alCircuito'
                  ? 'Agregar ejercicio al circuito'
                  : 'Agregar ejercicio'
        }
      >
        {agregando !== null && (
          <FormularioEjercicio
            key={`${agregando.tipo}-${'diaId' in agregando ? agregando.diaId : agregando.ejercicioId}`}
            opciones={opciones}
            vocabulario={vocabulario.data ?? []}
            rmBasePorEjercicio={rmBasePorEjercicio}
            modo={agregando.tipo}
            alEnviar={(ejercicio) =>
              agregando.tipo === 'alBloque' || agregando.tipo === 'alCircuito'
                ? operaciones.agregarEjercicioAlBloque(agregando.ejercicioId, ejercicio)
                : operaciones.agregarEjercicio(agregando.diaId, ejercicio)
            }
            alCerrar={() => setAgregando(null)}
          />
        )}
      </Drawer>

      <Drawer
        opened={cajonSerieAbierto}
        onClose={() => setSerieAbierta(null)}
        position="bottom"
        styles={CAJON}
        title={
          serieElegida === null
            ? `Nueva serie de ${ejercicioDeLaSerie?.ejercicioNombre ?? ''}`
            : `Serie ${numeroSerie} de ${ejercicioDeLaSerie?.ejercicioNombre ?? ''}`
        }
      >
        {cajonSerieAbierto && ejercicioDeLaSerie !== undefined && (
          <FormularioSerie
            key={`${ejercicioDeLaSerie.id}-${serieElegida?.id ?? 'nueva'}`}
            ejercicio={ejercicioDeLaSerie}
            serie={serieElegida}
            opciones={opciones}
            rmBase={rmBasePorEjercicio.get(ejercicioDeLaSerie.ejercicioId)}
            operaciones={operaciones}
            alCerrar={() => setSerieAbierta(null)}
            alConfirmar={setAConfirmar}
          />
        )}
      </Drawer>

      <Drawer
        opened={ejercicioDeVarias !== undefined}
        onClose={() => setVariasEn(null)}
        position="bottom"
        styles={CAJON}
        title={`Agregar series a ${ejercicioDeVarias?.ejercicioNombre ?? ''}`}
      >
        {ejercicioDeVarias !== undefined && (
          <FormularioVarias
            key={ejercicioDeVarias.id}
            ejercicio={ejercicioDeVarias}
            opciones={opciones}
            rmBase={rmBasePorEjercicio.get(ejercicioDeVarias.ejercicioId)}
            operaciones={operaciones}
            alCerrar={() => setVariasEn(null)}
          />
        )}
      </Drawer>

      <Drawer
        opened={ejercicioConSeriesAEditar !== undefined}
        onClose={() => setEditandoSeriesEn(null)}
        position="bottom"
        styles={CAJON}
        title={`Series de ${ejercicioConSeriesAEditar?.ejercicioNombre ?? ''}`}
      >
        {ejercicioConSeriesAEditar !== undefined && (
          <FormularioEditarSeries
            key={ejercicioConSeriesAEditar.id}
            ejercicio={ejercicioConSeriesAEditar}
            enCircuito={enCircuitoEditarSeries}
            rmBase={rmBasePorEjercicio.get(ejercicioConSeriesAEditar.ejercicioId)}
            operaciones={operaciones}
            alCerrar={() => setEditandoSeriesEn(null)}
          />
        )}
      </Drawer>

      <Drawer
        opened={ejercicioAReemplazar !== undefined}
        onClose={() => setReemplazandoEn(null)}
        position="bottom"
        styles={CAJON}
        title={`Reemplazar ${ejercicioAReemplazar?.ejercicioNombre ?? ''}`}
      >
        {ejercicioAReemplazar !== undefined && (
          <FormularioReemplazo
            key={ejercicioAReemplazar.id}
            ejercicio={ejercicioAReemplazar}
            opciones={opciones}
            operaciones={operaciones}
            alCerrar={() => setReemplazandoEn(null)}
          />
        )}
      </Drawer>

      <Drawer
        opened={diaAImportar !== undefined}
        onClose={() => setImportandoEn(null)}
        position="bottom"
        styles={CAJON}
        title={`Importar escritura · Día ${diaAImportar?.numero ?? ''}`}
      >
        {diaAImportar !== undefined && (
          <FormularioImportarEscritura
            key={diaAImportar.id}
            dia={diaAImportar}
            catalogo={catalogo.data ?? []}
            vocabulario={vocabulario.data ?? []}
            opciones={opciones}
            rmBasePorEjercicio={rmBasePorEjercicio}
            operaciones={operaciones}
            alCerrar={() => setImportandoEn(null)}
          />
        )}
      </Drawer>

      <Drawer
        opened={diaAMover !== undefined}
        onClose={() => setCambiandoDia(null)}
        position="bottom"
        styles={CAJON}
        title="Mover a otra fecha"
      >
        {diaAMover !== undefined && (
          <MoverDiaDelPlan
            key={diaAMover.id}
            dia={diaAMover}
            operaciones={operaciones}
            alCerrar={() => setCambiandoDia(null)}
          />
        )}
      </Drawer>

      <Modal
        opened={diaACambiar !== undefined}
        onClose={() => setCambiandoDia(null)}
        title={`Cambiar el día ${diaACambiar?.numero ?? ''} a…`}
        centered
      >
        <Stack gap="sm">
          {libres.length === 0 ? (
            <Text c="dimmed">No hay días libres en esta semana</Text>
          ) : (
            <Group gap="xs">
              {libres.map((n) => (
                <Button
                  key={n}
                  variant="default"
                  onClick={() => {
                    const id = diaACambiar?.id ?? 0
                    setCambiandoDia(null)
                    void operaciones.moverDia(id, { porNumero: n })
                  }}
                >
                  Día {n}
                </Button>
              ))}
            </Group>
          )}
        </Stack>
      </Modal>

      <Modal
        opened={ejercicioCambiandoVueltas !== undefined}
        onClose={() => setCambiandoVueltas(null)}
        title="Cambiar vueltas"
        size="sm"
        centered
      >
        {ejercicioCambiandoVueltas !== undefined && (
          <FormularioCambiarVueltas
            key={ejercicioCambiandoVueltas.id}
            ejercicio={ejercicioCambiandoVueltas}
            operaciones={operaciones}
            alCerrar={() => setCambiandoVueltas(null)}
          />
        )}
      </Modal>

      <Modal
        opened={semanaADuplicar !== undefined}
        onClose={() => setDuplicando(null)}
        title={`Duplicar semana ${semanaADuplicar?.numero ?? ''}`}
        size="sm"
        centered
      >
        {semanaADuplicar !== undefined && (
          <FormularioDuplicarSemana
            key={semanaADuplicar.id}
            semana={semanaADuplicar}
            alDuplicar={duplicarSemana}
            alCerrar={() => setDuplicando(null)}
          />
        )}
      </Modal>

      <Confirmacion
        abierto={aConfirmar !== null}
        titulo={aConfirmar?.titulo ?? ''}
        boton={aConfirmar?.boton ?? ''}
        rojo
        enviando={confirmando}
        alConfirmar={() => void confirmar()}
        alCerrar={() => setAConfirmar(null)}
      >
        <Text>{aConfirmar?.texto}</Text>
        {aConfirmar?.aviso != null && <Alert color="yellow">{aConfirmar.aviso}</Alert>}
      </Confirmacion>
      <ModalVideo video={videoAbierto} alCerrar={() => setVideoAbierto(null)} />
    </Stack>
  )
}

// ---------------------------------------------------------------------------
// La página de la plantilla

/** La plantilla de la API en la forma común del editor. */
function aSemanas(plantilla: Plantilla): SemanaEditable[] {
  return (plantilla.semanas ?? []).map((semana) => ({
    id: semana.id ?? 0,
    numero: semana.numero ?? 0,
    dias: (semana.dias ?? []).map((dia) => ({
      id: dia.id ?? 0,
      numero: dia.numero ?? 0,
      nombre: dia.nombre,
      ejercicios: [...(dia.ejercicios ?? [])]
        .sort((a, b) => (a.orden ?? 0) - (b.orden ?? 0))
        .map((ejercicio) => ({
          id: ejercicio.id ?? 0,
          ejercicioId: ejercicio.ejercicioId ?? 0,
          ejercicioNombre: ejercicio.ejercicioNombre ?? '',
          ejercicioVideo: ejercicio.ejercicioVideo,
          observacion: ejercicio.observacion,
          combinadoConAnterior: ejercicio.combinadoConAnterior ?? false,
          circuito: ejercicio.circuito ?? false,
          vueltas: ejercicio.vueltas ?? null,
          series: [...(ejercicio.series ?? [])]
            .sort((a, b) => (a.orden ?? 0) - (b.orden ?? 0))
            .map((serie) => ({ ...serie, id: serie.id ?? 0, tipoCarga: serie.tipoCarga ?? 'SIN_CARGA' })),
        })),
    })),
  }))
}

/** El nombre de la plantilla (o del plan asignado) con el lápiz; vacío no se guarda. */
export function NombrePlantilla({
  nombre,
  de = 'la plantilla',
  alGuardar,
}: {
  nombre: string
  /** "la plantilla" o "el plan", para las etiquetas. */
  de?: 'la plantilla' | 'el plan'
  alGuardar: (nombre: string) => void
}) {
  const sustantivo = de === 'el plan' ? 'plan' : 'plantilla'
  const [editando, setEditando] = useState(false)
  const [texto, setTexto] = useState(nombre)
  const [error, setError] = useState<string | null>(null)

  if (!editando) {
    return (
      <Group gap="xs" wrap="nowrap" style={{ minWidth: 0 }}>
        <Title order={1} size="h2" style={{ overflowWrap: 'anywhere' }}>
          {nombre}
        </Title>
        <ActionIcon
          variant="subtle"
          color="gray"
          aria-label={`Renombrar ${sustantivo}`}
          onClick={() => {
            setTexto(nombre)
            setError(null)
            setEditando(true)
          }}
        >
          <span aria-hidden>✎</span>
        </ActionIcon>
      </Group>
    )
  }

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (texto.trim() === '') {
      setError('Ingresá el nombre')
      return
    }
    setEditando(false)
    if (texto.trim() !== nombre) {
      alGuardar(texto.trim())
    }
  }

  return (
    <form onSubmit={enviar} noValidate style={{ flex: 1 }}>
      <Group gap="xs" align="flex-start" wrap="nowrap">
        <TextInput
          aria-label={`Nombre ${de === 'el plan' ? 'del plan' : 'de la plantilla'}`}
          autoFocus
          value={texto}
          error={error}
          onChange={(evento) => setTexto(evento.currentTarget.value)}
          onKeyDown={(evento) => {
            if (evento.key === 'Escape') {
              setEditando(false)
            }
          }}
          style={{ flex: 1 }}
        />
        <Button type="submit">Guardar</Button>
      </Group>
    </form>
  )
}

/** Las operaciones de la lectura: no se llaman, porque no hay botones de edición. */
const SIN_OPERACIONES: Operaciones = new Proxy({} as Operaciones, { get: () => () => Promise.resolve(false) })

/**
 * /plantillas/:id para el ADMIN: la plantilla de cualquier entrenador, en solo lectura, y el
 * pase a otro entrenador si está inactiva (decisiones 83 y 111).
 */
function LecturaPlantilla() {
  const plantillaId = Number(useParams().id)
  const plantilla = useQuery({
    queryKey: ['plantilla', plantillaId],
    queryFn: () => pedir(cliente.GET('/api/plantillas/{id}', { params: { path: { id: plantillaId } } })),
  })
  const entrenadores = useEntrenadores()
  const [pasando, setPasando] = useState(false)

  const volver = (
    <Group>
      <Button variant="subtle" size="compact-sm" component={Link} to="/plantillas">
        ← Plantillas
      </Button>
    </Group>
  )

  if (plantilla.isPending) {
    return <Loader aria-label="Cargando" />
  }
  if (plantilla.isError) {
    return (
      <Stack align="flex-start">
        {volver}
        <Alert color="red" role="alert">
          {mensajeDeError(plantilla.error)}
        </Alert>
      </Stack>
    )
  }

  const datos = plantilla.data
  const inactiva = datos.activa === false
  const entrenador = entrenadores.data?.find((usuario) => usuario.id === datos.entrenadorId)
  return (
    <Stack>
      <Stack gap={4}>
        {volver}
        <Title order={1} size="h2" style={{ overflowWrap: 'anywhere' }}>
          {datos.nombre}
        </Title>
        <Group gap="xs">
          <Text size="sm">de {entrenador === undefined ? '…' : nombreDeUsuario(entrenador)}</Text>
          {inactiva && (
            <Badge color="gray" variant="light">
              Inactiva
            </Badge>
          )}
        </Group>
      </Stack>
      {inactiva && (
        <Group>
          <Button variant="light" onClick={() => setPasando(true)}>
            Pasar a otro entrenador
          </Button>
        </Group>
      )}
      <Editor semanas={aSemanas(datos)} operaciones={SIN_OPERACIONES} soloLectura />
      <PasarPlantilla plantilla={pasando ? datos : null} alCerrar={() => setPasando(false)} />
    </Stack>
  )
}

/** /plantillas/:id: el editor del entrenador o la lectura del ADMIN. */
export function EditorPlantilla() {
  const { sesion } = useSesion()
  if (sesion.estado !== 'con-sesion') {
    return null
  }
  return sesion.usuario.rol === 'ADMIN' ? <LecturaPlantilla /> : <EdicionPlantilla />
}

/** /plantillas/:id del entrenador: la cabecera de la plantilla y el editor con sus operaciones (decisión 105). */
function EdicionPlantilla() {
  const plantillaId = Number(useParams().id)
  const queryClient = useQueryClient()
  const navegar = useNavigate()
  const clave = ['plantilla', plantillaId]
  const plantilla = useQuery({
    queryKey: clave,
    queryFn: () => pedir(cliente.GET('/api/plantillas/{id}', { params: { path: { id: plantillaId } } })),
  })
  const guardando = useIsMutating({ mutationKey: clave }) > 0
  const [borrando, setBorrando] = useState(false)
  const [asignando, setAsignando] = useState(false)

  // Cada cambio va enseguida a su endpoint y la respuesta, la plantilla completa, reemplaza
  // la caché (decisión 71). Un error se avisa y la plantilla se vuelve a pedir.
  const cambio = useMutation({
    mutationKey: clave,
    mutationFn: (pedido: () => Promise<Plantilla>) => pedido(),
    onSuccess: (respuesta) => {
      queryClient.setQueryData(clave, respuesta)
      void queryClient.invalidateQueries({ queryKey: ['plantillas'] })
    },
    onError: (e) => {
      notifications.show({ color: 'red', message: mensajeDeError(e) })
      void queryClient.invalidateQueries({ queryKey: clave })
    },
  })

  const borrar = useMutation({
    mutationFn: () => pedir(cliente.DELETE('/api/plantillas/{id}', { params: { path: { id: plantillaId } } })),
    onSuccess: () => {
      notifications.show({ color: 'green', message: `Borraste ${plantilla.data?.nombre ?? ''}` })
      queryClient.removeQueries({ queryKey: clave })
      void queryClient.invalidateQueries({ queryKey: ['plantillas'] })
      void navegar('/plantillas')
    },
    onError: (e) => {
      notifications.show({ color: 'red', message: mensajeDeError(e) })
      setBorrando(false)
      void queryClient.invalidateQueries({ queryKey: clave })
    },
  })

  async function guardar(pedido: () => Promise<Plantilla>): Promise<boolean> {
    try {
      await cambio.mutateAsync(pedido)
      return true
    } catch {
      return false
    }
  }

  const id = plantillaId
  const operaciones: Operaciones = {
    agregarSemana: (body) =>
      guardar(() => pedir(cliente.POST('/api/plantillas/{id}/semanas', { params: { path: { id } }, body }))),
    moverSemana: (semanaId, posicion) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/plantillas/{id}/semanas/{semanaId}/mover', {
            params: { path: { id, semanaId } },
            body: { posicion },
          }),
        ),
      ),
    quitarSemana: (semanaId) =>
      guardar(() =>
        pedir(cliente.DELETE('/api/plantillas/{id}/semanas/{semanaId}', { params: { path: { id, semanaId } } })),
      ),
    agregarDia: (semanaId, body) =>
      guardar(() =>
        pedir(cliente.POST('/api/plantillas/{id}/semanas/{semanaId}/dias', { params: { path: { id, semanaId } }, body })),
      ),
    renombrarDia: (diaId, nombre) =>
      guardar(() =>
        pedir(cliente.PATCH('/api/plantillas/{id}/dias/{diaId}', { params: { path: { id, diaId } }, body: { nombre } })),
      ),
    // La plantilla solo cambia el número de un día; las fechas son del plan asignado.
    moverDia: (diaId, destino) =>
      'porNumero' in destino
        ? guardar(() =>
            pedir(
              cliente.POST('/api/plantillas/{id}/dias/{diaId}/mover', {
                params: { path: { id, diaId } },
                body: { numero: destino.porNumero },
              }),
            ),
          )
        : Promise.resolve(false),
    quitarDia: (diaId) =>
      guardar(() => pedir(cliente.DELETE('/api/plantillas/{id}/dias/{diaId}', { params: { path: { id, diaId } } }))),
    agregarEjercicio: (diaId, body) =>
      guardar(() =>
        pedir(cliente.POST('/api/plantillas/{id}/dias/{diaId}/ejercicios', { params: { path: { id, diaId } }, body })),
      ),
    agregarEjercicioAlBloque: (ejercicioId, body) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/plantillas/{id}/ejercicios/{ejercicioId}/bloque', {
            params: { path: { id, ejercicioId } },
            body,
          }),
        ),
      ),
    cambiarObservacion: (ejercicioId, observacion) =>
      guardar(() =>
        pedir(
          cliente.PATCH('/api/plantillas/{id}/ejercicios/{ejercicioId}', {
            params: { path: { id, ejercicioId } },
            body: { observacion },
          }),
        ),
      ),
    moverEjercicio: (ejercicioId, posicion) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/plantillas/{id}/ejercicios/{ejercicioId}/mover', {
            params: { path: { id, ejercicioId } },
            body: { posicion },
          }),
        ),
      ),
    quitarEjercicio: (ejercicioId) =>
      guardar(() =>
        pedir(
          cliente.DELETE('/api/plantillas/{id}/ejercicios/{ejercicioId}', { params: { path: { id, ejercicioId } } }),
        ),
      ),
    reemplazarEjercicio: (ejercicioId, nuevoId) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/plantillas/{id}/ejercicios/{ejercicioId}/reemplazar', {
            params: { path: { id, ejercicioId } },
            body: { ejercicioId: nuevoId },
          }),
        ),
      ),
    moverBloque: (ejercicioId, posicion) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/plantillas/{id}/ejercicios/{ejercicioId}/bloque/mover', {
            params: { path: { id, ejercicioId } },
            body: { posicion },
          }),
        ),
      ),
    deshacerBloque: (ejercicioId) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/plantillas/{id}/ejercicios/{ejercicioId}/bloque/deshacer', {
            params: { path: { id, ejercicioId } },
          }),
        ),
      ),
    sacarDelBloque: (ejercicioId) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/plantillas/{id}/ejercicios/{ejercicioId}/bloque/sacar', {
            params: { path: { id, ejercicioId } },
          }),
        ),
      ),
    cambiarVueltasCircuito: (ejercicioId, vueltas) =>
      guardar(() =>
        pedir(
          cliente.PATCH('/api/plantillas/{id}/ejercicios/{ejercicioId}/circuito/vueltas', {
            params: { path: { id, ejercicioId } },
            body: vueltas === null ? {} : { vueltas },
          }),
        ),
      ),
    deshacerCircuito: (ejercicioId) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/plantillas/{id}/ejercicios/{ejercicioId}/circuito/deshacer', {
            params: { path: { id, ejercicioId } },
          }),
        ),
      ),
    unirConElDeArriba: (ejercicioId) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/plantillas/{id}/ejercicios/{ejercicioId}/unir', {
            params: { path: { id, ejercicioId } },
          }),
        ),
      ),
    agregarSerie: (ejercicioId, body) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/plantillas/{id}/ejercicios/{ejercicioId}/series', {
            params: { path: { id, ejercicioId } },
            body,
          }),
        ),
      ),
    agregarSeries: (ejercicioId, series) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/plantillas/{id}/ejercicios/{ejercicioId}/series/varias', {
            params: { path: { id, ejercicioId } },
            body: { series },
          }),
        ),
      ),
    reemplazarDia: (diaId, ejercicios) =>
      guardar(() =>
        pedir(
          cliente.PUT('/api/plantillas/{id}/dias/{diaId}/ejercicios', {
            params: { path: { id, diaId } },
            body: { ejercicios },
          }),
        ),
      ),
    reemplazarSeries: (ejercicioId, series, observacion) =>
      guardar(() =>
        pedir(
          cliente.PUT('/api/plantillas/{id}/ejercicios/{ejercicioId}/series', {
            params: { path: { id, ejercicioId } },
            body: observacion === undefined ? { series } : { series, observacion },
          }),
        ),
      ),
    reemplazarSerie: (serieId, body) =>
      guardar(() =>
        pedir(cliente.PUT('/api/plantillas/{id}/series/{serieId}', { params: { path: { id, serieId } }, body })),
      ),
    moverSerie: (serieId, posicion) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/plantillas/{id}/series/{serieId}/mover', {
            params: { path: { id, serieId } },
            body: { posicion },
          }),
        ),
      ),
    quitarSerie: (serieId) =>
      guardar(() =>
        pedir(cliente.DELETE('/api/plantillas/{id}/series/{serieId}', { params: { path: { id, serieId } } })),
      ),
  }

  if (plantilla.isPending) {
    return <Loader aria-label="Cargando" />
  }
  if (plantilla.isError) {
    return (
      <Stack align="flex-start">
        <Alert color="red" role="alert">
          {mensajeDeError(plantilla.error)}
        </Alert>
        <Button variant="default" component={Link} to="/plantillas">
          Volver a las plantillas
        </Button>
      </Stack>
    )
  }

  const nombre = plantilla.data.nombre ?? ''
  return (
    <Stack>
      <Stack gap={0}>
        <Group justify="space-between" wrap="nowrap" gap="xs" align="flex-start">
          <NombrePlantilla
            nombre={nombre}
            alGuardar={(nuevo) =>
              void guardar(() =>
                pedir(cliente.PATCH('/api/plantillas/{id}', { params: { path: { id } }, body: { nombre: nuevo } })),
              )
            }
          />
          <Group gap="xs" wrap="nowrap" style={{ flexShrink: 0 }}>
            <Button variant="light" onClick={() => setAsignando(true)}>
              Asignar
            </Button>
            <MenuAcciones etiqueta="Acciones de la plantilla">
              <Menu.Item color="red" onClick={() => setBorrando(true)}>
                Borrar plantilla
              </Menu.Item>
            </MenuAcciones>
          </Group>
        </Group>
        <Text size="xs" c="dimmed" aria-live="polite">
          {guardando ? 'Guardando…' : 'Guardado'}
        </Text>
      </Stack>
      <Editor semanas={aSemanas(plantilla.data)} operaciones={operaciones} />
      <AsignarPlantilla plantillaId={asignando ? plantillaId : null} alCerrar={() => setAsignando(false)} />
      <Confirmacion
        abierto={borrando}
        titulo="Borrar plantilla"
        boton="Borrar"
        rojo
        enviando={borrar.isPending}
        alConfirmar={() => borrar.mutate()}
        alCerrar={() => setBorrando(false)}
      >
        <Text>¿Borrar {nombre}? Los planes que ya asignaste no cambian</Text>
      </Confirmacion>
    </Stack>
  )
}
