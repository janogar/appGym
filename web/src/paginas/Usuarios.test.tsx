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

// El ADMIN logueado es ZOE (id 1).
const sesionDeAdmin = http.post('/api/auth/refresh', () =>
  HttpResponse.json({ accessToken: token({ sub: '1', rol: 'ADMIN' }), tipo: 'Bearer', expiraEn: 900 }),
)

function renderizar(ruta: string) {
  const router = createMemoryRouter(rutas, { initialEntries: [ruta] })
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  // env="test" apaga las transiciones y el hideDetached del Popover: en jsdom todo mide 0, floating-ui da el botón
  // por fuera de la vista y el menú ya abierto pasa a display: none según cuándo termine de calcular la posición.
  render(
    <MantineProvider env="test">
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
  vi.restoreAllMocks()
})

function problema(status: number, detail: string) {
  return HttpResponse.json({ title: 'Error', status, detail }, { status })
}

const ZOE = { id: 1, nombre: 'Zoe', apellido: 'Admin', email: 'zoe@ejemplo.com', rol: 'ADMIN', activo: true }
const OMAR = { id: 2, nombre: 'Omar', apellido: 'Admin', email: 'omar@ejemplo.com', rol: 'ADMIN', activo: true }
const MARTA = {
  id: 3,
  nombre: 'Marta',
  apellido: 'Gómez',
  email: 'marta@ejemplo.com',
  rol: 'ENTRENADOR',
  activo: true,
  debeCambiarPassword: true,
}
const NICO = { id: 4, nombre: 'Nico', apellido: 'Sosa', email: 'nico@ejemplo.com', rol: 'ENTRENADOR', activo: true }
const PEDRO = {
  id: 5,
  nombre: 'Pedro',
  apellido: 'Ruiz',
  email: 'pedro@ejemplo.com',
  rol: 'ENTRENADOR',
  activo: false,
  fechaDesactivacion: '2026-11-20T12:00:00Z',
}
// 17:35 UTC son las 14:35 en Buenos Aires.
const ANA = {
  id: 10,
  nombre: 'Ana',
  apellido: 'Pérez',
  email: 'ana@ejemplo.com',
  rol: 'JUGADOR',
  activo: true,
  entrenadorId: 3,
  bloqueado: true,
  bloqueoManual: false,
  bloqueadoHasta: '2026-11-29T17:35:00Z',
}
const BRUNO = {
  id: 11,
  nombre: 'Bruno',
  apellido: 'Díaz',
  email: 'bruno@ejemplo.com',
  rol: 'JUGADOR',
  activo: true,
  entrenadorId: 3,
  bloqueado: true,
  bloqueoManual: true,
}
const CARLA = {
  id: 12,
  nombre: 'Carla',
  apellido: 'Luna',
  email: 'carla@ejemplo.com',
  rol: 'JUGADOR',
  activo: false,
  entrenadorId: 4,
}
const DANTE = {
  id: 13,
  nombre: 'Dante',
  apellido: 'Vega',
  email: 'dante@ejemplo.com',
  rol: 'JUGADOR',
  activo: false,
  entrenadorId: 5,
}

// Por nombre, como los ordena la API.
const TODOS = [ANA, BRUNO, CARLA, DANTE, MARTA, NICO, OMAR, PEDRO, ZOE]

/** Los usuarios, contando cuántas veces se pidieron. */
function usuariosContados(respuesta: unknown[] = TODOS) {
  const pedidos = { cantidad: 0 }
  const handler = http.get('/api/usuarios', () => {
    pedidos.cantidad++
    return HttpResponse.json(respuesta)
  })
  return { pedidos, handler }
}

function nombres(lista: HTMLElement): (string | null)[] {
  return within(lista).getAllByRole('listitem').map((tarjeta) => tarjeta.getAttribute('aria-label'))
}

async function tarjeta(nombre: string): Promise<HTMLElement> {
  return screen.findByRole('listitem', { name: nombre })
}

async function elegirAccion(nombre: string, accion: string) {
  await userEvent.click(within(await tarjeta(nombre)).getByRole('button', { name: `Acciones de ${nombre}` }))
  await userEvent.click(await screen.findByRole('menuitem', { name: accion }))
}

