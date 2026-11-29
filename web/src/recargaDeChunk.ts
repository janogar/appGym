import type { DataRouter, RouterState } from 'react-router'

// En sessionStorage: la pestaña ya recargó por un chunk que faltaba.
export const MARCA_RECARGA = 'recargo-por-chunk'

/** Lo que usa de window; en los tests, uno falso. */
export interface Ventana {
  addEventListener(tipo: string, escucha: (evento: Event) => void): void
  sessionStorage: Storage
  location: { reload(): void }
}

function cargoBien(estado: RouterState): boolean {
  return estado.initialized && estado.navigation.state === 'idle' && estado.errors === null
}

/**
 * Si un chunk ya no existe porque hubo un deploy con la app abierta, recarga la página una vez para
 * traer el index.html nuevo (decisión 119). La marca evita el bucle: si vuelve a fallar, se ve el
 * error. Se borra cuando una página carga bien, así un deploy posterior vuelve a recargar.
 */
export function recargarAnteChunkViejo(router: Pick<DataRouter, 'state' | 'subscribe'>, ventana: Ventana = window) {
  // Con la recarga pedida, la marca queda aunque la página termine de cargar (por ejemplo, si
  // falló solo un CSS): si no, un archivo que sigue faltando recargaría la página una y otra vez.
  let recargando = false

  ventana.addEventListener('vite:preloadError', (evento) => {
    try {
      if (ventana.sessionStorage.getItem(MARCA_RECARGA) !== null) {
        return
      }
      ventana.sessionStorage.setItem(MARCA_RECARGA, '1')
    } catch {
      // Sin sessionStorage no hay marca: mejor el error que un bucle de recargas.
      return
    }
    evento.preventDefault()
    recargando = true
    ventana.location.reload()
  })

  function borrarMarca() {
    if (recargando) {
      return
    }
    try {
      ventana.sessionStorage.removeItem(MARCA_RECARGA)
    } catch {
      // Sin sessionStorage tampoco hubo marca.
    }
  }

  if (cargoBien(router.state)) {
    borrarMarca()
  }
  router.subscribe((estado) => {
    if (cargoBien(estado)) {
      borrarMarca()
    }
  })
}
