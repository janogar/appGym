import type { components } from '../api/esquema'
import { hoyEnLaApi } from '../fechas'

type Registro = components['schemas']['RMEjercicioResponseItem']

const KILOS = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2 })

/** 100 → "100 kg", 82.5 → "82,5 kg". */
export function kilos(peso: number | undefined): string {
  return `${KILOS.format(peso ?? 0)} kg`
}

/** "2026-11-12" → "12/11/2026". */
export function fechaLarga(fecha: string | undefined): string {
  if (fecha === undefined) {
    return ''
  }
  const [anio, mes, dia] = fecha.split('-').map(Number)
  return `${dia}/${mes}/${anio}`
}

/** Un punto del gráfico de evolución: el RM vigente desde esa fecha (decisión 157). */
export interface PuntoRM {
  id: number
  /** "2026-11-12", en la zona de la API. */
  fecha: string
  peso: number
}

/** Los rangos del selector: 3 meses, 1 año o todo el historial. */
export type RangoRM = '3m' | '1a' | 'todo'

/**
 * El historial de un ejercicio de `GET /api/jugadores/{id}/rm` como puntos, del más viejo al más nuevo.
 * El historial solo trae los RM cargados, nunca el estimado (decisión 137). Con dos RM el mismo día,
 * el de id mayor va después: es el vigente (decisión 28).
 */
export function puntosEvolucion(historial: Registro[] | undefined): PuntoRM[] {
  const puntos: PuntoRM[] = []
  for (const registro of historial ?? []) {
    if (registro.id !== undefined && registro.fecha !== undefined && registro.peso !== undefined) {
      puntos.push({ id: registro.id, fecha: registro.fecha, peso: registro.peso })
    }
  }
  return puntos.sort((a, b) => (a.fecha < b.fecha ? -1 : a.fecha > b.fecha ? 1 : a.id - b.id))
}

/**
 * La fecha en que empieza el rango, contando desde `hoy` ("2026-12-06" con `3m` → "2026-09-06").
 * Si el mes de llegada es más corto, queda el último día de ese mes. `todo` no tiene inicio.
 * Se calcula sobre el texto de la fecha: no depende de la zona del celular.
 */
export function inicioDelRango(rango: RangoRM, hoy: string = hoyEnLaApi()): string | null {
  if (rango === 'todo') {
    return null
  }
  const [anio, mes, dia] = hoy.split('-').map(Number)
  const meses = anio * 12 + (mes - 1) - (rango === '3m' ? 3 : 12)
  const anioInicio = Math.floor(meses / 12)
  const mesInicio = (meses % 12) + 1
  const ultimoDia = new Date(Date.UTC(anioInicio, mesInicio, 0)).getUTCDate()
  const dos = (n: number) => String(n).padStart(2, '0')
  return `${anioInicio}-${dos(mesInicio)}-${dos(Math.min(dia, ultimoDia))}`
}

/**
 * Los puntos que entran en el rango. Si el rango empieza después del primer RM, la línea arranca con
 * el RM vigente en ese momento: un punto en la fecha de inicio con el peso del último RM anterior.
 * `puntos` viene de `puntosEvolucion` (del más viejo al más nuevo).
 */
export function recortarAlRango(puntos: PuntoRM[], rango: RangoRM, hoy: string = hoyEnLaApi()): PuntoRM[] {
  const inicio = inicioDelRango(rango, hoy)
  if (inicio === null) {
    return puntos
  }
  const dentro = puntos.filter((punto) => punto.fecha >= inicio)
  const anteriores = puntos.filter((punto) => punto.fecha < inicio)
  const vigenteAlInicio = anteriores.at(-1)
  if (vigenteAlInicio === undefined || dentro[0]?.fecha === inicio) {
    return dentro
  }
  return [{ ...vigenteAlInicio, fecha: inicio }, ...dentro]
}
