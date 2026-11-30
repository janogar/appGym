import { MantineProvider } from '@mantine/core'
import { Notifications, notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { createMemoryRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { afterEach, describe, expect, it } from 'vitest'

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
})

function problema(status: number, detail: string) {
  return HttpResponse.json({ title: 'Error', status, detail }, { status })
}

const ANA = {
  id: 10,
  nombre: 'Ana',
  apellido: 'Pérez',
  email: 'ana@ejemplo.com',
  rol: 'JUGADOR',
  activo: true,
  funciones: { pesoCorporal: false, rpe: true, clips: false },
}
const BRUNO = { id: 11, nombre: 'Bruno', email: 'bruno@ejemplo.com', rol: 'JUGADOR', activo: true }
const CARLA = { id: 12, nombre: 'Carla', email: 'carla@ejemplo.com', rol: 'JUGADOR', activo: false }

/** Los jugadores, contando cuántas veces se pidieron. */
function jugadoresContados(respuesta: unknown[] = [ANA, CARLA, BRUNO]) {
  const pedidos = { cantidad: 0 }
  const handler = http.get('/api/jugadores', () => {
    pedidos.cantidad++
    return HttpResponse.json(respuesta)
  })
  return { pedidos, handler }
}

describe('lista de jugadores', () => {
  it('muestra primero los activos y aparte los desactivados, con el badge', async () => {
    servidor.use(sesionDeEntrenador, jugadoresContados().handler)
    renderizar('/jugadores')

    const activos = await screen.findByRole('list', { name: 'Activos' })
    const tarjetasActivas = within(activos).getAllByRole('listitem')
    expect(tarjetasActivas.map((tarjeta) => tarjeta.getAttribute('aria-label'))).toEqual(['Ana Pérez', 'Bruno'])
    expect(within(tarjetasActivas[0]).getByText('ana@ejemplo.com')).toBeInTheDocument()
    expect(within(activos).queryByText('Desactivado')).not.toBeInTheDocument()

    expect(screen.getByRole('heading', { name: 'Desactivados' })).toBeInTheDocument()
    const desactivados = screen.getByRole('list', { name: 'Desactivados' })
    const carla = within(desactivados).getByRole('listitem', { name: 'Carla' })
    expect(within(carla).getByText('Desactivado')).toBeInTheDocument()
    expect(within(carla).getByText('carla@ejemplo.com')).toBeInTheDocument()
  })

  it('sin jugadores muestra el mensaje con "Agregar jugador" e "Invitar"', async () => {
    servidor.use(sesionDeEntrenador, jugadoresContados([]).handler)
    renderizar('/jugadores')

    expect(await screen.findByText('Todavía no tenés jugadores')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Agregar jugador' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Invitar' })).toHaveAttribute('href', '/codigos')
    expect(screen.queryByRole('heading', { name: 'Desactivados' })).not.toBeInTheDocument()
  })
})

