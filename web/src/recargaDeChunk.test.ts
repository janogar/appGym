import type { DataRouter, RouterState } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { MARCA_RECARGA, recargarAnteChunkViejo, type Ventana } from './recargaDeChunk'

type Suscriptor = Parameters<DataRouter['subscribe']>[0]

/** Un estado del router: cargando una página o ya cargada, con o sin error. */
function estado({ cargando = false, conError = false } = {}): RouterState {
  return {
    initialized: !cargando,
    navigation: { state: cargando ? 'loading' : 'idle' },
    errors: conError ? { pagina: new Error('Falló el chunk') } : null,
  } as unknown as RouterState
}

function preparar(estadoInicial: RouterState = estado({ cargando: true })) {
  const destino = new EventTarget()
  const reload = vi.fn()
  const ventana: Ventana = {
    addEventListener: (tipo, escucha) => destino.addEventListener(tipo, escucha),
    sessionStorage,
    location: { reload },
  }
  const suscriptores: Suscriptor[] = []
  const router = {
    state: estadoInicial,
    subscribe: (fn: Suscriptor) => {
      suscriptores.push(fn)
      return () => {}
    },
  }
  recargarAnteChunkViejo(router, ventana)
  /** Lo que hace Vite cuando no puede bajar un chunk: el evento cancelable. */
  function faltaUnChunk(): Event {
    const evento = new Event('vite:preloadError', { cancelable: true })
    destino.dispatchEvent(evento)
    return evento
  }
  function cambiaElRouter(nuevo: RouterState) {
    suscriptores.forEach((fn) => fn(nuevo, { deletedFetchers: [], newErrors: null, flushSync: false }))
  }
  return { reload, faltaUnChunk, cambiaElRouter }
}

afterEach(() => {
  sessionStorage.clear()
})

describe('recarga ante un chunk viejo (decisión 119)', () => {
  it('recarga una vez y no dos', () => {
    const primera = preparar()
    const evento = primera.faltaUnChunk()
    expect(primera.reload).toHaveBeenCalledTimes(1)
    // Recarga en lugar de mostrar el error.
    expect(evento.defaultPrevented).toBe(true)

    // La página recargada vuelve a fallar: muestra el error.
    const segunda = preparar()
    const otroEvento = segunda.faltaUnChunk()
    expect(segunda.reload).not.toHaveBeenCalled()
    expect(otroEvento.defaultPrevented).toBe(false)
  })

  it('la marca no se borra si la página recargada falla', () => {
    const primera = preparar()
    primera.faltaUnChunk()

    const segunda = preparar()
    segunda.cambiaElRouter(estado({ conError: true }))
    segunda.faltaUnChunk()
    expect(segunda.reload).not.toHaveBeenCalled()
  })

  it('con una página cargada bien, un deploy posterior vuelve a recargar', () => {
    const primera = preparar()
    primera.faltaUnChunk()

    const segunda = preparar()
    segunda.cambiaElRouter(estado())
    expect(sessionStorage.getItem(MARCA_RECARGA)).toBeNull()
    segunda.faltaUnChunk()
    expect(segunda.reload).toHaveBeenCalledTimes(1)
  })

  it('una página sin chunk propio (el login) también borra la marca al arrancar', () => {
    sessionStorage.setItem(MARCA_RECARGA, '1')
    preparar(estado())
    expect(sessionStorage.getItem(MARCA_RECARGA)).toBeNull()
  })
})
