import { MantineProvider } from '@mantine/core'
import { Notifications, notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { createMemoryRouter, type RouteObject } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'

import { borrarToken, obtenerToken, terminarSesion } from './api/sesion'
import { SinPermiso } from './paginas/SinPermiso'
import { rutas } from './rutas'
import { Marco } from './sesion/Marco'
import { ProveedorSesion } from './sesion/ProveedorSesion'
import { RequiereSesion } from './sesion/RequiereSesion'
import { servidor } from './test/setup'

const pdf = vi.hoisted(() => ({ descargarPdfDia: vi.fn() }))
vi.mock('./pdfDia', () => pdf)

/** Un access token con el payload dado; la web no verifica la firma. */
function token(payload: Record<string, unknown>): string {
  const base64Url = (texto: string) =>
    btoa(texto).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
  return `${base64Url('{"alg":"HS256"}')}.${base64Url(JSON.stringify(payload))}.firma`
}

const TOKEN_JUGADOR = token({ sub: '7', rol: 'JUGADOR' })
// "/" lleva al JUGADOR a /plan (decisión 96), al ENTRENADOR a /hoy (125) y al ADMIN
// a /usuarios (110).
const TOKEN_ADMIN = token({ sub: '7', rol: 'ADMIN' })
const TOKEN_A_CAMBIAR = token({ sub: '7', rol: 'ADMIN', debeCambiarPassword: true })
const TOKEN_ENTRENADOR = token({ sub: '7', rol: 'ENTRENADOR' })

function respuestaDeToken(accessToken: string) {
  return HttpResponse.json({ accessToken, tipo: 'Bearer', expiraEn: 900 })
}

const NO_AUTORIZADO = { title: 'Unauthorized', status: 401, detail: 'No autorizado' }

const refreshSinSesion = http.post('/api/auth/refresh', () =>
  HttpResponse.json(NO_AUTORIZADO, { status: 401 }),
)

function refreshCon(accessToken: string) {
  return http.post('/api/auth/refresh', () => respuestaDeToken(accessToken))
}

// Las cuentas que ve el ADMIN en /usuarios, su inicio (decisión 110).
const usuariosDelAdmin = http.get('/api/usuarios', () =>
  HttpResponse.json([{ id: 7, nombre: 'Ana', apellido: 'Pérez', email: 'ana@ejemplo.com', rol: 'ADMIN', activo: true }]),
)

const sinPlan = http.get('/api/jugadores/7/plan', () =>
  HttpResponse.json(
    { title: 'Not Found', status: 404, detail: 'El jugador no tiene un plan activo' },
    { status: 404 },
  ),
)

// Los RM del jugador (decisión 99): ordenados por nombre, con el historial del más nuevo al más viejo.
const RMS = [
  {
    ejercicioId: 4,
    ejercicioNombre: 'Hip thrust',
    vigente: { id: 41, peso: 100, fecha: '2026-11-12' },
    historial: [
      { id: 41, peso: 100, fecha: '2026-11-12' },
      { id: 40, peso: 92.5, fecha: '2026-10-01' },
    ],
  },
  {
    ejercicioId: 1,
    ejercicioNombre: 'Sentadilla',
    vigente: { id: 11, peso: 110, fecha: '2026-11-20' },
    historial: [{ id: 11, peso: 110, fecha: '2026-11-20' }],
  },
]

/** Los RM, contando cuántas veces se pidieron. */
function rmsContados(respuesta: typeof RMS = RMS) {
  const pedidos = { cantidad: 0 }
  const handler = http.get('/api/jugadores/7/rm', () => {
    pedidos.cantidad++
    return HttpResponse.json(respuesta)
  })
  return { pedidos, handler }
}

// Los activos del catálogo, por nombre.
const conEjercicios = http.get('/api/ejercicios', () =>
  HttpResponse.json([
    { id: 4, nombre: 'Hip thrust', tipo: 'FUERZA', activo: true },
    { id: 3, nombre: 'Press banca', tipo: 'FUERZA', activo: true },
    { id: 1, nombre: 'Sentadilla', tipo: 'FUERZA', activo: true },
  ]),
)

// Dos con "cajón" y "activación", uno con cada palabra y 25 de relleno (T77).
const CATALOGO_BUSCADOR = [
  { id: 101, nombre: 'Salto al cajón (activación)', tipo: 'PLIO', activo: true },
  { id: 102, nombre: 'Activación en cajón bajo', tipo: 'WU', activo: true },
  { id: 103, nombre: 'Salto al cajón', tipo: 'PLIO', activo: true },
  { id: 104, nombre: 'Activación de glúteos', tipo: 'WU', activo: true },
  ...Array.from({ length: 25 }, (_, i) => ({ id: 200 + i, nombre: `Remo ${i + 10}`, tipo: 'P', activo: true })),
]

/** Las opciones de un `Select` de ejercicios (nombre y tipo) después de escribir la búsqueda. */
async function opcionesAlBuscar(combobox: HTMLElement, busqueda: string): Promise<string[]> {
  await userEvent.click(combobox)
  await userEvent.clear(combobox)
  if (busqueda !== '') {
    await userEvent.paste(busqueda)
  }
  const lista = document.getElementById(combobox.getAttribute('aria-controls') ?? '') as HTMLElement
  return within(lista)
    .queryAllByRole('option', { hidden: true })
    .map((opcion) => opcion.textContent ?? '')
}

function renderizar(ruta: string, rutasDelTest: RouteObject[] = rutas) {
  const router = createMemoryRouter(rutasDelTest, { initialEntries: [ruta] })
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
  sessionStorage.clear()
})

describe('login', () => {
  it('un login correcto lleva al inicio con el nombre', async () => {
    servidor.use(
      refreshSinSesion,
      http.post('/api/auth/login', () => respuestaDeToken(TOKEN_ADMIN)),
      usuariosDelAdmin,
    )
    renderizar('/')

    await screen.findByRole('heading', { name: 'Entrar' })
    await userEvent.type(screen.getByLabelText(/Email/), 'ana@ejemplo.com')
    await userEvent.type(screen.getByLabelText(/Contraseña/), 'secreta1234')
    await userEvent.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByRole('heading', { name: 'Usuarios' })).toBeInTheDocument()
  })

  it('un login con 401 muestra el mensaje', async () => {
    servidor.use(
      refreshSinSesion,
      http.post('/api/auth/login', () =>
        HttpResponse.json({ title: 'Unauthorized', status: 401, detail: 'Credenciales inválidas' }, { status: 401 }),
      ),
    )
    renderizar('/login')

    await screen.findByRole('heading', { name: 'Entrar' })
    await userEvent.type(screen.getByLabelText(/Email/), 'ana@ejemplo.com')
    await userEvent.type(screen.getByLabelText(/Contraseña/), 'mala')
    await userEvent.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Email o contraseña incorrectos')
  })
})

describe('nombre de la app', () => {
  // La app se llama Erreme (decisión 102).
  it('el login y el registro muestran "Erreme" arriba del título', async () => {
    servidor.use(refreshSinSesion)
    const router = renderizar('/login')

    await screen.findByRole('heading', { name: 'Entrar' })
    expect(screen.getByText('Erreme')).toBeInTheDocument()

    await router.navigate('/registro')
    await screen.findByRole('heading', { name: 'Registrarse' })
    expect(screen.getByText('Erreme')).toBeInTheDocument()
  })

  it('el encabezado de las páginas con sesión muestra "Erreme"', async () => {
    servidor.use(refreshCon(TOKEN_ADMIN), usuariosDelAdmin)
    renderizar('/')

    await screen.findByRole('heading', { name: 'Usuarios' })
    expect(screen.getByRole('heading', { name: 'Erreme' })).toBeInTheDocument()
  })
})

