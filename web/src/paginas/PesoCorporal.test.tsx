import { MantineProvider } from '@mantine/core'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { createMemoryRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'

import { borrarToken } from '../api/sesion'
import { rutas } from '../rutas'
import { servidor } from '../test/setup'

function token(payload: Record<string, unknown>): string {
  const base64Url = (texto: string) =>
    btoa(texto).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
  return `${base64Url('{"alg":"HS256"}')}.${base64Url(JSON.stringify(payload))}.firma`
}

const sesionDeJugador = http.post('/api/auth/refresh', () =>
  HttpResponse.json({ accessToken: token({ sub: '7', rol: 'JUGADOR' }), tipo: 'Bearer', expiraEn: 900 }),
)

function renderizar(ruta = '/progreso') {
  const router = createMemoryRouter(rutas, { initialEntries: [ruta] })
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  render(
    <MantineProvider>
      <QueryClientProvider client={queryClient}>
        <RouterProvider router={router} />
      </QueryClientProvider>
    </MantineProvider>,
  )
  return router
}

beforeAll(() => import('./Progreso'))

beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2026-11-30T15:00:00Z'))
})

afterEach(() => {
  vi.useRealTimers()
  borrarToken()
})

const JUGADOR_BASE = {
  id: 7,
  nombre: 'Ana',
  apellido: 'Pérez',
  email: 'ana@ejemplo.com',
  rol: 'JUGADOR',
  activo: true,
}

const PLANES = [{ id: 2, nombre: 'Fuerza 2', fechaInicio: '2026-11-30', activo: true, semanas: 1 }]

const PLAN_2 = {
  id: 2,
  semanas: [
    {
      dias: [
        {
          ejercicios: [{ id: 21, ejercicioId: 1, ejercicioNombre: 'Sentadilla', series: [] }],
        },
      ],
    },
  ],
}

const PROGRESO_2 = {
  planId: 2,
  seriesPlanificadas: 10,
  seriesHechas: 5,
  porcentaje: 50,
  semanas: [{ inicio: '2026-11-30', fin: '2026-12-06', seriesPlanificadas: 10, seriesHechas: 5, porcentaje: 50, volumen: 1000 }],
}

