import { QueryClientProvider, useQuery } from '@tanstack/react-query'
import { renderHook, waitFor } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import type { ReactNode } from 'react'
import { describe, expect, it } from 'vitest'

import { servidor } from '../test/setup'
import { cliente, pedir } from './cliente'
import { crearQueryClient } from './consultas'

/** /api/yo responde siempre con el status dado y cuenta los pedidos. */
function yoQueResponde(status: number, contador: { pedidos: number }) {
  return http.get('/api/yo', () => {
    contador.pedidos++
    return HttpResponse.json(
      { type: 'about:blank', title: 'Error', status, detail: 'Detalle' },
      { status },
    )
  })
}

function consultarYo() {
  const queryClient = crearQueryClient()
  const envoltorio = ({ children }: { children: ReactNode }) => (
    <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  )
  const { result, unmount } = renderHook(
    () => useQuery({ queryKey: ['yo'], queryFn: () => pedir(cliente.GET('/api/yo')) }),
    { wrapper: envoltorio },
  )
  function terminar() {
    unmount()
    queryClient.clear()
  }
  return { result, terminar }
}

describe('crearQueryClient', () => {
  it.each([403, 404])('un %i queda en error después de un solo pedido', async (status) => {
    const contador = { pedidos: 0 }
    servidor.use(yoQueResponde(status, contador))

    const { result, terminar } = consultarYo()

    await waitFor(() => expect(result.current.isError).toBe(true))
    expect(contador.pedidos).toBe(1)
    expect(result.current.failureCount).toBe(1)
    terminar()
  })

  it('un 503 vuelve a pedir', async () => {
    const contador = { pedidos: 0 }
    servidor.use(yoQueResponde(503, contador))

    const { result, terminar } = consultarYo()

    // TanStack espera 1 s antes del primer reintento.
    await waitFor(() => expect(contador.pedidos).toBe(2), { timeout: 3000 })
    expect(result.current.isError).toBe(false)
    terminar()
  })
})
