// "Hoy" es el de la API (app.zona-horaria), no el del celular (decisión 96). Todas las
// pantallas lo toman de acá, para que no haya dos "hoy" distintos.
const ZONA_DE_LA_API = 'America/Argentina/Buenos_Aires'

// en-CA da el formato ISO (año-mes-día).
const FORMATO_ISO = new Intl.DateTimeFormat('en-CA', {
  timeZone: ZONA_DE_LA_API,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
})

/** La fecha de un instante en la zona de la API, como "2026-12-01". */
export function fechaEnLaApi(instante: Date): string {
  return FORMATO_ISO.format(instante)
}

/** La fecha de hoy en la zona de la API, como "2026-12-01". */
export function hoyEnLaApi(): string {
  return fechaEnLaApi(new Date())
}
