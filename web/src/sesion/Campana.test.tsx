import { MantineProvider } from '@mantine/core'
import { Notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router'
import { describe, expect, it } from 'vitest'

import { servidor } from '../test/setup'
import { Campana } from './Campana'
import type { Rol } from './token'

const AVISOS = [
  { id: 1, tipo: 'DIA_TERMINADO', jugadorId: 10, jugadorNombre: 'Ana Pérez', planId: 100, diaId: 1002, creadoEn: '2026-12-02T12:00:00Z' },
  { id: 2, tipo: 'RM_NUEVO', jugadorId: 11, jugadorNombre: 'Beto Gómez', ejercicioNombre: 'Sentadilla', creadoEn: '2026-12-02T13:00:00Z' },
  { id: 3, tipo: 'CLIP_SUBIDO', jugadorId: 10, jugadorNombre: 'Ana Pérez', creadoEn: '2026-12-02T14:00:00Z' },
  { id: 4, tipo: 'COMENTARIO', jugadorId: 10, jugadorNombre: 'Ana Pérez', creadoEn: '2026-12-01T14:00:00Z', leidoEn: '2026-12-01T15:00:00Z' },
]

function Ruta() {
  const { pathname, search } = useLocation()
  return <p>{`Ruta ${pathname}${search}`}</p>
}

function renderizar(rol: Rol) {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={queryClient}>
      <MantineProvider env="test">
        <Notifications />
        <MemoryRouter initialEntries={['/inicio']}>
          <Campana rol={rol} />
          <Routes>
            <Route path="*" element={<Ruta />} />
          </Routes>
        </MemoryRouter>
      </MantineProvider>
    </QueryClientProvider>,
  )
}

describe('Campana', () => {
  it('cuenta solo los avisos sin leer en el nombre del botón', async () => {
    servidor.use(http.get('/api/yo/avisos', () => HttpResponse.json(AVISOS)))

    renderizar('ENTRENADOR')

    expect(await screen.findByRole('button', { name: 'Avisos, 3 sin leer' })).toBeInTheDocument()
  })

  it('sin avisos sin leer no muestra número y dice que no hay', async () => {
    const usuario = userEvent.setup()
    servidor.use(http.get('/api/yo/avisos', () => HttpResponse.json([AVISOS[3]])))

    renderizar('JUGADOR')

    await usuario.click(await screen.findByRole('button', { name: 'Avisos' }))
    expect(await screen.findByText('No tenés avisos sin leer.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Marcar todos leídos' })).not.toBeInTheDocument()
  })

  it('el entrenador ve los sin leer agrupados por jugador, con su cantidad, cerrados al abrir', async () => {
    const usuario = userEvent.setup()
    servidor.use(http.get('/api/yo/avisos', () => HttpResponse.json(AVISOS)))

    renderizar('ENTRENADOR')

    await usuario.click(await screen.findByRole('button', { name: 'Avisos, 3 sin leer' }))
    const grupoAna = await screen.findByRole('button', { name: 'Ana Pérez · 2' })
    expect(screen.getByRole('button', { name: 'Beto Gómez · 1' })).toBeInTheDocument()
    expect(grupoAna).toHaveAttribute('aria-expanded', 'false')
    expect(screen.queryByRole('button', { name: /Ana Pérez subió un video/ })).not.toBeInTheDocument()
    await usuario.click(grupoAna)
    expect(await screen.findByRole('button', { name: /Ana Pérez subió un video/ })).toBeVisible()
    expect(screen.getByRole('button', { name: /Ana Pérez terminó el día/ })).toBeVisible()
    expect(screen.queryByText('Ana Pérez dejó un comentario')).not.toBeInTheDocument()
  })

  it('el jugador ve una lista plana', async () => {
    const usuario = userEvent.setup()
    servidor.use(
      http.get('/api/yo/avisos', () =>
        HttpResponse.json([
          { id: 7, tipo: 'PLAN_ASIGNADO', creadoEn: '2026-12-02T12:00:00Z' },
          { id: 8, tipo: 'CLIP_COMENTADO', creadoEn: '2026-12-02T11:00:00Z' },
        ]),
      ),
    )

    renderizar('JUGADOR')

    await usuario.click(await screen.findByRole('button', { name: 'Avisos, 2 sin leer' }))
    expect(await screen.findByRole('button', { name: /Tenés un plan nuevo/ })).toBeVisible()
    expect(screen.getByRole('button', { name: /Tu entrenador comentó tu video/ })).toBeVisible()
  })

  it('tocar un aviso lo marca leído y lleva al caso', async () => {
    const usuario = userEvent.setup()
    let rutaPost = ''
    servidor.use(
      http.get('/api/yo/avisos', () => HttpResponse.json(AVISOS)),
      http.post('/api/yo/avisos/:id/leido', ({ request }) => {
        rutaPost = new URL(request.url).pathname
        return HttpResponse.json({ ...AVISOS[0], leidoEn: '2026-12-02T15:00:00Z' })
      }),
    )

    renderizar('ENTRENADOR')

    await usuario.click(await screen.findByRole('button', { name: 'Avisos, 3 sin leer' }))
    await usuario.click(await screen.findByRole('button', { name: 'Ana Pérez · 2' }))
    await usuario.click(await screen.findByRole('button', { name: /Ana Pérez terminó el día/ }))

    expect(await screen.findByText('Ruta /jugadores/10/plan?plan=100&dia=1002')).toBeInTheDocument()
    await waitFor(() => expect(rutaPost).toBe('/api/yo/avisos/1/leido'))
  })

  it('"Marcar todos leídos" hace el POST y la lista se actualiza', async () => {
    const usuario = userEvent.setup()
    let marcados = false
    servidor.use(
      http.get('/api/yo/avisos', () =>
        HttpResponse.json(AVISOS.map((a) => (marcados ? { ...a, leidoEn: '2026-12-02T15:00:00Z' } : a))),
      ),
      http.post('/api/yo/avisos/leidos', () => {
        marcados = true
        return new HttpResponse(null, { status: 204 })
      }),
    )

    renderizar('ENTRENADOR')

    await usuario.click(await screen.findByRole('button', { name: 'Avisos, 3 sin leer' }))
    await usuario.click(await screen.findByRole('button', { name: 'Marcar todos leídos' }))

    await waitFor(() => expect(marcados).toBe(true))
    expect(await screen.findByText('No tenés avisos sin leer.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Avisos' })).toBeInTheDocument()
  })

  it('"Ver todos" lleva a /avisos', async () => {
    const usuario = userEvent.setup()
    servidor.use(http.get('/api/yo/avisos', () => HttpResponse.json([])))

    renderizar('JUGADOR')

    await usuario.click(await screen.findByRole('button', { name: 'Avisos' }))
    const dropdown = await screen.findByRole('dialog')
    await usuario.click(within(dropdown).getByRole('link', { name: 'Ver todos' }))

    expect(await screen.findByText('Ruta /avisos')).toBeInTheDocument()
  })
})
