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

// El entrenador de los tests tiene el id 3.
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

afterEach(() => {
  borrarToken()
  notifications.clean()
})

function problema(status: number, detail: string) {
  return HttpResponse.json({ title: 'Error', status, detail }, { status })
}

const SENTADILLA = { id: 1, nombre: 'SENTADILLA', tipo: 'P', activo: true }
const PRESS = { id: 2, nombre: 'Press de banca', tipo: 'P', activo: true, creadoPorId: 3 }
const SALTO = { id: 3, nombre: 'Salto al cajón', tipo: 'PLIO', activo: true, creadoPorId: 3 }
const MOVILIDAD = { id: 4, nombre: 'Movilidad de cadera', tipo: 'WU', activo: true, creadoPorId: 5 }
const RUMANO = { id: 5, nombre: 'Peso muerto rumano', tipo: 'FUERZA', activo: true, creadoPorId: 3 }
const CATALOGO = [SENTADILLA, PRESS, SALTO, MOVILIDAD, RUMANO]

/** El catálogo, contando cuántas veces se pidió. */
function catalogoContado(respuesta: unknown[] = CATALOGO) {
  const pedidos = { cantidad: 0 }
  const handler = http.get('/api/ejercicios', () => {
    pedidos.cantidad++
    return HttpResponse.json(respuesta)
  })
  return { pedidos, handler }
}

async function nombresEnLaLista(): Promise<string[]> {
  const lista = await screen.findByRole('list', { name: 'Ejercicios' })
  return within(lista)
    .getAllByRole('listitem')
    .map((fila) => fila.getAttribute('aria-label') ?? '')
}

