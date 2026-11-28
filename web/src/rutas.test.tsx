import { MantineProvider } from '@mantine/core'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { describe, expect, it } from 'vitest'

import { rutas } from './rutas'

function renderizarEn(ruta: string) {
  const router = createMemoryRouter(rutas, { initialEntries: [ruta] })
  render(
    <MantineProvider>
      <RouterProvider router={router} />
    </MantineProvider>,
  )
}

describe('páginas de prueba', () => {
  it('muestra el inicio en /', () => {
    renderizarEn('/')
    expect(screen.getByRole('heading', { name: 'App de Entrenamiento' })).toBeInTheDocument()
  })

  it('muestra la página de prueba en /prueba', () => {
    renderizarEn('/prueba')
    expect(screen.getByRole('heading', { name: 'Página de prueba' })).toBeInTheDocument()
  })

  it('navega del inicio a la página de prueba', async () => {
    renderizarEn('/')
    await userEvent.click(screen.getByRole('link', { name: 'Ir a la página de prueba' }))
    expect(screen.getByRole('heading', { name: 'Página de prueba' })).toBeInTheDocument()
  })
})
