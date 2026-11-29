import { MantineProvider } from '@mantine/core'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, within } from '@testing-library/react'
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

const sesionDeAdmin = http.post('/api/auth/refresh', () =>
  HttpResponse.json({ accessToken: token({ sub: '1', rol: 'ADMIN' }), tipo: 'Bearer', expiraEn: 900 }),
)

function renderizar(ruta: string) {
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

// Hoy es domingo 29/11/2026, a las 12:00 en Buenos Aires.
beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2026-11-29T15:00:00Z'))
})

afterEach(() => {
  vi.useRealTimers()
  borrarToken()
})

function problema(status: number, detail: string) {
  return HttpResponse.json({ title: 'Error', status, detail }, { status })
}

const USUARIOS = [
  { id: 1, nombre: 'Zoe', apellido: 'Admin', email: 'zoe@ejemplo.com', rol: 'ADMIN', activo: true },
  { id: 3, nombre: 'Marta', apellido: 'Gómez', email: 'marta@ejemplo.com', rol: 'ENTRENADOR', activo: true },
  { id: 10, nombre: 'Ana', apellido: 'Pérez', email: 'ana@ejemplo.com', rol: 'JUGADOR', activo: true },
  { id: 11, nombre: 'Bruno', apellido: 'Díaz', email: 'bruno@ejemplo.com', rol: 'JUGADOR', activo: true },
]

const EJERCICIOS = [
  { id: 12, nombre: 'Sentadilla', tipo: 'P', activo: true },
  { id: 13, nombre: 'Press banca', tipo: 'P', activo: false },
]

// Del más nuevo al más viejo, como los devuelve la API.
const EVENTOS = [
  // 17:35 UTC son las 14:35 en Buenos Aires.
  { id: 9, tipo: 'LOGIN_FALLIDO', actorId: null, afectadoId: 10, fecha: '2026-11-29T17:35:00Z', detalle: null },
  {
    id: 8,
    tipo: 'ALTA_RM',
    actorId: 10,
    afectadoId: 10,
    fecha: '2026-11-29T13:00:00Z',
    detalle: 'Ejercicio 12, 100.0 kg (carga)',
  },
  // 02:00 UTC del 29 son las 23:00 del 28 en Buenos Aires: "Ayer".
  {
    id: 7,
    tipo: 'EDICION_RM',
    actorId: 3,
    afectadoId: 10,
    fecha: '2026-11-29T02:00:00Z',
    detalle: 'Ejercicio 12, 100.0 kg del 2026-11-20 → 102.5 kg del 2026-11-21',
  },
  {
    id: 6,
    tipo: 'BORRADO_RM',
    actorId: 10,
    afectadoId: 10,
    fecha: '2026-11-23T15:00:00Z',
    detalle: 'Ejercicio 13, 80.0 kg del 2026-11-01',
  },
  {
    id: 5,
    tipo: 'DESACTIVACION_EJERCICIO',
    actorId: 1,
    afectadoId: 1,
    fecha: '2026-11-23T12:00:00Z',
    detalle: 'Press banca',
  },
  // Un RM con un formato que la web no reconoce va tal cual.
  { id: 4, tipo: 'ALTA_RM', actorId: 3, afectadoId: 11, fecha: '2026-11-20T12:00:00Z', detalle: 'Ejercicio 12 sin peso' },
  // Un actor null que no es del sistema es una cuenta borrada.
  { id: 3, tipo: 'BLOQUEO_MANUAL', actorId: null, afectadoId: 11, fecha: '2026-11-20T11:00:00Z', detalle: null },
  { id: 2, tipo: 'REASIGNACION_JUGADOR', actorId: 1, afectadoId: 77, fecha: '2025-12-31T15:00:00Z', detalle: 'De Marta a Nico' },
  { id: 1, tipo: 'BORRADO_CUENTA', actorId: null, afectadoId: null, fecha: '2025-12-31T12:00:00Z', detalle: 'Rol: JUGADOR' },
]

const conUsuarios = http.get('/api/usuarios', () => HttpResponse.json(USUARIOS))
const conEjercicios = http.get('/api/ejercicios', () => HttpResponse.json(EJERCICIOS))

function conAuditoria(eventos: unknown[] = EVENTOS) {
  return http.get('/api/auditoria', () => HttpResponse.json(eventos))
}

/** El renglón de un evento, por un texto que tiene. */
function renglonCon(texto: string): HTMLElement {
  const elemento = screen.getByText(texto)
  const renglon = elemento.closest<HTMLElement>('[role="listitem"]')
  if (renglon === null) {
    throw new Error(`"${texto}" no está en un renglón`)
  }
  return renglon
}

function textosDe(lista: HTMLElement): string[] {
  return within(lista)
    .getAllByRole('listitem')
    .map((renglon) => renglon.textContent ?? '')
}

