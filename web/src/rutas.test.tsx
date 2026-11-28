import { MantineProvider } from '@mantine/core'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { createMemoryRouter, type RouteObject } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { afterEach, describe, expect, it } from 'vitest'

import { borrarToken, obtenerToken } from './api/sesion'
import { SinPermiso } from './paginas/SinPermiso'
import { rutas } from './rutas'
import { ProveedorSesion } from './sesion/ProveedorSesion'
import { RequiereSesion } from './sesion/RequiereSesion'
import { servidor } from './test/setup'

/** Un access token con el payload dado; la web no verifica la firma. */
function token(payload: Record<string, unknown>): string {
  const base64Url = (texto: string) =>
    btoa(texto).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
  return `${base64Url('{"alg":"HS256"}')}.${base64Url(JSON.stringify(payload))}.firma`
}

const TOKEN_JUGADOR = token({ sub: '7', rol: 'JUGADOR' })
const TOKEN_A_CAMBIAR = token({ sub: '7', rol: 'JUGADOR', debeCambiarPassword: true })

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

const yoAna = http.get('/api/yo', () =>
  HttpResponse.json({ id: 7, nombre: 'Ana', apellido: 'Pérez', email: 'ana@ejemplo.com', rol: 'JUGADOR' }),
)

function renderizar(ruta: string, rutasDelTest: RouteObject[] = rutas) {
  const router = createMemoryRouter(rutasDelTest, { initialEntries: [ruta] })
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

afterEach(() => {
  borrarToken()
})

describe('login', () => {
  it('un login correcto lleva al inicio con el nombre', async () => {
    servidor.use(
      refreshSinSesion,
      http.post('/api/auth/login', () => respuestaDeToken(TOKEN_JUGADOR)),
      yoAna,
    )
    renderizar('/')

    await screen.findByRole('heading', { name: 'Entrar' })
    await userEvent.type(screen.getByLabelText(/Email/), 'ana@ejemplo.com')
    await userEvent.type(screen.getByLabelText(/Contraseña/), 'secreta1234')
    await userEvent.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByRole('heading', { name: 'Hola, Ana' })).toBeInTheDocument()
    expect(screen.getByText('Rol: Jugador')).toBeInTheDocument()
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

describe('recuperar la sesión al recargar', () => {
  it('un refresh con 200 entra sin login a la ruta pedida', async () => {
    let refreshes = 0
    servidor.use(
      http.post('/api/auth/refresh', () => {
        refreshes++
        return respuestaDeToken(TOKEN_JUGADOR)
      }),
      yoAna,
    )
    const router = renderizar('/')

    expect(await screen.findByRole('heading', { name: 'Hola, Ana' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/')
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
      http.post('/api/yo/password', () => respuestaDeToken(TOKEN_JUGADOR)),
      yoAna,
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

    expect(await screen.findByRole('heading', { name: 'Hola, Ana' })).toBeInTheDocument()
    expect(obtenerToken()).toBe(TOKEN_JUGADOR)
  })

  it('una nueva corta o distinta de la repetida da error sin llamar a la API', async () => {
    let cambios = 0
    servidor.use(
      refreshCon(TOKEN_JUGADOR),
      http.post('/api/yo/password', () => {
        cambios++
        return respuestaDeToken(TOKEN_JUGADOR)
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
      refreshCon(TOKEN_JUGADOR),
      yoAna,
      http.post('/api/auth/logout', () => {
        logouts++
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const router = renderizar('/')
    await screen.findByRole('heading', { name: 'Hola, Ana' })

    await userEvent.click(screen.getByRole('button', { name: 'Salir' }))

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/login')
    expect(obtenerToken()).toBeNull()
    expect(logouts).toBe(1)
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

  it('un registro correcto entra solo y llega al inicio', async () => {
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
      yoAna,
    )
    const router = renderizar(`/registro?codigo=${CODIGO}`)
    await screen.findByRole('heading', { name: 'Registrarse' })

    await completar()

    expect(await screen.findByRole('heading', { name: 'Hola, Ana' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/')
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
    servidor.use(refreshCon(TOKEN_JUGADOR), yoAna)
    const router = renderizar(`/registro?codigo=${CODIGO}`)

    expect(await screen.findByRole('heading', { name: 'Hola, Ana' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/')
  })
})