describe('alta directa', () => {
  async function completar(datos: { nombre?: string; email?: string; password?: string } = {}) {
    await userEvent.click(await screen.findByRole('button', { name: 'Agregar jugador' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar jugador' })
    if (datos.nombre !== '') {
      await userEvent.type(within(cajon).getByLabelText(/Nombre/), datos.nombre ?? 'Dante')
    }
    await userEvent.type(within(cajon).getByLabelText(/Email/), datos.email ?? 'dante@ejemplo.com')
    await userEvent.type(within(cajon).getByLabelText(/Contraseña/), datos.password ?? 'temporal1234')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))
    return cajon
  }

  it('manda {nombre, email, password}, avisa y vuelve a pedir la lista', async () => {
    const { pedidos, handler } = jugadoresContados()
    let cuerpo: unknown
    servidor.use(
      sesionDeEntrenador,
      handler,
      http.post('/api/jugadores', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json(
          { id: 13, nombre: 'Dante', email: 'dante@ejemplo.com', rol: 'JUGADOR', activo: true },
          { status: 201 },
        )
      }),
    )
    renderizar('/jugadores')

    await completar()

    expect(await screen.findByText('Agregaste a Dante')).toBeInTheDocument()
    expect(cuerpo).toEqual({ nombre: 'Dante', email: 'dante@ejemplo.com', password: 'temporal1234' })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Agregar jugador' })).not.toBeInTheDocument())
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
  })

  it('la contraseña se puede ver para dictarla, con la nota del cambio obligatorio', async () => {
    servidor.use(sesionDeEntrenador, jugadoresContados().handler)
    renderizar('/jugadores')

    await userEvent.click(await screen.findByRole('button', { name: 'Agregar jugador' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar jugador' })
    expect(within(cajon).getByText('Va a tener que cambiarla al entrar')).toBeInTheDocument()
    const campo = within(cajon).getByLabelText(/Contraseña/)
    await userEvent.type(campo, 'temporal1234')
    expect(campo).toHaveAttribute('type', 'password')

    // El botón de ver del PasswordInput de Mantine.
    await userEvent.click(within(cajon).getByRole('button', { name: /mostrar|show|toggle/i }))
    expect(campo).toHaveAttribute('type', 'text')
  })

  it('datos inválidos no llaman a la API y marcan cada campo', async () => {
    let altas = 0
    servidor.use(
      sesionDeEntrenador,
      jugadoresContados().handler,
      http.post('/api/jugadores', () => {
        altas++
        return HttpResponse.json({}, { status: 201 })
      }),
    )
    renderizar('/jugadores')

    const cajon = await completar({ nombre: '', email: 'dante@ejemplo', password: 'corta' })

    expect(await within(cajon).findByText('Ingresá el nombre')).toBeInTheDocument()
    expect(within(cajon).getByText('Ingresá un email válido')).toBeInTheDocument()
    expect(within(cajon).getByText('La contraseña tiene que tener al menos 10 caracteres')).toBeInTheDocument()
    expect(altas).toBe(0)
  })

  it('un 409 se muestra en el campo email', async () => {
    servidor.use(
      sesionDeEntrenador,
      jugadoresContados().handler,
      http.post('/api/jugadores', () => problema(409, 'Ya existe un usuario con ese email.')),
    )
    renderizar('/jugadores')

    const cajon = await completar({ email: 'ana@ejemplo.com' })

    const email = within(cajon).getByLabelText(/Email/)
    await waitFor(() => expect(email).toHaveAttribute('aria-invalid', 'true'))
    expect(within(cajon).getByText('Ya existe un usuario con ese email.')).toBeInTheDocument()
    expect(within(cajon).queryByRole('alert')).not.toBeInTheDocument()
  })

  it('un 400 se muestra en un Alert del cajón', async () => {
    servidor.use(
      sesionDeEntrenador,
      jugadoresContados().handler,
      http.post('/api/jugadores', () => problema(400, 'Introduce un nombre y un email válido.')),
    )
    renderizar('/jugadores')

    const cajon = await completar()

    expect(await within(cajon).findByRole('alert')).toHaveTextContent('Introduce un nombre y un email válido.')
  })
})

describe('desactivar y reactivar', () => {
  async function elegir(jugador: string, accion: string) {
    await userEvent.click(await screen.findByRole('button', { name: `Acciones de ${jugador}` }))
    await userEvent.click(await screen.findByRole('menuitem', { name: accion }))
    return screen.findByRole('dialog')
  }

  it('desactivar pide confirmación, avisa y vuelve a pedir la lista', async () => {
    const { pedidos, handler } = jugadoresContados()
    let desactivados = 0
    servidor.use(
      sesionDeEntrenador,
      handler,
      http.post('/api/jugadores/11/desactivar', () => {
        desactivados++
        return HttpResponse.json({ ...BRUNO, activo: false })
      }),
    )
    renderizar('/jugadores')

    const modal = await elegir('Bruno', 'Desactivar')
    expect(modal).toHaveTextContent(
      '¿Desactivar a Bruno? No va a poder entrar. Vas a seguir viendo sus datos, y su cuenta se borra al año si no la reactivás.',
    )
    expect(desactivados).toBe(0)

    await userEvent.click(within(modal).getByRole('button', { name: 'Desactivar' }))

    expect(await screen.findByText('Desactivaste a Bruno')).toBeInTheDocument()
    expect(desactivados).toBe(1)
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
  })

  it('cancelar no desactiva', async () => {
    let desactivados = 0
    servidor.use(
      sesionDeEntrenador,
      jugadoresContados().handler,
      http.post('/api/jugadores/11/desactivar', () => {
        desactivados++
        return HttpResponse.json(BRUNO)
      }),
    )
    renderizar('/jugadores')

    const modal = await elegir('Bruno', 'Desactivar')
    await userEvent.click(within(modal).getByRole('button', { name: 'Cancelar' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(desactivados).toBe(0)
  })

  it('un desactivado se reactiva con confirmación', async () => {
    const { pedidos, handler } = jugadoresContados()
    let reactivados = 0
    servidor.use(
      sesionDeEntrenador,
      handler,
      http.post('/api/jugadores/12/reactivar', () => {
        reactivados++
        return HttpResponse.json({ ...CARLA, activo: true })
      }),
    )
    renderizar('/jugadores')

    const modal = await elegir('Carla', 'Reactivar')
    expect(modal).toHaveTextContent('¿Reactivar a Carla?')

    await userEvent.click(within(modal).getByRole('button', { name: 'Reactivar' }))

    expect(await screen.findByText('Reactivaste a Carla')).toBeInTheDocument()
    expect(reactivados).toBe(1)
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
  })

  it('un 404 va en una notificación y vuelve a pedir la lista', async () => {
    const { pedidos, handler } = jugadoresContados()
    servidor.use(
      sesionDeEntrenador,
      handler,
      http.post('/api/jugadores/11/desactivar', () => problema(404, 'Jugador no encontrado')),
    )
    renderizar('/jugadores')

    const modal = await elegir('Bruno', 'Desactivar')
    await userEvent.click(within(modal).getByRole('button', { name: 'Desactivar' }))

    expect(await screen.findByText('Jugador no encontrado')).toBeInTheDocument()
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
  })
})

describe('funciones del jugador', () => {
  it('abre el modal con el estado actual, guarda cambios y recarga la lista', async () => {
    const { pedidos, handler } = jugadoresContados()
    let cuerpo: unknown
    servidor.use(
      sesionDeEntrenador,
      handler,
      http.patch('/api/jugadores/10/funciones', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json({ ...ANA, funciones: { pesoCorporal: true, rpe: false, clips: true } })
      }),
    )
    renderizar('/jugadores')

    await userEvent.click(await screen.findByRole('button', { name: 'Acciones de Ana Pérez' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Funciones' }))
    const modal = await screen.findByRole('dialog', { name: 'Funciones' })

    const switchPeso = within(modal).getByRole('switch', { name: 'Peso corporal' })
    const switchRpe = within(modal).getByRole('switch', { name: 'RPE y cómo llega' })
    const switchClips = within(modal).getByRole('switch', { name: 'Clips de técnica' })
    expect(switchPeso).not.toBeChecked()
    expect(switchRpe).toBeChecked()
    expect(switchClips).not.toBeChecked()

    await userEvent.click(switchPeso)
    await userEvent.click(switchRpe)
    await userEvent.click(switchClips)
    await userEvent.click(within(modal).getByRole('button', { name: 'Guardar' }))

    expect(await screen.findByText('Guardaste las funciones de Ana Pérez')).toBeInTheDocument()
    expect(cuerpo).toEqual({ pesoCorporal: true, rpe: false, clips: true })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Funciones' })).not.toBeInTheDocument())
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
  })

  it('un jugador desactivado no ofrece Funciones y un 409 se muestra en el modal', async () => {
    servidor.use(
      sesionDeEntrenador,
      jugadoresContados().handler,
      http.patch('/api/jugadores/10/funciones', () => problema(409, 'El jugador está desactivado')),
    )
    renderizar('/jugadores')

    await userEvent.click(await screen.findByRole('button', { name: 'Acciones de Carla' }))
    expect(await screen.findByRole('menuitem', { name: 'Reactivar' })).toBeInTheDocument()
    expect(screen.queryByRole('menuitem', { name: 'Funciones' })).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Acciones de Ana Pérez' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Funciones' }))
    const modal = await screen.findByRole('dialog', { name: 'Funciones' })
    await userEvent.click(within(modal).getByRole('button', { name: 'Guardar' }))

    expect(await within(modal).findByRole('alert')).toHaveTextContent('El jugador está desactivado')
  })
})