describe('auditoría del ADMIN', () => {
  it('muestra los eventos agrupados por día, con el tipo, los nombres y la hora en Buenos Aires', async () => {
    servidor.use(sesionDeAdmin, conAuditoria(), conUsuarios, conEjercicios)
    renderizar('/auditoria')

    expect(await screen.findByRole('heading', { name: 'Auditoría' })).toBeInTheDocument()
    await screen.findByRole('list', { name: 'Hoy' })

    // Los encabezados de los días, del más nuevo al más viejo; el de otro año lleva el año.
    expect(screen.getAllByRole('heading', { level: 2 }).map((titulo) => titulo.textContent)).toEqual([
      'Hoy',
      'Ayer',
      'lun 23/11',
      'vie 20/11',
      'mié 31/12/2025',
    ])

    const hoy = screen.getByRole('list', { name: 'Hoy' })
    expect(textosDe(hoy)).toHaveLength(2)
    const login = renglonCon('Login fallido')
    expect(within(login).getByText('Sistema → Ana Pérez')).toBeInTheDocument()
    expect(within(login).getByText('14:35')).toBeInTheDocument()

    // El RM que carga el propio jugador muestra solo su nombre.
    const alta = renglonCon('Sentadilla, 100 kg (carga)')
    expect(within(alta).getByText('RM cargado')).toBeInTheDocument()
    expect(within(alta).getByText('Ana Pérez')).toBeInTheDocument()

    const ayer = screen.getByRole('list', { name: 'Ayer' })
    expect(within(ayer).getByText('RM editado')).toBeInTheDocument()
    expect(within(ayer).getByText('Marta Gómez → Ana Pérez')).toBeInTheDocument()
    expect(within(ayer).getByText('23:00')).toBeInTheDocument()

    // En los ejercicios, el afectado es el mismo actor.
    const ejercicio = renglonCon('Ejercicio desactivado')
    expect(within(ejercicio).getByText('Zoe Admin')).toBeInTheDocument()
    expect(within(ejercicio).getByText('Press banca')).toBeInTheDocument()

    expect(within(renglonCon('Bloqueo')).getByText('Cuenta borrada → Bruno Díaz')).toBeInTheDocument()
    // Un id que no está en los usuarios es una cuenta borrada.
    expect(within(renglonCon('Jugador reasignado')).getByText('Zoe Admin → Cuenta borrada')).toBeInTheDocument()
    const borrado = renglonCon('Rol: JUGADOR')
    expect(within(borrado).getByText('Sistema → Cuenta borrada')).toBeInTheDocument()
    expect(within(borrado).getByText('Cuenta borrada', { selector: '.mantine-Badge-label' })).toBeInTheDocument()
  })

  it('traduce el detalle de los RM con el nombre del ejercicio, y deja tal cual el que no reconoce', async () => {
    servidor.use(sesionDeAdmin, conAuditoria(), conUsuarios, conEjercicios)
    renderizar('/auditoria')

    expect(await screen.findByText('Sentadilla, 100 kg (carga)')).toBeInTheDocument()
    expect(screen.getByText('Sentadilla, 100 kg del 20/11/2026 → 102,5 kg del 21/11/2026')).toBeInTheDocument()
    // Un ejercicio desactivado también tiene nombre.
    expect(screen.getByText('Press banca, 80 kg del 1/11/2026')).toBeInTheDocument()
    expect(screen.getByText('Ejercicio 12 sin peso')).toBeInTheDocument()
    expect(screen.queryByText(/Ejercicio 12, 100.0 kg/)).not.toBeInTheDocument()
  })

  it('pide los ejercicios con los desactivados', async () => {
    const pedidos: string[] = []
    servidor.use(
      sesionDeAdmin,
      conAuditoria(),
      conUsuarios,
      http.get('/api/ejercicios', ({ request }) => {
        pedidos.push(new URL(request.url).searchParams.get('incluirInactivos') ?? '')
        return HttpResponse.json(EJERCICIOS)
      }),
    )
    renderizar('/auditoria')

    await screen.findByRole('list', { name: 'Hoy' })
    expect(pedidos).toEqual(['true'])
  })

  it('filtra por grupo en ?grupo=', async () => {
    servidor.use(sesionDeAdmin, conAuditoria(), conUsuarios, conEjercicios)
    const router = renderizar('/auditoria')
    await screen.findByRole('list', { name: 'Hoy' })

    await userEvent.click(screen.getByRole('radio', { name: 'RM' }))
    expect(router.state.location.search).toBe('?grupo=rm')
    expect(screen.getAllByRole('listitem')).toHaveLength(4)
    expect(screen.queryByText('Login fallido')).not.toBeInTheDocument()
    expect(screen.getAllByText(/^RM /)).toHaveLength(4)

    await userEvent.click(screen.getByRole('radio', { name: 'Accesos' }))
    expect(router.state.location.search).toBe('?grupo=accesos')
    const badges = screen
      .getAllByRole('listitem')
      .map((renglon) => within(renglon).getByText(/./, { selector: '.mantine-Badge-label' }).textContent)
    expect(badges).toEqual(['Login fallido', 'Bloqueo'])

    await userEvent.click(screen.getByRole('radio', { name: 'Todos' }))
    expect(router.state.location.search).toBe('')
    expect(screen.getAllByRole('listitem')).toHaveLength(9)
  })

  it('abre con el grupo de ?grupo=', async () => {
    servidor.use(sesionDeAdmin, conAuditoria(), conUsuarios, conEjercicios)
    renderizar('/auditoria?grupo=cuentas')

    expect(await screen.findByText('Jugador reasignado')).toBeInTheDocument()
    expect(screen.getByRole('radio', { name: 'Cuentas' })).toBeChecked()
    expect(screen.getAllByRole('listitem')).toHaveLength(2)
  })

  it('busca por el nombre del actor o del afectado, sin mayúsculas ni tildes', async () => {
    servidor.use(sesionDeAdmin, conAuditoria(), conUsuarios, conEjercicios)
    renderizar('/auditoria')
    await screen.findByRole('list', { name: 'Hoy' })

    await userEvent.type(screen.getByLabelText('Buscar'), 'PEREZ')
    // Ana Pérez es actor o afectada en cuatro eventos.
    expect(screen.getAllByRole('listitem')).toHaveLength(4)

    await userEvent.clear(screen.getByLabelText('Buscar'))
    await userEvent.type(screen.getByLabelText('Buscar'), 'marta')
    expect(screen.getAllByRole('listitem')).toHaveLength(2)

    // El buscador y el grupo se combinan.
    await userEvent.click(screen.getByRole('radio', { name: 'Ejercicios' }))
    expect(screen.getByText('No hay eventos con ese filtro')).toBeInTheDocument()
  })

  it('sin eventos, lo dice', async () => {
    servidor.use(sesionDeAdmin, conAuditoria([]), conUsuarios, conEjercicios)
    renderizar('/auditoria')

    expect(await screen.findByText('Todavía no hay eventos')).toBeInTheDocument()
  })

  it('muestra 50 por vez, con "Ver más"', async () => {
    const muchos = Array.from({ length: 120 }, (_, indice) => ({
      id: 200 - indice,
      tipo: 'DESBLOQUEO',
      actorId: 1,
      afectadoId: 11,
      fecha: '2026-11-29T14:00:00Z',
      detalle: null,
    }))
    servidor.use(sesionDeAdmin, conAuditoria(muchos), conUsuarios, conEjercicios)
    renderizar('/auditoria')

    await screen.findByRole('list', { name: 'Hoy' })
    expect(screen.getAllByRole('listitem')).toHaveLength(50)
    expect(screen.getByText('Mostrando 50 de 120')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Ver más' }))
    expect(screen.getAllByRole('listitem')).toHaveLength(100)
    expect(screen.getByText('Mostrando 100 de 120')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Ver más' }))
    expect(screen.getAllByRole('listitem')).toHaveLength(120)
    expect(screen.queryByRole('button', { name: 'Ver más' })).not.toBeInTheDocument()
  })

  it('un error de la auditoría va en un aviso con "Reintentar"', async () => {
    let pedidos = 0
    servidor.use(
      sesionDeAdmin,
      conUsuarios,
      conEjercicios,
      http.get('/api/auditoria', () => {
        pedidos += 1
        return pedidos === 1 ? problema(500, 'Se cayó la base') : HttpResponse.json(EVENTOS)
      }),
    )
    renderizar('/auditoria')

    expect(await screen.findByRole('alert')).toHaveTextContent('Se cayó la base')
    await userEvent.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByRole('list', { name: 'Hoy' })).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(pedidos).toBe(2)
  })

  it('si fallan los nombres, muestra la lista con los ids y el detalle tal cual', async () => {
    servidor.use(
      sesionDeAdmin,
      conAuditoria(),
      http.get('/api/usuarios', () => problema(500, 'Error')),
      http.get('/api/ejercicios', () => problema(500, 'Error')),
    )
    renderizar('/auditoria')

    await screen.findByRole('list', { name: 'Hoy' })
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(within(renglonCon('Login fallido')).getByText('Sistema → Usuario 10')).toBeInTheDocument()
    expect(screen.getByText('Usuario 3 → Usuario 10')).toBeInTheDocument()
    expect(screen.getByText('Ejercicio 12, 100.0 kg (carga)')).toBeInTheDocument()
    // Un null sigue siendo una cuenta borrada.
    expect(screen.getByText('Sistema → Cuenta borrada')).toBeInTheDocument()
  })
})
