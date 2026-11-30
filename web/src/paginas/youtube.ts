export interface VideoYoutube {
  id: string
  start: number | null
  end: number | null
}

const HOSTS_YOUTUBE = new Set(['youtube.com', 'www.youtube.com', 'm.youtube.com'])
const HOSTS_YOUTU_BE = new Set(['youtu.be', 'www.youtu.be'])
const HOSTS_NOCOOKIE = new Set(['youtube-nocookie.com', 'www.youtube-nocookie.com'])
const ID_YOUTUBE = /^[A-Za-z0-9_-]{11}$/
const PATH_YOUTU_BE = /^\/([A-Za-z0-9_-]{11})$/
const PATH_SHORTS_O_EMBED = /^\/(?:shorts|embed)\/([A-Za-z0-9_-]{11})$/
const PATH_EMBED = /^\/embed\/([A-Za-z0-9_-]{11})$/
const DIGITOS = /^\d+$/
const TIEMPO_YOUTUBE = /^(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?$/

function parsearSegundos(texto: string, estrictamentePositivo: boolean): number | null {
  if (!DIGITOS.test(texto)) {
    return null
  }
  const valor = Number(texto)
  if (!Number.isSafeInteger(valor)) {
    return null
  }
  if (estrictamentePositivo && valor <= 0) {
    return null
  }
  return valor
}

function parsearTiempoYoutube(texto: string): number | null {
  if (texto === '') {
    return null
  }
  if (DIGITOS.test(texto)) {
    return parsearSegundos(texto, false)
  }
  const match = TIEMPO_YOUTUBE.exec(texto)
  if (match === null || (match[1] === undefined && match[2] === undefined && match[3] === undefined)) {
    return null
  }
  const horas = match[1] === undefined ? 0 : Number(match[1])
  const minutos = match[2] === undefined ? 0 : Number(match[2])
  const segundos = match[3] === undefined ? 0 : Number(match[3])
  const total = horas * 3600 + minutos * 60 + segundos
  return Number.isSafeInteger(total) ? total : null
}

function extraerIdYoutube(host: string, path: string, params: URLSearchParams): string | null {
  if (HOSTS_YOUTU_BE.has(host)) {
    return PATH_YOUTU_BE.exec(path)?.[1] ?? null
  }
  if (HOSTS_NOCOOKIE.has(host)) {
    return PATH_EMBED.exec(path)?.[1] ?? null
  }
  if (HOSTS_YOUTUBE.has(host)) {
    if (path === '/watch') {
      const v = params.get('v')
      return v !== null && ID_YOUTUBE.test(v) ? v : null
    }
    return PATH_SHORTS_O_EMBED.exec(path)?.[1] ?? null
  }
  return null
}

/**
 * Extrae el id de YouTube y los parámetros `start`/`t` y `end` si la URL es válida.
 * No rechaza `end <= start` para permitir combinarlos con los campos numéricos del alta/edición.
 */
export function extraerYoutube(url: string): VideoYoutube | null {
  const limpio = url.trim()
  if (limpio === '') {
    return null
  }
  let parsed: URL
  try {
    parsed = new URL(limpio)
  } catch {
    return null
  }
  if (
    (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') ||
    parsed.username !== '' ||
    parsed.password !== '' ||
    parsed.port !== ''
  ) {
    return null
  }
  const host = parsed.hostname.toLowerCase()
  const path =
    parsed.pathname.length > 1 && parsed.pathname.endsWith('/') ? parsed.pathname.slice(0, -1) : parsed.pathname
  const id = extraerIdYoutube(host, path, parsed.searchParams)
  if (id === null) {
    return null
  }

  let startParam: number | null = null
  if (parsed.searchParams.has('start')) {
    startParam = parsearSegundos(parsed.searchParams.get('start') ?? '', false)
    if (startParam === null) {
      return null
    }
  }
  let tParam: number | null = null
  if (parsed.searchParams.has('t')) {
    tParam = parsearTiempoYoutube(parsed.searchParams.get('t') ?? '')
    if (tParam === null) {
      return null
    }
  }
  let end: number | null = null
  if (parsed.searchParams.has('end')) {
    end = parsearSegundos(parsed.searchParams.get('end') ?? '', true)
    if (end === null) {
      return null
    }
  }

  return { id, start: startParam ?? tParam, end }
}

/** Valida un link de YouTube completo incluyendo `end > start` si ambos están presentes. */
export function parsearYoutube(url: string): VideoYoutube | null {
  const video = extraerYoutube(url)
  if (video === null) {
    return null
  }
  if (video.start !== null && video.end !== null && video.end <= video.start) {
    return null
  }
  return video
}

export function urlBaseYoutube(id: string): string {
  return `https://www.youtube.com/watch?v=${id}`
}

export function construirUrlYoutube(id: string, start: number | null, end: number | null): string {
  let url = urlBaseYoutube(id)
  if (start !== null) {
    url += `&start=${start}`
  }
  if (end !== null) {
    url += `&end=${end}`
  }
  return url
}

export function embedYoutube(url: string): string | null {
  const video = parsearYoutube(url)
  if (video === null) {
    return null
  }
  const params = new URLSearchParams()
  if (video.start !== null) {
    params.set('start', String(video.start))
  }
  if (video.end !== null) {
    params.set('end', String(video.end))
  }
  const query = params.toString()
  return `https://www.youtube-nocookie.com/embed/${video.id}${query ? `?${query}` : ''}`
}