describe('peso corporal y fuerza relativa en /progreso', () => {
  it('con la función apagada y sin historial, no muestra la sección', async () => {
    servidor.use(
      sesionDeJugador,
      http.get('/api/jugadores/7/planes', () => HttpResponse.json([])),
      http.get('/api/jugadores/7', () =>
        HttpResponse.json({ ...JUGADOR_BASE, funciones: { pesoCorporal: false, rpe: false, clips: false } }),
      ),
      http.get('/api/jugadores/7/peso-corporal', () => HttpResponse.json([])),
    )
    renderizar()

    expect(await screen.findByText('Todavía no tenés planes; tu progreso va a aparecer acá')).toBeInTheDocument()
    await waitFor(() => expect(screen.queryByRole('heading', { name: 'Peso corporal' })).not.toBeInTheDocument())
  })

  it('con la función apagada pero con historial previo, muestra peso, historial y fuerza relativa en solo lectura', async () => {
    servidor.use(
      sesionDeJugador,
      http.get('/api/jugadores/7/planes', () => HttpResponse.json([])),
      http.get('/api/jugadores/7', () =>
        HttpResponse.json({ ...JUGADOR_BASE, funciones: { pesoCorporal: false, rpe: false, clips: false } }),
      ),
      http.get('/api/jugadores/7/peso-corporal', () =>
        HttpResponse.json([{ id: 1, peso: 80, fecha: '2026-11-25', creadoEn: '2026-11-25T14:00:00Z' }]),
      ),
      http.get('/api/jugadores/7/rm', () =>
        HttpResponse.json([
          {
            ejercicioId: 1,
            ejercicioNombre: 'Sentadilla',
            vigente: { id: 10, peso: 120, fecha: '2026-11-20' },
            historial: [{ id: 10, peso: 120, fecha: '2026-11-20' }],
          },
        ]),
      ),
    )
    renderizar()

    expect(await screen.findByRole('heading', { name: 'Peso corporal' })).toBeInTheDocument()
    expect(screen.getByText('Función desactivada · solo lectura')).toBeInTheDocument()
    expect(screen.getByText('Peso actual: 80 kg')).toBeInTheDocument()
    expect(await screen.findByText('120 kg · 1,50 × PC')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Cargar peso' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Borrar' })).not.toBeInTheDocument()
  })

  it('con la función activa y sin planes, permite cargar, editar, borrar y valida peso y fecha', async () => {
    let registros = [{ id: 1, peso: 81, fecha: '2026-11-20', creadoEn: '2026-11-20T14:00:00Z' }]
    let postBody: unknown
    let putBody: unknown
    let borradoId: string | undefined

    servidor.use(
      sesionDeJugador,
      http.get('/api/jugadores/7/planes', () => HttpResponse.json([])),
      http.get('/api/jugadores/7', () =>
        HttpResponse.json({ ...JUGADOR_BASE, funciones: { pesoCorporal: true, rpe: false, clips: false } }),
      ),
      http.get('/api/jugadores/7/peso-corporal', () => HttpResponse.json(registros)),
      http.get('/api/jugadores/7/rm', () => HttpResponse.json([])),
      http.post('/api/jugadores/7/peso-corporal', async ({ request }) => {
        postBody = await request.json()
        const nuevo = { id: 2, peso: 79.5, fecha: '2026-11-30', creadoEn: '2026-11-30T15:00:00Z' }
        registros = [nuevo, ...registros]
        return HttpResponse.json(nuevo, { status: 201 })
      }),
      http.put('/api/jugadores/7/peso-corporal/2', async ({ request }) => {
        putBody = await request.json()
        registros = registros.map((r) => (r.id === 2 ? { ...r, peso: 79, fecha: '2026-11-29' } : r))
        return HttpResponse.json(registros[0])
      }),
      http.delete('/api/jugadores/7/peso-corporal/:pesoId', ({ params }) => {
        borradoId = String(params.pesoId)
        registros = registros.filter((r) => r.id !== Number(params.pesoId))
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderizar()

    // Cargar peso + validación en cliente.
    await userEvent.click(await screen.findByRole('button', { name: 'Cargar peso' }))
    const cajon = await screen.findByRole('dialog', { name: 'Cargar peso corporal' })
    await userEvent.type(within(cajon).getByLabelText(/Peso/), '0')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
    expect(within(cajon).getByText('Ingresá un peso mayor que 0 (con coma decimal)')).toBeInTheDocument()
    expect(postBody).toBeUndefined()

    const campoFecha = within(cajon).getByLabelText(/Fecha/)
    await userEvent.clear(within(cajon).getByLabelText(/Peso/))
    await userEvent.type(within(cajon).getByLabelText(/Peso/), '79,5')
    await userEvent.clear(campoFecha)
    await userEvent.type(campoFecha, '2026-12-01')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
    expect(within(cajon).getByText('La fecha no puede ser futura')).toBeInTheDocument()
    expect(postBody).toBeUndefined()

    await userEvent.clear(campoFecha)
    await userEvent.type(campoFecha, '2026-11-30')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
    expect(postBody).toEqual({ peso: 79.5, fecha: '2026-11-30' })
    expect(await screen.findByText('Peso actual: 79,5 kg')).toBeInTheDocument()

    // Editar el registro nuevo (el primero de la lista).
    const historial = screen.getByRole('list', { name: 'Historial de peso corporal' })
    const primeraFila = within(historial).getAllByRole('listitem')[0]
    await userEvent.click(within(primeraFila).getByRole('button', { name: 'Editar' }))
    const cajonEditar = await screen.findByRole('dialog', { name: 'Editar peso corporal' })
    await userEvent.clear(within(cajonEditar).getByLabelText(/Peso/))
    await userEvent.type(within(cajonEditar).getByLabelText(/Peso/), '79')
    await userEvent.clear(within(cajonEditar).getByLabelText(/Fecha/))
    await userEvent.type(within(cajonEditar).getByLabelText(/Fecha/), '2026-11-29')
    await userEvent.click(within(cajonEditar).getByRole('button', { name: 'Guardar cambios' }))
    expect(putBody).toEqual({ peso: 79, fecha: '2026-11-29' })
    expect(await screen.findByText('Peso actual: 79 kg')).toBeInTheDocument()

    // Borrar con confirmación.
    const filaEditada = within(screen.getByRole('list', { name: 'Historial de peso corporal' })).getAllByRole('listitem')[0]
    await userEvent.click(within(filaEditada).getByRole('button', { name: 'Borrar' }))
    const cajonBorrar = await screen.findByRole('dialog', { name: 'Borrar peso corporal' })
    expect(within(cajonBorrar).getByText('¿Borrar el registro de 79 kg del 29/11?')).toBeInTheDocument()
    await userEvent.click(within(cajonBorrar).getByRole('button', { name: 'Sí, borrar' }))
    expect(borradoId).toBe('2')
    expect(await screen.findByText('Peso actual: 81 kg')).toBeInTheDocument()
  })

  it('muestra un 409 del servidor en el cajón y la fuerza relativa junto al peso máximo del historial', async () => {
    servidor.use(
      sesionDeJugador,
      http.get('/api/jugadores/7/planes', () => HttpResponse.json(PLANES)),
      http.get('/api/jugadores/7/planes/2/progreso', () => HttpResponse.json(PROGRESO_2)),
      http.get('/api/jugadores/7/planes/2', () => HttpResponse.json(PLAN_2)),
      http.get('/api/ejercicios', () => HttpResponse.json([{ id: 1, nombre: 'Sentadilla', tipo: 'FUERZA' }])),
      http.get('/api/jugadores/7/progreso/ejercicios/1', () =>
        HttpResponse.json({
          ejercicioId: 1,
          ejercicioNombre: 'Sentadilla',
          cantidadSeries: 1,
          pesoMaximo: 105,
          resultados: [{ id: 1, serieId: 10, planId: 2, fecha: '2026-11-30', peso: 105, repeticiones: 3 }],
        }),
      ),
      http.get('/api/jugadores/7', () =>
        HttpResponse.json({ ...JUGADOR_BASE, funciones: { pesoCorporal: true, rpe: false, clips: false } }),
      ),
      http.get('/api/jugadores/7/peso-corporal', () =>
        HttpResponse.json([{ id: 1, peso: 80, fecha: '2026-11-30', creadoEn: '2026-11-30T14:00:00Z' }]),
      ),
      http.get('/api/jugadores/7/rm', () => HttpResponse.json([])),
      http.post('/api/jugadores/7/peso-corporal', () =>
        HttpResponse.json(
          { title: 'Conflict', status: 409, detail: 'El registro de peso corporal no está activado para este jugador.' },
          { status: 409 },
        ),
      ),
    )
    renderizar()

    await userEvent.click(await screen.findByRole('combobox', { name: 'Ejercicio' }))
    await userEvent.click(await screen.findByRole('option', { name: 'Sentadilla FUERZA', hidden: true }))
    expect(await screen.findByText('Peso máximo: 105 kg (1,31 × PC)')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Cargar peso' }))
    const cajon = await screen.findByRole('dialog', { name: 'Cargar peso corporal' })
    await userEvent.type(within(cajon).getByLabelText(/Peso/), '80')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    expect(await within(cajon).findByRole('alert')).toHaveTextContent(
      'El registro de peso corporal no está activado para este jugador.',
    )
  })
})
