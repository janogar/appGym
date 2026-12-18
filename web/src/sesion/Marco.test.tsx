import { MantineProvider } from '@mantine/core'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { servidor } from '../test/setup'
import { ContextoSesion } from './contexto'
import { Marco } from './Marco'
import type { Rol } from './token'

const matchMediaOriginal = window.matchMedia

function simularCelular() {
  Object.defineProperty(window, 'matchMedia', {
    writable: true,
    value: (query: string) => ({
      matches: query.includes('47.99em'),
      media: query,
      onchange: null,
      addListener: () => {},
      removeListener: () => {},
      addEventListener: () => {},
      removeEventListener: () => {},
      dispatchEvent: () => false,
    }),
  })
}

function renderMarco({
  rol,
  debeCambiarPassword = false,
  ruta = '/',
  salir = vi.fn(async () => {}),
}: {
  rol: Rol
  debeCambiarPassword?: boolean
  ruta?: string
  salir?: () => Promise<void>
}) {
  // El menú del jugador consulta sus funciones y sus clips para decidir si ofrece "Mis videos".
  servidor.use(
    http.get('/api/jugadores/1', () => HttpResponse.json({ id: 1, rol: 'JUGADOR', funciones: {} })),
    http.get('/api/jugadores/1/clips', () => HttpResponse.json([])),
  )
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={queryClient}>
      <MantineProvider>
        <ContextoSesion.Provider
          value={{
            sesion: {
              estado: 'con-sesion',
              usuario: { id: 1, rol, debeCambiarPassword },
            },
            entrar: vi.fn(),
            salir,
          }}
        >
          <MemoryRouter initialEntries={[ruta]}>
            <Routes>
              <Route element={<Marco />}>
                <Route path="*" element={<p>Contenido</p>} />
              </Route>
            </Routes>
          </MemoryRouter>
        </ContextoSesion.Provider>
      </MantineProvider>
    </QueryClientProvider>,
  )
}

afterEach(() => {
  Object.defineProperty(window, 'matchMedia', {
    writable: true,
    value: matchMediaOriginal,
  })
})

describe('Marco en celular', () => {
  it('muestra la barra inferior rápida para JUGADOR con Mi plan, Mis RM, Progreso y Más', () => {
    simularCelular()
    renderMarco({ rol: 'JUGADOR', ruta: '/plan' })

    const barra = screen.getByRole('navigation', { name: 'Navegación rápida' })
    expect(within(barra).getByRole('link', { name: 'Mi plan' })).toHaveAttribute('href', '/plan')
    expect(within(barra).getByRole('link', { name: 'Mis RM' })).toHaveAttribute('href', '/rm')
    expect(within(barra).getByRole('link', { name: 'Progreso' })).toHaveAttribute('href', '/progreso')
    expect(within(barra).getByRole('button', { name: 'Más' })).toBeInTheDocument()
  })

  it('muestra la barra inferior rápida para ENTRENADOR con Hoy, Jugadores, Plantillas, Ejercicios y Más', () => {
    simularCelular()
    renderMarco({ rol: 'ENTRENADOR', ruta: '/hoy' })

    const barra = screen.getByRole('navigation', { name: 'Navegación rápida' })
    expect(within(barra).getByRole('link', { name: 'Hoy' })).toHaveAttribute('href', '/hoy')
    expect(within(barra).getByRole('link', { name: 'Jugadores' })).toHaveAttribute('href', '/jugadores')
    expect(within(barra).getByRole('link', { name: 'Plantillas' })).toHaveAttribute('href', '/plantillas')
    expect(within(barra).getByRole('link', { name: 'Ejercicios' })).toHaveAttribute('href', '/ejercicios')
    expect(within(barra).getByRole('button', { name: 'Más' })).toBeInTheDocument()
  })

  it('oculta la barra inferior cuando el cambio de contraseña es obligatorio', () => {
    simularCelular()
    renderMarco({ rol: 'ADMIN', debeCambiarPassword: true, ruta: '/cambiar-password' })

    expect(screen.queryByRole('navigation', { name: 'Navegación rápida' })).not.toBeInTheDocument()
  })

  it('deja espacio inferior en el menú lateral cuando hay barra inferior en celular', () => {
    simularCelular()
    renderMarco({ rol: 'JUGADOR', ruta: '/plan' })

    expect(screen.getByRole('navigation', { name: 'Menú principal' })).toHaveClass('vk-navbar-con-barra')
  })

  it('no agrega espacio inferior al menú lateral en escritorio ni con cambio de contraseña obligatorio', () => {
    const { unmount } = renderMarco({ rol: 'JUGADOR', ruta: '/plan' })
    expect(screen.getByRole('navigation', { name: 'Menú principal' })).not.toHaveClass('vk-navbar-con-barra')
    unmount()

    simularCelular()
    renderMarco({ rol: 'ADMIN', debeCambiarPassword: true, ruta: '/cambiar-password' })
    expect(screen.getByRole('navigation', { name: 'Menú principal' })).not.toHaveClass('vk-navbar-con-barra')
  })
})

describe('cerrar sesión en Marco', () => {
  it('muestra el botón Cerrar sesión en la barra superior y llama a salir al tocarlo (incluso con cambio de contraseña)', async () => {
    const salir = vi.fn(async () => {})
    const { unmount } = renderMarco({ rol: 'JUGADOR', ruta: '/plan', salir })

    await userEvent.click(screen.getByRole('button', { name: 'Cerrar sesión' }))
    expect(salir).toHaveBeenCalledTimes(1)
    unmount()

    const salirObligatorio = vi.fn(async () => {})
    renderMarco({ rol: 'ADMIN', debeCambiarPassword: true, ruta: '/cambiar-password', salir: salirObligatorio })
    await userEvent.click(screen.getByRole('button', { name: 'Cerrar sesión' }))
    expect(salirObligatorio).toHaveBeenCalledTimes(1)
  })

  it('mantiene el botón Salir en el menú lateral y llama a salir al tocarlo', async () => {
    const salir = vi.fn(async () => {})
    renderMarco({ rol: 'ENTRENADOR', ruta: '/hoy', salir })

    await userEvent.click(screen.getByRole('button', { name: 'Salir' }))
    expect(salir).toHaveBeenCalledTimes(1)
  })
})

describe('campana de avisos en Marco', () => {
  it('aparece para ENTRENADOR y JUGADOR y no para ADMIN ni con cambio de contraseña obligatorio', () => {
    servidor.use(http.get('/api/yo/avisos', () => HttpResponse.json([])))

    const entrenador = renderMarco({ rol: 'ENTRENADOR', ruta: '/hoy' })
    expect(screen.getByRole('button', { name: 'Avisos' })).toBeInTheDocument()
    entrenador.unmount()

    const jugador = renderMarco({ rol: 'JUGADOR', ruta: '/plan' })
    expect(screen.getByRole('button', { name: 'Avisos' })).toBeInTheDocument()
    jugador.unmount()

    const admin = renderMarco({ rol: 'ADMIN', ruta: '/usuarios' })
    expect(screen.queryByRole('button', { name: 'Avisos' })).not.toBeInTheDocument()
    admin.unmount()

    renderMarco({ rol: 'ENTRENADOR', debeCambiarPassword: true, ruta: '/cambiar-password' })
    expect(screen.queryByRole('button', { name: 'Avisos' })).not.toBeInTheDocument()
  })
})