describe('recuperar la sesión al recargar', () => {
  it('un refresh con 200 entra sin login a la ruta pedida', async () => {
    let refreshes = 0
    servidor.use(
      http.post('/api/auth/refresh', () => {
        refreshes++
        return respuestaDeToken(TOKEN_ADMIN)
      }),
      usuariosDelAdmin,
    )
    const router = renderizar('/usuarios')

    expect(await screen.findByRole('heading', { name: 'Usuarios' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/usuarios')
    expect(refreshes).toBe(1)
  })

  it('un refresh con 401 lleva al login', async () => {
    servidor.use(refreshSinSesion)
    const router = renderizar('/cambiar-password')

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/login')
  })
})

describe('cambio de contraseña', () => {
  it('con el claim, el cambio es obligatorio y después se llega al inicio', async () => {
    servidor.use(
      refreshCon(TOKEN_A_CAMBIAR),
      http.post('/api/yo/password', () => respuestaDeToken(TOKEN_ADMIN)),
      usuariosDelAdmin,
    )
    const router = renderizar('/')

    expect(await screen.findByRole('heading', { name: 'Cambiar contraseña' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/cambiar-password')
    // El menú solo ofrece "Salir".
    expect(screen.queryByRole('link', { name: 'Inicio' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Salir' })).toBeInTheDocument()

    await userEvent.type(screen.getByLabelText(/Contraseña actual/), 'temporal1234')
    await userEvent.type(screen.getByLabelText(/^Contraseña nueva/), 'nueva-secreta')
    await userEvent.type(screen.getByLabelText(/Repetí la contraseña nueva/), 'nueva-secreta')
    await userEvent.click(screen.getByRole('button', { name: 'Cambiar contraseña' }))

    expect(await screen.findByRole('heading', { name: 'Usuarios' })).toBeInTheDocument()
    expect(obtenerToken()).toBe(TOKEN_ADMIN)
  })

  it('una nueva corta o distinta de la repetida da error sin llamar a la API', async () => {
    let cambios = 0
    servidor.use(
      refreshCon(TOKEN_ADMIN),
      http.post('/api/yo/password', () => {
        cambios++
        return respuestaDeToken(TOKEN_ADMIN)
      }),
    )
    renderizar('/cambiar-password')
    await screen.findByRole('heading', { name: 'Cambiar contraseña' })
    const actual = screen.getByLabelText(/Contraseña actual/)
    const nueva = screen.getByLabelText(/^Contraseña nueva/)
    const repetida = screen.getByLabelText(/Repetí la contraseña nueva/)
    const boton = screen.getByRole('button', { name: 'Cambiar contraseña' })

    await userEvent.type(actual, 'temporal1234')
    await userEvent.type(nueva, 'corta')
    await userEvent.type(repetida, 'corta')
    await userEvent.click(boton)
    expect(await screen.findByRole('alert')).toHaveTextContent('al menos 10 caracteres')

    await userEvent.clear(nueva)
    await userEvent.type(nueva, 'nueva-secreta')
    await userEvent.clear(repetida)
    await userEvent.type(repetida, 'otra-secreta')
    await userEvent.click(boton)
    expect(await screen.findByRole('alert')).toHaveTextContent('Las contraseñas nuevas no coinciden')

    expect(cambios).toBe(0)
  })
})

describe('permisos', () => {
  it('una ruta de otro rol lleva a /sin-permiso', async () => {
    servidor.use(refreshCon(TOKEN_JUGADOR))
    const rutasConRol: RouteObject[] = [
      {
        element: <ProveedorSesion />,
        children: [
          {
            element: <RequiereSesion roles={['ADMIN']} />,
            children: [{ path: '/solo-admin', element: <p>Solo para el ADMIN</p> }],
          },
          {
            element: <RequiereSesion />,
            children: [{ path: '/sin-permiso', element: <SinPermiso /> }],
          },
        ],
      },
    ]
    const router = renderizar('/solo-admin', rutasConRol)

    expect(await screen.findByRole('heading', { name: 'No tenés permiso para ver esto' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/sin-permiso')
    expect(screen.queryByText('Solo para el ADMIN')).not.toBeInTheDocument()
  })

  it('una ruta que no existe muestra la página 404', async () => {
    servidor.use(refreshSinSesion)
    renderizar('/no-existe')

    expect(await screen.findByRole('heading', { name: 'Página no encontrada' })).toBeInTheDocument()
  })
})

describe('logout', () => {
  it('el logout borra el token y lleva al login', async () => {
    let logouts = 0
    servidor.use(
      refreshCon(TOKEN_ADMIN),
      usuariosDelAdmin,
      http.post('/api/auth/logout', () => {
        logouts++
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const router = renderizar('/')
    await screen.findByRole('heading', { name: 'Usuarios' })

    await userEvent.click(screen.getByRole('button', { name: 'Salir' }))

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/login')
    expect(obtenerToken()).toBeNull()
    expect(logouts).toBe(1)
  })

  it('el logout manda el endpoint push de este celular y da de baja la suscripción', async () => {
    const suscripcion = { endpoint: 'https://push.ejemplo/abc', unsubscribe: vi.fn(async () => true) }
    Object.defineProperty(navigator, 'serviceWorker', {
      configurable: true,
      value: {
        getRegistration: async () => ({ pushManager: { getSubscription: async () => suscripcion } }),
      },
    })
    let cuerpo: unknown = null
    servidor.use(
      refreshCon(TOKEN_ADMIN),
      usuariosDelAdmin,
      http.post('/api/auth/logout', async ({ request }) => {
        cuerpo = await request.json()
        return new HttpResponse(null, { status: 204 })
      }),
    )
    try {
      renderizar('/')
      await screen.findByRole('heading', { name: 'Usuarios' })

      await userEvent.click(screen.getByRole('button', { name: 'Salir' }))

      expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeInTheDocument()
      expect(cuerpo).toEqual({ endpointPush: 'https://push.ejemplo/abc' })
      expect(suscripcion.unsubscribe).toHaveBeenCalledTimes(1)
    } finally {
      Reflect.deleteProperty(navigator, 'serviceWorker')
    }
  })

  // T108: "Salir" no deja la página abierta para el que entra después.
  const logoutOk = http.post('/api/auth/logout', () => new HttpResponse(null, { status: 204 }))
  const MENSAJE_SIN_PLAN =
    'Todavía no tenés un plan asignado. Cuando tu entrenador te asigne uno, lo vas a ver acá.'

  async function salirYEntrarCon(accessToken: string) {
    servidor.use(http.post('/api/auth/login', () => respuestaDeToken(accessToken)))
    await userEvent.click(screen.getByRole('button', { name: 'Salir' }))
    await screen.findByRole('heading', { name: 'Entrar' })
    await userEvent.type(screen.getByLabelText(/Email/), 'otro@ejemplo.com')
    await userEvent.type(screen.getByLabelText(/Contraseña/), 'secreta1234')
    await userEvent.click(screen.getByRole('button', { name: 'Entrar' }))
  }

  it('tras "Salir" desde /plan?dia=…, un ADMIN entra a su inicio y no a /sin-permiso', async () => {
    servidor.use(refreshCon(TOKEN_JUGADOR), sinPlan, logoutOk, usuariosDelAdmin)
    const router = renderizar('/plan?dia=11')
    await screen.findByText(MENSAJE_SIN_PLAN)

    await salirYEntrarCon(TOKEN_ADMIN)

    expect(await screen.findByRole('heading', { name: 'Usuarios' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/usuarios')
  })

  it('tras "Salir" desde /plan?dia=…, otro jugador entra a su plan sin el día del anterior', async () => {
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      sinPlan,
      logoutOk,
      http.get('/api/jugadores/8/plan', () =>
        HttpResponse.json({ title: 'Not Found', status: 404, detail: 'Sin plan' }, { status: 404 }),
      ),
    )
    const router = renderizar('/plan?dia=11')
    await screen.findByText(MENSAJE_SIN_PLAN)

    await salirYEntrarCon(token({ sub: '8', rol: 'JUGADOR' }))

    await waitFor(() => expect(router.state.location.pathname).toBe('/plan'))
    expect(await screen.findByText(MENSAJE_SIN_PLAN)).toBeInTheDocument()
    expect(router.state.location.search).toBe('')
  })

  it('una sesión vencida vuelve a la ruta pedida al entrar de nuevo', async () => {
    servidor.use(refreshCon(TOKEN_ADMIN), usuariosDelAdmin, http.post('/api/auth/login', () => respuestaDeToken(TOKEN_ADMIN)))
    const router = renderizar('/usuarios?buscar=ana')
    await screen.findByRole('heading', { name: 'Usuarios' })

    act(() => terminarSesion())

    expect(await screen.findByText('Tu sesión terminó, volvé a entrar')).toBeInTheDocument()
    await userEvent.type(screen.getByLabelText(/Email/), 'ana@ejemplo.com')
    await userEvent.type(screen.getByLabelText(/Contraseña/), 'secreta1234')
    await userEvent.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByRole('heading', { name: 'Usuarios' })).toBeInTheDocument()
    expect(router.state.location.pathname + router.state.location.search).toBe('/usuarios?buscar=ana')
  })
})

describe('registro con código', () => {
  const CODIGO = 'ABCD234567'

  /** Completa el formulario; el código ya puede venir del link. */
  async function completar(datos: { password?: string; repetida?: string; codigo?: string } = {}) {
    await userEvent.type(screen.getByLabelText(/Nombre/), 'Ana')
    await userEvent.type(screen.getByLabelText(/Apellido/), 'Pérez')
    await userEvent.type(screen.getByLabelText(/Email/), 'ana@ejemplo.com')
    await userEvent.type(screen.getByLabelText(/^Contraseña/), datos.password ?? 'secreta1234')
    await userEvent.type(screen.getByLabelText(/Repetí la contraseña/), datos.repetida ?? datos.password ?? 'secreta1234')
    if (datos.codigo !== undefined) {
      await userEvent.type(screen.getByLabelText(/Código de invitación/), datos.codigo)
    }
    await userEvent.click(screen.getByRole('button', { name: 'Registrarse' }))
  }

  const registroNoEsperado = (contador: { pedidos: number }) =>
    http.post('/api/registro', () => {
      contador.pedidos++
      return HttpResponse.json({ id: 7 }, { status: 201 })
    })

  it('el código del link se precarga sin espacios y en mayúsculas', async () => {
    servidor.use(refreshSinSesion)
    renderizar('/registro?codigo=abcd%20234567')

    await screen.findByRole('heading', { name: 'Registrarse' })
    expect(screen.getByLabelText(/Código de invitación/)).toHaveValue(CODIGO)
  })

  it('el login lleva al registro', async () => {
    servidor.use(refreshSinSesion)
    const router = renderizar('/login')

    await userEvent.click(await screen.findByRole('link', { name: 'Registrate' }))

    expect(await screen.findByRole('heading', { name: 'Registrarse' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/registro')
  })

  it('un registro correcto entra solo y llega a su plan', async () => {
    let cuerpo: unknown
    servidor.use(
      refreshSinSesion,
      http.post('/api/registro', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json(
          { id: 7, nombre: 'Ana', apellido: 'Pérez', email: 'ana@ejemplo.com', rol: 'JUGADOR' },
          { status: 201 },
        )
      }),
      http.post('/api/auth/login', () => respuestaDeToken(TOKEN_JUGADOR)),
      sinPlan,
    )
    const router = renderizar(`/registro?codigo=${CODIGO}`)
    await screen.findByRole('heading', { name: 'Registrarse' })

    await completar()

    expect(await screen.findByText(/Todavía no tenés un plan asignado/)).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/plan')
    expect(cuerpo).toEqual({
      nombre: 'Ana',
      apellido: 'Pérez',
      email: 'ana@ejemplo.com',
      password: 'secreta1234',
      codigo: CODIGO,
    })
  })

  it('si el login después del registro falla, va al login con el aviso', async () => {
    servidor.use(
      refreshSinSesion,
      http.post('/api/registro', () => HttpResponse.json({ id: 7 }, { status: 201 })),
      http.post('/api/auth/login', () => HttpResponse.json(NO_AUTORIZADO, { status: 401 })),
    )
    const router = renderizar(`/registro?codigo=${CODIGO}`)
    await screen.findByRole('heading', { name: 'Registrarse' })

    await completar()

    expect(await screen.findByText('Tu cuenta se creó, ya podés entrar')).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/login')
  })

  it('un código inválido (400) muestra el mensaje de la API', async () => {
    servidor.use(
      refreshSinSesion,
      http.post('/api/registro', () =>
        HttpResponse.json(
          { title: 'Bad Request', status: 400, detail: 'El código de invitación no es válido' },
          { status: 400 },
        ),
      ),
    )
    renderizar('/registro')
    await screen.findByRole('heading', { name: 'Registrarse' })

    await completar({ codigo: 'zzzz999999' })

    expect(await screen.findByRole('alert')).toHaveTextContent('El código de invitación no es válido')
  })

  it('un email repetido (409) muestra el aviso en el email con un link al login', async () => {
    servidor.use(
      refreshSinSesion,
      http.post('/api/registro', () =>
        HttpResponse.json({ title: 'Conflict', status: 409, detail: 'El email ya está registrado' }, { status: 409 }),
      ),
    )
    renderizar(`/registro?codigo=${CODIGO}`)
    await screen.findByRole('heading', { name: 'Registrarse' })

    await completar()

    expect(await screen.findByText(/Ya hay una cuenta con ese email/)).toBeInTheDocument()
    expect(screen.getByLabelText(/Email/)).toHaveAttribute('aria-invalid', 'true')
    expect(screen.getByRole('link', { name: 'Entrar' })).toHaveAttribute('href', '/login')
  })

  it('contraseñas cortas o distintas no llaman a la API', async () => {
    const contador = { pedidos: 0 }
    servidor.use(refreshSinSesion, registroNoEsperado(contador))
    renderizar(`/registro?codigo=${CODIGO}`)
    await screen.findByRole('heading', { name: 'Registrarse' })

    await completar({ password: 'corta' })
    expect(await screen.findByRole('alert')).toHaveTextContent('al menos 10 caracteres')

    const password = screen.getByLabelText(/^Contraseña/)
    const repetida = screen.getByLabelText(/Repetí la contraseña/)
    await userEvent.clear(password)
    await userEvent.type(password, 'secreta1234')
    await userEvent.clear(repetida)
    await userEvent.type(repetida, 'otra-secreta')
    await userEvent.click(screen.getByRole('button', { name: 'Registrarse' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Las contraseñas no coinciden')

    expect(contador.pedidos).toBe(0)
  })

  it('un campo vacío no llama a la API', async () => {
    const contador = { pedidos: 0 }
    servidor.use(refreshSinSesion, registroNoEsperado(contador))
    renderizar('/registro')
    await screen.findByRole('heading', { name: 'Registrarse' })

    await completar()

    expect(await screen.findByRole('alert')).toHaveTextContent('Completá todos los campos')
    expect(contador.pedidos).toBe(0)
  })

  it('con una sesión activa va al inicio', async () => {
    servidor.use(refreshCon(TOKEN_ADMIN), usuariosDelAdmin)
    const router = renderizar(`/registro?codigo=${CODIGO}`)

    expect(await screen.findByRole('heading', { name: 'Usuarios' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/usuarios')
  })
})

describe('plan del jugador', () => {
  type Serie = Record<string, unknown>

  function serie(id: number, datos: Serie): Serie {
    return { id, orden: id, hecha: false, ...datos }
  }

  // Semana 1: lun 30/11 Piernas y mié 2/12 Torso (movido del mar 1/12 por el entrenador).
  // Semana 2: lun 7/12 Piernas y mié 9/12 Torso, sin ejercicios.
  const PLAN = {
    id: 1,
    jugadorId: 7,
    nombre: 'Fuerza de base',
    fechaInicio: '2026-11-30',
    activo: true,
    semanas: [
      {
        id: 2,
        numero: 2,
        dias: [
          { id: 22, numero: 2, nombre: 'Torso', fechaOriginal: '2026-12-09', fechaActual: '2026-12-09', ejercicios: [] },
          { id: 21, numero: 1, nombre: 'Piernas', fechaOriginal: '2026-12-07', fechaActual: '2026-12-07', ejercicios: [] },
        ],
      },
      {
        id: 1,
        numero: 1,
        dias: [
          {
            id: 12,
            numero: 2,
            nombre: 'Torso',
            fechaOriginal: '2026-12-01',
            fechaActual: '2026-12-02',
            movidoPorEntrenador: true,
            ejercicios: [
              {
                id: 120,
                orden: 1,
                ejercicioId: 3,
                ejercicioNombre: 'Press banca',
                series: [serie(1201, { tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 40 })],
              },
            ],
          },
          {
            id: 11,
            numero: 1,
            nombre: 'Piernas',
            fechaOriginal: '2026-11-30',
            fechaActual: '2026-11-30',
            movidoPorEntrenador: false,
            ejercicios: [
              {
                id: 110,
                orden: 1,
                ejercicioId: 1,
                ejercicioNombre: 'Sentadilla',
                observacion: 'Bajar controlado',
                series: [
                  serie(1101, {
                    tipoCarga: 'PORCENTAJE_RM',
                    repeticiones: 5,
                    porcentaje: 75,
                    ejercicioBaseId: 1,
                    ejercicioBaseNombre: 'Sentadilla',
                    kilos: 82.5,
                    hecha: true,
                    // Cargado el lun 30/11 a las 11:00 de Buenos Aires: se edita hasta el lun 7/12.
                    resultado: { id: 9, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 80, repeticiones: 5 },
                  }),
                  serie(1102, {
                    tipoCarga: 'PORCENTAJE_RM',
                    repeticiones: 5,
                    repeticionesParte2: 3,
                    porcentaje: 80,
                    ejercicioBaseId: 1,
                    ejercicioBaseNombre: 'Sentadilla',
                    kilos: 88,
                  }),
                ],
              },
              {
                id: 111,
                orden: 2,
                ejercicioId: 2,
                ejercicioNombre: 'Sentadilla búlgara',
                series: [
                  serie(1111, {
                    tipoCarga: 'PORCENTAJE_RM',
                    repeticiones: 6,
                    porcentaje: 60,
                    ejercicioBaseId: 1,
                    ejercicioBaseNombre: 'Sentadilla',
                    kilos: 66,
                  }),
                ],
              },
              {
                id: 112,
                orden: 3,
                ejercicioId: 4,
                ejercicioNombre: 'Hip thrust',
                series: [
                  serie(1121, {
                    tipoCarga: 'PORCENTAJE_RM',
                    repeticiones: 10,
                    porcentaje: 72.5,
                    ejercicioBaseId: 4,
                    ejercicioBaseNombre: 'Hip thrust',
                    kilos: null,
                  }),
                ],
              },
              {
                id: 113,
                orden: 4,
                ejercicioId: 5,
                ejercicioNombre: 'Peso muerto',
                series: [serie(1131, { tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 60 })],
              },
              {
                id: 114,
                orden: 5,
                ejercicioId: 6,
                ejercicioNombre: 'Plancha',
                series: [serie(1141, { tipoCarga: 'SIN_CARGA', segundos: 30 })],
              },
            ],
          },
        ],
      },
    ],
  }

  const conPlan = http.get('/api/jugadores/7/plan', () => HttpResponse.json(PLAN))

  function jugadorConRpe(rpe: boolean) {
    return http.get('/api/jugadores/7', () =>
      HttpResponse.json({
        id: 7,
        nombre: 'Ana',
        email: 'ana@ejemplo.com',
        rol: 'JUGADOR',
        activo: true,
        funciones: { pesoCorporal: false, rpe, clips: false },
      }),
    )
  }

  /** Fija "ahora" sin tocar los timers (MSW y Testing Library los usan). */
  function ahora(instante: string) {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(instante))
  }

  beforeEach(() => {
    servidor.use(jugadorConRpe(false))
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  /** La tarjeta de un ejercicio. */
  function tarjeta(ejercicio: string): HTMLElement {
    return screen.getByRole('heading', { name: ejercicio }).closest('.mantine-Card-root') as HTMLElement
  }

  /** Abre un ejercicio suelto si está cerrado. */
  async function abrirEjercicio(ejercicio: string) {
    const boton = screen.getByRole('button', { name: ejercicio })
    if (boton.getAttribute('aria-expanded') === 'false') {
      await userEvent.click(boton)
    }
  }

  /** La fila de una serie: la tabla del ejercicio, fila n (1 = la primera serie). */
  function fila(ejercicio: string, n: number): HTMLElement {
    return within(tarjeta(ejercicio)).getAllByRole('row')[n]
  }

  it('al JUGADOR, "/" lo lleva a /plan y el menú tiene "Mi plan" sin "Inicio"', async () => {
    ahora('2026-11-30T15:00:00Z')
    servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
    const router = renderizar('/')

    expect(await screen.findByRole('heading', { name: 'Fuerza de base' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/plan')
    expect(screen.getByRole('link', { name: 'Mi plan' })).toHaveAttribute('href', '/plan')
    expect(screen.queryByRole('link', { name: 'Inicio' })).not.toBeInTheDocument()
  })

  it('los otros roles no tienen "Mi plan" ni pueden entrar a /plan', async () => {
    servidor.use(refreshCon(TOKEN_ADMIN), usuariosDelAdmin)
    const router = renderizar('/')

    expect(await screen.findByRole('heading', { name: 'Usuarios' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Usuarios' })).toHaveAttribute('href', '/usuarios')
    expect(screen.queryByRole('link', { name: 'Mi plan' })).not.toBeInTheDocument()

    await router.navigate('/plan')
    expect(await screen.findByRole('heading', { name: 'No tenés permiso para ver esto' })).toBeInTheDocument()
  })

  it('no abre ningún día: muestra la semana de hoy en Buenos Aires (aunque en UTC ya sea mañana)', async () => {
    // 01:00 UTC del 1/12 son las 22:00 del 30/11 en Buenos Aires.
    ahora('2026-12-01T01:00:00Z')
    servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
    const router = renderizar('/plan')

    const hoy = await screen.findByRole('button', { name: /lun 30\/11 · Piernas.*Hoy/ })
    expect(hoy).toHaveAttribute('aria-pressed', 'false')
    expect(screen.getByRole('button', { name: /mié 2\/12 · Torso.*Pendiente/ })).toBeInTheDocument()
    expect(screen.getByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'lun 30/11 · Piernas' })).not.toBeInTheDocument()
    expect(screen.queryByText(/Hoy no tenés entrenamiento/)).not.toBeInTheDocument()
    expect(screen.getByRole('radio', { name: 'Sem 1' })).toBeChecked()

    await userEvent.click(hoy)
    expect(await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })).toBeInTheDocument()
    expect(router.state.location.search).toBe('?dia=11')
    expect(screen.queryByText('Elegí un día para ver sus ejercicios.')).not.toBeInTheDocument()
  })

  it('sin entrenamiento hoy, avisa cuál es el próximo sin abrirlo', async () => {
    ahora('2026-12-01T15:00:00Z')
    servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
    renderizar('/plan')

    expect(await screen.findByText('Hoy no tenés entrenamiento. El próximo es el mié 2/12')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'mié 2/12 · Torso' })).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: /mié 2\/12 · Torso/ }))
    expect(await screen.findByRole('heading', { name: 'mié 2/12 · Torso' })).toBeInTheDocument()
    expect(screen.queryByText(/Hoy no tenés entrenamiento/)).not.toBeInTheDocument()
    expect(screen.getByText('Movido del mar 1/12')).toBeInTheDocument()
    expect(screen.getByText('Movido por tu entrenador')).toBeInTheDocument()
  })

  it('con el plan terminado, muestra la última semana sin abrir un día', async () => {
    ahora('2026-12-20T15:00:00Z')
    servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
    renderizar('/plan?dia=22')

    expect(await screen.findByRole('heading', { name: 'mié 9/12 · Torso' })).toBeInTheDocument()
    expect(screen.getByRole('radio', { name: 'Sem 2' })).toBeChecked()
    expect(screen.getByText('Este día no tiene ejercicios.')).toBeInTheDocument()
    expect(screen.queryByText(/Hoy no tenés entrenamiento/)).not.toBeInTheDocument()
  })

  it('con el plan terminado y sin ?dia=, se ve la última semana', async () => {
    ahora('2026-12-20T15:00:00Z')
    servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
    renderizar('/plan')

    expect(await screen.findByRole('radio', { name: 'Sem 2' })).toBeChecked()
    expect(screen.getByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()
  })

  it('muestra los kilos en %, fijos y sin carga, y la serie hecha', async () => {
    ahora('2026-11-30T15:00:00Z')
    servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
    renderizar('/plan?dia=11')
    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

    expect(screen.getByText('Bajar controlado')).toBeInTheDocument()
    await abrirEjercicio('Sentadilla')
    await abrirEjercicio('Sentadilla búlgara')
    await abrirEjercicio('Peso muerto')
    await abrirEjercicio('Plancha')
    // En % con kilos: los kilos, con el % al lado; hecha, con su resultado.
    expect(fila('Sentadilla', 1)).toHaveTextContent('1✓582,5 kg (75 %)Hecho: 80 kg × 5')
    expect(fila('Sentadilla', 2)).toHaveTextContent('25 + 388 kg (80 %)')
    expect(fila('Sentadilla', 2)).not.toHaveTextContent('✓')
    // En % de otro ejercicio.
    expect(fila('Sentadilla búlgara', 1)).toHaveTextContent('66 kg (60 % de Sentadilla)')
    // Kilos fijos y sin carga.
    // Las pendientes de hoy tienen el botón "Hecho" al final (decisión 132).
    expect(fila('Peso muerto', 1)).toHaveTextContent(/^1560 kgHecho$/)
    expect(fila('Plancha', 1)).toHaveTextContent(/^130 sHecho$/)
  })

  it('muestra cada bloque de ejercicios combinados en un recuadro', async () => {
    ahora('2026-11-30T15:00:00Z')
    const conBloques = structuredClone(PLAN)
    type ConBloque = { id: number; combinadoConAnterior?: boolean }
    for (const semana of conBloques.semanas as { dias: { ejercicios: ConBloque[] }[] }[]) {
      for (const ejercicio of semana.dias.flatMap((d) => d.ejercicios)) {
        if (ejercicio.id === 111 || ejercicio.id === 114) {
          ejercicio.combinadoConAnterior = true
        }
      }
    }
    servidor.use(refreshCon(TOKEN_JUGADOR), http.get('/api/jugadores/7/plan', () => HttpResponse.json(conBloques)))
    renderizar('/plan?dia=11')
    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

    const recuadros = screen.getAllByRole('group', { name: 'Ejercicios combinados' })
    expect(
      recuadros.map((recuadro) =>
        within(recuadro)
          .getAllByRole('heading', { level: 3 })
          .map((titulo) => titulo.textContent),
      ),
    ).toEqual([
      ['Sentadilla', 'Sentadilla búlgara'],
      ['Peso muerto', 'Plancha'],
    ])
    const recuadroHipThrust = screen.getByRole('heading', { name: 'Hip thrust' }).closest('[aria-label="Ejercicio individual"]') as HTMLElement
    expect(recuadroHipThrust).not.toBeNull()
    expect(within(recuadroHipThrust).getByText('Individual')).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Hip thrust' }).closest('[aria-label="Ejercicios combinados"]')).toBeNull()
  })

  it('en % sin RM, muestra el % y un aviso por ejercicio', async () => {
    ahora('2026-11-30T15:00:00Z')
    servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
    renderizar('/plan?dia=11')
    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

    expect(screen.getByText('Cargá tu RM de Hip thrust para ver los kilos')).toBeInTheDocument()
    expect(screen.getAllByText(/^Cargá tu RM/)).toHaveLength(1)
    await abrirEjercicio('Hip thrust')
    expect(fila('Hip thrust', 1)).toHaveTextContent(/^11072,5 %$/)
  })

  it('el aviso sin RM lleva al alta de su RM con el ejercicio elegido', async () => {
    ahora('2026-11-30T15:00:00Z')
    servidor.use(refreshCon(TOKEN_JUGADOR), conPlan, rmsContados().handler, conEjercicios)
    const router = renderizar('/plan?dia=11')
    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

    await userEvent.click(screen.getByRole('link', { name: 'Cargá tu RM de Hip thrust para ver los kilos' }))

    expect(await screen.findByRole('heading', { name: 'Mis RM' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/rm')
    expect(router.state.location.search).toBe('?cargar=4')
    const cajon = await screen.findByRole('dialog', { name: 'Cargar RM' })
    await waitFor(() => expect(within(cajon).getByRole('combobox', { name: /Ejercicio/ })).toHaveValue('Hip thrust'))
  })

  it('con kilosEstimados muestra "estimado", el aviso con link a /rm y habilita "Hecho" rápido', async () => {
    ahora('2026-11-30T15:00:00Z')
    const conEstimado = structuredClone(PLAN)
    ;(conEstimado.semanas[1].dias[1].ejercicios as unknown[]).push({
      id: 115,
      orden: 5,
      ejercicioId: 8,
      ejercicioNombre: 'Sentadilla frontal',
      series: [
        {
          id: 1151,
          orden: 1,
          tipoCarga: 'PORCENTAJE_RM',
          repeticiones: 5,
          porcentaje: 75,
          ejercicioBaseId: 8,
          ejercicioBaseNombre: 'Sentadilla frontal',
          kilos: 60,
          kilosEstimados: true,
          hecha: false,
          resultado: null,
        },
      ],
    })
    const enviados: unknown[] = []
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      http.get('/api/jugadores/7/plan', () => HttpResponse.json(conEstimado)),
      http.post('/api/jugadores/7/planes/1/series/:serieId/resultado', async ({ request, params }) => {
        const cuerpo = (await request.json()) as Record<string, unknown>
        enviados.push({ serieId: params.serieId, ...cuerpo })
        return HttpResponse.json({ id: 91, serieId: Number(params.serieId), ...cuerpo, rmActualizado: false }, { status: 201 })
      }),
    )
    renderizar('/plan?dia=11')
    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

    const link = screen.getByRole('link', { name: 'Kilos estimados: cargá tu RM de Sentadilla frontal' })
    expect(link).toHaveAttribute('href', '/rm?cargar=8')
    await abrirEjercicio('Sentadilla frontal')
    expect(fila('Sentadilla frontal', 1)).toHaveTextContent(/60 kg \(75 %, estimado\)/)

    await userEvent.click(screen.getByRole('button', { name: 'Marcar hecha la serie 1 de Sentadilla frontal' }))
    await waitFor(() => expect(enviados).toEqual([{ serieId: '1151', peso: 60, repeticiones: 5 }]))
  })

  it('el día elegido queda en ?dia= y cambiar de semana no abre ningún día', async () => {
    ahora('2026-11-30T15:00:00Z')
    servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
    const router = renderizar('/plan?dia=12')

    expect(await screen.findByRole('heading', { name: 'mié 2/12 · Torso' })).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: /lun 30\/11 · Piernas/ }))
    expect(await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })).toBeInTheDocument()
    expect(router.state.location.search).toBe('?dia=11')

    await userEvent.click(screen.getByRole('radio', { name: 'Sem 2' }))
    expect(await screen.findByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'lun 30/11 · Piernas' })).not.toBeInTheDocument()
    expect(router.state.location.search).toBe('?semana=2')

    await userEvent.click(screen.getByRole('button', { name: /lun 7\/12 · Piernas/ }))
    expect(await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' })).toBeInTheDocument()
    expect(router.state.location.search).toBe('?dia=21')
  })

  /** Toca dos veces el lun 7/12 (semana 2, no la de hoy): lo abre y lo cierra en la misma semana (decisión 141). */
  async function abrirYCerrarElDia(router: ReturnType<typeof renderizar>, conPlanDelEntrenador: string) {
    const lunes = () => screen.getByRole('button', { name: /lun 7\/12 · Piernas/ })
    await userEvent.click(lunes())
    expect(await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' })).toBeInTheDocument()
    expect(router.state.location.search).toBe(`?${conPlanDelEntrenador}dia=21`)
    expect(lunes()).toHaveAttribute('aria-pressed', 'true')

    // Otro día con uno abierto sigue cambiando de día.
    await userEvent.click(screen.getByRole('button', { name: /mié 9\/12 · Torso/ }))
    expect(await screen.findByRole('heading', { name: 'mié 9/12 · Torso' })).toBeInTheDocument()
    expect(router.state.location.search).toBe(`?${conPlanDelEntrenador}dia=22`)

    await userEvent.click(lunes())
    expect(await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' })).toBeInTheDocument()
    await userEvent.click(lunes())
    expect(await screen.findByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'lun 7/12 · Piernas' })).not.toBeInTheDocument()
    expect(lunes()).toHaveAttribute('aria-pressed', 'false')
    expect(screen.getByRole('radio', { name: 'Sem 2' })).toBeChecked()
    expect(router.state.location.search).toBe(`?${conPlanDelEntrenador}semana=2`)
  }

  it('tocar el día abierto lo cierra y se queda en su semana', async () => {
    ahora('2026-11-30T15:00:00Z')
    servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
    const router = renderizar('/plan')
    await userEvent.click(await screen.findByRole('radio', { name: 'Sem 2' }))

    await abrirYCerrarElDia(router, '')
    expect(screen.queryByText(/Hoy no tenés entrenamiento/)).not.toBeInTheDocument()
  })

  it('en el plan de un jugador del entrenador, tocar el día abierto lo cierra y conserva ?plan=', async () => {
    ahora('2026-11-30T15:00:00Z')
    servidor.use(
      refreshCon(TOKEN_ENTRENADOR),
      http.get('/api/jugadores/7/planes', () =>
        HttpResponse.json([
          { id: 1, jugadorId: 7, nombre: 'Fuerza de base', fechaInicio: '2026-11-30', activo: true, semanas: 2 },
        ]),
      ),
      http.get('/api/jugadores/7/planes/1', () => HttpResponse.json(PLAN)),
    )
    const router = renderizar('/jugadores/7/plan?plan=1')
    // La página baja en su propio chunk (decisión 119).
    await userEvent.click(await screen.findByRole('radio', { name: 'Sem 2' }, { timeout: 5000 }))

    await abrirYCerrarElDia(router, 'plan=1&')
  })

  /** El plan PLAN como único plan del jugador 7, para la vista del entrenador. */
  const planDelEntrenador = [
    http.get('/api/jugadores/7/planes', () =>
      HttpResponse.json([
        { id: 1, jugadorId: 7, nombre: 'Fuerza de base', fechaInicio: '2026-11-30', activo: true, semanas: 2 },
      ]),
    ),
    http.get('/api/jugadores/7/planes/1', () => HttpResponse.json(PLAN)),
  ]

  describe('volver al mismo lugar (decisión 142)', () => {
    const scrollYOriginal = Object.getOwnPropertyDescriptor(window, 'scrollY')

    afterEach(() => {
      sessionStorage.clear()
      vi.restoreAllMocks()
      if (scrollYOriginal !== undefined) {
        Object.defineProperty(window, 'scrollY', scrollYOriginal)
      }
    })

    it('al recargar /plan con ?semana= se ve esa semana sin abrir un día', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
      renderizar('/plan?semana=2')

      expect(await screen.findByRole('radio', { name: 'Sem 2' })).toBeChecked()
      expect(screen.getByRole('button', { name: /lun 7\/12 · Piernas/ })).toHaveAttribute('aria-pressed', 'false')
      expect(screen.getByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()
    })

    it('al recargar el plan del entrenador con ?semana= se ve esa semana sin abrir un día', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_ENTRENADOR), ...planDelEntrenador)
      renderizar('/jugadores/7/plan?plan=1&semana=2')

      expect(await screen.findByRole('radio', { name: 'Sem 2' }, { timeout: 5000 })).toBeChecked()
      expect(screen.getByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()
    })

    for (const { ruta, conPlanDeLaRuta, pathname } of [
      { ruta: '/plan?dia=21', conPlanDeLaRuta: 'jugador', pathname: '/plan' },
      { ruta: '/jugadores/7/plan?plan=1&dia=21', conPlanDeLaRuta: 'entrenador', pathname: '/jugadores/7/plan' },
    ]) {
      it(`en ${pathname}, recargar con un día abierto vuelve a la misma posición cuando el plan cargó y la guarda al bajar`, async () => {
        ahora('2026-11-30T15:00:00Z')
        servidor.use(
          ...(conPlanDeLaRuta === 'jugador'
            ? [refreshCon(TOKEN_JUGADOR), conPlan]
            : [refreshCon(TOKEN_ENTRENADOR), ...planDelEntrenador]),
        )
        sessionStorage.setItem(`posicion:${pathname}`, '640')
        // Al volver a la posición, el día ya tiene que estar a la vista (si no, la página arrancaría arriba).
        const conElDia: boolean[] = []
        const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => {
          conElDia.push(screen.queryByRole('heading', { name: 'lun 7/12 · Piernas' }) !== null)
        })
        renderizar(ruta)

        expect(await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' }, { timeout: 5000 })).toBeInTheDocument()
        expect(screen.getByRole('radio', { name: 'Sem 2' })).toBeChecked()
        expect(scrollTo).toHaveBeenCalledWith(0, 640)
        expect(conElDia).toEqual([true])

        Object.defineProperty(window, 'scrollY', { value: 900, configurable: true })
        fireEvent.scroll(window)
        expect(sessionStorage.getItem(`posicion:${pathname}`)).toBe('900')
      })
    }

    it('sin posición guardada no mueve la pantalla', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
      const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => {})
      renderizar('/plan?dia=21')

      expect(await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' })).toBeInTheDocument()
      expect(scrollTo).not.toHaveBeenCalled()
    })
  })

  describe('volver a la semana y al día en Mi plan (decisión 149)', () => {
    const scrollYOriginal = Object.getOwnPropertyDescriptor(window, 'scrollY')

    afterEach(() => {
      vi.restoreAllMocks()
      if (scrollYOriginal !== undefined) {
        Object.defineProperty(window, 'scrollY', scrollYOriginal)
      }
    })

    it('abrir un día en /plan, ir a otra página y volver desde "Mi plan" deja la misma semana y el mismo día', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan, rmsContados().handler)
      const router = renderizar('/plan')

      await userEvent.click(await screen.findByRole('radio', { name: 'Sem 2' }))
      await userEvent.click(screen.getByRole('button', { name: /lun 7\/12 · Piernas/ }))
      expect(await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' })).toBeInTheDocument()

      await userEvent.click(screen.getByRole('link', { name: 'Mis RM' }))
      expect(await screen.findByRole('heading', { name: 'Mis RM' })).toBeInTheDocument()

      await userEvent.click(screen.getByRole('link', { name: 'Mi plan' }))
      expect(await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' })).toBeInTheDocument()
      expect(screen.getByRole('radio', { name: 'Sem 2' })).toBeChecked()
      expect(router.state.location.search).toBe('?dia=21')
    })

    it('cambiar de semana sin abrir un día y volver desde "Mi plan" deja esa semana sin abrir un día', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan, rmsContados().handler)
      const router = renderizar('/plan')

      await userEvent.click(await screen.findByRole('radio', { name: 'Sem 2' }))
      expect(await screen.findByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()

      await userEvent.click(screen.getByRole('link', { name: 'Mis RM' }))
      expect(await screen.findByRole('heading', { name: 'Mis RM' })).toBeInTheDocument()

      await userEvent.click(screen.getByRole('link', { name: 'Mi plan' }))
      expect(await screen.findByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()
      expect(screen.getByRole('radio', { name: 'Sem 2' })).toBeChecked()
      expect(screen.queryByRole('heading', { name: 'lun 7/12 · Piernas' })).not.toBeInTheDocument()
      expect(router.state.location.search).toBe('?semana=2')
    })

    it('cerrar el día abierto y volver a /plan sin parámetros no lo abre', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan, rmsContados().handler)
      const router = renderizar('/plan')

      await userEvent.click(await screen.findByRole('radio', { name: 'Sem 2' }))
      const lunes = () => screen.getByRole('button', { name: /lun 7\/12 · Piernas/ })
      await userEvent.click(lunes())
      expect(await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' })).toBeInTheDocument()

      // Tocar el día abierto lo cierra y borra el día guardado.
      await userEvent.click(lunes())
      expect(await screen.findByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()

      await userEvent.click(screen.getByRole('link', { name: 'Mis RM' }))
      expect(await screen.findByRole('heading', { name: 'Mis RM' })).toBeInTheDocument()

      await userEvent.click(screen.getByRole('link', { name: 'Mi plan' }))
      expect(await screen.findByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()
      expect(screen.getByRole('radio', { name: 'Sem 2' })).toBeChecked()
      expect(screen.queryByRole('heading', { name: 'lun 7/12 · Piernas' })).not.toBeInTheDocument()
      expect(router.state.location.search).toBe('?semana=2')
    })

    it('al volver desde "Mi plan" con un día y posición guardados, recupera la posición con el día abierto', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan, rmsContados().handler)
      renderizar('/plan')

      await userEvent.click(await screen.findByRole('radio', { name: 'Sem 2' }))
      await userEvent.click(screen.getByRole('button', { name: /lun 7\/12 · Piernas/ }))
      expect(await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' })).toBeInTheDocument()

      Object.defineProperty(window, 'scrollY', { value: 640, configurable: true })
      fireEvent.scroll(window)

      await userEvent.click(screen.getByRole('link', { name: 'Mis RM' }))
      expect(await screen.findByRole('heading', { name: 'Mis RM' })).toBeInTheDocument()

      const conElDia: boolean[] = []
      const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => {
        conElDia.push(screen.queryByRole('heading', { name: 'lun 7/12 · Piernas' }) !== null)
      })
      await userEvent.click(screen.getByRole('link', { name: 'Mi plan' }))

      expect(await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' })).toBeInTheDocument()
      expect(scrollTo).toHaveBeenCalledWith(0, 640)
      expect(conElDia).toEqual([true])
    })

    it('entrar con ?semana= o ?dia= explícitos pisa lo guardado en la pestaña', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
      renderizar('/plan?dia=21')
      expect(await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' })).toBeInTheDocument()

      cleanup()
      renderizar('/plan?semana=1')
      expect(await screen.findByRole('radio', { name: 'Sem 1' })).toBeChecked()
      expect(screen.getByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()

      cleanup()
      renderizar('/plan')
      expect(await screen.findByRole('radio', { name: 'Sem 1' })).toBeChecked()
      expect(screen.queryByRole('heading', { name: 'lun 7/12 · Piernas' })).not.toBeInTheDocument()
      expect(screen.getByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()
    })
  })

  it('un día con todas las series hechas se marca completo y uno empezado muestra hechas/total', async () => {
    ahora('2026-11-30T15:00:00Z')
    const torsoHecho = structuredClone(PLAN)
    const serieTorso = torsoHecho.semanas[1].dias[0].ejercicios[0].series[0]
    Object.assign(serieTorso, { hecha: true, resultado: { id: 8, peso: 40, repeticiones: 8 } })
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      http.get('/api/jugadores/7/plan', () => HttpResponse.json(torsoHecho)),
    )
    renderizar('/plan')

    expect(await screen.findByRole('button', { name: /mié 2\/12 · Torso.*Completo/ })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /lun 30\/11 · Piernas.*1\/6/ })).toBeInTheDocument()
  })

  it('sin plan activo (404) muestra el mensaje, sin error', async () => {
    servidor.use(refreshCon(TOKEN_JUGADOR), sinPlan)
    renderizar('/plan')

    expect(
      await screen.findByText(
        'Todavía no tenés un plan asignado. Cuando tu entrenador te asigne uno, lo vas a ver acá.',
      ),
    ).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /plan/i })).not.toBeInTheDocument()
  })

  it('otro error muestra el detalle de la API', async () => {
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      http.get('/api/jugadores/7/plan', () =>
        HttpResponse.json({ title: 'Forbidden', status: 403, detail: 'No podés ver este plan' }, { status: 403 }),
      ),
    )
    renderizar('/plan')

    expect(await screen.findByRole('alert')).toHaveTextContent('No podés ver este plan')
  })

  it('muestra ▶ en ejercicios con video y recién carga el iframe al tocar el botón', async () => {
    ahora('2026-11-30T15:00:00Z')
    const conVideo = structuredClone(PLAN)
    ;(conVideo.semanas[1].dias[1].ejercicios[0] as Record<string, unknown>).ejercicioVideo =
      'https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=5&end=30'
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      http.get('/api/jugadores/7/plan', () => HttpResponse.json(conVideo)),
    )
    renderizar('/plan?dia=11')

    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
    expect(document.querySelector('iframe')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Ver video de Sentadilla búlgara' })).not.toBeInTheDocument()

    const sentadilla = tarjeta('Sentadilla')
    await userEvent.click(screen.getByRole('button', { name: 'Ver video de Sentadilla' }))
    expect(screen.getByRole('button', { name: 'Sentadilla' })).toHaveAttribute('aria-expanded', 'false')
    expect(within(sentadilla).queryByRole('table')).not.toBeInTheDocument()
    const modal = await screen.findByRole('dialog', { name: 'Sentadilla' })
    expect(within(modal).getByTitle('Video de Sentadilla')).toHaveAttribute(
      'src',
      'https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?start=5&end=30',
    )
  })
  it('cada ejercicio suelto arranca cerrado con su resumen y estado, y se abre y cierra al tocarlo (decisión 152)', async () => {
    ahora('2026-11-30T15:00:00Z')
    const conCompleto = structuredClone(PLAN)
    ;(conCompleto.semanas[1].dias[1].ejercicios[3].series[0] as Record<string, unknown>).hecha = true
    servidor.use(refreshCon(TOKEN_JUGADOR), http.get('/api/jugadores/7/plan', () => HttpResponse.json(conCompleto)))
    renderizar('/plan?dia=11')
    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

    expect(screen.queryByRole('table')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Ejercicio hecho' })).not.toBeInTheDocument()

    const sentadilla = tarjeta('Sentadilla')
    expect(within(sentadilla).getByText('5x75% 5+3 80%')).toBeInTheDocument()
    expect(within(sentadilla).getByText('1/2')).toBeInTheDocument()
    expect(within(sentadilla).getByText('Bajar controlado')).toBeInTheDocument()

    expect(within(tarjeta('Sentadilla búlgara')).getByText('6x60%')).toBeInTheDocument()
    expect(within(tarjeta('Sentadilla búlgara')).getByText('0/1')).toBeInTheDocument()
    expect(within(tarjeta('Hip thrust')).getByText('10x72,5%')).toBeInTheDocument()
    expect(within(tarjeta('Peso muerto')).getByText('5x60kg')).toBeInTheDocument()
    expect(within(tarjeta('Peso muerto')).getByText('✓')).toBeInTheDocument()
    expect(within(tarjeta('Plancha')).getByText('30s')).toBeInTheDocument()

    const boton = within(sentadilla).getByRole('button', { name: 'Sentadilla' })
    expect(boton).toHaveAttribute('aria-expanded', 'false')
    await userEvent.click(boton)
    expect(boton).toHaveAttribute('aria-expanded', 'true')
    expect(within(sentadilla).getByRole('table')).toBeInTheDocument()
    expect(within(sentadilla).getByRole('button', { name: 'Marcar hecha la serie 2 de Sentadilla' })).toBeInTheDocument()

    await userEvent.click(boton)
    expect(boton).toHaveAttribute('aria-expanded', 'false')
    expect(within(sentadilla).queryByRole('table')).not.toBeInTheDocument()

    // Tocar el encabezado "Individual" del recuadro también abre y cierra el ejercicio.
    const recuadroSentadilla = sentadilla.closest('[aria-label="Ejercicio individual"]') as HTMLElement
    const encabezadoIndividual = within(recuadroSentadilla).getByText('Individual')
    await userEvent.click(encabezadoIndividual)
    expect(boton).toHaveAttribute('aria-expanded', 'true')
    expect(within(sentadilla).getByRole('table')).toBeInTheDocument()
    await userEvent.click(encabezadoIndividual)
    expect(boton).toHaveAttribute('aria-expanded', 'false')
    expect(within(sentadilla).queryByRole('table')).not.toBeInTheDocument()
  })

  it('cada bloque arranca cerrado con sus ejercicios, vueltas, video y avisos, y al tocarlo abre y cierra una sola tabla (decisión 152)', async () => {
    ahora('2026-11-30T15:00:00Z')
    const conBloques = structuredClone(PLAN)
    const ejercicios = conBloques.semanas[1].dias[1].ejercicios as unknown as Record<string, unknown>[]
    // Bloque 1: Sentadilla (1 vuelta de 2 series distintas) + Hip thrust (con video y sin RM) -> sin badge de vueltas.
    ejercicios[0].series = [
      serie(1101, { tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 80, hecha: true, resultado: { id: 9, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 80, repeticiones: 5 } }),
      serie(1102, { tipoCarga: 'KILOS_FIJOS', repeticiones: 3, kilos: 90 }),
    ]
    ejercicios[2].combinadoConAnterior = true
    ejercicios[2].ejercicioVideo = 'https://youtu.be/dQw4w9WgXcQ?t=5'
    // Reordenamos para que queden juntos: Sentadilla + Hip thrust (bloque 1) y Peso muerto + Plancha (bloque 2 de 2 vueltas).
    const hipThrust = ejercicios[2]
    const bulgara = ejercicios[1]
    hipThrust.orden = 2
    bulgara.orden = 3
    ejercicios[1] = hipThrust
    ejercicios[2] = bulgara
    ejercicios[2].combinadoConAnterior = false
    ejercicios[3].series = [
      serie(1131, { tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 60, hecha: true, resultado: { id: 10, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 60, repeticiones: 5 } }),
      serie(1132, { tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 60, hecha: true, resultado: { id: 11, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 60, repeticiones: 5 } }),
    ]
    ejercicios[4].combinadoConAnterior = true
    ejercicios[4].series = [
      serie(1141, { tipoCarga: 'SIN_CARGA', segundos: 30 }),
      serie(1142, { tipoCarga: 'SIN_CARGA', segundos: 30 }),
    ]

    servidor.use(refreshCon(TOKEN_JUGADOR), http.get('/api/jugadores/7/plan', () => HttpResponse.json(conBloques)))
    renderizar('/plan?dia=11')
    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

    const bloques = screen.getAllByRole('group', { name: 'Ejercicios combinados' })
    expect(bloques).toHaveLength(2)
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Bloque terminado' })).not.toBeInTheDocument()

    // Bloque 1: sin badge de vueltas, con resumen, estado, observación, ▶ y aviso de RM.
    expect(within(bloques[0]).queryByText(/vueltas/)).not.toBeInTheDocument()
    expect(within(bloques[0]).getByText('5x80kg 3x90kg')).toBeInTheDocument()
    expect(within(bloques[0]).getByText('1/2')).toBeInTheDocument()
    expect(within(bloques[0]).getByText('Bajar controlado')).toBeInTheDocument()
    expect(within(bloques[0]).getByText('10x72,5%')).toBeInTheDocument()
    expect(within(bloques[0]).getByText('0/1')).toBeInTheDocument()
    expect(within(bloques[0]).getByText('Cargá tu RM de Hip thrust para ver los kilos')).toBeInTheDocument()

    // Bloque 2: con badge "2 vueltas" y estado ✓ en el primero.
    expect(within(bloques[1]).getByText('2 vueltas')).toBeInTheDocument()
    expect(within(bloques[1]).getByText('✓')).toBeInTheDocument()
    expect(within(bloques[1]).getByText('0/2')).toBeInTheDocument()

    // Tocar ▶ abre el video sin abrir el bloque.
    const botonBloque1 = within(bloques[0]).getByRole('button', { name: 'Combinados · 2 ejercicios' })
    expect(botonBloque1).toHaveAttribute('aria-expanded', 'false')
    await userEvent.click(within(bloques[0]).getByRole('button', { name: 'Ver video de Hip thrust' }))
    expect(botonBloque1).toHaveAttribute('aria-expanded', 'false')
    const modal = await screen.findByRole('dialog', { name: 'Hip thrust' })
    expect(within(modal).getByTitle('Video de Hip thrust')).toBeInTheDocument()
    await userEvent.keyboard('{Escape}')
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())

    // Al tocar el bloque 1, abre una sola tabla con todos sus ejercicios y series, "Hecho" por fila y "Bloque terminado".
    await userEvent.click(within(bloques[0]).getByRole('heading', { name: 'Sentadilla' }))
    expect(botonBloque1).toHaveAttribute('aria-expanded', 'true')
    expect(within(bloques[0]).getAllByRole('table')).toHaveLength(1)
    expect(within(bloques[0]).getByRole('button', { name: 'Marcar hecha la serie 2 de Sentadilla' })).toBeInTheDocument()
    expect(within(bloques[0]).getByRole('button', { name: 'Serie 1 de Hip thrust' })).toBeInTheDocument()
    expect(within(bloques[0]).getByRole('button', { name: 'Bloque terminado' })).toBeInTheDocument()

    // El bloque 2 sigue cerrado; al abrirlo, muestra una sola tabla y "Bloque terminado" al pie.
    const botonBloque2 = within(bloques[1]).getByRole('button', { name: 'Combinados · 2 ejercicios' })
    expect(botonBloque2).toHaveAttribute('aria-expanded', 'false')
    await userEvent.click(botonBloque2)
    expect(botonBloque2).toHaveAttribute('aria-expanded', 'true')
    expect(within(bloques[1]).getAllByRole('table')).toHaveLength(1)
    expect(within(bloques[1]).getByRole('button', { name: 'Marcar hecha la serie 1 de Plancha' })).toBeInTheDocument()
    expect(within(bloques[1]).getByRole('button', { name: 'Marcar hecha la serie 2 de Plancha' })).toBeInTheDocument()
    expect(within(bloques[1]).getByRole('button', { name: 'Bloque terminado' })).toBeInTheDocument()

    // Volver a tocar el encabezado del bloque lo cierra.
    await userEvent.click(botonBloque2)
    expect(botonBloque2).toHaveAttribute('aria-expanded', 'false')
    expect(within(bloques[1]).queryByRole('table')).not.toBeInTheDocument()
    expect(within(bloques[1]).queryByRole('button', { name: 'Bloque terminado' })).not.toBeInTheDocument()
  })

  it('en /plan, volver desde "Mi plan" y recargar mantienen abiertos los mismos ejercicios y bloques, y cerrar el día los olvida (decisión 152)', async () => {
    ahora('2026-11-30T15:00:00Z')
    const conBloque = structuredClone(PLAN)
    ;(conBloque.semanas[1].dias[1].ejercicios[2] as Record<string, unknown>).combinadoConAnterior = true
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      http.get('/api/jugadores/7/plan', () => HttpResponse.json(conBloque)),
      rmsContados().handler,
    )
    renderizar('/plan')

    await userEvent.click(await screen.findByRole('button', { name: /lun 30\/11 · Piernas/ }))
    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

    // Abrimos Sentadilla (suelto), el bloque (Sentadilla búlgara + Hip thrust), y abrimos y cerramos Peso muerto.
    await userEvent.click(screen.getByRole('button', { name: 'Sentadilla' }))
    await userEvent.click(screen.getByRole('button', { name: 'Combinados · 2 ejercicios' }))
    await userEvent.click(screen.getByRole('button', { name: 'Peso muerto' }))
    await userEvent.click(screen.getByRole('button', { name: 'Peso muerto' }))

    expect(screen.getByRole('button', { name: 'Sentadilla' })).toHaveAttribute('aria-expanded', 'true')
    expect(screen.getByRole('button', { name: 'Combinados · 2 ejercicios' })).toHaveAttribute('aria-expanded', 'true')
    expect(screen.getByRole('button', { name: 'Peso muerto' })).toHaveAttribute('aria-expanded', 'false')

    // Volver desde "Mi plan" mantiene los mismos abiertos.
    await userEvent.click(screen.getByRole('link', { name: 'Mis RM' }))
    expect(await screen.findByRole('heading', { name: 'Mis RM' })).toBeInTheDocument()
    await userEvent.click(screen.getByRole('link', { name: 'Mi plan' }))
    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

    expect(screen.getByRole('button', { name: 'Sentadilla' })).toHaveAttribute('aria-expanded', 'true')
    expect(within(tarjeta('Sentadilla')).getByRole('table')).toBeInTheDocument()
    const bloqueAlVolver = screen.getByRole('group', { name: 'Ejercicios combinados' })
    expect(within(bloqueAlVolver).getByRole('button', { name: 'Combinados · 2 ejercicios' })).toHaveAttribute(
      'aria-expanded',
      'true',
    )
    expect(within(bloqueAlVolver).getByRole('table')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Peso muerto' })).toHaveAttribute('aria-expanded', 'false')
    expect(within(tarjeta('Peso muerto')).queryByRole('table')).not.toBeInTheDocument()

    // Recargar la página en /plan?dia=11 también mantiene los mismos abiertos.
    cleanup()
    renderizar('/plan?dia=11')
    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
    expect(screen.getByRole('button', { name: 'Sentadilla' })).toHaveAttribute('aria-expanded', 'true')
    expect(screen.getByRole('button', { name: 'Combinados · 2 ejercicios' })).toHaveAttribute('aria-expanded', 'true')
    expect(screen.getByRole('button', { name: 'Peso muerto' })).toHaveAttribute('aria-expanded', 'false')

    // Cerrar el día olvida los abiertos al volver a abrirlo.
    await userEvent.click(screen.getByRole('button', { name: /lun 30\/11 · Piernas/ }))
    expect(await screen.findByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: /lun 30\/11 · Piernas/ }))
    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

    expect(screen.getByRole('button', { name: 'Sentadilla' })).toHaveAttribute('aria-expanded', 'false')
    expect(screen.getByRole('button', { name: 'Combinados · 2 ejercicios' })).toHaveAttribute('aria-expanded', 'false')
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  describe('día terminado', () => {
    const RUTA_TERMINADO = '/api/jugadores/7/planes/1/dias/:diaId/terminado'

    /** El plan, con el día 11 (lun 30/11) terminado o no. */
    function planCon(terminadoEn: string | undefined) {
      return {
        ...PLAN,
        semanas: PLAN.semanas.map((semana) => ({
          ...semana,
          dias: semana.dias.map((dia) => (dia.id === 11 ? { ...dia, terminadoEn } : dia)),
        })),
      }
    }

    afterEach(() => {
      notifications.clean()
    })

    it('marcar hace el POST y, con el plan vuelto a pedir, muestra "Terminado" y "Deshacer"', async () => {
      ahora('2026-11-30T15:00:00Z')
      let terminado = false
      const rutas: string[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () =>
          HttpResponse.json(planCon(terminado ? '2026-11-30T15:00:00Z' : undefined)),
        ),
        http.post(RUTA_TERMINADO, ({ request }) => {
          terminado = true
          rutas.push(new URL(request.url).pathname)
          return HttpResponse.json({ diaId: 11, terminadoEn: '2026-11-30T15:00:00Z' })
        }),
      )
      renderizar('/plan?dia=11')

      await userEvent.click(await screen.findByRole('button', { name: 'Día terminado' }))

      expect(await screen.findByText('Terminado')).toBeInTheDocument()
      expect(screen.getByRole('button', { name: 'Deshacer' })).toBeInTheDocument()
      expect(screen.queryByRole('button', { name: 'Día terminado' })).not.toBeInTheDocument()
      expect(rutas).toEqual(['/api/jugadores/7/planes/1/dias/11/terminado'])
    })

    it('un día ya terminado muestra "Terminado" y "Deshacer" hace el DELETE', async () => {
      ahora('2026-11-30T15:00:00Z')
      let terminado = true
      const rutas: string[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () =>
          HttpResponse.json(planCon(terminado ? '2026-11-30T15:00:00Z' : undefined)),
        ),
        http.delete(RUTA_TERMINADO, ({ request }) => {
          terminado = false
          rutas.push(new URL(request.url).pathname)
          return new HttpResponse(null, { status: 204 })
        }),
      )
      renderizar('/plan?dia=11')

      expect(await screen.findByText('Terminado')).toBeInTheDocument()
      await userEvent.click(screen.getByRole('button', { name: 'Deshacer' }))

      expect(await screen.findByRole('button', { name: 'Día terminado' })).toBeInTheDocument()
      expect(screen.queryByText('Terminado')).not.toBeInTheDocument()
      expect(rutas).toEqual(['/api/jugadores/7/planes/1/dias/11/terminado'])
    })

    it('en un día futuro no se ofrece', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), http.get('/api/jugadores/7/plan', () => HttpResponse.json(PLAN)))
      renderizar('/plan?dia=22')

      await screen.findByRole('heading', { name: 'mié 9/12 · Torso' })
      expect(screen.queryByRole('button', { name: 'Día terminado' })).not.toBeInTheDocument()
      expect(screen.queryByRole('button', { name: 'Deshacer' })).not.toBeInTheDocument()
    })

    it.each([
      [409, 'El plan no está activo'],
      [403, 'No podés marcar el día de otro jugador'],
    ])('un %i muestra el detalle en una alerta', async (status, detail) => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () => HttpResponse.json(PLAN)),
        http.post(RUTA_TERMINADO, () => HttpResponse.json({ title: 'Error', status, detail }, { status })),
      )
      renderizar('/plan?dia=11')

      await userEvent.click(await screen.findByRole('button', { name: 'Día terminado' }))

      expect((await screen.findByText(detail)).closest('[role="alert"]')).not.toBeNull()
    })
  })

  describe('resultado de una serie', () => {
    const RUTA_RESULTADO = '/api/jugadores/7/planes/1/series/:serieId/resultado'

    /** El plan que cuenta cuántas veces se pidió. */
    function planContado() {
      const pedidos = { cantidad: 0 }
      const handler = http.get('/api/jugadores/7/plan', () => {
        pedidos.cantidad++
        return HttpResponse.json(PLAN)
      })
      return { pedidos, handler }
    }

    /** El resultado que devuelve la API para un cuerpo dado. */
    function respuestaResultado(serieId: string, cuerpo: Record<string, unknown>, rmActualizado = false) {
      return {
        id: 50,
        serieId: Number(serieId),
        fecha: '2026-11-30',
        registradoEn: '2026-11-30T15:00:00Z',
        ...cuerpo,
        rmActualizado,
      }
    }

    afterEach(() => {
      notifications.clean()
    })

    async function abrirSerie(nombre: string) {
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await abrirEjercicio(nombre.replace(/^Serie \d+ de /, ''))
      await userEvent.click(screen.getByRole('button', { name: nombre }))
      return screen.findByRole('dialog')
    }

    async function reemplazar(campo: HTMLElement, valor: string) {
      await userEvent.clear(campo)
      await userEvent.type(campo, valor)
    }

    it('el alta abre el formulario con lo planificado y manda el resultado', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { pedidos, handler } = planContado()
      const cuerpos: unknown[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        handler,
        http.post(RUTA_RESULTADO, async ({ request, params }) => {
          const cuerpo = (await request.json()) as Record<string, unknown>
          cuerpos.push({ serieId: params.serieId, ...cuerpo })
          return HttpResponse.json(respuestaResultado(params.serieId as string, cuerpo), { status: 201 })
        }),
      )
      renderizar('/plan?dia=11')

      const cajon = await abrirSerie('Serie 2 de Sentadilla')
      expect(within(cajon).getByText('Sentadilla · Serie 2')).toBeInTheDocument()
      expect(within(cajon).getByText(/Planificado:/)).toHaveTextContent('Planificado: 5 + 3 reps · 88 kg (80 %)')
      expect(within(cajon).getByLabelText(/Peso/)).toHaveValue('88')
      expect(within(cajon).getByRole('textbox', { name: 'Repeticiones' })).toHaveValue('5')
      expect(within(cajon).getByRole('textbox', { name: 'Repeticiones de la parte 2' })).toHaveValue('3')

      // Validación en el cliente: no llega a la API.
      await userEvent.clear(within(cajon).getByRole('textbox', { name: 'Repeticiones' }))
      await reemplazar(within(cajon).getByLabelText(/Peso/), '-1')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
      expect(within(cajon).getByText(/Ingresá un peso mayor o igual a 0/)).toBeInTheDocument()
      expect(within(cajon).getByText(/Ingresá las repeticiones/)).toBeInTheDocument()
      expect(cuerpos).toHaveLength(0)

      // El peso con coma decimal.
      await reemplazar(within(cajon).getByLabelText(/Peso/), '87,5')
      await userEvent.type(within(cajon).getByRole('textbox', { name: 'Repeticiones' }), '5')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
      expect(cuerpos).toEqual([{ serieId: '1102', peso: 87.5, repeticiones: 5, repeticionesParte2: 3 }])
      await waitFor(() => expect(pedidos.cantidad).toBe(2))
    })

    it('la edición precarga lo cargado y manda los cambios', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { pedidos, handler } = planContado()
      const cuerpos: unknown[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        handler,
        http.put(RUTA_RESULTADO, async ({ request, params }) => {
          const cuerpo = (await request.json()) as Record<string, unknown>
          cuerpos.push({ serieId: params.serieId, ...cuerpo })
          return HttpResponse.json(respuestaResultado(params.serieId as string, cuerpo))
        }),
      )
      renderizar('/plan?dia=11')

      const cajon = await abrirSerie('Serie 1 de Sentadilla')
      expect(within(cajon).getByText('Hecho: 80 kg × 5')).toBeInTheDocument()
      await userEvent.click(within(cajon).getByRole('button', { name: 'Editar' }))
      expect(within(cajon).getByLabelText(/Peso/)).toHaveValue('80')
      expect(within(cajon).getByRole('textbox', { name: 'Repeticiones' })).toHaveValue('5')

      await reemplazar(within(cajon).getByLabelText(/Peso/), '82,5')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar cambios' }))

      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
      expect(cuerpos).toEqual([{ serieId: '1101', peso: 82.5, repeticiones: 5 }])
      await waitFor(() => expect(pedidos.cantidad).toBe(2))
    })

    it('borrar pide confirmación y después borra', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { pedidos, handler } = planContado()
      const borrados: unknown[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        handler,
        http.delete(RUTA_RESULTADO, ({ params }) => {
          borrados.push(params.serieId)
          return new HttpResponse(null, { status: 204 })
        }),
      )
      renderizar('/plan?dia=11')

      const cajon = await abrirSerie('Serie 1 de Sentadilla')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Borrar' }))
      expect(within(cajon).getByText('¿Borrar el resultado?')).toBeInTheDocument()
      expect(borrados).toHaveLength(0)

      // Cancelar vuelve atrás sin borrar.
      await userEvent.click(within(cajon).getByRole('button', { name: 'Cancelar' }))
      expect(within(cajon).queryByText('¿Borrar el resultado?')).not.toBeInTheDocument()
      expect(borrados).toHaveLength(0)

      await userEvent.click(within(cajon).getByRole('button', { name: 'Borrar' }))
      await userEvent.click(within(cajon).getByRole('button', { name: 'Sí, borrar' }))

      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
      expect(borrados).toEqual(['1101'])
      await waitFor(() => expect(pedidos.cantidad).toBe(2))
    })

    it('un RM que sube se avisa con una notificación', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        conPlan,
        http.post(RUTA_RESULTADO, async ({ request, params }) => {
          const cuerpo = (await request.json()) as Record<string, unknown>
          return HttpResponse.json(respuestaResultado(params.serieId as string, cuerpo, true), { status: 201 })
        }),
      )
      renderizar('/plan?dia=11')

      const cajon = await abrirSerie('Serie 1 de Peso muerto')
      expect(within(cajon).getByLabelText(/Peso/)).toHaveValue('60')
      await reemplazar(within(cajon).getByLabelText(/Peso/), '100')
      await reemplazar(within(cajon).getByRole('textbox', { name: 'Repeticiones' }), '1')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

      expect(await screen.findByText('¡Nuevo RM en Peso muerto: 100 kg!')).toBeInTheDocument()
    })

    it('un 400 muestra el detalle en el cajón, que queda abierto', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { pedidos, handler } = planContado()
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        handler,
        http.put(RUTA_RESULTADO, () =>
          HttpResponse.json(
            {
              title: 'Bad Request',
              status: 400,
              detail: 'Pasaron más de 7 días desde la carga: el resultado ya no se puede cambiar.',
            },
            { status: 400 },
          ),
        ),
      )
      renderizar('/plan?dia=11')

      const cajon = await abrirSerie('Serie 1 de Sentadilla')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Editar' }))
      await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar cambios' }))

      expect(await within(cajon).findByRole('alert')).toHaveTextContent(
        'Pasaron más de 7 días desde la carga: el resultado ya no se puede cambiar.',
      )
      expect(screen.getByRole('dialog')).toBeInTheDocument()
      expect(pedidos.cantidad).toBe(1)
    })

    it('un 409 muestra el detalle en el cajón y vuelve a pedir el plan', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { pedidos, handler } = planContado()
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        handler,
        http.post(RUTA_RESULTADO, () =>
          HttpResponse.json(
            { title: 'Conflict', status: 409, detail: 'La serie ya tiene un resultado registrado' },
            { status: 409 },
          ),
        ),
      )
      renderizar('/plan?dia=11')

      const cajon = await abrirSerie('Serie 2 de Sentadilla')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

      expect(await within(cajon).findByRole('alert')).toHaveTextContent('La serie ya tiene un resultado registrado')
      expect(screen.getByRole('dialog')).toBeInTheDocument()
      await waitFor(() => expect(pedidos.cantidad).toBe(2))
    })

    it('un día futuro no abre el formulario', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
      renderizar('/plan?dia=12')

      await screen.findByRole('heading', { name: 'mié 2/12 · Torso' })
      await abrirEjercicio('Press banca')
      await userEvent.click(screen.getByRole('button', { name: 'Serie 1 de Press banca' }))
      const cajon = await screen.findByRole('dialog')

      expect(within(cajon).getByText('Vas a poder cargar resultados ese día')).toBeInTheDocument()
      expect(within(cajon).queryByRole('textbox')).not.toBeInTheDocument()
      expect(within(cajon).queryByRole('button', { name: /Guardar/ })).not.toBeInTheDocument()
    })

    it('una serie cargada hace más de 7 días queda en lectura', async () => {
      // Cargada el 30/11: el 7/12 se puede editar; el 8/12 ya no.
      ahora('2026-12-08T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
      renderizar('/plan?dia=11')

      const cajon = await abrirSerie('Serie 1 de Sentadilla')
      expect(within(cajon).getByText('Hecho: 80 kg × 5')).toBeInTheDocument()
      expect(within(cajon).getByText('Ya no se puede editar: pasaron 7 días')).toBeInTheDocument()
      expect(within(cajon).queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument()
      expect(within(cajon).queryByRole('button', { name: 'Borrar' })).not.toBeInTheDocument()
    })

    it('una serie por tiempo pide peso y segundos y manda repeticiones: 0', async () => {
      ahora('2026-11-30T15:00:00Z')
      const cuerpos: unknown[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        conPlan,
        http.post(RUTA_RESULTADO, async ({ request, params }) => {
          const cuerpo = (await request.json()) as Record<string, unknown>
          cuerpos.push({ serieId: params.serieId, ...cuerpo })
          return HttpResponse.json(respuestaResultado(params.serieId as string, cuerpo), { status: 201 })
        }),
      )
      renderizar('/plan?dia=11')

      const cajon = await abrirSerie('Serie 1 de Plancha')
      expect(within(cajon).getByLabelText(/Peso/)).toHaveValue('0')
      expect(within(cajon).getByRole('textbox', { name: 'Segundos' })).toHaveValue('30')
      expect(within(cajon).queryByRole('textbox', { name: 'Repeticiones' })).not.toBeInTheDocument()

      await reemplazar(within(cajon).getByRole('textbox', { name: 'Segundos' }), '45')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
      expect(cuerpos).toEqual([{ serieId: '1141', peso: 0, repeticiones: 0, duracionSegundos: 45 }])
    })

    it('muestra "1 rep" en singular y "8 reps" en plural en planificado y hecho sin peso', async () => {
      ahora('2026-11-30T15:00:00Z')
      const plan = structuredClone(PLAN)
      const ejercicios = plan.semanas[1].dias[1].ejercicios as unknown as Array<{
        series: Record<string, unknown>[]
      }>
      ejercicios[0].series = [
        serie(1101, {
          tipoCarga: 'SIN_CARGA',
          repeticiones: 1,
          hecha: true,
          resultado: { id: 9, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 0, repeticiones: 1 },
        }),
        serie(1102, {
          tipoCarga: 'SIN_CARGA',
          repeticiones: 8,
          hecha: true,
          resultado: { id: 10, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 0, repeticiones: 8 },
        }),
      ]
      servidor.use(refreshCon(TOKEN_JUGADOR), http.get('/api/jugadores/7/plan', () => HttpResponse.json(plan)))
      renderizar('/plan?dia=11')

      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await abrirEjercicio('Sentadilla')
      expect(screen.getByText('Hecho: 1 rep')).toBeInTheDocument()
      expect(screen.getByText('Hecho: 8 reps')).toBeInTheDocument()

      const cajon1 = await abrirSerie('Serie 1 de Sentadilla')
      expect(within(cajon1).getByText(/Planificado:/)).toHaveTextContent('Planificado: 1 rep')
      expect(within(cajon1).getByText('Hecho: 1 rep')).toBeInTheDocument()
      await userEvent.keyboard('{Escape}')
      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())

      const cajon2 = await abrirSerie('Serie 2 de Sentadilla')
      expect(within(cajon2).getByText(/Planificado:/)).toHaveTextContent('Planificado: 8 reps')
      expect(within(cajon2).getByText('Hecho: 8 reps')).toBeInTheDocument()
    })

    it('muestra "5 min" y "1 min 30 s" en el plan y en el cajón del resultado', async () => {
      ahora('2026-11-30T15:00:00Z')
      const plan = structuredClone(PLAN)
      const ejercicios = plan.semanas[1].dias[1].ejercicios as unknown as Array<{
        series: Record<string, unknown>[]
      }>
      ejercicios[4].series = [
        serie(1141, { tipoCarga: 'SIN_CARGA', segundos: 300 }),
        serie(1142, {
          tipoCarga: 'SIN_CARGA',
          segundos: 90,
          hecha: true,
          resultado: { id: 11, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 0, repeticiones: 0, duracionSegundos: 90 },
        }),
      ]
      servidor.use(refreshCon(TOKEN_JUGADOR), http.get('/api/jugadores/7/plan', () => HttpResponse.json(plan)))
      renderizar('/plan?dia=11')

      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await abrirEjercicio('Plancha')
      expect(screen.getByText('5 min')).toBeInTheDocument()
      expect(screen.getByText('1 min 30 s')).toBeInTheDocument()
      expect(screen.getByText('Hecho: 1 min 30 s')).toBeInTheDocument()

      const cajon1 = await abrirSerie('Serie 1 de Plancha')
      expect(within(cajon1).getByText(/Planificado:/)).toHaveTextContent('Planificado: 5 min')
      expect(within(cajon1).getByText('5 min')).toBeInTheDocument()
      await userEvent.keyboard('{Escape}')
      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())

      const cajon2 = await abrirSerie('Serie 2 de Plancha')
      expect(within(cajon2).getByText(/Planificado:/)).toHaveTextContent('Planificado: 1 min 30 s')
      expect(within(cajon2).getByText('Hecho: 1 min 30 s')).toBeInTheDocument()
    })
  })

  /** El plan con un cambio en el día dado, sin tocar PLAN. */
  function planConDia(diaId: number, cambios: Record<string, unknown>) {
    const plan = structuredClone(PLAN)
    const dias: { id: number }[] = plan.semanas.flatMap((semana) => semana.dias as { id: number }[])
    Object.assign(dias.find((d) => d.id === diaId) as object, cambios)
    return plan
  }

  /** Los días de la semana elegida, en el orden en que se ven. */
  function diasVisibles(): string[] {
    const grupo = screen.getByRole('group', { name: 'Días de la semana' })
    return within(grupo)
      .getAllByRole('button')
      .map((boton) => (boton.textContent ?? '').replace(/(Hoy)?(Completo|Pendiente|\d+\/\d+)$/, ''))
  }

  describe('mover un día', () => {
    const RUTA_MOVER = '/api/jugadores/7/planes/1/dias/:diaId/mover'

    it('mueve el día a la fecha elegida, se queda en él y lo reordena en su semana', async () => {
      ahora('2026-11-30T15:00:00Z')
      const cuerpos: unknown[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        conPlan,
        http.post(RUTA_MOVER, async ({ request, params }) => {
          cuerpos.push({ diaId: params.diaId, ...((await request.json()) as Record<string, unknown>) })
          return HttpResponse.json(planConDia(21, { fechaActual: '2026-12-10' }))
        }),
      )
      const router = renderizar('/plan?dia=21')

      await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' })
      expect(diasVisibles()).toEqual(['lun 7/12 · Piernas', 'mié 9/12 · Torso'])
      await userEvent.click(screen.getByRole('button', { name: 'Mover día' }))
      const cajon = await screen.findByRole('dialog')
      const fecha = within(cajon).getByLabelText('Nueva fecha')
      expect(fecha).toHaveAttribute('type', 'date')
      expect(fecha).toHaveAttribute('min', '2026-11-30')
      // Sin cambiar de fecha, no hay atajo.
      expect(within(cajon).queryByRole('button', { name: /Volver al/ })).not.toBeInTheDocument()

      // Una fecha pasada no llega a la API.
      fireEvent.change(fecha, { target: { value: '2026-11-29' } })
      await userEvent.click(within(cajon).getByRole('button', { name: 'Mover' }))
      expect(within(cajon).getByText('Elegí hoy o una fecha posterior')).toBeInTheDocument()
      expect(cuerpos).toHaveLength(0)

      fireEvent.change(fecha, { target: { value: '2026-12-10' } })
      await userEvent.click(within(cajon).getByRole('button', { name: 'Mover' }))

      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
      expect(cuerpos).toEqual([{ diaId: '21', fecha: '2026-12-10' }])
      expect(await screen.findByRole('heading', { name: 'jue 10/12 · Piernas' })).toBeInTheDocument()
      expect(screen.getByText('Movido del lun 7/12')).toBeInTheDocument()
      expect(diasVisibles()).toEqual(['mié 9/12 · Torso', 'jue 10/12 · Piernas'])
      expect(router.state.location.search).toBe('?dia=21')
    })

    it('el atajo vuelve el día a su fecha original', async () => {
      ahora('2026-11-30T15:00:00Z')
      const cuerpos: unknown[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () => HttpResponse.json(planConDia(22, { fechaActual: '2026-12-11' }))),
        http.post(RUTA_MOVER, async ({ request, params }) => {
          cuerpos.push({ diaId: params.diaId, ...((await request.json()) as Record<string, unknown>) })
          return HttpResponse.json(PLAN)
        }),
      )
      renderizar('/plan?dia=22')

      await screen.findByRole('heading', { name: 'vie 11/12 · Torso' })
      await userEvent.click(screen.getByRole('button', { name: 'Mover día' }))
      const cajon = await screen.findByRole('dialog')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Volver al mié 9/12' }))

      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
      expect(cuerpos).toEqual([{ diaId: '22', fecha: '2026-12-09' }])
      expect(await screen.findByRole('heading', { name: 'mié 9/12 · Torso' })).toBeInTheDocument()
    })

    it('no hay botón en un día movido por el entrenador ni en uno con series hechas', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
      renderizar('/plan?dia=12')

      await screen.findByRole('heading', { name: 'mié 2/12 · Torso' })
      expect(screen.getByText('Movido por tu entrenador')).toBeInTheDocument()
      expect(screen.queryByRole('button', { name: 'Mover día' })).not.toBeInTheDocument()

      // Hoy, con una serie hecha.
      await userEvent.click(screen.getByRole('button', { name: /lun 30\/11 · Piernas/ }))
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      expect(screen.queryByRole('button', { name: 'Mover día' })).not.toBeInTheDocument()
    })

    it('no hay botón en un día pasado', async () => {
      ahora('2026-12-08T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
      renderizar('/plan?dia=21')

      await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' })
      expect(screen.queryByRole('button', { name: 'Mover día' })).not.toBeInTheDocument()

      // El de la misma semana que todavía no llegó sí se mueve.
      await userEvent.click(screen.getByRole('button', { name: /mié 9\/12 · Torso/ }))
      expect(await screen.findByRole('button', { name: 'Mover día' })).toBeInTheDocument()
    })

    it('un 409 muestra el detalle en el cajón y vuelve a pedir el plan', async () => {
      ahora('2026-11-30T15:00:00Z')
      let pedidos = 0
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () => {
          pedidos++
          return HttpResponse.json(PLAN)
        }),
        http.post(RUTA_MOVER, () =>
          HttpResponse.json(
            { title: 'Conflict', status: 409, detail: 'Tu entrenador movió este día: no lo podés mover' },
            { status: 409 },
          ),
        ),
      )
      renderizar('/plan?dia=21')

      await screen.findByRole('heading', { name: 'lun 7/12 · Piernas' })
      await userEvent.click(screen.getByRole('button', { name: 'Mover día' }))
      const cajon = await screen.findByRole('dialog')
      fireEvent.change(within(cajon).getByLabelText('Nueva fecha'), { target: { value: '2026-12-10' } })
      await userEvent.click(within(cajon).getByRole('button', { name: 'Mover' }))

      expect(await within(cajon).findByRole('alert')).toHaveTextContent(
        'Tu entrenador movió este día: no lo podés mover',
      )
      expect(screen.getByRole('dialog')).toBeInTheDocument()
      await waitFor(() => expect(pedidos).toBe(2))
    })
  })

  it('un día sin nombre no muestra "·" colgado en el botón, el título ni el cajón de mover día', async () => {
    ahora('2026-11-30T15:00:00Z')
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      http.get('/api/jugadores/7/plan', () =>
        HttpResponse.json(planConDia(12, { nombre: '', movidoPorEntrenador: false })),
      ),
    )
    renderizar('/plan?dia=12')

    expect(await screen.findByRole('heading', { name: 'mié 2/12' })).toBeInTheDocument()
    expect(diasVisibles()).toEqual(['lun 30/11 · Piernas', 'mié 2/12'])

    await userEvent.click(screen.getByRole('button', { name: 'Mover día' }))
    const cajon = await screen.findByRole('dialog')
    expect(within(cajon).getByText('mié 2/12')).toBeInTheDocument()
    expect(within(cajon).queryByText(/mié 2\/12 ·/)).not.toBeInTheDocument()
  })

  describe('hecho rápido (decisión 132)', () => {
    const RUTA_RESULTADO = '/api/jugadores/7/planes/1/series/:serieId/resultado'

    afterEach(() => {
      notifications.clean()
    })

    /** El POST del resultado: guarda los cuerpos y responde con lo que diga `respuesta`. */
    function postContado(respuesta: (serieId: string) => { status: number; rm?: boolean } = () => ({ status: 201 })) {
      const cuerpos: Record<string, unknown>[] = []
      const handler = http.post(RUTA_RESULTADO, async ({ request, params }) => {
        const cuerpo = (await request.json()) as Record<string, unknown>
        const serieId = params.serieId as string
        cuerpos.push({ serieId, ...cuerpo })
        const { status, rm = false } = respuesta(serieId)
        if (status !== 201) {
          return HttpResponse.json({ title: 'Conflicto', detail: 'El plan no está activo', status }, { status })
        }
        return HttpResponse.json(
          { id: 50, serieId: Number(serieId), fecha: '2026-11-30', ...cuerpo, rmActualizado: rm },
          { status: 201 },
        )
      })
      return { cuerpos, handler }
    }

    /** El plan con cambios en los ejercicios del lunes 30/11 (día 11). */
    function planCon(cambiar: (ejercicios: Record<string, unknown>[]) => void) {
      const plan = structuredClone(PLAN)
      cambiar(plan.semanas[1].dias[1].ejercicios as unknown as Record<string, unknown>[])
      return http.get('/api/jugadores/7/plan', () => HttpResponse.json(plan))
    }

    it('"Hecho" manda lo planificado sin abrir el cajón, también sin carga y por tiempo', async () => {
      ahora('2026-11-30T15:00:00Z')
      let pedidosDelPlan = 0
      const { cuerpos, handler } = postContado()
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () => {
          pedidosDelPlan++
          return HttpResponse.json(PLAN)
        }),
        handler,
      )
      renderizar('/plan?dia=11')
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await abrirEjercicio('Sentadilla')
      await abrirEjercicio('Hip thrust')
      await abrirEjercicio('Peso muerto')
      await abrirEjercicio('Plancha')

      // La serie hecha y la de % sin RM no tienen el botón.
      expect(screen.queryByRole('button', { name: 'Marcar hecha la serie 1 de Sentadilla' })).not.toBeInTheDocument()
      expect(screen.queryByRole('button', { name: 'Marcar hecha la serie 1 de Hip thrust' })).not.toBeInTheDocument()
      // Con una sola serie para marcar no hay "Ejercicio hecho".
      expect(screen.queryByRole('button', { name: 'Ejercicio hecho' })).not.toBeInTheDocument()

      await userEvent.click(screen.getByRole('button', { name: 'Marcar hecha la serie 2 de Sentadilla' }))
      await waitFor(() => expect(cuerpos).toHaveLength(1))
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
      await waitFor(() => expect(pedidosDelPlan).toBe(2))

      await userEvent.click(screen.getByRole('button', { name: 'Marcar hecha la serie 1 de Peso muerto' }))
      await waitFor(() => expect(cuerpos).toHaveLength(2))
      await userEvent.click(screen.getByRole('button', { name: 'Marcar hecha la serie 1 de Plancha' }))
      await waitFor(() => expect(cuerpos).toHaveLength(3))

      expect(cuerpos).toEqual([
        { serieId: '1102', peso: 88, repeticiones: 5, repeticionesParte2: 3 },
        { serieId: '1131', peso: 60, repeticiones: 5 },
        { serieId: '1141', peso: 0, repeticiones: 0, duracionSegundos: 30 },
      ])
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    })

    it('al marcar hecha la última serie de un ejercicio suelto, queda abierto y pasa a ✓', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { cuerpos, handler } = postContado()
      const plan = structuredClone(PLAN)
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () => {
          const actual = structuredClone(plan)
          if (cuerpos.some((c) => c.serieId === '1102')) {
            const sentadillaSeries = actual.semanas[1].dias[1].ejercicios[0].series as Record<string, unknown>[]
            Object.assign(sentadillaSeries[1], {
              hecha: true,
              resultado: { id: 50, fecha: '2026-11-30', peso: 88, repeticiones: 5, repeticionesParte2: 3 },
            })
          }
          return HttpResponse.json(actual)
        }),
        handler,
      )
      renderizar('/plan?dia=11')
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

      const sentadilla = tarjeta('Sentadilla')
      expect(within(sentadilla).getByText('1/2')).toBeInTheDocument()
      await abrirEjercicio('Sentadilla')
      await userEvent.click(screen.getByRole('button', { name: 'Marcar hecha la serie 2 de Sentadilla' }))

      await waitFor(() => expect(within(sentadilla).queryByText('1/2')).not.toBeInTheDocument())
      expect(within(sentadilla).getAllByText('✓')).toHaveLength(3)
      expect(within(sentadilla).getByRole('button', { name: 'Sentadilla' })).toHaveAttribute('aria-expanded', 'true')
      expect(within(sentadilla).getByRole('table')).toBeInTheDocument()
    })

    it('un día futuro no tiene botones para marcar, pero sí el PDF', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
      renderizar('/plan?dia=12')

      await screen.findByRole('heading', { name: 'mié 2/12 · Torso' })
      expect(screen.queryByRole('button', { name: /^Marcar hecha/ })).not.toBeInTheDocument()
      expect(screen.getByRole('button', { name: 'Descargar PDF' })).toBeInTheDocument()
    })

    it('"Descargar PDF" lo arma claro u oscuro según el tema de la app', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
      pdf.descargarPdfDia.mockClear()

      renderizar('/plan?dia=12')
      await userEvent.click(await screen.findByRole('button', { name: 'Descargar PDF' }))
      await waitFor(() => expect(pdf.descargarPdfDia).toHaveBeenCalledTimes(1))
      expect(pdf.descargarPdfDia.mock.calls[0][2]).toBe('claro')
      cleanup()

      localStorage.setItem('mantine-color-scheme-value', 'dark')
      try {
        renderizar('/plan?dia=12')
        await userEvent.click(await screen.findByRole('button', { name: 'Descargar PDF' }))
        await waitFor(() => expect(pdf.descargarPdfDia).toHaveBeenCalledTimes(2))
        expect(pdf.descargarPdfDia.mock.calls[1][2]).toBe('oscuro')
      } finally {
        localStorage.removeItem('mantine-color-scheme-value')
      }
    })

    it('"Ejercicio hecho" confirma y manda un POST por serie pendiente, en orden', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { cuerpos, handler } = postContado()
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        planCon((ejercicios) => {
          const series = ejercicios[0].series as Record<string, unknown>[]
          Object.assign(series[0], { hecha: false, resultado: null })
        }),
        handler,
      )
      renderizar('/plan?dia=11')
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await abrirEjercicio('Sentadilla')

      await userEvent.click(screen.getByRole('button', { name: 'Ejercicio hecho' }))
      const confirmacion = await screen.findByRole('dialog', { name: 'Sentadilla hecho' })
      expect(within(confirmacion).getByText(/¿Marcar hechas 2 series con lo planificado\?/)).toBeInTheDocument()
      // Cancelar no manda nada.
      await userEvent.click(within(confirmacion).getByRole('button', { name: 'Cancelar' }))
      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
      expect(cuerpos).toHaveLength(0)

      await userEvent.click(screen.getByRole('button', { name: 'Ejercicio hecho' }))
      await userEvent.click(
        within(await screen.findByRole('dialog', { name: 'Sentadilla hecho' })).getByRole('button', {
          name: 'Marcar hechas',
        }),
      )

      expect(await screen.findByText('Se marcaron 2 series')).toBeInTheDocument()
      expect(cuerpos.map((c) => c.serieId)).toEqual(['1101', '1102'])
      expect(cuerpos[0]).toEqual({ serieId: '1101', peso: 82.5, repeticiones: 5 })
      // Sin series salteadas, no hay nada que cargar a mano.
      expect(screen.queryByText(/Falta cargar/)).not.toBeInTheDocument()
    })

    it('"Bloque terminado" marca el bloque, avisa las de % sin RM y corta con un error', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { cuerpos, handler } = postContado((serieId) => ({ status: serieId === '1141' ? 409 : 201 }))
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        // Hip thrust (sin RM), Peso muerto y Plancha combinados.
        planCon((ejercicios) => {
          ejercicios[3].combinadoConAnterior = true
          ejercicios[4].combinadoConAnterior = true
        }),
        handler,
      )
      renderizar('/plan?dia=11')
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

      const bloque = screen.getByRole('group', { name: 'Ejercicios combinados' })
      await userEvent.click(within(bloque).getByRole('button', { name: 'Combinados · 3 ejercicios' }))
      await userEvent.click(within(bloque).getByRole('button', { name: 'Bloque terminado' }))
      const confirmacion = await screen.findByRole('dialog', { name: 'Bloque terminado' })
      expect(within(confirmacion).getByText(/¿Marcar hechas 2 series/)).toBeInTheDocument()
      expect(within(confirmacion).getByText('Falta cargar: Hip thrust serie 1 (% sin RM)')).toBeInTheDocument()
      await userEvent.click(within(confirmacion).getByRole('button', { name: 'Marcar hechas' }))

      expect(
        await screen.findByText(
          'Se marcó 1 serie y después falló: El plan no está activo. Falta cargar: Hip thrust serie 1 (% sin RM)',
        ),
      ).toBeInTheDocument()
      expect(cuerpos.map((c) => c.serieId)).toEqual(['1131', '1141'])
    })

    it('un RM que sube se avisa como en el cajón', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { handler } = postContado(() => ({ status: 201, rm: true }))
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan, handler)
      renderizar('/plan?dia=11')
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

      await abrirEjercicio('Peso muerto')
      await userEvent.click(screen.getByRole('button', { name: 'Marcar hecha la serie 1 de Peso muerto' }))
      expect(await screen.findByText('¡Nuevo RM en Peso muerto: 60 kg!')).toBeInTheDocument()
    })

    it('una serie al máximo muestra "máx. reps", "Hecho" abre el cajón con peso precargado y repeticiones vacías', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { cuerpos, handler } = postContado()
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        planCon((ejercicios) => {
          ejercicios[3].series = [
            { id: 1131, orden: 1, tipoCarga: 'KILOS_FIJOS', alMaximo: true, kilos: 60, hecha: false, resultado: null },
          ]
        }),
        handler,
      )
      renderizar('/plan?dia=11')
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

      await abrirEjercicio('Peso muerto')
      expect(fila('Peso muerto', 1)).toHaveTextContent(/^1máx\. reps60 kgHecho$/)
      await userEvent.click(screen.getByRole('button', { name: 'Marcar hecha la serie 1 de Peso muerto' }))
      // No manda el POST: abre el cajón del resultado con el peso precargado y repeticiones vacías.
      expect(cuerpos).toHaveLength(0)
      const cajon = await screen.findByRole('dialog', { name: 'Peso muerto · Serie 1' })
      expect(within(cajon).getByText(/Planificado:/)).toHaveTextContent('Planificado: máx. reps · 60 kg')
      expect(within(cajon).getByRole('textbox', { name: /Peso/ })).toHaveValue('60')
      expect(within(cajon).getByRole('textbox', { name: /Repeticiones/ })).toHaveValue('')

      await userEvent.type(within(cajon).getByRole('textbox', { name: /Repeticiones/ }), '9')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

      await waitFor(() => expect(cuerpos).toEqual([{ serieId: '1131', peso: 60, repeticiones: 9 }]))
    })

    it('el alta propone el peso cargado en la serie anterior mientras la carga planificada no cambie', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { handler } = postContado()
      const resultado = { id: 9, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 65, repeticiones: 5 }
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        planCon((ejercicios) => {
          ejercicios[3].series = [
            { id: 1131, orden: 1, tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 60, hecha: true, resultado },
            { id: 1132, orden: 2, tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 60, hecha: false, resultado: null },
            { id: 1133, orden: 3, tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 60, hecha: false, resultado: null },
            { id: 1134, orden: 4, tipoCarga: 'KILOS_FIJOS', repeticiones: 3, kilos: 70, hecha: false, resultado: null },
          ]
        }),
        handler,
      )
      renderizar('/plan?dia=11')
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await abrirEjercicio('Peso muerto')

      // La serie 2 y la 3 (la 2 sin cargar) proponen los 65 kg de la 1, no los 60 planificados.
      for (const numero of [2, 3]) {
        await userEvent.click(screen.getByRole('button', { name: `Serie ${numero} de Peso muerto` }))
        const cajon = await screen.findByRole('dialog', { name: `Peso muerto · Serie ${numero}` })
        expect(within(cajon).getByText(/Planificado:/)).toHaveTextContent('60 kg')
        expect(within(cajon).getByRole('textbox', { name: /Peso/ })).toHaveValue('65')
        await userEvent.keyboard('{Escape}')
        await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
      }

      // La 4 sube la carga planificada: vale lo planificado.
      await userEvent.click(screen.getByRole('button', { name: 'Serie 4 de Peso muerto' }))
      const cajon = await screen.findByRole('dialog', { name: 'Peso muerto · Serie 4' })
      expect(within(cajon).getByRole('textbox', { name: /Peso/ })).toHaveValue('70')
    })

    it('sin carga, el alta propone el peso cargado en la serie anterior', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { handler } = postContado()
      const resultado = { id: 9, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 10, repeticiones: 12 }
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        planCon((ejercicios) => {
          ejercicios[3].series = [
            { id: 1131, orden: 1, tipoCarga: 'SIN_CARGA', repeticiones: 12, hecha: true, resultado },
            { id: 1132, orden: 2, tipoCarga: 'SIN_CARGA', repeticiones: 12, hecha: false, resultado: null },
          ]
        }),
        handler,
      )
      renderizar('/plan?dia=11')
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await abrirEjercicio('Peso muerto')

      await userEvent.click(screen.getByRole('button', { name: 'Serie 2 de Peso muerto' }))
      const cajon = await screen.findByRole('dialog', { name: 'Peso muerto · Serie 2' })
      expect(within(cajon).getByRole('textbox', { name: /Peso/ })).toHaveValue('10')
    })

    // Decisión 156: las series al máximo se marcan con 0 reps y la carga planificada; solo se
    // saltean las en % sin RM.
    it('"Ejercicio hecho" y "Bloque terminado" marcan las series al máximo con 0 reps y saltean las en % sin RM', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { cuerpos, handler } = postContado()
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        planCon((ejercicios) => {
          // Sentadilla: 2 series normales pendientes y 1 serie al máximo pendiente.
          const seriesSentadilla = ejercicios[0].series as Record<string, unknown>[]
          Object.assign(seriesSentadilla[0], { hecha: false, resultado: null })
          seriesSentadilla.push({
            id: 1103,
            orden: 1103,
            tipoCarga: 'PORCENTAJE_RM',
            alMaximo: true,
            porcentaje: 65,
            kilos: 71.5,
            hecha: false,
            resultado: null,
          })
          // Bloque combinado con Hip thrust (sin RM), Peso muerto (1 normal) y Plancha (al máximo).
          ejercicios[3].combinadoConAnterior = true
          ejercicios[4].combinadoConAnterior = true
          ejercicios[4].series = [
            { id: 1141, orden: 1, tipoCarga: 'SIN_CARGA', alMaximo: true, hecha: false, resultado: null },
          ]
        }),
        handler,
      )
      renderizar('/plan?dia=11')
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await abrirEjercicio('Sentadilla')

      await userEvent.click(screen.getByRole('button', { name: 'Ejercicio hecho' }))
      const confirmacionEjercicio = await screen.findByRole('dialog', { name: 'Sentadilla hecho' })
      expect(within(confirmacionEjercicio).getByText(/¿Marcar hechas 3 series con lo planificado\?/)).toBeInTheDocument()
      expect(
        within(confirmacionEjercicio).getByText('Las series al máximo quedan con 0 reps: cargá las que hiciste desde cada serie.'),
      ).toBeInTheDocument()
      expect(within(confirmacionEjercicio).queryByText(/Falta cargar/)).not.toBeInTheDocument()
      await userEvent.click(within(confirmacionEjercicio).getByRole('button', { name: 'Cancelar' }))
      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())

      const bloque = screen.getByRole('group', { name: 'Ejercicios combinados' })
      await userEvent.click(within(bloque).getByRole('button', { name: 'Combinados · 3 ejercicios' }))
      await userEvent.click(within(bloque).getByRole('button', { name: 'Bloque terminado' }))
      const confirmacionBloque = await screen.findByRole('dialog', { name: 'Bloque terminado' })
      expect(within(confirmacionBloque).getByText(/¿Marcar hechas 2 series con lo planificado\?/)).toBeInTheDocument()
      expect(within(confirmacionBloque).getByText('Falta cargar: Hip thrust serie 1 (% sin RM)')).toBeInTheDocument()
      await userEvent.click(within(confirmacionBloque).getByRole('button', { name: 'Marcar hechas' }))

      await waitFor(() =>
        expect(cuerpos).toEqual([
          { serieId: '1131', peso: 60, repeticiones: 5 },
          { serieId: '1141', peso: 0, repeticiones: 0 },
        ]),
      )
      expect(await screen.findByText('Se marcaron 2 series. Falta cargar: Hip thrust serie 1 (% sin RM)')).toBeInTheDocument()
    })

    // T102 (2026-12-02) y el reporte del 2026-12-04: "Bloque terminado" dejaba sin marcar las
    // series al máximo. Desde la decisión 156 las marca con 0 reps y el bloque queda completo.
    it('tras "Bloque terminado", la serie al máximo queda hecha con 0 reps y se puede corregir desde el cajón', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { cuerpos, handler } = postContado()
      const plan = structuredClone(PLAN)
      const ejercicios = plan.semanas[1].dias[1].ejercicios as unknown as Record<string, unknown>[]
      // Bloque de Peso muerto (2 series normales) y Plancha (1 serie al máximo).
      ejercicios[3].series = [
        { id: 1131, orden: 1, tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 60, hecha: false, resultado: null },
        { id: 1132, orden: 2, tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 60, hecha: false, resultado: null },
      ]
      ejercicios[4].combinadoConAnterior = true
      ejercicios[4].series = [
        { id: 1141, orden: 1, tipoCarga: 'SIN_CARGA', alMaximo: true, hecha: false, resultado: null },
      ]
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        // Como la API: las series con un POST vuelven hechas, con lo que se mandó.
        http.get('/api/jugadores/7/plan', () => {
          const actual = structuredClone(plan)
          const delDia = actual.semanas[1].dias[1].ejercicios as unknown as { series: Record<string, unknown>[] }[]
          for (const serie of delDia.flatMap((ejercicio) => ejercicio.series)) {
            const cuerpo = cuerpos.find((c) => c.serieId === String(serie.id))
            if (cuerpo !== undefined) {
              Object.assign(serie, {
                hecha: true,
                resultado: {
                  id: 50,
                  fecha: '2026-11-30',
                  registradoEn: '2026-11-30T15:00:00Z',
                  peso: cuerpo.peso,
                  repeticiones: cuerpo.repeticiones,
                },
              })
            }
          }
          return HttpResponse.json(actual)
        }),
        handler,
      )
      renderizar('/plan?dia=11')
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

      const bloque = screen.getByRole('group', { name: 'Ejercicios combinados' })
      await userEvent.click(within(bloque).getByRole('button', { name: 'Combinados · 2 ejercicios' }))
      await userEvent.click(within(bloque).getByRole('button', { name: 'Bloque terminado' }))
      const confirmacion = await screen.findByRole('dialog', { name: 'Bloque terminado' })
      expect(within(confirmacion).getByText(/¿Marcar hechas 3 series/)).toBeInTheDocument()
      expect(within(confirmacion).queryByText(/Falta cargar/)).not.toBeInTheDocument()
      await userEvent.click(within(confirmacion).getByRole('button', { name: 'Marcar hechas' }))

      expect(await screen.findByText('Se marcaron 3 series')).toBeInTheDocument()
      expect(cuerpos.map((c) => c.serieId)).toEqual(['1131', '1132', '1141'])
      expect(cuerpos[2]).toEqual({ serieId: '1141', peso: 0, repeticiones: 0 })
      const filaDe = (ejercicio: string, numero: number) =>
        within(bloque).getByRole('button', { name: `Serie ${numero} de ${ejercicio}` }).closest('tr') as HTMLElement
      await waitFor(() => expect(within(filaDe('Plancha', 1)).getByLabelText('hecha')).toBeInTheDocument())
      expect(within(filaDe('Peso muerto', 1)).getByLabelText('hecha')).toBeInTheDocument()
      expect(within(filaDe('Peso muerto', 2)).getByLabelText('hecha')).toBeInTheDocument()
      // Ya no queda nada pendiente en el bloque.
      expect(within(bloque).queryByRole('button', { name: 'Bloque terminado' })).not.toBeInTheDocument()
      expect(screen.queryByRole('button', { name: 'Marcar hecha la serie 1 de Plancha' })).not.toBeInTheDocument()

      // La serie al máximo se corrige desde el cajón, como cualquier resultado.
      await userEvent.click(within(bloque).getByRole('button', { name: 'Serie 1 de Plancha' }))
      const cajon = await screen.findByRole('dialog', { name: 'Plancha · Serie 1' })
      expect(within(cajon).getByRole('button', { name: 'Editar' })).toBeInTheDocument()
    })

    it('un ejercicio con todas las series al máximo tiene "Ejercicio hecho" y las marca con 0 reps y su carga', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { cuerpos, handler } = postContado()
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        planCon((ejercicios) => {
          ejercicios[3].series = [1, 2, 3].map((orden) => ({
            id: 1130 + orden,
            orden,
            tipoCarga: 'KILOS_FIJOS',
            alMaximo: true,
            kilos: 20,
            hecha: false,
            resultado: null,
          }))
        }),
        handler,
      )
      renderizar('/plan?dia=11')
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await abrirEjercicio('Peso muerto')

      await userEvent.click(screen.getByRole('button', { name: 'Ejercicio hecho' }))
      const confirmacion = await screen.findByRole('dialog', { name: 'Peso muerto hecho' })
      expect(within(confirmacion).getByText(/¿Marcar hechas 3 series con lo planificado\?/)).toBeInTheDocument()
      await userEvent.click(within(confirmacion).getByRole('button', { name: 'Marcar hechas' }))

      await waitFor(() =>
        expect(cuerpos).toEqual([
          { serieId: '1131', peso: 20, repeticiones: 0 },
          { serieId: '1132', peso: 20, repeticiones: 0 },
          { serieId: '1133', peso: 20, repeticiones: 0 },
        ]),
      )
      // Mientras la confirmación se cierra no muestra "undefined".
      expect(screen.queryByText(/undefined/)).not.toBeInTheDocument()
    })
  })

  describe('comentario del día', () => {
    const RUTA_COMENTARIO = '/api/jugadores/7/planes/1/dias/:diaId/comentario'

    function seccion(): HTMLElement {
      return screen.getByRole('region', { name: 'Comentario para tu entrenador' })
    }

    /** El plan, que cuenta cuántas veces se pidió. */
    function planContado(plan: object = PLAN) {
      const pedidos = { cantidad: 0 }
      const handler = http.get('/api/jugadores/7/plan', () => {
        pedidos.cantidad++
        return HttpResponse.json(plan)
      })
      return { pedidos, handler }
    }

    const CON_COMENTARIO = planConDia(11, {
      comentario: {
        id: 5,
        texto: 'Me costó la última serie',
        creadoEn: '2026-11-30T15:00:00Z',
        // 02:00 UTC del 3/12 son las 23:00 del 2/12 en Buenos Aires.
        editadoEn: '2026-12-03T02:00:00Z',
      },
    })

    it('el alta manda el texto y vuelve a pedir el plan', async () => {
      ahora('2026-11-30T15:00:00Z')
      const { pedidos, handler } = planContado()
      const cuerpos: unknown[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        handler,
        http.post(RUTA_COMENTARIO, async ({ request, params }) => {
          const cuerpo = (await request.json()) as Record<string, unknown>
          cuerpos.push({ diaId: params.diaId, ...cuerpo })
          return HttpResponse.json({ id: 5, diaId: 11, ...cuerpo, creadoEn: '2026-11-30T15:00:00Z' }, { status: 201 })
        }),
      )
      renderizar('/plan?dia=11')

      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      expect(within(seccion()).getByText('0/1000')).toBeInTheDocument()
      await userEvent.type(within(seccion()).getByRole('textbox', { name: 'Comentario' }), 'Todo bien')
      expect(within(seccion()).getByText('9/1000')).toBeInTheDocument()
      const antes = pedidos.cantidad
      await userEvent.click(within(seccion()).getByRole('button', { name: 'Guardar' }))

      await waitFor(() => expect(pedidos.cantidad).toBe(antes + 1))
      expect(cuerpos).toEqual([{ diaId: '11', texto: 'Todo bien' }])
    })

    it('un comentario en blanco no llega a la API', async () => {
      ahora('2026-11-30T15:00:00Z')
      const cuerpos: unknown[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        conPlan,
        http.post(RUTA_COMENTARIO, () => {
          cuerpos.push('post')
          return HttpResponse.json({}, { status: 201 })
        }),
      )
      renderizar('/plan?dia=11')

      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await userEvent.type(within(seccion()).getByRole('textbox', { name: 'Comentario' }), '   ')
      await userEvent.click(within(seccion()).getByRole('button', { name: 'Guardar' }))

      expect(within(seccion()).getByText('Escribí un comentario')).toBeInTheDocument()
      expect(cuerpos).toHaveLength(0)
    })

    it('la edición precarga el texto y manda el cambio', async () => {
      ahora('2026-12-03T15:00:00Z')
      const { pedidos, handler } = planContado(CON_COMENTARIO)
      const cuerpos: unknown[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        handler,
        http.put(RUTA_COMENTARIO, async ({ request, params }) => {
          const cuerpo = (await request.json()) as Record<string, unknown>
          cuerpos.push({ diaId: params.diaId, ...cuerpo })
          return HttpResponse.json({ id: 5, diaId: 11, ...cuerpo })
        }),
      )
      renderizar('/plan?dia=11')

      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      expect(within(seccion()).getByText('Me costó la última serie')).toBeInTheDocument()
      expect(within(seccion()).getByText('Editado el 2/12')).toBeInTheDocument()
      expect(within(seccion()).queryByRole('textbox')).not.toBeInTheDocument()

      await userEvent.click(within(seccion()).getByRole('button', { name: 'Editar' }))
      const texto = within(seccion()).getByRole('textbox', { name: 'Comentario' })
      expect(texto).toHaveValue('Me costó la última serie')
      await userEvent.clear(texto)
      await userEvent.type(texto, 'Me costó la última')
      await userEvent.click(within(seccion()).getByRole('button', { name: 'Guardar cambios' }))

      await waitFor(() => expect(within(seccion()).queryByRole('textbox')).not.toBeInTheDocument())
      expect(cuerpos).toEqual([{ diaId: '11', texto: 'Me costó la última' }])
      expect(pedidos.cantidad).toBe(2)
    })

    it('borrar pide confirmación y después borra', async () => {
      ahora('2026-12-03T15:00:00Z')
      const { pedidos, handler } = planContado(CON_COMENTARIO)
      const borrados: unknown[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        handler,
        http.delete(RUTA_COMENTARIO, ({ params }) => {
          borrados.push(params.diaId)
          return new HttpResponse(null, { status: 204 })
        }),
      )
      renderizar('/plan?dia=11')

      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await userEvent.click(within(seccion()).getByRole('button', { name: 'Borrar' }))
      expect(within(seccion()).getByText('¿Borrar el comentario?')).toBeInTheDocument()
      await userEvent.click(within(seccion()).getByRole('button', { name: 'Cancelar' }))
      expect(borrados).toHaveLength(0)

      await userEvent.click(within(seccion()).getByRole('button', { name: 'Borrar' }))
      await userEvent.click(within(seccion()).getByRole('button', { name: 'Sí, borrar' }))

      await waitFor(() => expect(pedidos.cantidad).toBe(2))
      expect(borrados).toEqual(['11'])
    })

    it('un 409 se muestra en la sección', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        conPlan,
        http.post(RUTA_COMENTARIO, () =>
          HttpResponse.json(
            { title: 'Conflict', status: 409, detail: 'El día ya tiene un comentario' },
            { status: 409 },
          ),
        ),
      )
      renderizar('/plan?dia=11')

      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await userEvent.type(within(seccion()).getByRole('textbox', { name: 'Comentario' }), 'Hola')
      await userEvent.click(within(seccion()).getByRole('button', { name: 'Guardar' }))

      expect(await within(seccion()).findByRole('alert')).toHaveTextContent('El día ya tiene un comentario')
    })

    it('un día futuro sin comentario no deja escribir', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
      renderizar('/plan?dia=12')

      await screen.findByRole('heading', { name: 'mié 2/12 · Torso' })
      expect(within(seccion()).getByText('Vas a poder comentar este día cuando llegue')).toBeInTheDocument()
      expect(within(seccion()).queryByRole('textbox')).not.toBeInTheDocument()
      expect(within(seccion()).queryByRole('button', { name: 'Guardar' })).not.toBeInTheDocument()
    })
  })

  describe('sensación del día ("¿Cómo terminaste?")', () => {
    const RUTA_SENSACION = '/api/jugadores/7/planes/1/dias/:diaId/sensacion'
    const RUTA_TERMINADO = '/api/jugadores/7/planes/1/dias/:diaId/terminado'

    /** El día 12 (mié 2/12) con su única serie hecha: queda "Completo". */
    function diaCompleto() {
      return planConDia(12, {
        ejercicios: [
          {
            id: 120,
            orden: 1,
            ejercicioId: 3,
            ejercicioNombre: 'Press banca',
            series: [
              {
                id: 1201,
                orden: 1,
                tipoCarga: 'KILOS_FIJOS',
                repeticiones: 8,
                kilos: 40,
                hecha: true,
                resultado: { id: 31, fecha: '2026-12-02', registradoEn: '2026-12-02T14:00:00Z', peso: 40, repeticiones: 8 },
              },
            ],
          },
        ],
      })
    }

    it('aparece abajo de los ejercicios y antes del comentario, sin destacar', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(jugadorConRpe(true), refreshCon(TOKEN_JUGADOR), conPlan)
      renderizar('/plan?dia=11')

      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      const tarjeta = await screen.findByRole('region', { name: '¿Cómo terminaste?' })
      const ultimoEjercicio = screen.getByRole('button', { name: /Plancha/ })
      const comentario = screen.getByRole('region', { name: 'Comentario para tu entrenador' })
      expect(ultimoEjercicio.compareDocumentPosition(tarjeta) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
      expect(tarjeta.compareDocumentPosition(comentario) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
      expect(within(tarjeta).getByRole('heading', { name: '¿Cómo terminaste?' })).toBeInTheDocument()
    })

    it('se destaca con el día completo y con el día terminado', async () => {
      ahora('2026-12-03T15:00:00Z')
      servidor.use(
        jugadorConRpe(true),
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () => HttpResponse.json(diaCompleto())),
      )
      renderizar('/plan?dia=12')

      await screen.findByRole('heading', { name: /mié 2\/12 · Torso/ })
      const tarjeta = await screen.findByRole('region', { name: '¿Cómo terminaste?' })
      expect(within(tarjeta).getByRole('heading', { name: '¡Día completo! ¿Cómo terminaste?' })).toBeInTheDocument()
      cleanup()

      servidor.use(
        http.get('/api/jugadores/7/plan', () => HttpResponse.json(planConDia(11, { terminadoEn: '2026-11-30T15:00:00Z' }))),
      )
      renderizar('/plan?dia=11')
      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      expect(
        within(await screen.findByRole('region', { name: '¿Cómo terminaste?' })).getByRole('heading', {
          name: '¡Día completo! ¿Cómo terminaste?',
        }),
      ).toBeInTheDocument()
    })

    it('tocar "Día terminado" baja hasta la tarjeta, que queda abierta y destacada', async () => {
      ahora('2026-11-30T15:00:00Z')
      let terminado = false
      const espia = vi.spyOn(Element.prototype, 'scrollIntoView')
      servidor.use(
        jugadorConRpe(true),
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () =>
          HttpResponse.json(planConDia(11, { terminadoEn: terminado ? '2026-11-30T15:00:00Z' : undefined })),
        ),
        http.post(RUTA_TERMINADO, () => {
          terminado = true
          return HttpResponse.json({ diaId: 11, terminadoEn: '2026-11-30T15:00:00Z' })
        }),
      )
      renderizar('/plan?dia=11')

      await userEvent.click(await screen.findByRole('button', { name: 'Día terminado' }))

      const tarjeta = await screen.findByRole('region', { name: '¿Cómo terminaste?' })
      await waitFor(() => expect(espia).toHaveBeenCalled())
      expect(espia.mock.contexts.at(-1)).toBe(tarjeta)
      expect(within(tarjeta).getByRole('button', { name: 'Guardar' })).toBeInTheDocument()
      expect(within(tarjeta).getByRole('heading', { name: '¡Día completo! ¿Cómo terminaste?' })).toBeInTheDocument()
      espia.mockRestore()
    })

    it('se carga desde /plan con el POST a la API', async () => {
      ahora('2026-11-30T15:00:00Z')
      const pedidos: { ruta: string; cuerpo: unknown }[] = []
      servidor.use(
        jugadorConRpe(true),
        refreshCon(TOKEN_JUGADOR),
        conPlan,
        http.post(RUTA_SENSACION, async ({ request }) => {
          pedidos.push({ ruta: new URL(request.url).pathname, cuerpo: await request.json() })
          return HttpResponse.json({ id: 4 }, { status: 201 })
        }),
      )
      renderizar('/plan?dia=11')

      const tarjeta = await screen.findByRole('region', { name: '¿Cómo terminaste?' })
      await userEvent.click(within(within(tarjeta).getByRole('group', { name: 'Cansancio' })).getByRole('button', { name: '2' }))
      await userEvent.click(within(within(tarjeta).getByRole('group', { name: 'Esfuerzo' })).getByRole('button', { name: '4' }))
      await userEvent.click(within(within(tarjeta).getByRole('group', { name: 'Dolor' })).getByRole('button', { name: '1' }))
      await userEvent.click(within(tarjeta).getByRole('button', { name: 'Guardar' }))

      await waitFor(() => expect(pedidos).toHaveLength(1))
      expect(pedidos[0]).toEqual({
        ruta: '/api/jugadores/7/planes/1/dias/11/sensacion',
        cuerpo: { cansancio: 2, esfuerzo: 4, dolor: 1, zonas: [] },
      })
    })
  })

  describe('estado del día y RPE', () => {
    const RUTA_ESTADO = '/api/jugadores/7/planes/1/dias/:diaId/estado'
    const RUTA_RESULTADO = '/api/jugadores/7/planes/1/series/:serieId/resultado'

    function seccionEstado(): HTMLElement {
      return screen.getByRole('region', { name: '¿Cómo llegás hoy?' })
    }

    function planContado(plan: object = PLAN) {
      const pedidos = { cantidad: 0 }
      const handler = http.get('/api/jugadores/7/plan', () => {
        pedidos.cantidad++
        return HttpResponse.json(plan)
      })
      return { pedidos, handler }
    }

    it('con rpe apagado oculta lo vacío, pero conserva estado y RPE previos en lectura', async () => {
      ahora('2026-11-30T15:00:00Z')
      const cuerpos: Record<string, unknown>[] = []
      const conDatosPrevios = {
        ...PLAN,
        semanas: PLAN.semanas.map((semana) => ({
          ...semana,
          dias: semana.dias.map((dia) =>
            dia.id !== 11
              ? dia
              : {
                  ...dia,
                  estado: {
                    id: 9,
                    sueno: 4,
                    fatiga: 2,
                    dolor: 1,
                    creadoEn: '2026-11-30T14:00:00Z',
                    editadoEn: '2026-11-30T14:30:00Z',
                  },
                  ejercicios: dia.ejercicios.map((ej, i) =>
                    i !== 0
                      ? ej
                      : {
                          ...ej,
                          series: ej.series.map((s, j) =>
                            j !== 0
                              ? s
                              : {
                                  ...s,
                                  hecha: true,
                                  resultado: {
                                    id: 77,
                                    fecha: '2026-11-30',
                                    registradoEn: '2026-11-30T14:15:00Z',
                                    peso: 80,
                                    repeticiones: 5,
                                    rpe: 7,
                                  },
                                },
                          ),
                        },
                  ),
                },
          ),
        })),
      }
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () => HttpResponse.json(conDatosPrevios)),
        http.put(RUTA_RESULTADO, async ({ request }) => {
          const cuerpo = (await request.json()) as Record<string, unknown>
          cuerpos.push(cuerpo)
          return HttpResponse.json({ id: 77, serieId: 1101, fecha: '2026-11-30', ...cuerpo, rpe: 7, rmActualizado: false })
        }),
      )
      renderizar('/plan?dia=11')

      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      expect(within(seccionEstado()).getByText('Función desactivada · solo lectura')).toBeInTheDocument()
      expect(within(seccionEstado()).getByText('Sueño 4/5 · Fatiga 2/5 · Dolor 1/5')).toBeInTheDocument()
      expect(within(seccionEstado()).getByText('Editado el 30/11')).toBeInTheDocument()
      expect(within(seccionEstado()).queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument()
      await abrirEjercicio('Sentadilla')
      expect(within(fila('Sentadilla', 1)).getByText('Hecho: 80 kg × 5 · RPE 7')).toBeInTheDocument()

      await userEvent.click(screen.getByRole('button', { name: 'Serie 1 de Sentadilla' }))
      const cajon = await screen.findByRole('dialog')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Editar' }))
      expect(within(cajon).queryByLabelText(/RPE/)).not.toBeInTheDocument()
      await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar cambios' }))

      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
      expect(cuerpos[0].rpe).toBeUndefined()
    })

    it('con rpe apagado y sin datos previos no muestra "¿Cómo llegás hoy?" ni RPE', async () => {
      ahora('2026-11-30T15:00:00Z')
      servidor.use(refreshCon(TOKEN_JUGADOR), conPlan)
      renderizar('/plan?dia=11')

      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      expect(screen.queryByRole('region', { name: '¿Cómo llegás hoy?' })).not.toBeInTheDocument()

      await abrirEjercicio('Sentadilla')
      await userEvent.click(screen.getByRole('button', { name: 'Serie 2 de Sentadilla' }))
      const cajon = await screen.findByRole('dialog')
      expect(within(cajon).queryByLabelText(/RPE/)).not.toBeInTheDocument()
    })

    it('con rpe activo permite cargar, validar, editar y borrar "¿Cómo llegás hoy?"', async () => {
      ahora('2026-11-30T15:00:00Z')
      let estadoActual: Record<string, unknown> | null = null
      const pedidosEstado: unknown[] = []
      const { pedidos, handler } = (() => {
        const cont = { cantidad: 0 }
        return {
          pedidos: cont,
          handler: http.get('/api/jugadores/7/plan', () => {
            cont.cantidad++
            return HttpResponse.json(planConDia(11, { estado: estadoActual }))
          }),
        }
      })()
      servidor.use(
        jugadorConRpe(true),
        refreshCon(TOKEN_JUGADOR),
        handler,
        http.post(RUTA_ESTADO, async ({ request }) => {
          const cuerpo = (await request.json()) as Record<string, unknown>
          pedidosEstado.push({ metodo: 'POST', ...cuerpo })
          estadoActual = { id: 9, ...cuerpo, creadoEn: '2026-11-30T15:00:00Z', editadoEn: null }
          return HttpResponse.json(estadoActual, { status: 201 })
        }),
        http.put(RUTA_ESTADO, async ({ request }) => {
          const cuerpo = (await request.json()) as Record<string, unknown>
          pedidosEstado.push({ metodo: 'PUT', ...cuerpo })
          estadoActual = {
            id: 9,
            ...cuerpo,
            creadoEn: '2026-11-30T15:00:00Z',
            editadoEn: '2026-12-03T02:00:00Z',
          }
          return HttpResponse.json(estadoActual)
        }),
        http.delete(RUTA_ESTADO, () => {
          pedidosEstado.push({ metodo: 'DELETE' })
          estadoActual = null
          return new HttpResponse(null, { status: 204 })
        }),
      )
      renderizar('/plan?dia=11')

      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await screen.findByRole('region', { name: '¿Cómo llegás hoy?' })
      await userEvent.click(within(within(seccionEstado()).getByRole('group', { name: 'Sueño' })).getByRole('button', { name: '4' }))
      await userEvent.click(within(seccionEstado()).getByRole('button', { name: 'Guardar' }))
      expect(within(seccionEstado()).getByText('Elegí un valor de 1 a 5 en sueño, fatiga y dolor')).toBeInTheDocument()
      expect(pedidosEstado).toHaveLength(0)

      await userEvent.click(within(within(seccionEstado()).getByRole('group', { name: 'Fatiga' })).getByRole('button', { name: '2' }))
      await userEvent.click(within(within(seccionEstado()).getByRole('group', { name: 'Dolor' })).getByRole('button', { name: '1' }))
      await userEvent.click(within(seccionEstado()).getByRole('button', { name: 'Guardar' }))

      await waitFor(() => expect(pedidos.cantidad).toBe(2))
      expect(within(seccionEstado()).getByText('Sueño 4/5 · Fatiga 2/5 · Dolor 1/5')).toBeInTheDocument()

      await userEvent.click(within(seccionEstado()).getByRole('button', { name: 'Editar' }))
      await userEvent.click(within(within(seccionEstado()).getByRole('group', { name: 'Sueño' })).getByRole('button', { name: '5' }))
      await userEvent.click(within(seccionEstado()).getByRole('button', { name: 'Guardar cambios' }))

      await waitFor(() => expect(pedidos.cantidad).toBe(3))
      expect(within(seccionEstado()).getByText('Sueño 5/5 · Fatiga 2/5 · Dolor 1/5')).toBeInTheDocument()
      expect(within(seccionEstado()).getByText('Editado el 2/12')).toBeInTheDocument()

      await userEvent.click(within(seccionEstado()).getByRole('button', { name: 'Borrar' }))
      expect(within(seccionEstado()).getByText('¿Borrar cómo llegás?')).toBeInTheDocument()
      await userEvent.click(within(seccionEstado()).getByRole('button', { name: 'Sí, borrar' }))

      await waitFor(() => expect(pedidos.cantidad).toBe(4))
      expect(within(seccionEstado()).getByRole('button', { name: 'Guardar' })).toBeInTheDocument()
      expect(pedidosEstado).toEqual([
        { metodo: 'POST', sueno: 4, fatiga: 2, dolor: 1 },
        { metodo: 'PUT', sueno: 5, fatiga: 2, dolor: 1 },
        { metodo: 'DELETE' },
      ])
    })

    it('con rpe activo muestra aviso en día futuro y permite cargar RPE en la serie', async () => {
      ahora('2026-11-30T15:00:00Z')
      const cuerpos: Record<string, unknown>[] = []
      const { handler } = planContado()
      servidor.use(
        jugadorConRpe(true),
        refreshCon(TOKEN_JUGADOR),
        handler,
        http.post(RUTA_RESULTADO, async ({ request }) => {
          const cuerpo = (await request.json()) as Record<string, unknown>
          cuerpos.push(cuerpo)
          return HttpResponse.json(
            { id: 50, serieId: 1102, fecha: '2026-11-30', registradoEn: '2026-11-30T15:00:00Z', ...cuerpo, rmActualizado: false },
            { status: 201 },
          )
        }),
      )
      renderizar('/plan?dia=11')

      await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
      await screen.findByRole('region', { name: '¿Cómo llegás hoy?' })
      await abrirEjercicio('Sentadilla')
      await userEvent.click(screen.getByRole('button', { name: 'Serie 2 de Sentadilla' }))
      const cajon = await screen.findByRole('dialog')
      const campoRpe = within(cajon).getByLabelText('RPE (1 a 10, opcional)')
      await userEvent.type(campoRpe, '11')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
      expect(within(cajon).getByText('El RPE tiene que ser un número entero de 1 a 10')).toBeInTheDocument()
      expect(cuerpos).toHaveLength(0)

      await userEvent.clear(campoRpe)
      await userEvent.type(campoRpe, '8')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
      expect(cuerpos[0].rpe).toBe(8)

      await userEvent.click(screen.getByRole('button', { name: /mié 2\/12 · Torso/ }))
      expect(within(seccionEstado()).getByText('Vas a poder cargar cómo llegás ese día')).toBeInTheDocument()
    })
  })

  describe('circuito en /plan (decisión 154)', () => {
    const RUTA_CIRCUITO = '/api/jugadores/7/planes/1/ejercicios/:ejercicioId/circuito'
    const wakeLockOriginal = Object.getOwnPropertyDescriptor(navigator, 'wakeLock')

    function ahoraConCronometro(instante: string) {
      vi.useFakeTimers({ toFake: ['Date', 'setInterval', 'clearInterval'] })
      vi.setSystemTime(new Date(instante))
    }

    function planConCircuito({
      vueltas = 3,
      soloUnEjercicio = false,
      resultadoCircuito = null,
      activo = true,
      conDiaFuturo = false,
    }: {
      vueltas?: number | null
      soloUnEjercicio?: boolean
      resultadoCircuito?: Record<string, unknown> | null
      activo?: boolean
      conDiaFuturo?: boolean
    } = {}) {
      const hecha = resultadoCircuito !== null
      const ejercicios = [
        {
          id: 500,
          orden: 1,
          ejercicioId: 10,
          ejercicioNombre: 'Burpees',
          combinadoConAnterior: false,
          circuito: true,
          vueltas,
          resultadoCircuito,
          series: [serie(5001, { tipoCarga: 'SIN_CARGA', repeticiones: 10, hecha })],
        },
        ...(soloUnEjercicio
          ? []
          : [
              {
                id: 501,
                orden: 2,
                ejercicioId: 11,
                ejercicioNombre: 'Kettlebell swing',
                combinadoConAnterior: true,
                circuito: false,
                vueltas: null,
                resultadoCircuito: null,
                series: [serie(5011, { tipoCarga: 'KILOS_FIJOS', repeticiones: 15, kilos: 16, hecha })],
              },
            ]),
      ]
      const dias = [
        {
          id: 11,
          numero: 1,
          nombre: 'Metabólico',
          fechaOriginal: '2026-11-30',
          fechaActual: '2026-11-30',
          movidoPorEntrenador: false,
          ejercicios,
        },
        ...(conDiaFuturo
          ? [
              {
                id: 12,
                numero: 2,
                nombre: 'Futuro',
                fechaOriginal: '2026-12-02',
                fechaActual: '2026-12-02',
                movidoPorEntrenador: false,
                ejercicios: [
                  {
                    id: 600,
                    orden: 1,
                    ejercicioId: 10,
                    ejercicioNombre: 'Burpees',
                    combinadoConAnterior: false,
                    circuito: true,
                    vueltas: 2,
                    resultadoCircuito: null,
                    series: [serie(6001, { tipoCarga: 'SIN_CARGA', repeticiones: 10, hecha: false })],
                  },
                ],
              },
            ]
          : []),
      ]
      return {
        id: 1,
        jugadorId: 7,
        nombre: 'Acondicionamiento',
        fechaInicio: '2026-11-30',
        activo,
        semanas: [{ id: 1, numero: 1, dias }],
      }
    }

    afterEach(() => {
      cleanup()
      if (vi.isFakeTimers()) {
        vi.advanceTimersByTime(50)
        vi.useRealTimers()
      }
      localStorage.clear()
      if (wakeLockOriginal !== undefined) {
        Object.defineProperty(navigator, 'wakeLock', wakeLockOriginal)
      } else {
        delete (navigator as { wakeLock?: unknown }).wakeLock
      }
    })

    it('en un día con solo un circuito y vueltas fijas, cronometra, deshace vuelta, usa Wake Lock, detiene al completar y guarda', async () => {
      ahoraConCronometro('2026-11-30T15:00:00Z')
      const liberarWakeLock = vi.fn().mockResolvedValue(undefined)
      const pedirWakeLock = vi.fn().mockResolvedValue({ release: liberarWakeLock })
      Object.defineProperty(navigator, 'wakeLock', {
        configurable: true,
        value: { request: pedirWakeLock },
      })

      let resultadoActual: Record<string, unknown> | null = null
      const cuerpos: unknown[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () =>
          HttpResponse.json(planConCircuito({ vueltas: 3, resultadoCircuito: resultadoActual, conDiaFuturo: true })),
        ),
        http.post(RUTA_CIRCUITO, async ({ request, params }) => {
          const body = (await request.json()) as Record<string, unknown>
          cuerpos.push({ ejercicioId: params.ejercicioId, ...body })
          resultadoActual = {
            id: 90,
            fecha: '2026-11-30',
            registradoEn: '2026-11-30T15:03:25Z',
            ...body,
          }
          return HttpResponse.json({ ejercicioDiaId: 500, ...resultadoActual }, { status: 201 })
        }),
      )

      renderizar('/plan?dia=11')

      expect(await screen.findByText('Circuito · 2 ejercicios')).toBeInTheDocument()
      expect(screen.getByText('3 vueltas')).toBeInTheDocument()
      expect(screen.queryByText('Este día no tiene ejercicios.')).not.toBeInTheDocument()
      expect(screen.getByText('Burpees')).toBeInTheDocument()
      expect(screen.getByText('Kettlebell swing')).toBeInTheDocument()
      expect(screen.getByRole('group', { name: 'Circuito' })).toHaveTextContent('15 reps · 16 kg')

      await userEvent.click(screen.getByRole('button', { name: 'Empezar' }))
      expect(pedirWakeLock).toHaveBeenCalledWith('screen')
      expect(screen.getByRole('timer', { name: 'Cronómetro' })).toHaveTextContent('00:00')
      expect(screen.getByText('0 de 3 vueltas')).toBeInTheDocument()

      act(() => {
        vi.advanceTimersByTime(65_000)
      })
      expect(screen.getByRole('timer', { name: 'Cronómetro' })).toHaveTextContent('01:05')

      await userEvent.click(screen.getByRole('button', { name: '+ Vuelta' }))
      expect(screen.getByText('Vuelta 1 de 3')).toBeInTheDocument()
      expect(screen.getByText('Vuelta 1: 01:05')).toBeInTheDocument()

      act(() => {
        vi.advanceTimersByTime(70_000)
      })
      await userEvent.click(screen.getByRole('button', { name: '+ Vuelta' }))
      expect(screen.getByText('Vuelta 2 de 3')).toBeInTheDocument()

      await userEvent.click(screen.getByRole('button', { name: 'Deshacer vuelta' }))
      expect(screen.getByText('Vuelta 1 de 3')).toBeInTheDocument()
      expect(screen.queryByText(/Vuelta 2:/)).not.toBeInTheDocument()

      act(() => {
        vi.advanceTimersByTime(10_000)
      })
      await userEvent.click(screen.getByRole('button', { name: '+ Vuelta' }))
      expect(screen.getByText('Vuelta 2 de 3')).toBeInTheDocument()
      expect(screen.getByText('Vuelta 2: 01:20')).toBeInTheDocument()

      act(() => {
        vi.advanceTimersByTime(60_000)
      })
      await userEvent.click(screen.getByRole('button', { name: '+ Vuelta' }))

      expect(await screen.findByText('3 vueltas en 03:25')).toBeInTheDocument()
      expect(screen.getByText('Vuelta 1: 01:05')).toBeInTheDocument()
      expect(screen.getByText('Vuelta 2: 01:20')).toBeInTheDocument()
      expect(screen.getByText('Vuelta 3: 01:00')).toBeInTheDocument()
      expect(cuerpos).toEqual([
        { ejercicioId: '500', vueltasCompletadas: 3, duracionSegundos: 205, tiemposVueltas: [65, 80, 60] },
      ])
      expect(liberarWakeLock).toHaveBeenCalled()
      expect(localStorage.getItem('circuito:7:1:500')).toBeNull()
      expect(within(screen.getByRole('button', { name: /lun 30\/11 · Metabólico/ })).getByText('Completo')).toBeInTheDocument()

      // En un día futuro no se puede empezar el circuito.
      await userEvent.click(screen.getByRole('button', { name: /mié 2\/12 · Futuro/ }))
      expect(await screen.findByText('Circuito · 1 ejercicio')).toBeInTheDocument()
      expect(screen.queryByRole('button', { name: 'Empezar' })).not.toBeInTheDocument()
    })

    it('en vueltas libres con 1 ejercicio, "Terminar" detiene el cronómetro y guarda el resultado', async () => {
      ahoraConCronometro('2026-11-30T15:00:00Z')
      let resultadoActual: Record<string, unknown> | null = null
      const cuerpos: unknown[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () =>
          HttpResponse.json(
            planConCircuito({ vueltas: null, soloUnEjercicio: true, resultadoCircuito: resultadoActual }),
          ),
        ),
        http.post(RUTA_CIRCUITO, async ({ request }) => {
          const body = (await request.json()) as Record<string, unknown>
          cuerpos.push(body)
          resultadoActual = { id: 91, fecha: '2026-11-30', registradoEn: '2026-11-30T15:01:20Z', ...body }
          return HttpResponse.json({ ejercicioDiaId: 500, ...resultadoActual }, { status: 201 })
        }),
      )

      renderizar('/plan?dia=11')

      expect(await screen.findByText('Circuito · 1 ejercicio')).toBeInTheDocument()
      expect(screen.getByText('Vueltas libres')).toBeInTheDocument()

      await userEvent.click(screen.getByRole('button', { name: 'Empezar' }))
      expect(screen.getByText('0 vueltas')).toBeInTheDocument()
      expect(screen.getByRole('button', { name: 'Terminar' })).toBeDisabled()
      expect(screen.getByRole('button', { name: 'Deshacer vuelta' })).toBeDisabled()

      act(() => {
        vi.advanceTimersByTime(30_000)
      })
      await userEvent.click(screen.getByRole('button', { name: '+ Vuelta' }))
      expect(screen.getByText('Vuelta 1')).toBeInTheDocument()
      expect(screen.getByRole('button', { name: 'Terminar' })).toBeEnabled()

      act(() => {
        vi.advanceTimersByTime(45_000)
      })
      await userEvent.click(screen.getByRole('button', { name: '+ Vuelta' }))
      expect(screen.getByText('Vuelta 2')).toBeInTheDocument()

      act(() => {
        vi.advanceTimersByTime(5_000)
      })
      await userEvent.click(screen.getByRole('button', { name: 'Terminar' }))

      expect(await screen.findByText('2 vueltas en 01:20')).toBeInTheDocument()
      expect(screen.getByText('Vuelta 1: 00:30')).toBeInTheDocument()
      expect(screen.getByText('Vuelta 2: 00:45')).toBeInTheDocument()
      expect(cuerpos).toEqual([{ vueltasCompletadas: 2, duracionSegundos: 80, tiemposVueltas: [30, 45] }])
    })

    it('conserva el cronómetro en localStorage tras recargar y permite reintentar si falla el guardado', async () => {
      ahoraConCronometro('2026-11-30T15:00:00Z')
      let resultadoActual: Record<string, unknown> | null = null
      let fallarPost = true
      const cuerpos: unknown[] = []
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () =>
          HttpResponse.json(planConCircuito({ vueltas: 2, resultadoCircuito: resultadoActual })),
        ),
        http.post(RUTA_CIRCUITO, async ({ request }) => {
          if (fallarPost) {
            return HttpResponse.json({ title: 'Error', status: 500, detail: 'Error temporal al guardar' }, { status: 500 })
          }
          const body = (await request.json()) as Record<string, unknown>
          cuerpos.push(body)
          resultadoActual = { id: 92, fecha: '2026-11-30', registradoEn: '2026-11-30T15:01:20Z', ...body }
          return HttpResponse.json({ ejercicioDiaId: 500, ...resultadoActual }, { status: 201 })
        }),
      )

      renderizar('/plan?dia=11')

      await screen.findByRole('button', { name: 'Empezar' })
      await userEvent.click(screen.getByRole('button', { name: 'Empezar' }))
      act(() => {
        vi.advanceTimersByTime(40_000)
      })
      await userEvent.click(screen.getByRole('button', { name: '+ Vuelta' }))
      expect(localStorage.getItem('circuito:7:1:500')).not.toBeNull()

      // Simula recargar la página 25 segundos después.
      cleanup()
      act(() => {
        vi.advanceTimersByTime(25_000)
      })
      renderizar('/plan?dia=11')

      expect(await screen.findByRole('timer', { name: 'Cronómetro' })).toHaveTextContent('01:05')
      expect(screen.getByText('Vuelta 1 de 2')).toBeInTheDocument()
      expect(screen.getByText('Vuelta 1: 00:40')).toBeInTheDocument()

      act(() => {
        vi.advanceTimersByTime(15_000)
      })
      await userEvent.click(screen.getByRole('button', { name: '+ Vuelta' }))

      expect(await screen.findByRole('alert')).toHaveTextContent('Error temporal al guardar')
      expect(localStorage.getItem('circuito:7:1:500')).not.toBeNull()
      const circuito = screen.getByRole('group', { name: 'Circuito' })
      expect(within(circuito).getByRole('button', { name: 'Guardar' })).toBeInTheDocument()

      fallarPost = false
      await userEvent.click(within(circuito).getByRole('button', { name: 'Guardar' }))

      expect(await screen.findByText('2 vueltas en 01:20')).toBeInTheDocument()
      expect(localStorage.getItem('circuito:7:1:500')).toBeNull()
      expect(cuerpos).toEqual([{ vueltasCompletadas: 2, duracionSegundos: 80, tiemposVueltas: [40, 40] }])
    })

    it('muestra, edita y borra un resultado guardado y bloquea edición pasados 7 días', async () => {
      ahoraConCronometro('2026-11-30T15:00:00Z')
      let resultadoActual: Record<string, unknown> | null = {
        id: 95,
        fecha: '2026-11-30',
        registradoEn: '2026-11-30T14:00:00Z',
        vueltasCompletadas: 5,
        duracionSegundos: 1112,
        tiemposVueltas: [220, 225, 222, 223, 222],
      }
      const editados: unknown[] = []
      let borrados = 0
      servidor.use(
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/plan', () =>
          HttpResponse.json(planConCircuito({ vueltas: 5, resultadoCircuito: resultadoActual })),
        ),
        http.put(RUTA_CIRCUITO, async ({ request }) => {
          const body = (await request.json()) as Record<string, unknown>
          editados.push(body)
          resultadoActual = { id: 95, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', ...body }
          return HttpResponse.json({ ejercicioDiaId: 500, ...resultadoActual })
        }),
        http.delete(RUTA_CIRCUITO, () => {
          borrados++
          resultadoActual = null
          return new HttpResponse(null, { status: 204 })
        }),
      )

      renderizar('/plan?dia=11')

      expect(await screen.findByText('5 vueltas en 18:32')).toBeInTheDocument()
      expect(screen.getByText('Vuelta 1: 03:40')).toBeInTheDocument()

      await userEvent.click(screen.getByRole('button', { name: 'Editar' }))
      const campoVueltas = screen.getByLabelText('Vueltas')
      const campoDuracion = screen.getByLabelText('Duración (mm:ss)')
      await userEvent.clear(campoVueltas)
      await userEvent.type(campoVueltas, '0')
      await userEvent.clear(campoDuracion)
      await userEvent.type(campoDuracion, 'abc')
      await userEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }))

      expect(screen.getByText('Ingresá una cantidad de vueltas mayor o igual a 1')).toBeInTheDocument()
      expect(screen.getByText('Ingresá la duración en formato mm:ss')).toBeInTheDocument()
      expect(editados).toHaveLength(0)

      await userEvent.clear(campoVueltas)
      await userEvent.type(campoVueltas, '6')
      await userEvent.clear(campoDuracion)
      await userEvent.type(campoDuracion, '20:00')
      await userEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }))

      expect(await screen.findByText('6 vueltas en 20:00')).toBeInTheDocument()
      expect(editados).toEqual([{ vueltasCompletadas: 6, duracionSegundos: 1200, tiemposVueltas: [] }])

      await userEvent.click(screen.getByRole('button', { name: 'Borrar' }))
      expect(screen.getByText('¿Borrar el resultado del circuito?')).toBeInTheDocument()
      await userEvent.click(screen.getByRole('button', { name: 'Sí, borrar' }))

      expect(await screen.findByRole('button', { name: 'Empezar' })).toBeInTheDocument()
      expect(borrados).toBe(1)

      // Pasados 7 días desde registradoEn (cargado el 30/11, hoy 8/12): no permite editar ni borrar.
      cleanup()
      vi.setSystemTime(new Date('2026-12-08T15:00:00Z'))
      resultadoActual = {
        id: 95,
        fecha: '2026-11-30',
        registradoEn: '2026-11-30T14:00:00Z',
        vueltasCompletadas: 5,
        duracionSegundos: 1112,
        tiemposVueltas: [220, 225, 222, 223, 222],
      }
      renderizar('/plan?dia=11')

      expect(await screen.findByText('5 vueltas en 18:32')).toBeInTheDocument()
      expect(screen.getByText('Ya no se puede editar: pasaron 7 días')).toBeInTheDocument()
      expect(screen.queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument()
      expect(screen.queryByRole('button', { name: 'Borrar' })).not.toBeInTheDocument()

      // En un plan inactivo tampoco aparece "Empezar".
      cleanup()
      servidor.use(
        http.get('/api/jugadores/7/plan', () =>
          HttpResponse.json(planConCircuito({ vueltas: 3, resultadoCircuito: null, activo: false })),
        ),
      )
      renderizar('/plan?dia=11')
      expect(await screen.findByText('Circuito · 2 ejercicios')).toBeInTheDocument()
      expect(screen.queryByRole('button', { name: 'Empezar' })).not.toBeInTheDocument()
    })
  })
})

