// Service worker mínimo: solo recibe los avisos push y los abre (decisión 159).
// Sin caché y sin handler fetch: no toca ningún pedido de la web.

function rutaDelAviso(datos) {
  const jugador = datos.jugadorId
  switch (datos.tipo) {
    case 'ENTRENAMIENTO_EMPEZADO':
    case 'DIA_TERMINADO':
    case 'DOLOR_ALTO':
    case 'COMENTARIO':
      if (datos.planId != null && datos.diaId != null) {
        return `/jugadores/${jugador}/plan?plan=${datos.planId}&dia=${datos.diaId}`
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

self.addEventListener('install', () => {
  self.skipWaiting()
})

self.addEventListener('activate', (event) => {
  event.waitUntil(self.clients.claim())
})

self.addEventListener('push', (event) => {
  let datos = {}
  try {
    datos = event.data ? event.data.json() : {}
  } catch {
    datos = {}
  }
  if (datos === null || typeof datos !== 'object') {
    datos = {}
  }
  event.waitUntil(
    self.registration.showNotification(datos.titulo || 'Erreme', {
      body: datos.cuerpo || '',
      icon: '/icono-192.png',
      data: { url: rutaDelAviso(datos) },
    }),
  )
})

self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  const url = (event.notification.data && event.notification.data.url) || '/avisos'
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((ventanas) => {
      const ventana = ventanas.find((v) => new URL(v.url).origin === self.location.origin)
      if (!ventana) {
        return self.clients.openWindow(url)
      }
      const navegada = typeof ventana.navigate === 'function' ? ventana.navigate(url).catch(() => {}) : Promise.resolve()
      return navegada.then(() => ventana.focus())
    }),
  )
})
