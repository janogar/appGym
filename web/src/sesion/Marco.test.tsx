import { MantineProvider } from '@mantine/core'
import { render, screen, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'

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
}: {
  rol: Rol
  debeCambiarPassword?: boolean
  ruta?: string
}) {
  return render(
    <MantineProvider>
      <ContextoSesion.Provider
        value={{
          sesion: {
            estado: 'con-sesion',
            usuario: { id: 1, rol, debeCambiarPassword },
          },
          entrar: vi.fn(),
          salir: vi.fn(async () => {}),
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
    </MantineProvider>,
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
})
