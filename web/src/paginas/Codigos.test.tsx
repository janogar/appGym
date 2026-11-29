import { MantineProvider } from '@mantine/core'
import { Notifications, notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { createMemoryRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { afterEach, describe, expect, it, vi } from 'vitest'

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

/** Simula navigator.share (o lo saca) y el portapapeles. */
function simularNavegador({ share }: { share: boolean }) {
  const compartir = vi.fn().mockResolvedValue(undefined)
  const copiar = vi.fn().mockResolvedValue(undefined)
  Object.defineProperty(navigator, 'share', { value: share ? compartir : undefined, configurable: true })
  Object.defineProperty(navigator, 'clipboard', { value: { writeText: copiar }, configurable: true })
  return { compartir, copiar }
}

afterEach(() => {
  borrarToken()
  notifications.clean()
  Object.defineProperty(navigator, 'share', { value: undefined, configurable: true })
})

function problema(status: number, detail: string) {
  return HttpResponse.json({ title: 'Error', status, detail }, { status })
}

// En el orden de la API: del más nuevo al más viejo. Las fechas, en Buenos Aires.
const PENDIENTE = {
  id: 5,
  codigo: 'PEND234567',
  estado: 'PENDIENTE',
  creadoEn: '2026-11-29T13:00:00Z',
  venceEn: '2026-12-06T13:00:00Z',
}
const USADO_POR_ANA = {
  id: 4,
  codigo: 'USAD234567',
  estado: 'USADO',
  creadoEn: '2026-11-20T13:00:00Z',
  venceEn: '2026-11-27T13:00:00Z',
  usadoEn: '2026-11-21T13:00:00Z',
  usadoPorId: 10,
}
const USADO_POR_OTRO = {
  id: 3,
  codigo: 'OTRO234567',
  estado: 'USADO',
  creadoEn: '2026-11-10T13:00:00Z',
  venceEn: '2026-11-17T13:00:00Z',
  usadoEn: '2026-11-12T13:00:00Z',
  usadoPorId: 99,
}
const VENCIDO = {
  id: 2,
  codigo: 'VENC234567',
  estado: 'VENCIDO',
  creadoEn: '2026-11-01T13:00:00Z',
  venceEn: '2026-11-08T13:00:00Z',
}
const REVOCADO = {
  id: 1,
  codigo: 'REVO234567',
  estado: 'REVOCADO',
  creadoEn: '2026-10-25T13:00:00Z',
  venceEn: '2026-11-01T13:00:00Z',
  revocadoEn: '2026-10-26T13:00:00Z',
}
const CODIGOS = [PENDIENTE, USADO_POR_ANA, USADO_POR_OTRO, VENCIDO, REVOCADO]

const conJugadores = http.get('/api/jugadores', () =>
  HttpResponse.json([{ id: 10, nombre: 'Ana', apellido: 'Pérez', email: 'ana@ejemplo.com', activo: true }]),
)

/** Los códigos, contando cuántas veces se pidieron. */
function codigosContados(respuesta: unknown[] = CODIGOS) {
  const pedidos = { cantidad: 0 }
  const handler = http.get('/api/codigos-invitacion', () => {
    pedidos.cantidad++
    return HttpResponse.json(respuesta)
  })
  return { pedidos, handler }
}

describe('lista de códigos', () => {
  it('muestra cada código en el orden de la API con su estado y su dato', async () => {
    simularNavegador({ share: true })
    servidor.use(sesionDeEntrenador, conJugadores, codigosContados().handler)
    renderizar('/codigos')

    expect(await screen.findByRole('heading', { name: 'Invitaciones' })).toBeInTheDocument()
    const lista = await screen.findByRole('list', { name: 'Códigos' })
    const tarjetas = within(lista).getAllByRole('listitem')
    expect(tarjetas.map((tarjeta) => tarjeta.getAttribute('aria-label'))).toEqual(CODIGOS.map((c) => c.codigo))

    expect(tarjetas[0]).toHaveTextContent('Pendiente')
    expect(tarjetas[0]).toHaveTextContent('Vence el 6/12')
    await waitFor(() => expect(tarjetas[1]).toHaveTextContent('Lo usó Ana Pérez'))
    expect(tarjetas[1]).toHaveTextContent('Usado')
    expect(tarjetas[2]).toHaveTextContent('Usado el 12/11')
    expect(tarjetas[3]).toHaveTextContent('Vencido')
    expect(tarjetas[3]).toHaveTextContent('8/11')
    expect(tarjetas[4]).toHaveTextContent('Revocado')
    expect(tarjetas[4]).toHaveTextContent('26/10')

    // Solo los pendientes se comparten y se revocan.
    expect(within(tarjetas[0]).getByRole('button', { name: 'Compartir' })).toBeInTheDocument()
    expect(within(tarjetas[0]).getByRole('button', { name: 'Revocar' })).toBeInTheDocument()
    for (const tarjeta of tarjetas.slice(1)) {
      expect(within(tarjeta).queryByRole('button')).not.toBeInTheDocument()
    }
  })

  it('sin códigos muestra el mensaje y el botón para generar', async () => {
    servidor.use(sesionDeEntrenador, conJugadores, codigosContados([]).handler)
    renderizar('/codigos')

    expect(await screen.findByText('Todavía no generaste códigos')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Generar código' })).toBeInTheDocument()
  })
})

describe('generar y compartir', () => {
  const NUEVO = { id: 6, codigo: 'NUEV234567', estado: 'PENDIENTE', venceEn: '2026-12-06T15:00:00Z' }

  function conGenerar() {
    let generados = 0
    const handler = http.post('/api/codigos-invitacion', () => {
      generados++
      return HttpResponse.json(NUEVO, { status: 201 })
    })
    return { handler, generados: () => generados }
  }

  it('genera el código, muestra el link y lo comparte con navigator.share', async () => {
    const { compartir, copiar } = simularNavegador({ share: true })
    const { pedidos, handler } = codigosContados([])
    const generar = conGenerar()
    servidor.use(sesionDeEntrenador, conJugadores, handler, generar.handler)
    renderizar('/codigos')

    await userEvent.click(await screen.findByRole('button', { name: 'Generar código' }))

    const cajon = await screen.findByRole('dialog', { name: 'Código generado' })
    const link = `${window.location.origin}/registro?codigo=NUEV234567`
    expect(within(cajon).getByText('NUEV234567')).toBeInTheDocument()
    expect(within(cajon).getByText(link)).toBeInTheDocument()
    expect(generar.generados()).toBe(1)
    await waitFor(() => expect(pedidos.cantidad).toBe(2))

    await userEvent.click(within(cajon).getByRole('button', { name: 'Compartir' }))

    expect(compartir).toHaveBeenCalledWith({ text: `Te invito a Erreme: ${link}` })
    expect(copiar).not.toHaveBeenCalled()
  })

  it('sin navigator.share, el botón copia el link al portapapeles y avisa', async () => {
    const { copiar } = simularNavegador({ share: false })
    const generar = conGenerar()
    servidor.use(sesionDeEntrenador, conJugadores, codigosContados([]).handler, generar.handler)
    renderizar('/codigos')

    await userEvent.click(await screen.findByRole('button', { name: 'Generar código' }))
    const cajon = await screen.findByRole('dialog', { name: 'Código generado' })
    expect(within(cajon).queryByRole('button', { name: 'Compartir' })).not.toBeInTheDocument()

    await userEvent.click(within(cajon).getByRole('button', { name: 'Copiar link' }))

    expect(copiar).toHaveBeenCalledWith(`${window.location.origin}/registro?codigo=NUEV234567`)
    expect(await screen.findByText('Link copiado')).toBeInTheDocument()
  })

  it('"Compartir" de un pendiente de la lista comparte su link', async () => {
    const { compartir } = simularNavegador({ share: true })
    servidor.use(sesionDeEntrenador, conJugadores, codigosContados().handler)
    renderizar('/codigos')

    const tarjeta = await screen.findByRole('listitem', { name: 'PEND234567' })
    await userEvent.click(within(tarjeta).getByRole('button', { name: 'Compartir' }))

    expect(compartir).toHaveBeenCalledWith({
      text: `Te invito a Erreme: ${window.location.origin}/registro?codigo=PEND234567`,
    })
  })
})

describe('revocar', () => {
  it('pide confirmación, revoca y vuelve a pedir la lista', async () => {
    simularNavegador({ share: true })
    const { pedidos, handler } = codigosContados()
    let revocados = 0
    servidor.use(
      sesionDeEntrenador,
      conJugadores,
      handler,
      http.post('/api/codigos-invitacion/5/revocar', () => {
        revocados++
        return HttpResponse.json({ ...PENDIENTE, estado: 'REVOCADO', revocadoEn: '2026-11-29T14:00:00Z' })
      }),
    )
    renderizar('/codigos')

    const tarjeta = await screen.findByRole('listitem', { name: 'PEND234567' })
    await userEvent.click(within(tarjeta).getByRole('button', { name: 'Revocar' }))
    const modal = await screen.findByRole('dialog')
    expect(modal).toHaveTextContent('¿Revocar el código PEND234567? El link deja de servir')
    expect(revocados).toBe(0)

    await userEvent.click(within(modal).getByRole('button', { name: 'Revocar' }))

    await waitFor(() => expect(revocados).toBe(1))
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  })

  it('un 409 (ya se usó) va en una notificación y vuelve a pedir la lista', async () => {
    simularNavegador({ share: true })
    const { pedidos, handler } = codigosContados()
    servidor.use(
      sesionDeEntrenador,
      conJugadores,
      handler,
      http.post('/api/codigos-invitacion/5/revocar', () => problema(409, 'El código ya se usó')),
    )
    renderizar('/codigos')

    const tarjeta = await screen.findByRole('listitem', { name: 'PEND234567' })
    await userEvent.click(within(tarjeta).getByRole('button', { name: 'Revocar' }))
    await userEvent.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Revocar' }))

    expect(await screen.findByText('El código ya se usó')).toBeInTheDocument()
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
  })
})