describe('RM del jugador', () => {
  // El gráfico baja en su propio chunk (decisión 119): se carga antes para que el test no espere el módulo.
  beforeAll(() => import('./paginas/GraficoRM'))

  /** Fija "ahora" sin tocar los timers (MSW y Testing Library los usan). */
  function ahora(instante: string) {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(instante))
  }

  afterEach(() => {
    vi.useRealTimers()
  })

  /** Despliega el historial de un ejercicio y lo devuelve. */
  async function historial(ejercicio: string): Promise<HTMLElement> {
    await userEvent.click(await screen.findByRole('button', { name: new RegExp(`^${ejercicio}`) }))
    return screen.findByRole('list', { name: `Historial de ${ejercicio}` })
  }

  function registro(lista: HTMLElement, n: number): HTMLElement {
    return within(lista).getAllByRole('listitem')[n]
  }

  it('lista cada ejercicio con su RM vigente y despliega el historial', async () => {
    servidor.use(refreshCon(TOKEN_JUGADOR), rmsContados().handler)
    renderizar('/rm')

    expect(await screen.findByRole('heading', { name: 'Mis RM' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Mis RM' })).toHaveAttribute('href', '/rm')
    const filas = await screen.findAllByRole('button', { name: /kg ·/ })
    expect(filas.map((fila) => fila.textContent)).toEqual([
      'Hip thrust100 kg · 12/11/2026',
      'Sentadilla110 kg · 20/11/2026',
    ])

    const lista = await historial('Hip thrust')
    expect(registro(lista, 0)).toHaveTextContent('100 kg · 12/11/2026Vigente')
    expect(registro(lista, 1)).toHaveTextContent('92,5 kg · 1/10/2026')
    expect(registro(lista, 1)).not.toHaveTextContent('Vigente')
  })

  it('al abrir la fila muestra el gráfico arriba del historial, con "1 año" por defecto', async () => {
    servidor.use(refreshCon(TOKEN_JUGADOR), rmsContados().handler)
    renderizar('/rm')

    const lista = await historial('Hip thrust')
    const grafico = await screen.findByRole('img', { name: 'Evolución del RM de Hip thrust' })
    expect(screen.getByRole('radio', { name: '1 año' })).toBeChecked()
    expect(grafico.compareDocumentPosition(lista) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    expect(screen.queryByRole('img', { name: 'Evolución del RM de Sentadilla' })).not.toBeInTheDocument()
  })

  it('el rango se cambia y queda en ?rango=', async () => {
    servidor.use(refreshCon(TOKEN_JUGADOR), rmsContados().handler)
    const router = renderizar('/rm?rango=3m')

    await historial('Hip thrust')
    expect(await screen.findByRole('radio', { name: '3 meses' })).toBeChecked()
    await userEvent.click(screen.getByRole('radio', { name: 'Todo' }))

    await waitFor(() => expect(router.state.location.search).toBe('?rango=todo'))
    expect(screen.getByRole('radio', { name: 'Todo' })).toBeChecked()
  })

  it('con un solo RM muestra el punto y pide cargar otro', async () => {
    servidor.use(refreshCon(TOKEN_JUGADOR), rmsContados().handler)
    renderizar('/rm')

    await historial('Sentadilla')
    expect(await screen.findByRole('img', { name: 'Evolución del RM de Sentadilla' })).toBeInTheDocument()
    expect(screen.getByText('Cargá otro RM para ver la evolución')).toBeInTheDocument()
    expect(screen.queryByRole('radio', { name: '1 año' })).not.toBeInTheDocument()
  })

  it('sin RM muestra el mensaje y el botón para cargar', async () => {
    servidor.use(refreshCon(TOKEN_JUGADOR), rmsContados([]).handler)
    renderizar('/rm')

    expect(await screen.findByText('Todavía no cargaste ningún RM')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Cargar RM' })).toBeInTheDocument()
  })

  it('el alta manda {ejercicioId, peso, fecha} y vuelve a pedir los RM', async () => {
    ahora('2026-11-29T15:00:00Z')
    const { pedidos, handler } = rmsContados()
    const altas: unknown[] = []
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      handler,
      conEjercicios,
      http.post('/api/jugadores/7/rm', async ({ request }) => {
        altas.push(await request.json())
        return HttpResponse.json({ id: 50, ejercicioId: 3, peso: 82.5, fecha: '2026-11-20' }, { status: 201 })
      }),
    )
    renderizar('/rm')

    await userEvent.click(await screen.findByRole('button', { name: 'Cargar RM' }))
    const cajon = await screen.findByRole('dialog', { name: 'Cargar RM' })
    const fecha = within(cajon).getByLabelText(/Fecha/)
    // Hoy por defecto, y nunca futura.
    expect(fecha).toHaveValue('2026-11-29')
    expect(fecha).toHaveAttribute('max', '2026-11-29')

    await userEvent.click(within(cajon).getByRole('combobox', { name: /Ejercicio/ }))
    await userEvent.type(within(cajon).getByRole('combobox', { name: /Ejercicio/ }), 'press')
    await userEvent.click(await screen.findByRole('option', { name: 'Press banca FUERZA', hidden: true }))
    await userEvent.type(within(cajon).getByLabelText(/Peso/), '82,5')
    fireEvent.change(fecha, { target: { value: '2026-11-20' } })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    await waitFor(() => expect(pedidos.cantidad).toBe(2))
    expect(altas).toEqual([{ ejercicioId: 3, peso: 82.5, fecha: '2026-11-20' }])
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Cargar RM' })).not.toBeInTheDocument())
  })

  it('un peso inválido no llama a la API', async () => {
    ahora('2026-11-29T15:00:00Z')
    let altas = 0
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      rmsContados().handler,
      conEjercicios,
      http.post('/api/jugadores/7/rm', () => {
        altas++
        return HttpResponse.json({}, { status: 201 })
      }),
    )
    renderizar('/rm?cargar=4')

    const cajon = await screen.findByRole('dialog', { name: 'Cargar RM' })
    const peso = within(cajon).getByLabelText(/Peso/)
    for (const invalido of ['0', '-5', 'abc', '80.5.1']) {
      await userEvent.clear(peso)
      await userEvent.type(peso, invalido)
      await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
      expect(within(cajon).getByText('Ingresá un peso mayor que 0 (con coma decimal)')).toBeInTheDocument()
    }
    expect(altas).toBe(0)
  })

  it('un 404 de la API se muestra en el cajón', async () => {
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      rmsContados().handler,
      conEjercicios,
      http.post('/api/jugadores/7/rm', () =>
        HttpResponse.json({ title: 'Not Found', status: 404, detail: 'El ejercicio no existe' }, { status: 404 }),
      ),
    )
    renderizar('/rm?cargar=4')

    const cajon = await screen.findByRole('dialog', { name: 'Cargar RM' })
    await waitFor(() => expect(within(cajon).getByRole('combobox', { name: /Ejercicio/ })).toHaveValue('Hip thrust'))
    await userEvent.type(within(cajon).getByLabelText(/Peso/), '100')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    expect(await within(cajon).findByRole('alert')).toHaveTextContent('El ejercicio no existe')
  })

  it('la edición cambia peso y fecha con PUT, sin cambiar el ejercicio', async () => {
    ahora('2026-11-29T15:00:00Z')
    const { pedidos, handler } = rmsContados()
    const ediciones: unknown[] = []
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      handler,
      http.put('/api/jugadores/7/rm/:rmId', async ({ params, request }) => {
        ediciones.push({ rmId: params.rmId, cuerpo: await request.json() })
        return HttpResponse.json({ id: 40, ejercicioId: 4, peso: 95, fecha: '2026-10-02' })
      }),
    )
    renderizar('/rm')

    const lista = await historial('Hip thrust')
    await userEvent.click(within(registro(lista, 1)).getByRole('button', { name: 'Editar' }))
    const cajon = await screen.findByRole('dialog', { name: 'Editar RM' })
    expect(within(cajon).getByText('Hip thrust')).toBeInTheDocument()
    expect(within(cajon).queryByRole('combobox', { name: /Ejercicio/ })).not.toBeInTheDocument()
    const peso = within(cajon).getByLabelText(/Peso/)
    expect(peso).toHaveValue('92,5')
    expect(within(cajon).getByLabelText(/Fecha/)).toHaveValue('2026-10-01')

    await userEvent.clear(peso)
    await userEvent.type(peso, '95')
    fireEvent.change(within(cajon).getByLabelText(/Fecha/), { target: { value: '2026-10-02' } })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() => expect(pedidos.cantidad).toBe(2))
    expect(ediciones).toEqual([{ rmId: '40', cuerpo: { peso: 95, fecha: '2026-10-02' } }])
  })

  it('borrar pide confirmación y después borra', async () => {
    const { pedidos, handler } = rmsContados()
    const borrados: unknown[] = []
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      handler,
      http.delete('/api/jugadores/7/rm/:rmId', ({ params }) => {
        borrados.push(params.rmId)
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderizar('/rm')

    const lista = await historial('Hip thrust')
    await userEvent.click(within(registro(lista, 0)).getByRole('button', { name: 'Borrar' }))
    let cajon = await screen.findByRole('dialog', { name: 'Borrar RM' })
    expect(within(cajon).getByText('¿Borrar el RM de 100 kg del 12/11?')).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Cancelar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Borrar RM' })).not.toBeInTheDocument())
    expect(borrados).toHaveLength(0)

    await userEvent.click(within(registro(lista, 0)).getByRole('button', { name: 'Borrar' }))
    cajon = await screen.findByRole('dialog', { name: 'Borrar RM' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Sí, borrar' }))

    await waitFor(() => expect(pedidos.cantidad).toBe(2))
    expect(borrados).toEqual(['41'])
  })

  it('el alta busca el ejercicio por palabras, con el tipo al lado y hasta 20', async () => {
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      rmsContados().handler,
      http.get('/api/ejercicios', () => HttpResponse.json(CATALOGO_BUSCADOR)),
    )
    renderizar('/rm')

    await userEvent.click(await screen.findByRole('button', { name: 'Cargar RM' }))
    const cajon = await screen.findByRole('dialog', { name: 'Cargar RM' })
    const combobox = within(cajon).getByRole('combobox', { name: /Ejercicio/ })
    await waitFor(() => expect(combobox).toHaveAttribute('placeholder', 'Buscá un ejercicio'))
    expect(await opcionesAlBuscar(combobox, 'cajon activacion')).toEqual([
      'Activación en cajón bajo WU',
      'Salto al cajón (activación) PLIO',
    ])
    expect(await opcionesAlBuscar(combobox, '')).toHaveLength(20)
  })

  it('oculta variantes con rmBaseId en el selector manual, salvo al llegar con ?cargar=<id>', async () => {
    const catalogoConVariantes = [
      { id: 1, nombre: 'Arranque', tipo: 'P', activo: true },
      { id: 2, nombre: 'Arranque colgado', tipo: 'P', activo: true, rmBaseId: 1, rmBaseNombre: 'Arranque' },
      { id: 3, nombre: 'Tirón de arranque', tipo: 'P', activo: true, rmBaseId: 1, rmBaseNombre: 'Arranque' },
    ]
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      rmsContados().handler,
      http.get('/api/ejercicios', () => HttpResponse.json(catalogoConVariantes)),
    )

    renderizar('/rm')
    await userEvent.click(await screen.findByRole('button', { name: 'Cargar RM' }))
    const cajonManual = await screen.findByRole('dialog', { name: 'Cargar RM' })
    const comboboxManual = within(cajonManual).getByRole('combobox', { name: /Ejercicio/ })
    await waitFor(() => expect(comboboxManual).toHaveAttribute('placeholder', 'Buscá un ejercicio'))
    expect(await opcionesAlBuscar(comboboxManual, '')).toEqual(['Arranque P'])
    cleanup()

    renderizar('/rm?cargar=2')
    const cajonLink = await screen.findByRole('dialog', { name: 'Cargar RM' })
    const comboboxLink = within(cajonLink).getByRole('combobox', { name: /Ejercicio/ })
    await waitFor(() => expect(comboboxLink).toHaveValue('Arranque colgado'))
    expect(await opcionesAlBuscar(comboboxLink, '')).toEqual(['Arranque P', 'Arranque colgado P'])
  })
})

describe('progreso del jugador', () => {
  // Del más nuevo al más viejo (decisión 73).
  const PLANES = [
    { id: 2, nombre: 'Fuerza 2', fechaInicio: '2026-11-30', activo: true, semanas: 2 },
    { id: 1, nombre: 'Fuerza 1', fechaInicio: '2026-10-05', activo: false, semanas: 1 },
  ]

  const PROGRESO_PLAN_2 = {
    planId: 2,
    seriesPlanificadas: 50,
    seriesHechas: 36,
    porcentaje: 72,
    semanas: [
      { inicio: '2026-11-30', fin: '2026-12-06', seriesPlanificadas: 20, seriesHechas: 18, porcentaje: 90, volumen: 4250.5 },
      { inicio: '2026-12-07', fin: '2026-12-13', seriesPlanificadas: 30, seriesHechas: 18, porcentaje: 60, volumen: 3000 },
    ],
  }

  const PROGRESO_PLAN_1 = {
    planId: 1,
    seriesPlanificadas: 10,
    seriesHechas: 4,
    porcentaje: 40,
    semanas: [{ inicio: '2026-10-05', fin: '2026-10-11', seriesPlanificadas: 10, seriesHechas: 4, porcentaje: 40, volumen: 900 }],
  }

  // Solo lo que usa el historial: los ejercicios del plan elegido.
  const PLAN_2 = {
    id: 2,
    semanas: [
      {
        dias: [
          {
            ejercicios: [
              { id: 21, ejercicioId: 1, ejercicioNombre: 'Sentadilla', series: [] },
              { id: 22, ejercicioId: 4, ejercicioNombre: 'Hip thrust', series: [] },
            ],
          },
          { ejercicios: [{ id: 23, ejercicioId: 1, ejercicioNombre: 'Sentadilla', series: [] }] },
        ],
      },
    ],
  }

  const HISTORIAL_SENTADILLA = {
    ejercicioId: 1,
    ejercicioNombre: 'Sentadilla',
    cantidadSeries: 3,
    pesoMaximo: 105,
    resultados: [
      { id: 3, serieId: 30, planId: 2, fecha: '2026-12-09', peso: 105, repeticiones: 3 },
      { id: 2, serieId: null, planId: null, fecha: '2026-12-02', peso: 100, repeticiones: 5 },
      { id: 1, serieId: 10, planId: 1, fecha: '2026-10-07', peso: 90, repeticiones: 5, repeticionesParte2: 2 },
    ],
  }

  /** Los handlers de un jugador con dos planes; cada progreso pedido queda en `pedidos`. */
  function conPlanes(progresos: Record<string, object> = { 2: PROGRESO_PLAN_2, 1: PROGRESO_PLAN_1 }) {
    const pedidos: string[] = []
    return {
      pedidos,
      handlers: [
        refreshCon(TOKEN_JUGADOR),
        http.get('/api/jugadores/7/planes', () => HttpResponse.json(PLANES)),
        http.get('/api/jugadores/7/planes/:planId/progreso', ({ params }) => {
          pedidos.push(String(params.planId))
          return HttpResponse.json(progresos[String(params.planId)])
        }),
        http.get('/api/jugadores/7/planes/:planId', () => HttpResponse.json(PLAN_2)),
        http.get('/api/jugadores/7', () =>
          HttpResponse.json({
            id: 7,
            nombre: 'Ana',
            email: 'ana@ejemplo.com',
            rol: 'JUGADOR',
            activo: true,
            funciones: { pesoCorporal: false, rpe: false, clips: false },
          }),
        ),
        http.get('/api/jugadores/7/peso-corporal', () => HttpResponse.json([])),
        conEjercicios,
      ],
    }
  }

  function filas(tabla: string): string[][] {
    const filasDeLaTabla = within(screen.getByRole('table', { name: tabla })).getAllByRole('row').slice(1)
    return filasDeLaTabla.map((fila) => within(fila).getAllByRole('cell').map((celda) => celda.textContent ?? ''))
  }

  async function elegirEjercicio(nombre: string) {
    await userEvent.click(await screen.findByRole('combobox', { name: 'Ejercicio' }))
    await userEvent.click(await screen.findByRole('option', { name: nombre, hidden: true }))
  }

  it('muestra el cumplimiento total y, por semana, el cumplimiento y el volumen en tablas', async () => {
    const { pedidos, handlers } = conPlanes()
    servidor.use(...handlers)
    renderizar('/progreso')

    expect(await screen.findByRole('heading', { name: 'Progreso' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Progreso' })).toHaveAttribute('href', '/progreso')
    // El activo por defecto.
    expect(await screen.findByRole('combobox', { name: 'Plan' })).toHaveValue('Fuerza 2 (desde 30/11/2026) · activo')
    const total = await screen.findByRole('group', { name: 'Cumplimiento total' })
    expect(within(total).getByText('72 %')).toBeInTheDocument()
    expect(within(total).getByText('36 de 50 series hasta hoy')).toBeInTheDocument()

    expect(filas('Cumplimiento por semana')).toEqual([
      ['30/11', '18 de 20', '90 %'],
      ['7/12', '18 de 30', '60 %'],
    ])
    expect(filas('Volumen por semana')).toEqual([
      ['30/11', '4.250,5 kg'],
      ['7/12', '3.000 kg'],
    ])
    expect(pedidos).toEqual(['2'])
  })

  it('con porcentaje null avisa que todavía no hay series para contar', async () => {
    const { handlers } = conPlanes({
      2: {
        planId: 2,
        seriesPlanificadas: 0,
        seriesHechas: 0,
        porcentaje: null,
        semanas: [
          { inicio: '2026-11-30', fin: '2026-12-06', seriesPlanificadas: 0, seriesHechas: 0, porcentaje: null, volumen: 0 },
        ],
      },
    })
    servidor.use(...handlers)
    renderizar('/progreso')

    expect(await screen.findByText('Todavía no hay series para contar')).toBeInTheDocument()
    expect(screen.queryByRole('group', { name: 'Cumplimiento total' })).not.toBeInTheDocument()
    expect(filas('Cumplimiento por semana')).toEqual([['30/11', '0 de 0', '—']])
  })

  it('al cambiar de plan muestra el progreso del elegido', async () => {
    const { pedidos, handlers } = conPlanes()
    servidor.use(...handlers)
    renderizar('/progreso')

    await screen.findByRole('group', { name: 'Cumplimiento total' })
    await userEvent.click(screen.getByRole('combobox', { name: 'Plan' }))
    await userEvent.click(await screen.findByRole('option', { name: 'Fuerza 1 (desde 5/10/2026)', hidden: true }))

    await waitFor(() => expect(filas('Volumen por semana')).toEqual([['5/10', '900 kg']]))
    expect(within(screen.getByRole('group', { name: 'Cumplimiento total' })).getByText('40 %')).toBeInTheDocument()
    expect(filas('Cumplimiento por semana')).toEqual([['5/10', '4 de 10', '40 %']])
    expect(pedidos).toEqual(['2', '1'])
  })

  it('el historial agrupa los ejercicios del plan primero y muestra el peso máximo y los resultados', async () => {
    const { handlers } = conPlanes()
    servidor.use(
      ...handlers,
      http.get('/api/jugadores/7/progreso/ejercicios/1', () => HttpResponse.json(HISTORIAL_SENTADILLA)),
    )
    renderizar('/progreso')

    await userEvent.click(await screen.findByRole('combobox', { name: 'Ejercicio' }))
    await waitFor(() =>
      expect(
        within(screen.getByRole('listbox', { name: 'Ejercicio', hidden: true }))
          .getAllByRole('option', { hidden: true })
          .map((opcion) => opcion.textContent),
      ).toEqual(['Sentadilla FUERZA', 'Hip thrust FUERZA', 'Press banca FUERZA']),
    )
    expect(screen.getByText('De este plan')).toBeInTheDocument()
    expect(screen.getByText('Otros')).toBeInTheDocument()
    await userEvent.click(screen.getByRole('option', { name: 'Sentadilla FUERZA', hidden: true }))

    expect(await screen.findByText('Peso máximo: 105 kg')).toBeInTheDocument()
    const resultados = within(screen.getByRole('list', { name: 'Resultados' })).getAllByRole('listitem')
    expect(resultados.map((resultado) => resultado.textContent)).toEqual([
      '9/12/2026105 kg × 3',
      '2/12/2026100 kg × 5De una serie quitada',
      '7/10/202690 kg × 5 + 2De otro plan',
    ])
  })

  it('un ejercicio sin resultados lo dice', async () => {
    const { handlers } = conPlanes()
    servidor.use(
      ...handlers,
      http.get('/api/jugadores/7/progreso/ejercicios/3', () =>
        HttpResponse.json({ ejercicioId: 3, ejercicioNombre: 'Press banca', cantidadSeries: 0, pesoMaximo: null, resultados: [] }),
      ),
    )
    renderizar('/progreso')

    await elegirEjercicio('Press banca FUERZA')

    expect(await screen.findByText('Sin resultados')).toBeInTheDocument()
    expect(screen.queryByText(/Peso máximo/)).not.toBeInTheDocument()
    expect(screen.queryByRole('list', { name: 'Resultados' })).not.toBeInTheDocument()
  })

  it('un jugador sin planes ve el aviso', async () => {
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      http.get('/api/jugadores/7/planes', () => HttpResponse.json([])),
      http.get('/api/jugadores/7', () =>
        HttpResponse.json({
          id: 7,
          nombre: 'Ana',
          email: 'ana@ejemplo.com',
          rol: 'JUGADOR',
          activo: true,
          funciones: { pesoCorporal: false, rpe: false, clips: false },
        }),
      ),
      http.get('/api/jugadores/7/peso-corporal', () => HttpResponse.json([])),
    )
    renderizar('/progreso')

    expect(await screen.findByText('Todavía no tenés planes; tu progreso va a aparecer acá')).toBeInTheDocument()
    expect(screen.queryByRole('combobox', { name: 'Plan' })).not.toBeInTheDocument()
  })

  it('el historial busca por palabras, con el tipo al lado y hasta 20', async () => {
    const { handlers } = conPlanes()
    // El catálogo del buscador va antes que el de conPlanes: gana el primero.
    servidor.use(http.get('/api/ejercicios', () => HttpResponse.json(CATALOGO_BUSCADOR)), ...handlers)
    renderizar('/progreso')

    const combobox = await screen.findByRole('combobox', { name: 'Ejercicio' })
    await waitFor(() => expect(combobox).toHaveAttribute('placeholder', 'Buscá un ejercicio'))
    expect(await opcionesAlBuscar(combobox, 'cajon activacion')).toEqual([
      'Activación en cajón bajo WU',
      'Salto al cajón (activación) PLIO',
    ])
    // Los del plan van primero; sin tipo en el catálogo, solo con el nombre.
    const todas = await opcionesAlBuscar(combobox, '')
    expect(todas).toHaveLength(20)
    expect(todas[0]).toBe('Sentadilla')
  })
})

describe('inicio del entrenador', () => {
  beforeEach(() => {
    servidor.use(http.get('/api/yo/avisos', () => HttpResponse.json([])))
  })

  it('al ENTRENADOR, "/" lo lleva a /hoy y el menú tiene "Hoy" primero sin "Inicio"', async () => {
    servidor.use(
      refreshCon(TOKEN_ENTRENADOR),
      http.get('/api/entrenador/panel', () =>
        HttpResponse.json({
          hoy: '2026-12-02',
          inicioSemana: '2026-11-30',
          finSemana: '2026-12-06',
          jugadores: [],
        }),
      ),
    )
    const router = renderizar('/')

    expect(await screen.findByRole('heading', { name: 'Hoy' })).toBeInTheDocument()
    expect(await screen.findByText('Todavía no tenés jugadores activos')).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/hoy')
    const menu = screen.getByRole('navigation', { name: 'Menú principal' })
    expect(within(menu).getAllByRole('link').map((enlace) => [enlace.textContent, enlace.getAttribute('href')])).toEqual([
      ['Hoy', '/hoy'],
      ['Jugadores', '/jugadores'],
      ['Invitaciones', '/codigos'],
      ['Plantillas', '/plantillas'],
      ['Ejercicios', '/ejercicios'],
      ['Avisos', '/avisos'],
      ['Cambiar contraseña', '/cambiar-password'],
    ])
    expect(screen.queryByRole('link', { name: 'Inicio' })).not.toBeInTheDocument()
  })

  it('en el plan y el progreso de un jugador, el menú marca solo "Jugadores"', async () => {
    servidor.use(refreshCon(TOKEN_ENTRENADOR))
    const rutasDeJugador: RouteObject[] = [
      {
        element: <ProveedorSesion />,
        children: [
          {
            element: <RequiereSesion />,
            children: [
              {
                element: <Marco />,
                children: [
                  { path: '/jugadores/:id/plan', element: <p>Plan de un jugador</p> },
                  { path: '/jugadores/:id/progreso', element: <p>Progreso de un jugador</p> },
                ],
              },
            ],
          },
        ],
      },
    ]
    const router = renderizar('/jugadores/9/plan', rutasDeJugador)
    const marcadas = () => screen.getAllByRole('link').filter((link) => link.hasAttribute('data-active'))

    expect(await screen.findByText('Plan de un jugador')).toBeInTheDocument()
    expect(marcadas().map((link) => link.textContent)).toEqual(['Jugadores'])

    await router.navigate('/jugadores/9/progreso')
    expect(await screen.findByText('Progreso de un jugador')).toBeInTheDocument()
    expect(marcadas().map((link) => link.textContent)).toEqual(['Jugadores'])
  })

  it('un JUGADOR que entra a /hoy, /jugadores o /codigos va a /sin-permiso', async () => {
    servidor.use(refreshCon(TOKEN_JUGADOR))
    const router = renderizar('/hoy')

    expect(await screen.findByRole('heading', { name: 'No tenés permiso para ver esto' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/sin-permiso')

    await router.navigate('/jugadores')
    await waitFor(() => expect(router.state.location.pathname).toBe('/sin-permiso'))

    await router.navigate('/codigos')
    await waitFor(() => expect(router.state.location.pathname).toBe('/sin-permiso'))
    expect(screen.getByRole('heading', { name: 'No tenés permiso para ver esto' })).toBeInTheDocument()
  })
})

describe('inicio del ADMIN', () => {
  it('al ADMIN, "/" lo lleva a /usuarios y el menú tiene "Usuarios" sin "Inicio"', async () => {
    servidor.use(refreshCon(TOKEN_ADMIN), usuariosDelAdmin)
    const router = renderizar('/')

    expect(await screen.findByRole('heading', { name: 'Usuarios' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/usuarios')
    expect(screen.getByRole('link', { name: 'Usuarios' })).toHaveAttribute('href', '/usuarios')
    expect(screen.getByRole('link', { name: 'Cambiar contraseña' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Inicio' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Jugadores' })).not.toBeInTheDocument()
  })

  it('el menú del ADMIN es "Usuarios · Plantillas · Ejercicios · Auditoría · Cambiar contraseña" (decisiones 111 y 112)', async () => {
    servidor.use(refreshCon(TOKEN_ADMIN), usuariosDelAdmin)
    renderizar('/usuarios')

    const menu = await screen.findByRole('navigation', { name: 'Menú principal' })
    await screen.findByRole('link', { name: 'Usuarios' })
    expect(within(menu).getAllByRole('link').map((enlace) => [enlace.textContent, enlace.getAttribute('href')])).toEqual([
      ['Usuarios', '/usuarios'],
      ['Plantillas', '/plantillas'],
      ['Ejercicios', '/ejercicios'],
      ['Auditoría', '/auditoria'],
      ['Cambiar contraseña', '/cambiar-password'],
    ])
  })

  it('un ENTRENADOR que entra a /auditoria va a /sin-permiso', async () => {
    servidor.use(refreshCon(TOKEN_ENTRENADOR))
    const router = renderizar('/auditoria')

    expect(await screen.findByRole('heading', { name: 'No tenés permiso para ver esto' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/sin-permiso')
  })

  it('un JUGADOR que entra a /plantillas o /ejercicios va a /sin-permiso', async () => {
    servidor.use(refreshCon(TOKEN_JUGADOR))
    const router = renderizar('/plantillas')

    expect(await screen.findByRole('heading', { name: 'No tenés permiso para ver esto' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/sin-permiso')

    await router.navigate('/ejercicios')
    await waitFor(() => expect(router.state.location.pathname).toBe('/sin-permiso'))
  })

  it('un ENTRENADOR que entra a /usuarios va a /sin-permiso', async () => {
    servidor.use(refreshCon(TOKEN_ENTRENADOR))
    const router = renderizar('/usuarios')

    expect(await screen.findByRole('heading', { name: 'No tenés permiso para ver esto' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/sin-permiso')
    expect(screen.queryByRole('link', { name: 'Usuarios' })).not.toBeInTheDocument()
  })
})
