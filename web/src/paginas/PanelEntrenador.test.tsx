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

function token(payload: Record<string, unknown>): string {
  const base64Url = (texto: string) =>
    btoa(texto).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
  return `${base64Url('{"alg":"HS256"}')}.${base64Url(JSON.stringify(payload))}.firma`
}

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

afterEach(() => {
  borrarToken()
  notifications.clean()
})

const PANEL = {
  hoy: '2026-12-02',
  inicioSemana: '2026-11-30',
  finSemana: '2026-12-06',
  jugadores: [
    {
      id: 10,
      nombre: 'Ana',
      apellido: 'Pérez',
      planActivoId: 100,
      planActivoNombre: 'Fuerza',
      tieneDiaHoy: true,
      entrenoHoy: true,
      diasPlanificadosSemana: 2,
      diasEntrenadosSemana: 2,
      seriesPlanificadasSemana: 10,
      seriesHechasSemana: 8,
      cumplimientoSemana: 80,
      cumplimientoBajo: false,
      dolorAlto: [
        { id: 700, planId: 100, diaId: 1001, fechaDia: '2026-12-01', nombreDia: 'Torso', dolor: 4, zonas: ['ESPALDA_ALTA', 'RODILLA'] },
      ],
      rmNuevos: [
        { id: 300, ejercicioId: 50, ejercicioNombre: 'Sentadilla', peso: 120.5, fecha: '2026-12-02' },
      ],
      comentariosSinLeer: [
        {
          id: 500,
          planId: 100,
          diaId: 1002,
          fechaDia: '2026-12-02',
          nombreDia: 'Pierna',
          texto: 'Me sentí muy bien',
          creadoEn: '2026-12-02T11:00:00Z',
          editadoEn: '2026-12-02T11:30:00Z',
        },
      ],
    },
    {
      id: 11,
      nombre: 'Bruno',
      apellido: null,
      planActivoId: 101,
      planActivoNombre: 'Hipertrofia',
      tieneDiaHoy: true,
      entrenoHoy: false,
      diasPlanificadosSemana: 2,
      diasEntrenadosSemana: 1,
      seriesPlanificadasSemana: 6,
      seriesHechasSemana: 2,
      cumplimientoSemana: 33.333,
      cumplimientoBajo: true,
      rmNuevos: [],
      comentariosSinLeer: [],
    },
    {
      id: 12,
      nombre: 'Carla',
      apellido: 'López',
      planActivoId: 102,
      planActivoNombre: 'Base',
      tieneDiaHoy: false,
      entrenoHoy: false,
      diasPlanificadosSemana: 0,
      diasEntrenadosSemana: 0,
      seriesPlanificadasSemana: 0,
      seriesHechasSemana: 0,
      cumplimientoSemana: null,
      cumplimientoBajo: false,
      rmNuevos: [],
      comentariosSinLeer: [],
    },
    {
      id: 13,
      nombre: 'Diego',
      apellido: 'Suárez',
      planActivoId: null,
      planActivoNombre: null,
      tieneDiaHoy: false,
      entrenoHoy: false,
      diasPlanificadosSemana: 0,
      diasEntrenadosSemana: 0,
      seriesPlanificadasSemana: 0,
      seriesHechasSemana: 0,
      cumplimientoSemana: null,
      cumplimientoBajo: false,
      rmNuevos: [],
      comentariosSinLeer: [],
    },
  ],
}

const AVISOS = [
  { id: 1, tipo: 'DIA_TERMINADO', jugadorId: 10, jugadorNombre: 'Ana Pérez', planId: 100, diaId: 1002, creadoEn: '2026-12-02T12:00:00Z' },
  { id: 2, tipo: 'RM_NUEVO', jugadorId: 10, jugadorNombre: 'Ana Pérez', ejercicioNombre: 'Sentadilla', creadoEn: '2026-12-02T13:00:00Z' },
  { id: 3, tipo: 'CLIP_SUBIDO', jugadorId: 10, jugadorNombre: 'Ana Pérez', creadoEn: '2026-12-02T14:00:00Z' },
  { id: 4, tipo: 'COMENTARIO', jugadorId: 10, jugadorNombre: 'Ana Pérez', creadoEn: '2026-12-01T14:00:00Z', leidoEn: '2026-12-01T15:00:00Z' },
]

