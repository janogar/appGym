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