describe('catálogo', () => {
  it('está en el menú del entrenador, ordenado y con el tipo de cada uno', async () => {
    servidor.use(sesionDeEntrenador, catalogoContado().handler)
    renderizar('/ejercicios')

    expect(await screen.findByRole('heading', { name: 'Ejercicios' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Ejercicios' })).toHaveAttribute('href', '/ejercicios')
    expect(await nombresEnLaLista()).toEqual([
      'Movilidad de cadera',
      'Peso muerto rumano',
      'Press de banca',
      'Salto al cajón',
      'SENTADILLA',
    ])
    expect(within(screen.getByRole('listitem', { name: 'Salto al cajón' })).getByText('PLIO')).toBeInTheDocument()
  })

  it('busca sin mayúsculas ni tildes y filtra por tipo y por los propios', async () => {
    servidor.use(sesionDeEntrenador, catalogoContado().handler)
    renderizar('/ejercicios')
    await nombresEnLaLista()

    const buscador = screen.getByLabelText('Buscar')
    await userEvent.type(buscador, 'CAJON')
    expect(await nombresEnLaLista()).toEqual(['Salto al cajón'])

    await userEvent.clear(buscador)
    await userEvent.type(buscador, 'sentadílla')
    expect(await nombresEnLaLista()).toEqual(['SENTADILLA'])

    await userEvent.clear(buscador)
    await userEvent.click(screen.getByRole('radio', { name: 'P' }))
    expect(await nombresEnLaLista()).toEqual(['Press de banca', 'SENTADILLA'])

    await userEvent.click(screen.getByRole('switch', { name: 'Solo los míos' }))
    expect(await nombresEnLaLista()).toEqual(['Press de banca'])

    await userEvent.click(screen.getByRole('radio', { name: 'Todos' }))
    expect(await nombresEnLaLista()).toEqual(['Peso muerto rumano', 'Press de banca', 'Salto al cajón'])

    await userEvent.type(buscador, 'remo')
    expect(await screen.findByText('No hay ejercicios con esos filtros')).toBeInTheDocument()
  })

  it('muestra 50 por vez, con "Ver más"', async () => {
    const muchos = Array.from({ length: 120 }, (_, i) => ({
      id: 100 + i,
      nombre: `Ejercicio ${String(i).padStart(3, '0')}`,
      tipo: 'P',
      activo: true,
    }))
    servidor.use(sesionDeEntrenador, catalogoContado(muchos).handler)
    renderizar('/ejercicios')

    expect(await nombresEnLaLista()).toHaveLength(50)
    expect(screen.getByText('Mostrando 50 de 120. Buscá para encontrar más')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Ver más' }))
    expect(await nombresEnLaLista()).toHaveLength(100)
    expect(screen.getByText('Mostrando 100 de 120. Buscá para encontrar más')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Ver más' }))
    expect(await nombresEnLaLista()).toHaveLength(120)
    expect(screen.queryByRole('button', { name: 'Ver más' })).not.toBeInTheDocument()
  })

  it('uno ajeno no tiene menú; uno propio, "Editar" y "Borrar"', async () => {
    servidor.use(sesionDeEntrenador, catalogoContado().handler)
    renderizar('/ejercicios')
    await nombresEnLaLista()

    expect(screen.queryByRole('button', { name: 'Acciones de Movilidad de cadera' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Acciones de SENTADILLA' })).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Acciones de Press de banca' }))
    // Mientras dura la transición del desplegable de Mantine, sus ítems quedan ocultos.
    const menu = await screen.findByRole('menu')
    expect(within(menu).getAllByRole('menuitem', { hidden: true }).map((item) => item.textContent)).toEqual(['Editar', 'Borrar'])
  })
})

describe('alta y edición', () => {
  it('el alta manda {nombre, tipo} tal cual, avisa, vuelve a pedir la lista y busca el nuevo', async () => {
    const { pedidos, handler } = catalogoContado()
    let cuerpo: unknown
    servidor.use(
      sesionDeEntrenador,
      handler,
      http.post('/api/ejercicios', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json(
          { id: 6, nombre: 'Estocadas', tipo: 'P', activo: true, creadoPorId: 3 },
          { status: 201 },
        )
      }),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await userEvent.click(screen.getByRole('button', { name: 'Nuevo ejercicio' }))
    const cajon = await screen.findByRole('dialog', { name: 'Nuevo ejercicio' })
    expect(within(cajon).getByText('P: con peso; calcula los kilos con el RM')).toBeInTheDocument()
    expect(within(cajon).getByText('WU: entrada en calor')).toBeInTheDocument()
    expect(within(cajon).getByText('PLIO: pliometría')).toBeInTheDocument()

    // Sin datos, no manda nada.
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
    expect(within(cajon).getByText('Ingresá el nombre')).toBeInTheDocument()
    expect(within(cajon).getByText('Elegí el tipo')).toBeInTheDocument()

    await userEvent.type(within(cajon).getByLabelText(/Nombre/), '  Estocadas ')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'P' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    expect(await screen.findByText('Creaste Estocadas')).toBeInTheDocument()
    expect(cuerpo).toEqual({ nombre: 'Estocadas', tipo: 'P' })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Nuevo ejercicio' })).not.toBeInTheDocument())
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
    expect(screen.getByLabelText('Buscar')).toHaveValue('Estocadas')
  })

  it('un nombre repetido (409) se muestra en el campo', async () => {
    servidor.use(
      sesionDeEntrenador,
      catalogoContado().handler,
      http.post('/api/ejercicios', () => problema(409, 'Ya existe un ejercicio con ese nombre.')),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await userEvent.click(screen.getByRole('button', { name: 'Nuevo ejercicio' }))
    const cajon = await screen.findByRole('dialog', { name: 'Nuevo ejercicio' })
    await userEvent.type(within(cajon).getByLabelText(/Nombre/), 'sentadilla')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'WU' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    expect(await within(cajon).findByText('Ya existe un ejercicio con ese nombre')).toBeInTheDocument()
    expect(within(cajon).getByLabelText(/Nombre/)).toHaveAttribute('aria-invalid', 'true')
    expect(within(cajon).queryByRole('alert')).not.toBeInTheDocument()
  })

  it('un 400 va en un Alert del cajón', async () => {
    servidor.use(
      sesionDeEntrenador,
      catalogoContado().handler,
      http.post('/api/ejercicios', () => problema(400, 'Completa el nombre y el tipo del ejercicio.')),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await userEvent.click(screen.getByRole('button', { name: 'Nuevo ejercicio' }))
    const cajon = await screen.findByRole('dialog', { name: 'Nuevo ejercicio' })
    await userEvent.type(within(cajon).getByLabelText(/Nombre/), 'Remo')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'P' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    expect(await within(cajon).findByRole('alert')).toHaveTextContent('Completa el nombre y el tipo del ejercicio.')
  })

  it('edita uno propio con PUT, precargado y con su tipo raro como cuarta opción', async () => {
    const { pedidos, handler } = catalogoContado()
    let cuerpo: unknown
    servidor.use(
      sesionDeEntrenador,
      handler,
      http.put('/api/ejercicios/5', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json({ ...RUMANO, nombre: 'Peso muerto rumano con mancuernas', tipo: 'P' })
      }),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await userEvent.click(screen.getByRole('button', { name: 'Acciones de Peso muerto rumano' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Editar' }))
    const cajon = await screen.findByRole('dialog', { name: 'Editar ejercicio' })
    const nombre = within(cajon).getByLabelText(/Nombre/)
    expect(nombre).toHaveValue('Peso muerto rumano')
    expect(within(cajon).getByRole('radio', { name: 'FUERZA' })).toBeChecked()

    await userEvent.type(nombre, ' con mancuernas')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'P' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    expect(await screen.findByText('Guardaste Peso muerto rumano con mancuernas')).toBeInTheDocument()
    expect(cuerpo).toEqual({ nombre: 'Peso muerto rumano con mancuernas', tipo: 'P' })
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
  })

  it('un 404 al editar avisa en rojo y vuelve a pedir la lista', async () => {
    const { pedidos, handler } = catalogoContado()
    servidor.use(
      sesionDeEntrenador,
      handler,
      http.put('/api/ejercicios/2', () => problema(404, 'Ejercicio no encontrado')),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await userEvent.click(screen.getByRole('button', { name: 'Acciones de Press de banca' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Editar' }))
    const cajon = await screen.findByRole('dialog', { name: 'Editar ejercicio' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    expect(await screen.findByText('Ejercicio no encontrado')).toBeInTheDocument()
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Editar ejercicio' })).not.toBeInTheDocument())
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
  })
})

describe('borrado', () => {
  async function pedirBorrar(nombre: string) {
    await nombresEnLaLista()
    await userEvent.click(screen.getByRole('button', { name: `Acciones de ${nombre}` }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Borrar' }))
    return screen.findByRole('dialog', { name: 'Borrar ejercicio' })
  }

  it('confirma, borra, avisa y vuelve a pedir la lista', async () => {
    const { pedidos, handler } = catalogoContado()
    let borrado = false
    servidor.use(
      sesionDeEntrenador,
      handler,
      http.delete('/api/ejercicios/3', () => {
        borrado = true
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderizar('/ejercicios')

    const modal = await pedirBorrar('Salto al cajón')
    expect(within(modal).getByText('¿Borrar Salto al cajón?')).toBeInTheDocument()
    await userEvent.click(within(modal).getByRole('button', { name: 'Borrar' }))

    expect(await screen.findByText('Borraste Salto al cajón')).toBeInTheDocument()
    expect(borrado).toBe(true)
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Borrar ejercicio' })).not.toBeInTheDocument())
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
  })

  it('cancelar no borra', async () => {
    servidor.use(sesionDeEntrenador, catalogoContado().handler)
    renderizar('/ejercicios')

    const modal = await pedirBorrar('Salto al cajón')
    await userEvent.click(within(modal).getByRole('button', { name: 'Cancelar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Borrar ejercicio' })).not.toBeInTheDocument())
  })

  it('uno usado (409) se explica en el mismo modal', async () => {
    servidor.use(
      sesionDeEntrenador,
      catalogoContado().handler,
      http.delete('/api/ejercicios/2', () =>
        problema(409, 'El ejercicio está en uso: no se puede borrar, solo desactivar.'),
      ),
    )
    renderizar('/ejercicios')

    const modal = await pedirBorrar('Press de banca')
    await userEvent.click(within(modal).getByRole('button', { name: 'Borrar' }))

    expect(await within(modal).findByRole('alert')).toHaveTextContent(
      'No se puede borrar: ya está en una plantilla, un plan o un RM. Si querés que no se use más, pedíselo al administrador',
    )
    expect(within(modal).queryByRole('button', { name: 'Borrar' })).not.toBeInTheDocument()
    await userEvent.click(within(modal).getByRole('button', { name: 'Cerrar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Borrar ejercicio' })).not.toBeInTheDocument())
  })
})
