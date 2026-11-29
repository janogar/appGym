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

/**
 * La fecha de hoy en la zona de la API (decisión 96), como "2026-12-01": la del alta por
 * defecto y el máximo de la fecha, que nunca es futura (decisión 28).
 */
export function hoyEnLaApi(): string {
  // en-CA da el formato ISO (año-mes-día).
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: 'America/Argentina/Buenos_Aires',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(new Date())
}
