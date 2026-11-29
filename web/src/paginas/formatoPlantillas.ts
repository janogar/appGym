import { fechaEnLaApi } from '../fechas'

/** "2026-11-29T15:00:00Z" → "29/11", el día en la zona de la API. */
export function diaYMes(instante: string | undefined): string {
  if (instante === undefined) {
    return ''
  }
  const [, mes, dia] = fechaEnLaApi(new Date(instante)).split('-').map(Number)
  return `${dia}/${mes}`
}

export function semanas(cantidad: number): string {
  return cantidad === 1 ? '1 semana' : `${cantidad} semanas`
}
