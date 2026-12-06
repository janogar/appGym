import '@testing-library/jest-dom/vitest'

import { cleanup, configure } from '@testing-library/react'
import { setupServer } from 'msw/node'
import { afterAll, afterEach, beforeAll } from 'vitest'

// La API simulada con MSW (decisión 89). Cada test define sus handlers con servidor.use().
// En MSW 3, onUnhandledFrame reemplaza a onUnhandledRequest: un pedido sin handler falla.
export const servidor = setupServer()

// findBy y waitFor esperan hasta 5 s en lugar de 1 s, por la misma carga en paralelo.
configure({ asyncUtilTimeout: 5000 })

beforeAll(() => {
  servidor.listen({ onUnhandledFrame: 'error' })
})

afterEach(() => {
  cleanup()
  servidor.resetHandlers()
  sessionStorage.clear()
})

afterAll(() => {
  servidor.close()
})

// jsdom no trae ResizeObserver, y lo usan el SegmentedControl, el Select y los gráficos de Mantine Charts.
globalThis.ResizeObserver = class {
  observe() {}
  unobserve() {}
  disconnect() {}
}

// jsdom no trae scrollIntoView, y el Select lo usa al abrirse con un valor elegido (el plan en /progreso).
Element.prototype.scrollIntoView = () => {}

// jsdom no trae matchMedia, y Mantine lo usa para el tema según el sistema.
Object.defineProperty(window, 'matchMedia', {
  writable: true,
  value: (query: string) => ({
    matches: false,
    media: query,
    onchange: null,
    addListener: () => {},
    removeListener: () => {},
    addEventListener: () => {},
    removeEventListener: () => {},
    dispatchEvent: () => false,
  }),
})
