const ENTERO = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 0 })

/** "2026-12-01" → "1/12": el rótulo de una semana (su lunes) o de una fecha en un gráfico. */
export function fechaCorta(fecha: string | undefined): string {
  if (fecha === undefined) {
    return ''
  }
  const [, mes, dia] = fecha.split('-').map(Number)
  return `${dia}/${mes}`
}

/** 72.4 → "72 %"; null → "—". La API manda el porcentaje sin redondear (decisión 76). */
export function porcentaje(valor: number | undefined | null): string {
  return valor === undefined || valor === null ? '—' : `${ENTERO.format(valor)} %`
}