describe('panel del entrenador', () => {
  beforeEach(() => {
    servidor.use(http.get('/api/yo/avisos', () => HttpResponse.json([])))
  })

  it('muestra los jugadores activos, hoy, cumplimiento, RM nuevos y comentarios sin leer en un pedido', async () => {
    let pedidos = 0
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/entrenador/panel', () => {
        pedidos++
        return HttpResponse.json(PANEL)
      }),
    )

    renderizar('/hoy')

    expect(await screen.findByText('Hoy 2/12 · Semana del 30/11 al 6/12')).toBeInTheDocument()
    expect(pedidos).toBe(1)

    const comentarios = screen.getByRole('list', { name: 'Comentarios sin leer' })
    expect(within(comentarios).getByText('Me sentí muy bien')).toBeInTheDocument()
    expect(within(comentarios).getByText('2/12 · Pierna')).toBeInTheDocument()
    expect(within(comentarios).getByText('Editado')).toBeInTheDocument()
    expect(within(comentarios).getByRole('link', { name: 'Ana Pérez' })).toHaveAttribute(
      'href',
      '/jugadores/10/plan?plan=100&dia=1002',
    )

    const rms = screen.getByRole('list', { name: 'RM nuevos esta semana' })
    expect(within(rms).getByText('Sentadilla')).toBeInTheDocument()
    expect(within(rms).getByText('120,5 kg')).toBeInTheDocument()
    expect(within(rms).getByRole('link', { name: 'Ana Pérez' })).toHaveAttribute('href', '/jugadores/10/rm')

    const jugadores = screen.getByRole('list', { name: 'Jugadores' })
    const ana = within(jugadores).getByRole('listitem', { name: 'Ana Pérez' })
    expect(within(ana).getByRole('link', { name: 'Ana Pérez' })).toHaveAttribute('href', '/jugadores/10/plan')
    expect(within(ana).getByText('Entrenó hoy')).toBeInTheDocument()
    expect(within(ana).getByText('Semana: 2/2 días · Cumplimiento: 80 %')).toBeInTheDocument()
    expect(within(ana).getByText('1 RM nuevo')).toBeInTheDocument()
    expect(within(ana).getByText('1 comentario sin leer')).toBeInTheDocument()
    expect(within(ana).getByText('1 día con dolor alto')).toBeInTheDocument()
    expect(within(ana).queryByText('Cumplimiento bajo')).not.toBeInTheDocument()

    const bruno = within(jugadores).getByRole('listitem', { name: 'Bruno' })
    expect(within(bruno).getByText('Pendiente hoy')).toBeInTheDocument()
    expect(within(bruno).queryByText(/con dolor alto/)).not.toBeInTheDocument()
    expect(within(bruno).getByText('Cumplimiento bajo')).toBeInTheDocument()
    expect(within(bruno).getByText('Semana: 1/2 días · Cumplimiento: 33 %')).toBeInTheDocument()

    const carla = within(jugadores).getByRole('listitem', { name: 'Carla López' })
    expect(within(carla).getByText('Descanso hoy')).toBeInTheDocument()
    expect(within(carla).getByText('Semana: 0/0 días · Cumplimiento: —')).toBeInTheDocument()
    expect(within(carla).queryByText('Cumplimiento bajo')).not.toBeInTheDocument()

    const diego = within(jugadores).getByRole('listitem', { name: 'Diego Suárez' })
    expect(within(diego).getByText('Sin plan')).toBeInTheDocument()
    expect(within(diego).getByText('Sin plan activo')).toBeInTheDocument()
  })

  it('al tocar "Leído" marca el comentario y lo saca de los sin leer', async () => {
    const usuario = userEvent.setup()
    let leido = false
    let rutaPost = ''
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/entrenador/panel', () =>
        HttpResponse.json({
          ...PANEL,
          jugadores: [
            {
              ...PANEL.jugadores[0],
              comentariosSinLeer: leido ? [] : PANEL.jugadores[0].comentariosSinLeer,
            },
          ],
        }),
      ),
      http.post('/api/jugadores/:jugadorId/planes/:planId/dias/:diaId/comentario/leido', ({ request }) => {
        leido = true
        rutaPost = new URL(request.url).pathname
        return HttpResponse.json({
          id: 500,
          diaId: 1002,
          texto: 'Me sentí muy bien',
          creadoEn: '2026-12-02T11:00:00Z',
          editadoEn: '2026-12-02T11:30:00Z',
          leidoEn: '2026-12-02T12:00:00Z',
        })
      }),
    )

    renderizar('/hoy')

    await usuario.click(
      within(await screen.findByRole('list', { name: 'Comentarios sin leer' })).getByRole('button', { name: 'Leído' }),
    )

    await waitFor(() => expect(screen.queryByText('Me sentí muy bien')).not.toBeInTheDocument())
    expect(rutaPost).toBe('/api/jugadores/10/planes/100/dias/1002/comentario/leido')
    expect(screen.queryByRole('heading', { name: 'Comentarios sin leer' })).not.toBeInTheDocument()
  })

  it('muestra la lista "Dolor alto" con el día, el dolor y las zonas', async () => {
    servidor.use(sesionDeEntrenador, http.get('/api/entrenador/panel', () => HttpResponse.json(PANEL)))

    renderizar('/hoy')

    const lista = await screen.findByRole('list', { name: 'Dolor alto' })
    expect(within(lista).getByText('Mar 1/12 · dolor 4 · espalda alta, rodilla')).toBeInTheDocument()
    expect(within(lista).getByRole('link', { name: 'Ana Pérez' })).toHaveAttribute(
      'href',
      '/jugadores/10/plan?plan=100&dia=1001',
    )
  })

  it('al tocar "Leído" en Dolor alto marca la sensación y la saca de la lista', async () => {
    const usuario = userEvent.setup()
    let leido = false
    let rutaPost = ''
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/entrenador/panel', () =>
        HttpResponse.json({
          ...PANEL,
          jugadores: [{ ...PANEL.jugadores[0], dolorAlto: leido ? [] : PANEL.jugadores[0].dolorAlto }],
        }),
      ),
      http.post('/api/jugadores/:jugadorId/planes/:planId/dias/:diaId/sensacion/leido', ({ request }) => {
        leido = true
        rutaPost = new URL(request.url).pathname
        return HttpResponse.json({ id: 700, diaId: 1001, dolor: 4 })
      }),
    )

    renderizar('/hoy')

    await usuario.click(
      within(await screen.findByRole('list', { name: 'Dolor alto' })).getByRole('button', { name: 'Leído' }),
    )

    await waitFor(() => expect(screen.queryByRole('list', { name: 'Dolor alto' })).not.toBeInTheDocument())
    expect(rutaPost).toBe('/api/jugadores/10/planes/100/dias/1001/sensacion/leido')
  })

  it('si falla marcar leído muestra el error y conserva el comentario', async () => {
    const usuario = userEvent.setup()
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/entrenador/panel', () => HttpResponse.json(PANEL)),
      http.post('/api/jugadores/:jugadorId/planes/:planId/dias/:diaId/comentario/leido', () =>
        HttpResponse.json(
          { title: 'Conflict', status: 409, detail: 'El jugador está desactivado' },
          { status: 409 },
        ),
      ),
    )

    renderizar('/hoy')

    await usuario.click(
      within(await screen.findByRole('list', { name: 'Comentarios sin leer' })).getByRole('button', { name: 'Leído' }),
    )

    expect(await screen.findByText('El jugador está desactivado')).toBeInTheDocument()
    expect(screen.getByText('Me sentí muy bien')).toBeInTheDocument()
  })

  it('sin jugadores activos muestra el mensaje vacío y los enlaces', async () => {
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/entrenador/panel', () =>
        HttpResponse.json({ hoy: '2026-12-02', inicioSemana: '2026-11-30', finSemana: '2026-12-06', jugadores: [] }),
      ),
    )

    renderizar('/hoy')

    expect(await screen.findByText('Todavía no tenés jugadores activos')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Ir a jugadores' })).toHaveAttribute('href', '/jugadores')
    expect(screen.getByRole('link', { name: 'Invitar' })).toHaveAttribute('href', '/codigos')
  })

  it('si falla la carga del panel muestra la alerta', async () => {
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/entrenador/panel', () =>
        HttpResponse.json({ title: 'Error', status: 500, detail: 'Error interno' }, { status: 500 }),
      ),
    )

    renderizar('/hoy')

    expect(await screen.findByRole('alert')).toHaveTextContent('Error interno')
  })

  it('Novedades lista solo los avisos sin leer', async () => {
    servidor.use(sesionDeEntrenador, http.get('/api/entrenador/panel', () => HttpResponse.json(PANEL)), http.get('/api/yo/avisos', () => HttpResponse.json(AVISOS)))

    renderizar('/hoy')

    const lista = await screen.findByRole('list', { name: 'Novedades' })
    expect(within(lista).getAllByRole('listitem')).toHaveLength(3)
    expect(within(lista).getByText('Ana Pérez terminó el día')).toBeInTheDocument()
    expect(within(lista).queryByText('Ana Pérez dejó un comentario')).not.toBeInTheDocument()
  })

  it('cada aviso lleva al caso según su tipo', async () => {
    servidor.use(sesionDeEntrenador, http.get('/api/entrenador/panel', () => HttpResponse.json(PANEL)), http.get('/api/yo/avisos', () => HttpResponse.json(AVISOS)))

    renderizar('/hoy')

    const lista = await screen.findByRole('list', { name: 'Novedades' })
    expect(within(lista).getByRole('link', { name: 'Ana Pérez terminó el día' })).toHaveAttribute(
      'href',
      '/jugadores/10/plan?plan=100&dia=1002',
    )
    expect(within(lista).getByRole('link', { name: 'Ana Pérez tiene un RM nuevo en Sentadilla' })).toHaveAttribute(
      'href',
      '/jugadores/10/rm',
    )
    expect(within(lista).getByRole('link', { name: 'Ana Pérez subió un video' })).toHaveAttribute(
      'href',
      '/jugadores/10/videos',
    )
  })

  it('"Leído" en Novedades marca el aviso y lo saca', async () => {
    const usuario = userEvent.setup()
    let leido = false
    let rutaPost = ''
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/entrenador/panel', () => HttpResponse.json(PANEL)),
      http.get('/api/yo/avisos', () =>
        HttpResponse.json(AVISOS.map((a) => (a.id === 3 && leido ? { ...a, leidoEn: '2026-12-02T15:00:00Z' } : a))),
      ),
      http.post('/api/yo/avisos/:id/leido', ({ request }) => {
        leido = true
        rutaPost = new URL(request.url).pathname
        return HttpResponse.json({ ...AVISOS[2], leidoEn: '2026-12-02T15:00:00Z' })
      }),
    )

    renderizar('/hoy')

    const lista = await screen.findByRole('list', { name: 'Novedades' })
    const aviso = within(lista).getByText('Ana Pérez subió un video').closest('[role="listitem"]') as HTMLElement
    await usuario.click(within(aviso).getByRole('button', { name: 'Leído' }))

    await waitFor(() => expect(screen.queryByText('Ana Pérez subió un video')).not.toBeInTheDocument())
    expect(rutaPost).toBe('/api/yo/avisos/3/leido')
    expect(within(screen.getByRole('list', { name: 'Novedades' })).getAllByRole('listitem')).toHaveLength(2)
  })

  it('sin avisos sin leer no muestra Novedades', async () => {
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/entrenador/panel', () => HttpResponse.json(PANEL)),
      http.get('/api/yo/avisos', () => HttpResponse.json([AVISOS[3]])),
    )

    renderizar('/hoy')

    expect(await screen.findByText('Hoy 2/12 · Semana del 30/11 al 6/12')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Novedades' })).not.toBeInTheDocument()
  })
})
