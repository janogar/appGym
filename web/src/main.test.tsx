import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { recargarAnteChunkViejo } from './recargaDeChunk'
import { servidor } from './test/setup'

vi.mock('./recargaDeChunk', () => ({ recargarAnteChunkViejo: vi.fn() }))

afterEach(() => {
  document.body.innerHTML = ''
})

describe('main.tsx', () => {
  it('conecta la recarga ante un chunk viejo con el router de la app (decisión 119)', async () => {
    // La app arranca recuperando la sesión: sin sesión, va al login.
    servidor.use(
      http.post('/api/auth/refresh', () =>
        HttpResponse.json({ title: 'Unauthorized', status: 401, detail: 'No autorizado' }, { status: 401 }),
      ),
    )
    document.body.innerHTML = '<div id="root"></div>'

    await import('./main')

    expect(recargarAnteChunkViejo).toHaveBeenCalledTimes(1)
    expect(recargarAnteChunkViejo).toHaveBeenCalledWith(
      expect.objectContaining({ navigate: expect.any(Function), subscribe: expect.any(Function) }),
    )
  })
})
