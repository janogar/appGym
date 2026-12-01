import { MantineProvider } from '@mantine/core'
import { Notifications, notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { createMemoryRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'

import { borrarToken } from '../api/sesion'
import { rutas } from '../rutas'
import { servidor } from '../test/setup'

/** Un access token con el payload dado; la web no verifica la firma. */
function token(payload: Record<string, unknown>): string {
  const base64Url = (texto: string) =>
    btoa(texto).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
  return `${base64Url('{"alg":"HS256"}')}.${base64Url(JSON.stringify(payload))}.firma`
}

const sesionDeEntrenador = http.post('/api/auth/refresh', () =>
  HttpResponse.json({ accessToken: token({ sub: '3', rol: 'ENTRENADOR' }), tipo: 'Bearer', expiraEn: 900 }),
)

const catalogo = http.get('/api/ejercicios', () =>
  HttpResponse.json([{ id: 1, nombre: 'SENTADILLA', tipo: 'P', activo: true }]),
)

function renderizar(ruta: string) {
  const router = createMemoryRouter(rutas, { initialEntries: [ruta] })
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  render(
    <MantineProvider>
      <Notifications />
      <QueryClientProvider client={queryClient}>
        <RouterProvider router={router} />
      </QueryClientProvider>
    </MantineProvider>,
  )
  return router
}

beforeEach(() => {
  servidor.use(http.get('/api/entrenador/vocabulario', () => HttpResponse.json([])))
})

afterEach(() => {
  borrarToken()
  notifications.clean()
})

const RESUMENES = [
  { id: 11, nombre: 'Hipertrofia', entrenadorId: 3, creadaEn: '2026-11-28T12:00:00Z', cantidadSemanas: 1 },
  // A las 01:00 UTC del 20/11 en Buenos Aires todavía es el 19/11.
  { id: 10, nombre: 'Fuerza A', entrenadorId: 3, creadaEn: '2026-11-20T01:00:00Z', cantidadSemanas: 4 },
]

describe('plantillas', () => {
  it('está en el menú del entrenador y lista las plantillas en el orden de la API', async () => {
    servidor.use(sesionDeEntrenador, http.get('/api/plantillas', () => HttpResponse.json(RESUMENES)))
    renderizar('/plantillas')

    expect(await screen.findByRole('heading', { name: 'Plantillas' })).toBeInTheDocument()
    const menu = screen.getByRole('navigation', { name: 'Menú principal' })
    const enlaces = within(menu)
      .getAllByRole('link')
      .map((enlace) => enlace.textContent)
    expect(enlaces.slice(enlaces.indexOf('Invitaciones'), enlaces.indexOf('Ejercicios') + 1)).toEqual([
      'Invitaciones',
      'Plantillas',
      'Ejercicios',
    ])

    const lista = await screen.findByRole('list', { name: 'Plantillas' })
    const tarjetas = within(lista).getAllByRole('listitem')
    expect(tarjetas.map((tarjeta) => tarjeta.getAttribute('aria-label'))).toEqual(['Hipertrofia', 'Fuerza A'])
    expect(tarjetas[0]).toHaveTextContent('1 semana · Creada el 28/11')
    expect(tarjetas[1]).toHaveTextContent('4 semanas · Creada el 19/11')
    expect(within(tarjetas[1]).getByRole('link')).toHaveAttribute('href', '/plantillas/10')
  })

  it('sin plantillas lo dice y ofrece crear una', async () => {
    servidor.use(sesionDeEntrenador, http.get('/api/plantillas', () => HttpResponse.json([])))
    renderizar('/plantillas')

    expect(await screen.findByText('Todavía no tenés plantillas')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Nueva plantilla' })).toBeInTheDocument()
  })

  it('crea una con una semana vacía y abre el editor', async () => {
    const creada = {
      id: 12,
      nombre: 'Fuerza C',
      entrenadorId: 3,
      activa: true,
      creadaEn: '2026-11-29T12:00:00Z',
      semanas: [{ id: 200, numero: 1, dias: [] }],
    }
    let cuerpo: unknown
    servidor.use(
      sesionDeEntrenador,
      catalogo,
      http.get('/api/plantillas', () => HttpResponse.json([])),
      http.post('/api/plantillas', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json(creada, { status: 201 })
      }),
      http.get('/api/plantillas/12', () => HttpResponse.json(creada)),
    )
    const router = renderizar('/plantillas')

    await userEvent.click(await screen.findByRole('button', { name: 'Nueva plantilla' }))
    const cajon = await screen.findByRole('dialog', { name: 'Nueva plantilla' })
    // Sin nombre no manda nada.
    await userEvent.click(within(cajon).getByRole('button', { name: 'Crear' }))
    expect(within(cajon).getByText('Ingresá el nombre')).toBeInTheDocument()

    await userEvent.type(within(cajon).getByLabelText(/Nombre/), ' Fuerza C ')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Crear' }))

    expect(await screen.findByRole('heading', { name: 'Fuerza C' })).toBeInTheDocument()
    expect(cuerpo).toEqual({ nombre: 'Fuerza C', semanas: [{ dias: [] }] })
    await waitFor(() => expect(router.state.location.pathname).toBe('/plantillas/12'))
    expect(screen.getByText('Esta semana no tiene días')).toBeInTheDocument()
  })

  it('una tarjeta abre el editor', async () => {
    servidor.use(
      sesionDeEntrenador,
      catalogo,
      http.get('/api/plantillas', () => HttpResponse.json(RESUMENES)),
      http.get('/api/plantillas/10', () =>
        HttpResponse.json({ id: 10, nombre: 'Fuerza A', semanas: [{ id: 100, numero: 1, dias: [] }] }),
      ),
    )
    const router = renderizar('/plantillas')

    await userEvent.click(within(await screen.findByRole('listitem', { name: 'Fuerza A' })).getByRole('link'))
    expect(await screen.findByRole('heading', { name: 'Fuerza A' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/plantillas/10')
  })
})