async function opcionesDelMenu(nombre: string): Promise<string[]> {
  await userEvent.click(within(await tarjeta(nombre)).getByRole('button', { name: `Acciones de ${nombre}` }))
  const items = await screen.findAllByRole('menuitem')
  return items.map((item) => item.textContent ?? '')
}

describe('pestañas y filtros', () => {
  it('Entrenadores: activos y dados de baja aparte, con los jugadores activos y los badges', async () => {
    servidor.use(sesionDeAdmin, usuariosContados().handler)
    renderizar('/usuarios')

    expect(await screen.findByRole('heading', { name: 'Usuarios' })).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: 'Entrenadores' })).toHaveAttribute('aria-selected', 'true')
    expect(nombres(await screen.findByRole('list', { name: 'Activos' }))).toEqual(['Marta Gómez', 'Nico Sosa'])
    expect(nombres(screen.getByRole('list', { name: 'Desactivados' }))).toEqual(['Pedro Ruiz'])

    const marta = await tarjeta('Marta Gómez')
    expect(within(marta).getByText('marta@ejemplo.com')).toBeInTheDocument()
    expect(within(marta).getByText('2 jugadores activos')).toBeInTheDocument()
    expect(within(marta).getByText('Debe cambiar la contraseña')).toBeInTheDocument()
    expect(within(await tarjeta('Nico Sosa')).getByText('0 jugadores activos')).toBeInTheDocument()
    expect(within(await tarjeta('Pedro Ruiz')).getByText('Desactivado')).toBeInTheDocument()
  })

  it('Jugadores: el entrenador, los bloqueos y "Entrenador dado de baja"', async () => {
    servidor.use(sesionDeAdmin, usuariosContados().handler)
    const router = renderizar('/usuarios')

    await userEvent.click(await screen.findByRole('tab', { name: 'Jugadores' }))
    expect(router.state.location.search).toBe('?vista=jugadores')
    expect(nombres(await screen.findByRole('list', { name: 'Activos' }))).toEqual(['Ana Pérez', 'Bruno Díaz'])
    expect(nombres(screen.getByRole('list', { name: 'Desactivados' }))).toEqual(['Carla Luna', 'Dante Vega'])

    const ana = await tarjeta('Ana Pérez')
    expect(within(ana).getByText('Entrenador: Marta Gómez')).toBeInTheDocument()
    expect(within(ana).getByText('Bloqueado hasta 14:35')).toBeInTheDocument()
    expect(within(await tarjeta('Bruno Díaz')).getByText('Bloqueado')).toBeInTheDocument()
    const dante = await tarjeta('Dante Vega')
    expect(within(dante).getByText('Entrenador: Pedro Ruiz')).toBeInTheDocument()
    expect(within(dante).getByText('Entrenador dado de baja')).toBeInTheDocument()
    expect(within(ana).queryByText('Entrenador dado de baja')).not.toBeInTheDocument()
  })

  it('Administradores, y "Ver jugadores" abre Jugadores filtrada por ese entrenador', async () => {
    servidor.use(sesionDeAdmin, usuariosContados().handler)
    const router = renderizar('/usuarios?vista=administradores')

    expect(nombres(await screen.findByRole('list', { name: 'Activos' }))).toEqual(['Omar Admin', 'Zoe Admin'])
    expect(screen.queryByRole('button', { name: 'Nuevo entrenador' })).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('tab', { name: 'Entrenadores' }))
    await userEvent.click(within(await tarjeta('Nico Sosa')).getByRole('link', { name: 'Ver jugadores' }))

    await waitFor(() => expect(router.state.location.search).toBe('?vista=jugadores&entrenador=4'))
    expect(screen.getByRole('tab', { name: 'Jugadores' })).toHaveAttribute('aria-selected', 'true')
    expect(screen.getByRole('combobox', { name: 'Entrenador' })).toHaveValue('Nico Sosa')
    expect(screen.queryByRole('list', { name: 'Activos' })).not.toBeInTheDocument()
    expect(nombres(screen.getByRole('list', { name: 'Desactivados' }))).toEqual(['Carla Luna'])
  })

  it('el Select filtra por entrenador y el buscador, por nombre o email sin mayúsculas ni tildes', async () => {
    servidor.use(sesionDeAdmin, usuariosContados().handler)
    const router = renderizar('/usuarios?vista=jugadores')

    const select = await screen.findByRole('combobox', { name: 'Entrenador' })
    await userEvent.click(select)
    await userEvent.click(await screen.findByRole('option', { name: 'Pedro Ruiz (dado de baja)', hidden: true }))
    await waitFor(() => expect(router.state.location.search).toBe('?vista=jugadores&entrenador=5'))
    expect(nombres(screen.getByRole('list', { name: 'Desactivados' }))).toEqual(['Dante Vega'])

    // El botón de borrar del Select de Mantine es aria-hidden.
    await userEvent.click(screen.getByLabelText('Quitar el filtro'))
    await waitFor(() => expect(router.state.location.search).toBe('?vista=jugadores'))

    await userEvent.type(screen.getByRole('textbox', { name: 'Buscar' }), 'PEREZ')
    expect(nombres(screen.getByRole('list', { name: 'Activos' }))).toEqual(['Ana Pérez'])
    expect(screen.queryByRole('list', { name: 'Desactivados' })).not.toBeInTheDocument()

    await userEvent.clear(screen.getByRole('textbox', { name: 'Buscar' }))
    await userEvent.type(screen.getByRole('textbox', { name: 'Buscar' }), 'carla@')
    expect(nombres(screen.getByRole('list', { name: 'Desactivados' }))).toEqual(['Carla Luna'])

    await userEvent.clear(screen.getByRole('textbox', { name: 'Buscar' }))
    await userEvent.type(screen.getByRole('textbox', { name: 'Buscar' }), 'nadie')
    expect(screen.getByText('No hay cuentas para mostrar')).toBeInTheDocument()
  })
})

