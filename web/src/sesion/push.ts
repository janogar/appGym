import type { components } from '../api/esquema'

type Aviso = components['schemas']['AvisoResponse']

export interface DatosSuscripcion {
  endpoint: string
  p256dh: string
  auth: string
}

/** A dónde lleva un aviso (decisión 159); el mismo mapeo que public/sw.js. */
export function rutaDelAviso(aviso: Pick<Aviso, 'tipo' | 'jugadorId' | 'planId' | 'diaId'>): string {
  const jugador = aviso.jugadorId
  switch (aviso.tipo) {
    case 'ENTRENAMIENTO_EMPEZADO':
    case 'DIA_TERMINADO':
    case 'COMENTARIO':
      if (aviso.planId != null && aviso.diaId != null) {
        return `/jugadores/${jugador}/plan?plan=${aviso.planId}&dia=${aviso.diaId}`
      }
      return `/jugadores/${jugador}/plan`
    case 'RM_NUEVO':
      return `/jugadores/${jugador}/rm`
    case 'CLIP_SUBIDO':
      return `/jugadores/${jugador}/videos`
    case 'CLIP_COMENTADO':
      return '/videos'
    case 'PLAN_ASIGNADO':
      return '/plan'
    default:
      return '/avisos'
  }
}

export function registrarServiceWorker(): void {
  if (!('serviceWorker' in navigator)) {
    return
  }
  navigator.serviceWorker.register('/sw.js').catch(() => {
    // Sin service worker no hay avisos push, pero la web funciona igual.
  })
}

export function soportaPush(): boolean {
  return (
    'serviceWorker' in navigator &&
    'PushManager' in window &&
    'Notification' in window
  )
}

export function esIphoneSinInstalar(): boolean {
  const esIos = /iPhone|iPad|iPod/.test(navigator.userAgent)
  if (!esIos) {
    return false
  }
  const instalada =
    (navigator as Navigator & { standalone?: boolean }).standalone === true ||
    window.matchMedia('(display-mode: standalone)').matches
  return !instalada
}

/** La suscripción push de este celular, o null si no hay (o algo falla). */
export async function suscripcionActual(): Promise<PushSubscription | null> {
  try {
    if (!('serviceWorker' in navigator)) {
      return null
    }
    const registro = await navigator.serviceWorker.getRegistration()
    if (!registro) {
      return null
    }
    return await registro.pushManager.getSubscription()
  } catch {
    return null
  }
}

function base64UrlABytes(texto: string): Uint8Array<ArrayBuffer> {
  const base64 = texto.replace(/-/g, '+').replace(/_/g, '/')
  const binario = atob(base64.padEnd(Math.ceil(base64.length / 4) * 4, '='))
  const bytes = new Uint8Array(binario.length)
  for (let i = 0; i < binario.length; i++) {
    bytes[i] = binario.charCodeAt(i)
  }
  return bytes
}

/** Suscribe este celular a los avisos push con la clave pública del servidor. */
export async function suscribir(clavePublica: string): Promise<DatosSuscripcion> {
  const existente = await navigator.serviceWorker.getRegistration()
  if (!existente) {
    await navigator.serviceWorker.register('/sw.js')
  }
  const registro = await navigator.serviceWorker.ready
  const suscripcion = await registro.pushManager.subscribe({
    userVisibleOnly: true,
    applicationServerKey: base64UrlABytes(clavePublica),
  })
  const { endpoint, keys } = suscripcion.toJSON()
  return { endpoint: endpoint ?? suscripcion.endpoint, p256dh: keys?.p256dh ?? '', auth: keys?.auth ?? '' }
}
