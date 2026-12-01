import { MantineProvider } from '@mantine/core'
import { Notifications, notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { createMemoryRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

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

const RESUMENES = [{ id: 10, nombre: 'Fuerza A', entrenadorId: 3, creadaEn: '2026-11-20T12:00:00Z', cantidadSemanas: 4 }]

const DIA = { id: 300, numero: 1, ejercicios: [] }

/** Fuerza A: 4 semanas, con un día en la primera. */
const FUERZA_A = {
  id: 10,
  nombre: 'Fuerza A',
  entrenadorId: 3,
  semanas: [
    { id: 100, numero: 1, dias: [DIA] },
    { id: 101, numero: 2, dias: [] },
    { id: 102, numero: 3, dias: [] },
    { id: 103, numero: 4, dias: [] },
  ],
}

const JUGADORES = [
  { id: 7, nombre: 'Ana', apellido: 'Pérez', rol: 'JUGADOR', activo: true, entrenadorId: 3 },
  { id: 8, nombre: 'Beto', apellido: 'Gómez', rol: 'JUGADOR', activo: false, entrenadorId: 3 },
  { id: 9, nombre: 'Caro', rol: 'JUGADOR', activo: true, entrenadorId: 3 },
]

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
  return { router, queryClient }
}

/** Fija "ahora" sin tocar los timers (MSW y Testing Library los usan). */
function ahora(instante: string) {
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date(instante))
}

beforeEach(() => {
  servidor.use(http.get('/api/entrenador/vocabulario', () => HttpResponse.json([])))
})

afterEach(() => {
  vi.useRealTimers()
  borrarToken()
  notifications.clean()
})

/** Abre el cajón desde el menú "⋯" de la tarjeta de Fuerza A en /plantillas. */
async function abrirDesdeLaLista(): Promise<HTMLElement> {
  renderizar('/plantillas')
  await userEvent.click(await screen.findByRole('button', { name: 'Acciones de Fuerza A' }))
  await userEvent.click(await screen.findByRole('menuitem', { name: 'Asignar', hidden: true }))
  const cajon = await screen.findByRole('dialog', { name: 'Asignar plantilla' })
  await within(cajon).findByLabelText('Fecha de inicio')
  return cajon
}

function conPlantilla(plantilla: object = FUERZA_A) {
  return [
    sesionDeEntrenador,
    http.get('/api/plantillas', () => HttpResponse.json(RESUMENES)),
    http.get('/api/plantillas/10', () => HttpResponse.json(plantilla)),
    http.get('/api/jugadores', () => HttpResponse.json(JUGADORES)),
  ]
}