describe('alta de un entrenador', () => {
  async function completar(datos: { email?: string; password?: string } = {}) {
    await userEvent.click(await screen.findByRole('button', { name: 'Nuevo entrenador' }))
    const cajon = await screen.findByRole('dialog', { name: 'Nuevo entrenador' })
    await userEvent.type(within(cajon).getByLabelText(/^Nombre/), 'Elsa')
    await userEvent.type(within(cajon).getByLabelText(/^Apellido/), 'Ríos')
    await userEvent.type(within(cajon).getByLabelText(/^Email/), datos.email ?? 'elsa@ejemplo.com')
    if (datos.password === undefined) {
      await userEvent.click(within(cajon).getByRole('button', { name: 'Generar' }))
    } else {
      await userEvent.type(within(cajon).getByLabelText(/^Contraseña temporal/), datos.password)
    }
    await userEvent.click(within(cajon).getByRole('button', { name: 'Dar de alta' }))
    return cajon
  }

  it('con "Generar", manda la contraseña y después del 201 la muestra para copiarla', async () => {
    const { pedidos, handler } = usuariosContados()
    let cuerpo: { password?: string } | undefined
    servidor.use(
      sesionDeAdmin,
      handler,
      http.post('/api/entrenadores', async ({ request }) => {
        cuerpo = (await request.json()) as typeof cuerpo
        return HttpResponse.json(
          { id: 20, nombre: 'Elsa', apellido: 'Ríos', email: 'elsa@ejemplo.com', rol: 'ENTRENADOR', activo: true },
          { status: 201 },
        )
      }),
    )
    const escribir = vi.fn().mockResolvedValue(undefined)
    Object.defineProperty(navigator, 'clipboard', { value: { writeText: escribir }, configurable: true })
    renderizar('/usuarios')

    const cajon = await completar()

    const mostrada = await within(cajon).findByLabelText('Contraseña temporal')
    expect(cuerpo).toEqual({ nombre: 'Elsa', apellido: 'Ríos', email: 'elsa@ejemplo.com', password: cuerpo?.password })
    expect(cuerpo?.password).toMatch(/^[A-HJ-NP-Za-km-np-z2-9]{12}$/)
    expect(mostrada).toHaveTextContent(cuerpo?.password ?? '')
    expect(within(cajon).getByText('Va a tener que cambiarla al entrar')).toBeInTheDocument()
    await waitFor(() => expect(pedidos.cantidad).toBe(2))

    await userEvent.click(within(cajon).getByRole('button', { name: 'Copiar' }))
    expect(escribir).toHaveBeenCalledWith(cuerpo?.password)
    expect(await screen.findByText('Contraseña copiada')).toBeInTheDocument()

    await userEvent.click(within(cajon).getByRole('button', { name: 'Listo' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Nuevo entrenador' })).not.toBeInTheDocument())
  })

  it('el 409 va en el email y el 400 en un Alert del cajón', async () => {
    let respuesta = problema(409, 'Ya existe un usuario con ese email')
    servidor.use(
      sesionDeAdmin,
      usuariosContados().handler,
      http.post('/api/entrenadores', () => respuesta),
    )
    renderizar('/usuarios')

    const cajon = await completar({ email: 'marta@ejemplo.com', password: 'temporal1234' })
    expect(await within(cajon).findByText('Ya existe un usuario con ese email.')).toBeInTheDocument()
    expect(within(cajon).getByLabelText(/^Email/)).toHaveAttribute('aria-invalid', 'true')

    respuesta = problema(400, 'El email no es válido')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Dar de alta' }))
    expect(await within(cajon).findByRole('alert')).toHaveTextContent('El email no es válido')
  })

  it('una contraseña corta no llega a la API', async () => {
    let altas = 0
    servidor.use(
      sesionDeAdmin,
      usuariosContados().handler,
      http.post('/api/entrenadores', () => {
        altas++
        return HttpResponse.json({}, { status: 201 })
      }),
    )
    renderizar('/usuarios')

    const cajon = await completar({ password: 'corta' })
    expect(within(cajon).getByText('La contraseña tiene que tener al menos 10 caracteres')).toBeInTheDocument()
    expect(altas).toBe(0)
  })
})

describe('baja y reactivación de un entrenador', () => {
  it('con jugadores activos, la baja no se puede confirmar', async () => {
    servidor.use(sesionDeAdmin, usuariosContados().handler)
    renderizar('/usuarios')

    await elegirAccion('Marta Gómez', 'Dar de baja')
    const modal = await screen.findByRole('dialog', { name: 'Dar de baja' })
    expect(within(modal).getByText('Tiene 2 jugadores activos: reasignalos o desactivalos antes.')).toBeInTheDocument()
    expect(within(modal).getByRole('button', { name: 'Dar de baja' })).toBeDisabled()
  })

  it('sin jugadores activos avisa qué pasa y da de baja; el 409 de la API va en el modal', async () => {
    let respuesta = problema(409, 'El entrenador tiene jugadores activos')
    const { pedidos, handler } = usuariosContados()
    servidor.use(
      sesionDeAdmin,
      handler,
      http.post('/api/entrenadores/4/desactivar', () => respuesta),
    )
    renderizar('/usuarios')

    await elegirAccion('Nico Sosa', 'Dar de baja')
    const modal = await screen.findByRole('dialog', { name: 'Dar de baja' })
    expect(within(modal).getByText(/Se cierran sus sesiones, se revocan sus códigos pendientes/)).toHaveTextContent(
      'sus plantillas quedan inactivas',
    )
    await userEvent.click(within(modal).getByRole('button', { name: 'Dar de baja' }))
    expect(await within(modal).findByRole('alert')).toHaveTextContent('El entrenador tiene jugadores activos')
    await waitFor(() => expect(pedidos.cantidad).toBe(2))

    respuesta = HttpResponse.json({ ...NICO, activo: false })
    await userEvent.click(within(modal).getByRole('button', { name: 'Dar de baja' }))
    expect(await screen.findByText('Diste de baja a Nico Sosa')).toBeInTheDocument()
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Dar de baja' })).not.toBeInTheDocument())
    await waitFor(() => expect(pedidos.cantidad).toBe(3))
  })

  it('reactiva a un entrenador dado de baja', async () => {
    let reactivaciones = 0
    servidor.use(
      sesionDeAdmin,
      usuariosContados().handler,
      http.post('/api/entrenadores/5/reactivar', () => {
        reactivaciones++
        return HttpResponse.json({ ...PEDRO, activo: true })
      }),
    )
    renderizar('/usuarios')

    await elegirAccion('Pedro Ruiz', 'Reactivar')
    const modal = await screen.findByRole('dialog', { name: 'Reactivar entrenador' })
    await userEvent.click(within(modal).getByRole('button', { name: 'Reactivar' }))
    expect(await screen.findByText('Reactivaste a Pedro Ruiz')).toBeInTheDocument()
    expect(reactivaciones).toBe(1)
  })

  it('un 404 va en una notificación roja y vuelve a pedir la lista', async () => {
    const { pedidos, handler } = usuariosContados()
    servidor.use(
      sesionDeAdmin,
      handler,
      http.post('/api/entrenadores/5/reactivar', () => problema(404, 'No existe el entrenador')),
    )
    renderizar('/usuarios')

    await elegirAccion('Pedro Ruiz', 'Reactivar')
    await userEvent.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Reactivar' }))
    expect(await screen.findByText('No existe el entrenador')).toBeInTheDocument()
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
  })
})

describe('reset de la contraseña', () => {
  it('manda la contraseña escrita y después del 204 la muestra', async () => {
    let cuerpo: unknown
    servidor.use(
      sesionDeAdmin,
      usuariosContados().handler,
      http.post('/api/usuarios/2/reset-password', async ({ request }) => {
        cuerpo = await request.json()
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderizar('/usuarios?vista=administradores')

    await elegirAccion('Omar Admin', 'Resetear contraseña')
    const cajon = await screen.findByRole('dialog', { name: 'Resetear la contraseña de Omar Admin' })
    await userEvent.type(within(cajon).getByLabelText(/^Contraseña temporal/), 'temporal1234')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Resetear' }))

    expect(await within(cajon).findByLabelText('Contraseña temporal')).toHaveTextContent('temporal1234')
    expect(cuerpo).toEqual({ password: 'temporal1234' })
    expect(within(cajon).getByText('Va a tener que cambiarla al entrar')).toBeInTheDocument()
  })

  it('una corta no llega a la API, y el 400 de la API va en el cajón', async () => {
    let resets = 0
    servidor.use(
      sesionDeAdmin,
      usuariosContados().handler,
      http.post('/api/usuarios/10/reset-password', () => {
        resets++
        return problema(400, 'La contraseña tiene que tener al menos 10 caracteres')
      }),
    )
    renderizar('/usuarios?vista=jugadores')

    await elegirAccion('Ana Pérez', 'Resetear contraseña')
    const cajon = await screen.findByRole('dialog', { name: 'Resetear la contraseña de Ana Pérez' })
    const campo = within(cajon).getByLabelText(/^Contraseña temporal/)
    await userEvent.type(campo, 'corta')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Resetear' }))
    expect(within(cajon).getByText('La contraseña tiene que tener al menos 10 caracteres')).toBeInTheDocument()
    expect(resets).toBe(0)

    await userEvent.type(campo, '-de-diez')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Resetear' }))
    expect(await within(cajon).findByRole('alert')).toHaveTextContent(
      'La contraseña tiene que tener al menos 10 caracteres',
    )
    expect(resets).toBe(1)
  })
})

describe('bloqueos', () => {
  it('bloquea con confirmación que avisa del cierre de sesiones', async () => {
    let bloqueos = 0
    const { pedidos, handler } = usuariosContados()
    servidor.use(
      sesionDeAdmin,
      handler,
      http.post('/api/usuarios/3/bloquear', () => {
        bloqueos++
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderizar('/usuarios')

    await elegirAccion('Marta Gómez', 'Bloquear')
    const modal = await screen.findByRole('dialog', { name: 'Bloquear' })
    expect(within(modal).getByText(/Se cierran sus sesiones/)).toBeInTheDocument()
    await userEvent.click(within(modal).getByRole('button', { name: 'Bloquear' }))
    expect(await screen.findByText('Bloqueaste a Marta Gómez')).toBeInTheDocument()
    expect(bloqueos).toBe(1)
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
  })

  it('desbloquea sin confirmación', async () => {
    let desbloqueos = 0
    servidor.use(
      sesionDeAdmin,
      usuariosContados().handler,
      http.post('/api/usuarios/11/desbloquear', () => {
        desbloqueos++
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderizar('/usuarios?vista=jugadores')

    await elegirAccion('Bruno Díaz', 'Desbloquear')
    expect(await screen.findByText('Desbloqueaste a Bruno Díaz')).toBeInTheDocument()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(desbloqueos).toBe(1)
  })

  it('el ADMIN no ve "Bloquear" en su propia tarjeta', async () => {
    servidor.use(sesionDeAdmin, usuariosContados().handler)
    renderizar('/usuarios?vista=administradores')

    expect(await opcionesDelMenu('Zoe Admin')).toEqual(['Resetear contraseña'])
  })

  it('en la tarjeta de otro ADMIN sí está "Bloquear"', async () => {
    servidor.use(sesionDeAdmin, usuariosContados().handler)
    renderizar('/usuarios?vista=administradores')

    expect(await opcionesDelMenu('Omar Admin')).toEqual(['Resetear contraseña', 'Bloquear'])
  })
})

describe('jugadores', () => {
  it('desactiva y reactiva con confirmación', async () => {
    const llamados: string[] = []
    servidor.use(
      sesionDeAdmin,
      usuariosContados().handler,
      http.post('/api/jugadores/:id/:accion', ({ params }) => {
        llamados.push(`${params.id}/${params.accion}`)
        return HttpResponse.json({})
      }),
    )
    renderizar('/usuarios?vista=jugadores')

    await elegirAccion('Ana Pérez', 'Desactivar')
    const desactivar = await screen.findByRole('dialog', { name: 'Desactivar jugador' })
    await userEvent.click(within(desactivar).getByRole('button', { name: 'Desactivar' }))
    expect(await screen.findByText('Desactivaste a Ana Pérez')).toBeInTheDocument()
    // El aviso sale mientras el modal todavía se cierra: abrir otro menú antes puede perderlo al volver el foco.
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Desactivar jugador' })).not.toBeInTheDocument())

    await elegirAccion('Carla Luna', 'Reactivar')
    const reactivar = await screen.findByRole('dialog', { name: 'Reactivar jugador' })
    await userEvent.click(within(reactivar).getByRole('button', { name: 'Reactivar' }))
    expect(await screen.findByText('Reactivaste a Carla Luna')).toBeInTheDocument()

    expect(llamados).toEqual(['10/desactivar', '12/reactivar'])
  })

  it('reasigna solo a entrenadores activos distintos del actual, y el 409 va en el cajón', async () => {
    let respuesta = problema(409, 'El entrenador está dado de baja')
    let cuerpo: unknown
    servidor.use(
      sesionDeAdmin,
      usuariosContados().handler,
      http.post('/api/jugadores/10/reasignar', async ({ request }) => {
        cuerpo = await request.json()
        return respuesta
      }),
    )
    renderizar('/usuarios?vista=jugadores')

    await elegirAccion('Ana Pérez', 'Reasignar')
    const cajon = await screen.findByRole('dialog', { name: 'Reasignar a Ana Pérez' })
    const select = within(cajon).getByRole('combobox', { name: 'Nuevo entrenador' })
    await userEvent.click(select)
    const lista = document.getElementById(select.getAttribute('aria-controls') ?? '') as HTMLElement
    const opciones = within(lista).getAllByRole('option', { hidden: true })
    expect(opciones.map((opcion) => opcion.textContent)).toEqual(['Nico Sosa'])
    await userEvent.click(opciones[0])

    await userEvent.click(within(cajon).getByRole('button', { name: 'Reasignar' }))
    expect(await within(cajon).findByRole('alert')).toHaveTextContent('El entrenador está dado de baja')
    expect(cuerpo).toEqual({ entrenadorId: 4 })

    respuesta = HttpResponse.json({ ...ANA, entrenadorId: 4 })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Reasignar' }))
    expect(await screen.findByText('Ana Pérez pasó a Nico Sosa')).toBeInTheDocument()
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Reasignar a Ana Pérez' })).not.toBeInTheDocument())
  })
})
