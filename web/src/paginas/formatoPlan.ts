// Formatos del plan asignado que comparten la pantalla del plan y su PDF (T91).
import type { components } from '../api/esquema'

type Dia = components['schemas']['PlanAsignadoResponseDia']
type Ejercicio = components['schemas']['PlanAsignadoResponseEjercicio']
type Serie = components['schemas']['PlanAsignadoResponseSerie']
type Resultado = components['schemas']['PlanAsignadoResponseResultado']

const DIAS_DE_LA_SEMANA = ['dom', 'lun', 'mar', 'mié', 'jue', 'vie', 'sáb']

/** "2026-12-01" → "mar 1/12". */
export function fechaCorta(fecha: string | undefined): string {
  if (fecha === undefined) {
    return ''
  }
  const [anio, mes, dia] = fecha.split('-').map(Number)
  const diaDeLaSemana = new Date(Date.UTC(anio, mes - 1, dia)).getUTCDay()
  return `${DIAS_DE_LA_SEMANA[diaDeLaSemana]} ${dia}/${mes}`
}

/** "mié 2/12 · Torso" o "mié 2/12" si el día no tiene nombre. */
export function tituloDia(dia: Pick<Dia, 'fechaActual' | 'nombre'>): string {
  const fecha = fechaCorta(dia.fechaActual)
  const nombre = (dia.nombre ?? '').trim()
  if (fecha === '') {
    return nombre
  }
  return nombre === '' ? fecha : `${fecha} · ${nombre}`
}

const NUMERO = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2 })

/** Kilos y porcentajes con coma decimal (es-AR). */
export function numero(valor: number): string {
  return NUMERO.format(valor)
}

export function repeticiones(repes: number | undefined, parte2: number | undefined | null): string {
  return parte2 === undefined || parte2 === null ? `${repes ?? ''}` : `${repes ?? ''} + ${parte2}`
}

function conUnidadRep(repes: string): string {
  return `${repes} ${repes === '1' ? 'rep' : 'reps'}`
}

/** "30 s", "5 min" o "1 min 30 s" (decisión 150). */
export function formatoTiempo(segundos: number): string {
  if (segundos < 60) {
    return `${segundos} s`
  }
  const minutos = Math.floor(segundos / 60)
  const resto = segundos % 60
  return resto === 0 ? `${minutos} min` : `${minutos} min ${resto} s`
}

/** "5", "5 + 3", "30 s", "5 min", "1 min 30 s" o "máx. reps". */
export function volumen(serie: Serie): string {
  if (serie.alMaximo) {
    return 'máx. reps'
  }
  if (serie.segundos !== undefined && serie.segundos !== null) {
    return formatoTiempo(serie.segundos)
  }
  return repeticiones(serie.repeticiones, serie.repeticionesParte2)
}

/** "1 rep", "5 reps", "5 + 3 reps", "30 s" o "máx. reps". */
export function volumenConUnidad(serie: Serie): string {
  const texto = volumen(serie)
  return !serie.alMaximo && serie.segundos == null ? conUnidadRep(texto) : texto
}

/** El nombre del ejercicio base de una serie en %; si no viene, el del propio ejercicio. */
export function nombreDelBase(serie: Serie, ejercicio: Ejercicio): string {
  return serie.ejercicioBaseNombre ?? ejercicio.ejercicioNombre ?? ''
}

/** La carga en una línea: "82,5 kg (75 %)", "66 kg (60 % de Sentadilla)", "60 kg", "72,5 %" o "". */
export function cargaEnTexto(serie: Serie, ejercicio: Ejercicio): string {
  if (serie.tipoCarga === 'KILOS_FIJOS' && serie.kilos != null) {
    return `${numero(serie.kilos)} kg`
  }
  if (serie.tipoCarga !== 'PORCENTAJE_RM' || serie.porcentaje == null) {
    return ''
  }
  const porcentaje = `${numero(serie.porcentaje)} %`
  if (serie.kilos == null) {
    return porcentaje
  }
  const deOtro = serie.ejercicioBaseId != null && serie.ejercicioBaseId !== ejercicio.ejercicioId
  const partes = [porcentaje]
  if (deOtro) {
    partes[0] = `${porcentaje} de ${nombreDelBase(serie, ejercicio)}`
  }
  if (serie.kilosEstimados) {
    partes.push('estimado')
  }
  return `${numero(serie.kilos)} kg (${partes.join(', ')})`
}

/** "Hecho: 80 kg × 5", "Hecho: 80 kg × 5 · RPE 8", "Hecho: 30 s", "Hecho: 5 min", "Hecho: 1 rep" o "Hecho: 5 reps". */
export function hecho(resultado: Resultado): string {
  const hizo =
    resultado.duracionSegundos != null
      ? formatoTiempo(resultado.duracionSegundos)
      : repeticiones(resultado.repeticiones, resultado.repeticionesParte2)
  const base =
    resultado.peso != null && resultado.peso > 0
      ? `Hecho: ${numero(resultado.peso)} kg × ${hizo}`
      : resultado.duracionSegundos != null
        ? `Hecho: ${hizo}`
        : `Hecho: ${conUnidadRep(hizo)}`
  return resultado.rpe == null ? base : `${base} · RPE ${resultado.rpe}`
}

/** "00:00", "01:05" o "18:32" (decisión 154). */
export function formatoCronometro(segundos: number): string {
  const total = Math.max(0, Math.floor(segundos))
  const minutos = Math.floor(total / 60)
  const resto = total % 60
  return `${String(minutos).padStart(2, '0')}:${String(resto).padStart(2, '0')}`
}

/** "1 vuelta", "5 vueltas" o "Vueltas libres" (decisión 154). */
export function etiquetaVueltasCircuito(vueltas: number | null | undefined): string {
  if (vueltas == null) {
    return 'Vueltas libres'
  }
  return vueltas === 1 ? '1 vuelta' : `${vueltas} vueltas`
}

/** "5 vueltas en 18:32" o "1 vuelta en 01:05" (decisión 154). */
export function resumenCircuito(vueltas: number, duracionSegundos: number): string {
  return `${vueltas} ${vueltas === 1 ? 'vuelta' : 'vueltas'} en ${formatoCronometro(duracionSegundos)}`
}

/** Parsea "mm:ss" a segundos, o devuelve null si el formato no es válido. */
export function parsearCronometro(texto: string): number | null {
  const match = /^(\d+):([0-5]\d)$/.exec(texto.trim())
  if (match === null) {
    return null
  }
  return Number(match[1]) * 60 + Number(match[2])
}