describe('asignar una plantilla', () => {
  it('lista solo los activos, con "Todos", y manda el próximo lunes por defecto', async () => {
    // Miércoles 2/12 a las 01:00 UTC: en Buenos Aires todavía es el martes 1/12.
    ahora('2026-12-02T01:00:00Z')
    let cuerpo: unknown
    servidor.use(
      ...conPlantilla(),
      http.post('/api/plantillas/10/asignaciones', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json(
          [7, 9].map((jugadorId, i) => ({
            id: 50 + i,
            jugadorId,
            plantillaId: 10,
            nombre: 'Fuerza A',
            fechaInicio: '2026-12-07',
            semanas: 4,
          })),
          { status: 201 },
        )
      }),
    )
    const cajon = await abrirDesdeLaLista()

    const lista = within(cajon).getByRole('group', { name: 'Jugadores' })
    expect(within(lista).getAllByRole('checkbox').map((casilla) => casilla.closest('.mantine-Checkbox-root')?.textContent)).toEqual([
      'Ana Pérez',
      'Caro',
    ])
    expect(within(cajon).queryByText(/Beto/)).not.toBeInTheDocument()
    expect(within(cajon).queryByLabelText('Buscar jugador')).not.toBeInTheDocument()

    expect(within(cajon).getByLabelText('Fecha de inicio')).toHaveValue('2026-12-07')
    expect(within(cajon).getByText('Del lunes 7/12 al domingo 3/1 (4 semanas)')).toBeInTheDocument()
    expect(
      within(cajon).getByText(
        'Si alguno ya tiene un plan activo, se reemplaza por este; el anterior se conserva en su historial',
      ),
    ).toBeInTheDocument()
    expect(within(cajon).getByRole('button', { name: 'Asignar a 0 jugadores' })).toBeDisabled()

    await userEvent.click(within(cajon).getByRole('checkbox', { name: 'Todos' }))
    expect(within(cajon).getByRole('checkbox', { name: 'Ana Pérez' })).toBeChecked()
    expect(within(cajon).getByRole('checkbox', { name: 'Caro' })).toBeChecked()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Asignar a 2 jugadores' }))

    expect(await screen.findByText('Asignaste Fuerza A a 2 jugadores')).toBeInTheDocument()
    expect(cuerpo).toEqual({ jugadorIds: [7, 9], fechaInicio: '2026-12-07' })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Asignar plantilla' })).not.toBeInTheDocument())
  })

  it('si hoy es lunes propone hoy, y "Todos" se destilda', async () => {
    // Lunes 7/12 a las 12:00 en Buenos Aires.
    ahora('2026-12-07T15:00:00Z')
    servidor.use(...conPlantilla())
    const cajon = await abrirDesdeLaLista()

    expect(within(cajon).getByLabelText('Fecha de inicio')).toHaveValue('2026-12-07')
    const todos = within(cajon).getByRole('checkbox', { name: 'Todos' })
    await userEvent.click(within(cajon).getByRole('checkbox', { name: 'Caro' }))
    expect(todos).not.toBeChecked()
    expect(within(cajon).getByRole('button', { name: 'Asignar a 1 jugador' })).toBeEnabled()
    await userEvent.click(todos)
    expect(within(cajon).getByRole('button', { name: 'Asignar a 2 jugadores' })).toBeEnabled()
    await userEvent.click(todos)
    expect(within(cajon).getByRole('button', { name: 'Asignar a 0 jugadores' })).toBeDisabled()
  })

  it('recalcula el rango y avisa si la fecha es pasada', async () => {
    ahora('2026-12-02T15:00:00Z')
    servidor.use(...conPlantilla({ ...FUERZA_A, semanas: FUERZA_A.semanas.slice(0, 1) }))
    const cajon = await abrirDesdeLaLista()
    const aviso = 'La fecha es pasada: los días anteriores a hoy van a quedar como vencidos'

    expect(within(cajon).getByText('Del lunes 7/12 al domingo 13/12 (1 semana)')).toBeInTheDocument()
    expect(within(cajon).queryByText(aviso)).not.toBeInTheDocument()

    // Hoy no es pasada.
    fireEvent.change(within(cajon).getByLabelText('Fecha de inicio'), { target: { value: '2026-12-02' } })
    expect(within(cajon).queryByText(aviso)).not.toBeInTheDocument()
    expect(within(cajon).getByText('Del miércoles 2/12 al martes 8/12 (1 semana)')).toBeInTheDocument()

    fireEvent.change(within(cajon).getByLabelText('Fecha de inicio'), { target: { value: '2026-11-30' } })
    expect(within(cajon).getByText(aviso)).toBeInTheDocument()
    expect(within(cajon).getByText('Del lunes 30/11 al domingo 6/12 (1 semana)')).toBeInTheDocument()
  })

  it.each([
    [400, 'Faltan los jugadores'],
    [409, 'Otro pedido cambió los planes al mismo tiempo'],
  ])('muestra el %i en el cajón y no lo cierra', async (status, detalle) => {
    ahora('2026-12-02T15:00:00Z')
    servidor.use(
      ...conPlantilla(),
      http.post('/api/plantillas/10/asignaciones', () =>
        HttpResponse.json({ title: 'Error', status, detail: detalle }, { status }),
      ),
    )
    const cajon = await abrirDesdeLaLista()

    await userEvent.click(within(cajon).getByRole('checkbox', { name: 'Ana Pérez' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Asignar a 1 jugador' }))

    expect(await within(cajon).findByRole('alert')).toHaveTextContent(detalle)
    expect(screen.getByRole('dialog', { name: 'Asignar plantilla' })).toBeInTheDocument()
    expect(screen.queryByText(/Asignaste/)).not.toBeInTheDocument()
  })

  it('con la plantilla vacía el botón queda deshabilitado', async () => {
    ahora('2026-12-02T15:00:00Z')
    servidor.use(...conPlantilla({ ...FUERZA_A, semanas: [{ id: 100, numero: 1, dias: [] }] }))
    const cajon = await abrirDesdeLaLista()

    await userEvent.click(within(cajon).getByRole('checkbox', { name: 'Todos' }))
    expect(within(cajon).getByText('La plantilla está vacía')).toBeInTheDocument()
    expect(within(cajon).getByRole('button', { name: 'Asignar a 2 jugadores' })).toBeDisabled()
  })

  it('sin jugadores activos lo dice y lleva a /jugadores', async () => {
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/plantillas', () => HttpResponse.json(RESUMENES)),
      http.get('/api/plantillas/10', () => HttpResponse.json(FUERZA_A)),
      http.get('/api/jugadores', () => HttpResponse.json([JUGADORES[1]])),
    )
    renderizar('/plantillas')
    await userEvent.click(await screen.findByRole('button', { name: 'Acciones de Fuerza A' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Asignar', hidden: true }))
    const cajon = await screen.findByRole('dialog', { name: 'Asignar plantilla' })

    expect(await within(cajon).findByText('No tenés jugadores activos')).toBeInTheDocument()
    expect(within(cajon).getByRole('link', { name: 'Ir a jugadores' })).toHaveAttribute('href', '/jugadores')
  })

  it('con más de 10 activos hay un buscador sin mayúsculas ni tildes', async () => {
    ahora('2026-12-02T15:00:00Z')
    const muchos = Array.from({ length: 11 }, (_, i) => ({
      id: 100 + i,
      nombre: i === 0 ? 'Martín' : `Jugador ${i}`,
      rol: 'JUGADOR',
      activo: true,
      entrenadorId: 3,
    }))
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/plantillas', () => HttpResponse.json(RESUMENES)),
      http.get('/api/plantillas/10', () => HttpResponse.json(FUERZA_A)),
      http.get('/api/jugadores', () => HttpResponse.json(muchos)),
    )
    const cajon = await abrirDesdeLaLista()

    await userEvent.type(within(cajon).getByLabelText('Buscar jugador'), 'MARTIN')
    const lista = within(cajon).getByRole('group', { name: 'Jugadores' })
    expect(within(lista).getAllByRole('checkbox')).toHaveLength(1)
    expect(within(lista).getByRole('checkbox', { name: 'Martín' })).toBeInTheDocument()
  })

  it('se abre también desde el editor e invalida los planes de los jugadores', async () => {
    ahora('2026-12-02T15:00:00Z')
    servidor.use(
      ...conPlantilla(),
      catalogo,
      http.post('/api/plantillas/10/asignaciones', () =>
        HttpResponse.json(
          [{ id: 50, jugadorId: 9, plantillaId: 10, nombre: 'Fuerza A', fechaInicio: '2026-12-07', semanas: 4 }],
          { status: 201 },
        ),
      ),
    )
    const { queryClient } = renderizar('/plantillas/10')
    const invalidar = vi.spyOn(queryClient, 'invalidateQueries')

    await userEvent.click(await screen.findByRole('button', { name: 'Asignar' }))
    const cajon = await screen.findByRole('dialog', { name: 'Asignar plantilla' })
    await userEvent.click(await within(cajon).findByRole('checkbox', { name: 'Caro' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Asignar a 1 jugador' }))

    expect(await screen.findByText('Asignaste Fuerza A a 1 jugador')).toBeInTheDocument()
    expect(invalidar).toHaveBeenCalledWith({ queryKey: ['plan', 9] })
    expect(invalidar).toHaveBeenCalledWith({ queryKey: ['planes', 9] })
  })
})
