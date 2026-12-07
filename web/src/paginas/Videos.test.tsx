import { MantineProvider } from '@mantine/core'
import { Notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { createMemoryRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'

import { borrarToken } from '../api/sesion'
import { rutas } from '../rutas'
import { servidor } from '../test/setup'

/** Un access token con el payload dado; la web no verifica la firma. */
function token(payload: Record<string, unknown>): string {
  const base64Url = (texto: string) =>
    btoa(texto).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
  return `${base64Url('{"alg":"HS256"}')}.${base64Url(JSON.stringify(payload))}.firma`
}

const sesionDeJugador = http.post('/api/auth/refresh', () =>
  HttpResponse.json({ accessToken: token({ sub: '10', rol: 'JUGADOR' }), tipo: 'Bearer', expiraEn: 900 }),
)
const sesionDeEntrenador = http.post('/api/auth/refresh', () =>
  HttpResponse.json({ accessToken: token({ sub: '3', rol: 'ENTRENADOR' }), tipo: 'Bearer', expiraEn: 900 }),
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

beforeAll(() => import('./Videos'))
beforeAll(() => import('./JugadorEntrenador'))

beforeEach(() => {
  // El lun 30/11 al mediodía de Buenos Aires, sin tocar los timers (MSW y Testing Library los usan).
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2026-11-30T15:00:00Z'))
})

afterEach(() => {
  vi.useRealTimers()
  borrarToken()
  sessionStorage.clear()
  cleanup()
})

interface ClipApi {
  id: number
  ejercicioId: number
  ejercicioNombre: string
  fecha: string
  serie: string
  comentario?: string
  creadoEn: string
  seBorraEl: string
}

function clip(id: number, datos: Partial<ClipApi>): ClipApi {
  return {
    id,
    ejercicioId: 1,
    ejercicioNombre: 'Sentadilla',
    fecha: '2026-11-30',
    serie: 'Serie 1',
    creadoEn: '2026-11-30T13:00:00Z',
    seBorraEl: '2026-12-30',
    ...datos,
  }
}

// Del más nuevo al más viejo: dos en la semana del 30/11 y uno en la del 23/11.
const CLIPS = [
  clip(1, { fecha: '2026-12-01', seBorraEl: '2026-12-05' }),
  clip(2, { ejercicioId: 2, ejercicioNombre: 'Press banca', fecha: '2026-11-30', seBorraEl: '2026-12-30' }),
  clip(3, { fecha: '2026-11-25', serie: 'Serie 2', seBorraEl: '2026-12-25' }),
]

function conClips(inicial: ClipApi[], funciones: object = { clips: true }) {
  let clips = inicial
  const pedidos: string[] = []
  return {
    pedidos,
    handlers: [
      http.get('/api/jugadores/10', () =>
        HttpResponse.json({ id: 10, nombre: 'Ana', apellido: 'Pérez', rol: 'JUGADOR', activo: true, funciones }),
      ),
      http.get('/api/jugadores/10/clips', () => HttpResponse.json(clips)),
      http.get('/api/jugadores/10/clips/:clipId/enlace', ({ params }) =>
        HttpResponse.json({
          video: `/api/clips/${params.clipId}/video?firma=abc`,
          portada: `/api/clips/${params.clipId}/portada?firma=def`,
          venceEn: '2026-11-30T15:05:00Z',
        }),
      ),
      http.delete('/api/jugadores/10/clips/:clipId', ({ params }) => {
        pedidos.push(`DELETE ${params.clipId}`)
        clips = clips.filter((c) => c.id !== Number(params.clipId))
        return new HttpResponse(null, { status: 204 })
      }),
      http.put('/api/jugadores/10/clips/:clipId/comentario', async ({ params, request }) => {
        const { texto } = (await request.json()) as { texto: string }
        pedidos.push(`PUT ${params.clipId} ${texto}`)
        clips = clips.map((c) => (c.id === Number(params.clipId) ? { ...c, comentario: texto } : c))
        return HttpResponse.json(clips.find((c) => c.id === Number(params.clipId)))
      }),
    ],
  }
}

describe('Videos del jugador', () => {
  it('agrupa por semana, la más nueva primero, y cada clip bajo la suya', async () => {
    servidor.use(sesionDeJugador, ...conClips(CLIPS).handlers)
    renderizar('/videos')

    const titulos = await screen.findAllByRole('heading', { name: /^Semana del/ })
    expect(titulos.map((t) => t.textContent)).toEqual(['Semana del 30/11', 'Semana del 23/11'])
    const primera = titulos[0].parentElement!
    const segunda = titulos[1].parentElement!
    expect(within(primera).getByRole('button', { name: 'Ver clip de Sentadilla del 1/12' })).toBeInTheDocument()
    expect(within(primera).getByRole('button', { name: 'Ver clip de Press banca del 30/11' })).toBeInTheDocument()
    expect(within(segunda).getByRole('button', { name: 'Ver clip de Sentadilla del 25/11' })).toBeInTheDocument()
    expect(screen.getByText('Los videos se guardan 30 días.')).toBeInTheDocument()
  })

  it('el filtro por ejercicio deja solo sus clips y vive en ?ejercicioId=', async () => {
    servidor.use(sesionDeJugador, ...conClips(CLIPS).handlers)
    const usuario = userEvent.setup()
    const router = renderizar('/videos')

    await screen.findAllByRole('button', { name: /^Ver clip de/ })
    await usuario.click(screen.getByPlaceholderText('Todos'))
    await usuario.click(await screen.findByRole('option', { name: 'Press banca', hidden: true }))

    expect(screen.getAllByRole('button', { name: /^Ver clip de/ })).toHaveLength(1)
    expect(screen.getByRole('button', { name: 'Ver clip de Press banca del 30/11' })).toBeInTheDocument()
    expect(router.state.location.search).toBe('?ejercicioId=2')
  })

  it('entrando con ?ejercicioId= ya filtra', async () => {
    servidor.use(sesionDeJugador, ...conClips(CLIPS).handlers)
    renderizar('/videos?ejercicioId=1')

    await screen.findAllByRole('button', { name: /^Ver clip de/ })
    expect(screen.getAllByRole('button', { name: /^Ver clip de/ })).toHaveLength(2)
    expect(screen.queryByRole('button', { name: /Press banca/ })).not.toBeInTheDocument()
  })

  it('destaca "Se borra el" con 7 días o menos y no con más', async () => {
    servidor.use(sesionDeJugador, ...conClips(CLIPS).handlers)
    renderizar('/videos')

    const pronto = await screen.findByText('Se borra el 5/12')
    const lejos = screen.getByText('Se borra el 25/12')
    expect(pronto).toHaveAttribute('data-pronto', 'true')
    expect(lejos).toHaveAttribute('data-pronto', 'false')
  })

  it('borra con confirmación y el clip desaparece de la lista', async () => {
    const { handlers, pedidos } = conClips(CLIPS)
    servidor.use(sesionDeJugador, ...handlers)
    const usuario = userEvent.setup()
    renderizar('/videos')

    await usuario.click(await screen.findByRole('button', { name: 'Ver clip de Press banca del 30/11' }))
    await usuario.click(await screen.findByRole('button', { name: 'Borrar clip' }))
    expect(await screen.findByText('¿Borrar este clip?')).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Sí, borrar' }))

    await waitFor(() => expect(pedidos).toEqual(['DELETE 2']))
    await waitFor(() =>
      expect(screen.queryByRole('button', { name: 'Ver clip de Press banca del 30/11' })).not.toBeInTheDocument(),
    )
    expect(screen.getByRole('button', { name: 'Ver clip de Sentadilla del 1/12' })).toBeInTheDocument()
  })

  it('con "Cancelar" no borra', async () => {
    const { handlers, pedidos } = conClips(CLIPS)
    servidor.use(sesionDeJugador, ...handlers)
    const usuario = userEvent.setup()
    renderizar('/videos')

    await usuario.click(await screen.findByRole('button', { name: 'Ver clip de Press banca del 30/11' }))
    await usuario.click(await screen.findByRole('button', { name: 'Borrar clip' }))
    await usuario.click(screen.getByRole('button', { name: 'Cancelar' }))

    expect(screen.getByRole('button', { name: 'Borrar clip' })).toBeInTheDocument()
    expect(pedidos).toEqual([])
  })

  it('sin clips muestra el texto vacío', async () => {
    servidor.use(sesionDeJugador, ...conClips([]).handlers)
    renderizar('/videos')

    expect(await screen.findByText('Todavía no subiste ningún video')).toBeInTheDocument()
  })
})

describe('Menú "Mis videos"', () => {
  it('sin la función y sin clips no aparece', async () => {
    servidor.use(sesionDeJugador, ...conClips([], { clips: false }).handlers)
    renderizar('/videos')

    await screen.findByText('Todavía no subiste ningún video')
    expect(screen.queryByRole('link', { name: 'Mis videos' })).not.toBeInTheDocument()
  })

  it('sin la función pero con un clip aparece', async () => {
    servidor.use(sesionDeJugador, ...conClips(CLIPS, { clips: false }).handlers)
    renderizar('/videos')

    expect(await screen.findByRole('link', { name: 'Mis videos' })).toBeInTheDocument()
  })

  it('con la función aparece aunque no haya clips', async () => {
    servidor.use(sesionDeJugador, ...conClips([], { clips: true }).handlers)
    renderizar('/videos')

    expect(await screen.findByRole('link', { name: 'Mis videos' })).toBeInTheDocument()
  })
})

describe('Videos vistos por el entrenador', () => {
  it('los ve sin poder borrar y comenta desde el modal', async () => {
    const { handlers, pedidos } = conClips(CLIPS)
    servidor.use(sesionDeEntrenador, ...handlers)
    const usuario = userEvent.setup()
    renderizar('/jugadores/10/videos')

    expect(await screen.findByRole('tab', { name: 'Videos', selected: true })).toBeInTheDocument()
    await usuario.click(await screen.findByRole('button', { name: 'Ver clip de Press banca del 30/11' }))
    expect(screen.queryByRole('button', { name: 'Borrar clip' })).not.toBeInTheDocument()

    await usuario.type(await screen.findByRole('textbox', { name: 'Comentario del entrenador' }), 'Bajá más')
    await usuario.click(screen.getByRole('button', { name: 'Guardar comentario' }))

    await waitFor(() => expect(pedidos).toEqual(['PUT 2 Bajá más']))
    await waitFor(() =>
      expect(screen.getByRole('textbox', { name: 'Comentario del entrenador' })).toHaveValue('Bajá más'),
    )
    expect(await screen.findByRole('button', { name: 'Quitar comentario' })).toBeInTheDocument()
  })
})
