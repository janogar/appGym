import { MantineProvider } from '@mantine/core'
import { Notifications, notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { createMemoryRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'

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

// Sin parecidos ni posibles duplicados, salvo que el test diga otra cosa (T82).
beforeEach(() => {
  servidor.use(
    http.get('/api/ejercicios/similares', () => HttpResponse.json([])),
    http.get('/api/ejercicios/duplicados', () => HttpResponse.json([])),
    http.get('/api/entrenador/vocabulario', () => HttpResponse.json([])),
  )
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

// Dos con "cajón" y "activación", uno con cada palabra y 25 de relleno (T77).
const CATALOGO_BUSCADOR = [
  { id: 101, nombre: 'Salto al cajón (activación)', tipo: 'PLIO', activo: true },
  { id: 102, nombre: 'Activación en cajón bajo', tipo: 'WU', activo: true },
  { id: 103, nombre: 'Salto al cajón', tipo: 'PLIO', activo: true },
  { id: 104, nombre: 'Activación de glúteos', tipo: 'WU', activo: true },
  ...Array.from({ length: 25 }, (_, i) => ({ id: 200 + i, nombre: `Remo ${i + 10}`, tipo: 'P', activo: true })),
]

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
    // Mientras dura la transición del desplegable de Mantine, el menú y sus ítems quedan ocultos.
    const menu = await screen.findByRole('menu', { hidden: true })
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

  it('un nombre repetido (409) se muestra en el campo, con el nombre del que ya existe', async () => {
    servidor.use(
      sesionDeEntrenador,
      catalogoContado().handler,
      http.post('/api/ejercicios', () => problema(409, 'Ya existe un ejercicio con ese nombre: SENTADILLA.')),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await userEvent.click(screen.getByRole('button', { name: 'Nuevo ejercicio' }))
    const cajon = await screen.findByRole('dialog', { name: 'Nuevo ejercicio' })
    await userEvent.type(within(cajon).getByLabelText(/Nombre/), 'sentadillas')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'WU' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    expect(await within(cajon).findByText('Ya existe un ejercicio con ese nombre: SENTADILLA')).toBeInTheDocument()
    expect(within(cajon).getByLabelText(/Nombre/)).toHaveAttribute('aria-invalid', 'true')
    expect(within(cajon).queryByRole('alert')).not.toBeInTheDocument()
  })

  it('mientras se escribe pregunta "¿Es alguno de estos?" y se puede usar el que existe', async () => {
    const pedidos: string[] = []
    let creados = 0
    servidor.use(
      sesionDeEntrenador,
      catalogoContado().handler,
      http.get('/api/ejercicios/similares', ({ request }) => {
        const nombre = new URL(request.url).searchParams.get('nombre') ?? ''
        pedidos.push(nombre)
        return HttpResponse.json([
          { id: 1, nombre: 'SENTADILLA', tipo: 'P', puntaje: 100 },
          { id: 5, nombre: 'Peso muerto rumano', tipo: 'FUERZA', puntaje: 61 },
        ])
      }),
      http.post('/api/ejercicios', () => {
        creados++
        return HttpResponse.json({}, { status: 201 })
      }),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await userEvent.click(screen.getByRole('button', { name: 'Nuevo ejercicio' }))
    const cajon = await screen.findByRole('dialog', { name: 'Nuevo ejercicio' })
    await userEvent.type(within(cajon).getByLabelText(/Nombre/), 'se')
    expect(within(cajon).queryByText('¿Es alguno de estos?')).not.toBeInTheDocument()

    await userEvent.type(within(cajon).getByLabelText(/Nombre/), 'ntadillas ')
    const sugerencias = await within(cajon).findByRole('group', { name: '¿Es alguno de estos?' })
    expect(pedidos.at(-1)).toBe('sentadillas')
    expect(within(sugerencias).getByText('Mismo nombre')).toBeInTheDocument()
    expect(within(sugerencias).getByText('Peso muerto rumano')).toBeInTheDocument()
    expect(within(sugerencias).getByText('Si no es ninguno, guardalo igual')).toBeInTheDocument()

    await userEvent.click(within(sugerencias).getByRole('button', { name: 'Usar SENTADILLA' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Nuevo ejercicio' })).not.toBeInTheDocument())
    expect(screen.getByLabelText('Buscar')).toHaveValue('SENTADILLA')
    expect(await nombresEnLaLista()).toEqual(['SENTADILLA'])
    expect(creados).toBe(0)
  })

  it('lo parecido no impide guardar igual', async () => {
    let cuerpo: unknown
    servidor.use(
      sesionDeEntrenador,
      catalogoContado().handler,
      http.get('/api/ejercicios/similares', () =>
        HttpResponse.json([{ id: 3, nombre: 'Salto al cajón', tipo: 'PLIO', puntaje: 91 }]),
      ),
      http.post('/api/ejercicios', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json({ id: 9, nombre: 'Altos al cajón', tipo: 'PLIO', activo: true }, { status: 201 })
      }),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await userEvent.click(screen.getByRole('button', { name: 'Nuevo ejercicio' }))
    const cajon = await screen.findByRole('dialog', { name: 'Nuevo ejercicio' })
    await userEvent.type(within(cajon).getByLabelText(/Nombre/), 'Altos al cajón')
    expect(await within(cajon).findByRole('group', { name: '¿Es alguno de estos?' })).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('radio', { name: 'PLIO' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    expect(await screen.findByText('Creaste Altos al cajón')).toBeInTheDocument()
    expect(cuerpo).toEqual({ nombre: 'Altos al cajón', tipo: 'PLIO' })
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

describe('catálogo del ADMIN', () => {
  // El ADMIN de los tests tiene el id 1.
  const sesionDeAdmin = http.post('/api/auth/refresh', () =>
    HttpResponse.json({ accessToken: token({ sub: '1', rol: 'ADMIN' }), tipo: 'Bearer', expiraEn: 900 }),
  )
  const REMO = { id: 6, nombre: 'Remo viejo', tipo: 'P', activo: false, creadoPorId: 5 }
  const SENTADILLA_BIS = { id: 7, nombre: 'Sentadilla bis', tipo: 'P', activo: true, creadoPorId: 5 }
  const CON_INACTIVOS = [...CATALOGO, REMO, SENTADILLA_BIS]

  /** El catálogo con los desactivados, contando los pedidos y si vino con ?incluirInactivos=true. */
  function catalogoDelAdmin() {
    const pedidos = { cantidad: 0, conInactivos: true }
    const handler = http.get('/api/ejercicios', ({ request }) => {
      pedidos.cantidad++
      pedidos.conInactivos &&= new URL(request.url).searchParams.get('incluirInactivos') === 'true'
      return HttpResponse.json(CON_INACTIVOS)
    })
    return { pedidos, handler }
  }

  async function opcionesDelMenu(nombre: string): Promise<string[]> {
    await nombresEnLaLista()
    await userEvent.click(screen.getByRole('button', { name: `Acciones de ${nombre}` }))
    const items = await screen.findAllByRole('menuitem', { hidden: true })
    return items.map((item) => item.textContent ?? '')
  }

  async function elegir(nombre: string, accion: string) {
    await nombresEnLaLista()
    await userEvent.click(screen.getByRole('button', { name: `Acciones de ${nombre}` }))
    await userEvent.click(await screen.findByRole('menuitem', { name: accion, hidden: true }))
  }

  it('pide también los desactivados y los filtra por estado, con su badge', async () => {
    const { pedidos, handler } = catalogoDelAdmin()
    servidor.use(sesionDeAdmin, handler)
    renderizar('/ejercicios')

    expect(await nombresEnLaLista()).toEqual([
      'Movilidad de cadera',
      'Peso muerto rumano',
      'Press de banca',
      'Salto al cajón',
      'SENTADILLA',
      'Sentadilla bis',
    ])
    expect(pedidos.conInactivos).toBe(true)
    expect(screen.queryByRole('switch', { name: 'Solo los míos' })).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('radio', { name: 'Desactivados' }))
    expect(await nombresEnLaLista()).toEqual(['Remo viejo'])
    const remo = screen.getByRole('listitem', { name: 'Remo viejo' })
    expect(within(remo).getByText('Desactivado')).toBeInTheDocument()

    await userEvent.click(within(screen.getByRole('radiogroup', { name: 'Estado' })).getByRole('radio', { name: 'Todos' }))
    expect(await nombresEnLaLista()).toHaveLength(7)
  })

  it('tiene el menú en todos: Desactivar en un activo y Reactivar en uno desactivado', async () => {
    servidor.use(sesionDeAdmin, catalogoDelAdmin().handler)
    renderizar('/ejercicios')

    // Uno de otro entrenador también.
    expect(await opcionesDelMenu('Movilidad de cadera')).toEqual(['Editar', 'Desactivar', 'Unificar con otro…', 'Borrar'])
    await userEvent.keyboard('{Escape}')
    await userEvent.click(screen.getByRole('radio', { name: 'Desactivados' }))
    expect(await opcionesDelMenu('Remo viejo')).toEqual(['Editar', 'Reactivar', 'Unificar con otro…', 'Borrar'])
  })

  it('desactivar confirma en un modal, avisa y vuelve a pedir la lista', async () => {
    const { pedidos, handler } = catalogoDelAdmin()
    let desactivado = false
    servidor.use(
      sesionDeAdmin,
      handler,
      http.post('/api/ejercicios/4/desactivar', () => {
        desactivado = true
        return HttpResponse.json({ ...MOVILIDAD, activo: false })
      }),
    )
    renderizar('/ejercicios')

    await elegir('Movilidad de cadera', 'Desactivar')
    const modal = await screen.findByRole('dialog', { name: 'Desactivar ejercicio' })
    expect(
      within(modal).getByText(
        'No se va a poder agregar a plantillas ni planes; lo que ya lo usa no cambia y su RM se sigue cargando',
      ),
    ).toBeInTheDocument()
    expect(desactivado).toBe(false)
    await userEvent.click(within(modal).getByRole('button', { name: 'Desactivar' }))

    expect(await screen.findByText('Desactivaste Movilidad de cadera')).toBeInTheDocument()
    expect(desactivado).toBe(true)
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Desactivar ejercicio' })).not.toBeInTheDocument())
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
  })

  it('reactivar va directo, avisa y vuelve a pedir la lista', async () => {
    const { pedidos, handler } = catalogoDelAdmin()
    servidor.use(
      sesionDeAdmin,
      handler,
      http.post('/api/ejercicios/6/reactivar', () => HttpResponse.json({ ...REMO, activo: true })),
    )
    renderizar('/ejercicios')

    await nombresEnLaLista()
    await userEvent.click(screen.getByRole('radio', { name: 'Desactivados' }))
    await elegir('Remo viejo', 'Reactivar')

    expect(await screen.findByText('Reactivaste Remo viejo')).toBeInTheDocument()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
  })

  async function abrirUnificar(): Promise<HTMLElement> {
    await elegir('Sentadilla bis', 'Unificar con otro…')
    return screen.findByRole('dialog', { name: 'Unificar Sentadilla bis en…' })
  }

  async function elegirDestino(cajon: HTMLElement, nombre: string): Promise<string[]> {
    const select = within(cajon).getByRole('combobox', { name: 'Ejercicio que queda' })
    await userEvent.click(select)
    const lista = document.getElementById(select.getAttribute('aria-controls') ?? '') as HTMLElement
    const opciones = within(lista)
      .getAllByRole('option', { hidden: true })
      .map((opcion) => opcion.textContent ?? '')
    await userEvent.click(within(lista).getByRole('option', { name: nombre, hidden: true }))
    return opciones
  }

  it('unifica entre los activos y muestra el resumen de lo que cambió, sin cerrar el cajón', async () => {
    const { pedidos, handler } = catalogoDelAdmin()
    let cuerpo: unknown
    servidor.use(
      sesionDeAdmin,
      handler,
      http.post('/api/ejercicios/7/unificar', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json({
          ejercicio: SENTADILLA,
          ejerciciosPlantilla: 3,
          seriesPlantilla: 12,
          ejerciciosPlan: 0,
          seriesPlan: 0,
          resultados: 40,
          rm: 1,
        })
      }),
    )
    renderizar('/ejercicios')

    const cajon = await abrirUnificar()
    expect(within(cajon).getByText(/pasan al elegido, y Sentadilla bis queda desactivado. No se puede deshacer/)).toBeInTheDocument()
    expect(within(cajon).getByRole('button', { name: 'Unificar' })).toBeDisabled()
    // Sin él mismo ni los desactivados.
    expect(await elegirDestino(cajon, 'SENTADILLA P')).toEqual([
      'Movilidad de cadera WU',
      'Peso muerto rumano FUERZA',
      'Press de banca P',
      'Salto al cajón PLIO',
      'SENTADILLA P',
    ])
    await userEvent.click(within(cajon).getByRole('button', { name: 'Unificar Sentadilla bis en SENTADILLA' }))

    expect(await within(cajon).findByText('Sentadilla bis quedó unificado en SENTADILLA')).toBeInTheDocument()
    expect(within(cajon).getByText('En plantillas: 3 ejercicios y 12 series · 40 resultados · 1 RM')).toBeInTheDocument()
    expect(cuerpo).toEqual({ ejercicioId: 1 })
    await waitFor(() => expect(pedidos.cantidad).toBe(2))

    await userEvent.click(within(cajon).getByRole('button', { name: 'Cerrar' }))
    await waitFor(() =>
      expect(screen.queryByRole('dialog', { name: 'Unificar Sentadilla bis en…' })).not.toBeInTheDocument(),
    )
  })

  it('con todo en 0 dice que no había nada que pasar', async () => {
    servidor.use(
      sesionDeAdmin,
      catalogoDelAdmin().handler,
      http.post('/api/ejercicios/7/unificar', () =>
        HttpResponse.json({
          ejercicio: SENTADILLA,
          ejerciciosPlantilla: 0,
          seriesPlantilla: 0,
          ejerciciosPlan: 0,
          seriesPlan: 0,
          resultados: 0,
          rm: 0,
        }),
      ),
    )
    renderizar('/ejercicios')

    const cajon = await abrirUnificar()
    await elegirDestino(cajon, 'SENTADILLA P')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Unificar Sentadilla bis en SENTADILLA' }))

    expect(await within(cajon).findByText('No había nada que pasar')).toBeInTheDocument()
  })

  it('el 409 de unificar va en un Alert del cajón', async () => {
    servidor.use(
      sesionDeAdmin,
      catalogoDelAdmin().handler,
      http.post('/api/ejercicios/7/unificar', () => problema(409, 'El ejercicio que queda está desactivado.')),
    )
    renderizar('/ejercicios')

    const cajon = await abrirUnificar()
    await elegirDestino(cajon, 'Press de banca P')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Unificar Sentadilla bis en Press de banca' }))

    expect(await within(cajon).findByRole('alert')).toHaveTextContent('El ejercicio que queda está desactivado.')
    expect(within(cajon).queryByText(/quedó unificado/)).not.toBeInTheDocument()
  })

  it('el borrado de uno usado (409) sugiere desactivarlo o unificarlo', async () => {
    servidor.use(
      sesionDeAdmin,
      catalogoDelAdmin().handler,
      http.delete('/api/ejercicios/4', () =>
        problema(409, 'El ejercicio está en uso: no se puede borrar, solo desactivar.'),
      ),
    )
    renderizar('/ejercicios')

    await elegir('Movilidad de cadera', 'Borrar')
    const modal = await screen.findByRole('dialog', { name: 'Borrar ejercicio' })
    await userEvent.click(within(modal).getByRole('button', { name: 'Borrar' }))

    expect(await within(modal).findByRole('alert')).toHaveTextContent(
      'No se puede borrar: ya está en una plantilla, un plan o un RM. Podés desactivarlo o unificarlo con otro',
    )
  })

  it('el ejercicio que queda se busca por palabras, con el tipo al lado y hasta 20', async () => {
    servidor.use(
      sesionDeAdmin,
      http.get('/api/ejercicios', () => HttpResponse.json([SENTADILLA_BIS, ...CATALOGO_BUSCADOR])),
    )
    renderizar('/ejercicios')

    const cajon = await abrirUnificar()
    const select = within(cajon).getByRole('combobox', { name: 'Ejercicio que queda' })
    await userEvent.click(select)
    await userEvent.paste('cajon activacion')
    const lista = document.getElementById(select.getAttribute('aria-controls') ?? '') as HTMLElement
    const opciones = () =>
      within(lista)
        .queryAllByRole('option', { hidden: true })
        .map((opcion) => opcion.textContent ?? '')
    expect(opciones()).toEqual(['Activación en cajón bajo WU', 'Salto al cajón (activación) PLIO'])

    await userEvent.clear(select)
    expect(opciones()).toHaveLength(20)
  })

  it('"Posibles duplicados" muestra los grupos y unifica con otro del grupo ya elegido', async () => {
    const { handler } = catalogoDelAdmin()
    let cuerpo: unknown
    let grupos = [{ puntaje: 92, ejercicios: [SENTADILLA, SENTADILLA_BIS] }]
    servidor.use(
      sesionDeAdmin,
      handler,
      http.get('/api/ejercicios/duplicados', () => HttpResponse.json(grupos)),
      http.post('/api/ejercicios/7/unificar', async ({ request }) => {
        cuerpo = await request.json()
        grupos = []
        return HttpResponse.json({ ejercicio: SENTADILLA, ejerciciosPlantilla: 0, seriesPlantilla: 0 })
      }),
    )
    renderizar('/ejercicios')

    await userEvent.click(await screen.findByRole('button', { name: 'Posibles duplicados (1)' }))
    const grupo = await screen.findByRole('group', { name: 'SENTADILLA / Sentadilla bis' })
    await userEvent.click(within(grupo).getByRole('button', { name: 'Unificar Sentadilla bis' }))

    const cajon = await screen.findByRole('dialog', { name: 'Unificar Sentadilla bis en…' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Unificar Sentadilla bis en SENTADILLA' }))

    expect(await within(cajon).findByText('Sentadilla bis quedó unificado en SENTADILLA')).toBeInTheDocument()
    expect(cuerpo).toEqual({ ejercicioId: 1 })
    // Unificado, vuelve a pedir los duplicados y el grupo ya no está.
    await waitFor(() =>
      expect(screen.queryByRole('button', { name: 'Posibles duplicados (1)' })).not.toBeInTheDocument(),
    )
  })

  it('sin posibles duplicados no muestra la sección', async () => {
    let pedidos = 0
    servidor.use(
      sesionDeAdmin,
      catalogoDelAdmin().handler,
      http.get('/api/ejercicios/duplicados', () => {
        pedidos++
        return HttpResponse.json([])
      }),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await waitFor(() => expect(pedidos).toBe(1))
    expect(screen.queryByText(/Posibles duplicados/)).not.toBeInTheDocument()
  })
})

describe('posibles duplicados del entrenador', () => {
  it('el entrenador no pide los duplicados', async () => {
    let pedidos = 0
    servidor.use(
      sesionDeEntrenador,
      catalogoContado().handler,
      http.get('/api/ejercicios/duplicados', () => {
        pedidos++
        return HttpResponse.json([])
      }),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    expect(pedidos).toBe(0)
    expect(screen.queryByText(/Posibles duplicados/)).not.toBeInTheDocument()
  })
})

describe('buscador de /ejercicios', () => {
  it('busca por palabras en cualquier orden y muestra el tipo de cada uno', async () => {
    servidor.use(sesionDeEntrenador, catalogoContado(CATALOGO_BUSCADOR).handler)
    renderizar('/ejercicios')

    const buscador = await screen.findByRole('textbox', { name: 'Buscar' })
    for (const busqueda of ['cajon activacion', 'activacion cajon']) {
      await userEvent.clear(buscador)
      await userEvent.paste(busqueda)
      expect(await nombresEnLaLista()).toEqual(['Activación en cajón bajo', 'Salto al cajón (activación)'])
    }
    const tipo = (nombre: string) => within(screen.getByRole('listitem', { name: nombre })).getByText(/^(WU|PLIO)$/)
    expect(tipo('Activación en cajón bajo')).toHaveTextContent('WU')
    expect(tipo('Salto al cajón (activación)')).toHaveTextContent('PLIO')
  })

  it('con la búsqueda sigue mostrando 50 por vez, con "Ver más"', async () => {
    const muchos = Array.from({ length: 60 }, (_, i) => ({
      id: 300 + i,
      nombre: `Cajón ${String(i).padStart(2, '0')} de activación`,
      tipo: 'PLIO',
      activo: true,
    }))
    servidor.use(sesionDeEntrenador, catalogoContado([...CATALOGO_BUSCADOR, ...muchos]).handler)
    renderizar('/ejercicios')

    await userEvent.click(await screen.findByRole('textbox', { name: 'Buscar' }))
    await userEvent.paste('activacion cajon')
    expect(await nombresEnLaLista()).toHaveLength(50)
    expect(screen.getByText('Mostrando 50 de 62. Buscá para encontrar más')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Ver más' }))
    expect(await nombresEnLaLista()).toHaveLength(62)
    expect(screen.queryByRole('listitem', { name: 'Salto al cajón' })).not.toBeInTheDocument()
  })
})

describe('videos del catálogo', () => {
  it('permite cargar link con inicio y fin en el alta y valida link y fin mayor que inicio', async () => {
    const lista = [SENTADILLA, PRESS]
    let cuerpoAlta: unknown
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/ejercicios', () => HttpResponse.json(lista)),
      http.post('/api/ejercicios', async ({ request }) => {
        cuerpoAlta = await request.json()
        const nuevo = { id: 6, nombre: 'Estocadas', tipo: 'P', activo: true, creadoPorId: 3, ...(cuerpoAlta as object) }
        lista.push(nuevo)
        return HttpResponse.json(nuevo, { status: 201 })
      }),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await userEvent.click(screen.getByRole('button', { name: 'Nuevo ejercicio' }))
    const alta = await screen.findByRole('dialog', { name: 'Nuevo ejercicio' })
    await userEvent.type(within(alta).getByLabelText(/Nombre/), 'Estocadas')
    await userEvent.click(within(alta).getByRole('radio', { name: 'P' }))
    await userEvent.type(within(alta).getByLabelText('Link de YouTube (opcional)'), 'https://vimeo.com/123')
    await userEvent.click(within(alta).getByRole('button', { name: 'Guardar' }))
    expect(within(alta).getByText('Ingresá un link válido de YouTube')).toBeInTheDocument()

    await userEvent.clear(within(alta).getByLabelText('Link de YouTube (opcional)'))
    await userEvent.type(within(alta).getByLabelText('Link de YouTube (opcional)'), 'https://youtu.be/dQw4w9WgXcQ')
    await userEvent.type(within(alta).getByLabelText('Inicio (seg)'), '30')
    await userEvent.type(within(alta).getByLabelText('Fin (seg)'), '20')
    await userEvent.click(within(alta).getByRole('button', { name: 'Guardar' }))
    expect(within(alta).getByText('El fin tiene que ser mayor que el inicio')).toBeInTheDocument()

    await userEvent.clear(within(alta).getByLabelText('Fin (seg)'))
    await userEvent.type(within(alta).getByLabelText('Fin (seg)'), '60')
    await userEvent.click(within(alta).getByRole('button', { name: 'Guardar' }))

    expect(await screen.findByText('Creaste Estocadas')).toBeInTheDocument()
    expect(cuerpoAlta).toEqual({
      nombre: 'Estocadas',
      tipo: 'P',
      video: 'https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=30&end=60',
    })
  })

  it('en la edición precarga link, inicio y fin, y vaciar el link borra el video', async () => {
    const conVideo = {
      ...PRESS,
      video: 'https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=15&end=45',
    }
    let cuerpoEdicion: unknown
    servidor.use(
      sesionDeEntrenador,
      catalogoContado([SENTADILLA, conVideo]).handler,
      http.put('/api/ejercicios/2', async ({ request }) => {
        cuerpoEdicion = await request.json()
        return HttpResponse.json({ ...PRESS, video: null })
      }),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await userEvent.click(screen.getByRole('button', { name: 'Acciones de Press de banca' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Editar' }))
    const edicion = await screen.findByRole('dialog', { name: 'Editar ejercicio' })
    expect(within(edicion).getByLabelText('Link de YouTube (opcional)')).toHaveValue(
      'https://www.youtube.com/watch?v=dQw4w9WgXcQ',
    )
    expect(within(edicion).getByLabelText('Inicio (seg)')).toHaveValue('15')
    expect(within(edicion).getByLabelText('Fin (seg)')).toHaveValue('45')

    await userEvent.clear(within(edicion).getByLabelText('Link de YouTube (opcional)'))
    await userEvent.click(within(edicion).getByRole('button', { name: 'Guardar' }))
    expect(await screen.findByText('Guardaste Press de banca')).toBeInTheDocument()
    expect(cuerpoEdicion).toEqual({ nombre: 'Press de banca', tipo: 'P' })
  })

  it('muestra ▶ solo en ejercicios con video y carga el iframe al abrir el modal', async () => {
    servidor.use(
      sesionDeEntrenador,
      catalogoContado([
        SENTADILLA,
        { ...PRESS, video: 'https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=10&end=35' },
      ]).handler,
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    expect(screen.queryByRole('button', { name: 'Ver video de SENTADILLA' })).not.toBeInTheDocument()
    expect(document.querySelector('iframe')).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Ver video de Press de banca' }))
    const modal = await screen.findByRole('dialog', { name: 'Press de banca' })
    expect(within(modal).getByTitle('Video de Press de banca')).toHaveAttribute(
      'src',
      'https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?start=10&end=35',
    )
  })

  it('permite configurar RM base y RM estimado con validación y los muestra en la lista', async () => {
    const lista = [SENTADILLA, PRESS]
    let cuerpoAlta: unknown
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/ejercicios', () => HttpResponse.json(lista)),
      http.post('/api/ejercicios', async ({ request }) => {
        cuerpoAlta = await request.json()
        const nuevo = {
          id: 8,
          nombre: 'Sentadilla frontal',
          tipo: 'P',
          activo: true,
          creadoPorId: 3,
          rmBaseId: 2,
          rmBaseNombre: 'Press de banca',
          rmEstimadoDeId: 1,
          rmEstimadoDeNombre: 'SENTADILLA',
          rmEstimadoPorcentaje: 80,
        }
        lista.push(nuevo)
        return HttpResponse.json(nuevo, { status: 201 })
      }),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await userEvent.click(screen.getByRole('button', { name: 'Nuevo ejercicio' }))
    const alta = await screen.findByRole('dialog', { name: 'Nuevo ejercicio' })
    await userEvent.type(within(alta).getByLabelText(/Nombre/), 'Sentadilla frontal')
    await userEvent.click(within(alta).getByRole('radio', { name: 'P' }))

    // Elegir ejercicio estimado sin porcentaje da error.
    const estimadoSelect = within(alta).getByRole('combobox', { name: 'Estimar desde el RM de' })
    await userEvent.click(estimadoSelect)
    const opcionesEst = document.getElementById(estimadoSelect.getAttribute('aria-controls') ?? '') as HTMLElement
    await userEvent.click(await within(opcionesEst).findByRole('option', { name: 'SENTADILLA P', hidden: true }))
    await userEvent.click(within(alta).getByRole('button', { name: 'Guardar' }))
    expect(within(alta).getByText('Ingresá un porcentaje mayor que 0 y hasta 200')).toBeInTheDocument()

    // Porcentaje > 200 da error.
    const pctInput = within(alta).getByLabelText('Porcentaje (%)')
    await userEvent.type(pctInput, '201')
    await userEvent.click(within(alta).getByRole('button', { name: 'Guardar' }))
    expect(within(alta).getByText('Ingresá un porcentaje mayor que 0 y hasta 200')).toBeInTheDocument()

    await userEvent.clear(pctInput)
    await userEvent.type(pctInput, '80')

    const baseSelect = within(alta).getByRole('combobox', { name: 'Su % sale del RM de (opcional)' })
    await userEvent.click(baseSelect)
    const opcionesBase = document.getElementById(baseSelect.getAttribute('aria-controls') ?? '') as HTMLElement
    await userEvent.click(await within(opcionesBase).findByRole('option', { name: 'Press de banca P', hidden: true }))

    await userEvent.click(within(alta).getByRole('button', { name: 'Guardar' }))
    expect(await screen.findByText('Creaste Sentadilla frontal')).toBeInTheDocument()
    expect(cuerpoAlta).toEqual({
      nombre: 'Sentadilla frontal',
      tipo: 'P',
      rmBaseId: 2,
      rmEstimadoDeId: 1,
      rmEstimadoPorcentaje: 80,
    })
    expect(screen.getByText('% del RM de Press de banca · RM ≈ 80 % de SENTADILLA')).toBeInTheDocument()
  })

  it('al editar conserva en las opciones un RM base desactivado y permite borrarlo', async () => {
    const tiron = {
      ...PRESS,
      rmBaseId: 99,
      rmBaseNombre: 'Arranque viejo',
      rmEstimadoDeId: 1,
      rmEstimadoDeNombre: 'SENTADILLA',
      rmEstimadoPorcentaje: 85,
    }
    let cuerpoEdicion: unknown
    servidor.use(
      sesionDeEntrenador,
      catalogoContado([SENTADILLA, tiron]).handler,
      http.put('/api/ejercicios/2', async ({ request }) => {
        cuerpoEdicion = await request.json()
        return HttpResponse.json(PRESS)
      }),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await userEvent.click(screen.getByRole('button', { name: 'Acciones de Press de banca' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Editar' }))
    const edicion = await screen.findByRole('dialog', { name: 'Editar ejercicio' })
    expect(within(edicion).getByRole('combobox', { name: 'Su % sale del RM de (opcional)' })).toHaveValue(
      'Arranque viejo',
    )
    expect(within(edicion).getByRole('combobox', { name: 'Estimar desde el RM de' })).toHaveValue('SENTADILLA')
    expect(within(edicion).getByLabelText('Porcentaje (%)')).toHaveValue('85')

    // Limpiar el RM base y el estimado borra la configuración en el PUT.
    await userEvent.click(edicion.querySelector('button[aria-label="Limpiar RM base"]') as HTMLElement)
    await userEvent.click(edicion.querySelector('button[aria-label="Limpiar ejercicio estimado"]') as HTMLElement)
    await userEvent.clear(within(edicion).getByLabelText('Porcentaje (%)'))
    await userEvent.click(within(edicion).getByRole('button', { name: 'Guardar' }))

    expect(await screen.findByText('Guardaste Press de banca')).toBeInTheDocument()
    expect(cuerpoEdicion).toEqual({ nombre: 'Press de banca', tipo: 'P' })
  })
})

describe('Mi vocabulario (decisión 140)', () => {
  it('muestra lo aprendido y permite borrar una entrada', async () => {
    let entradas = [
      {
        id: 10,
        texto: 'sentadila',
        ejercicioId: 1,
        ejercicioNombre: 'SENTADILLA',
        ejercicioActivo: true,
        confirmaciones: 5,
        actualizadoEn: '2026-12-01T12:00:00Z',
      },
      {
        id: 11,
        texto: 'arr',
        ejercicioId: 2,
        ejercicioNombre: 'Press de banca',
        ejercicioActivo: false,
        confirmaciones: 1,
        actualizadoEn: '2026-12-01T11:00:00Z',
      },
    ]
    servidor.use(
      sesionDeEntrenador,
      catalogoContado().handler,
      http.get('/api/entrenador/vocabulario', () => HttpResponse.json(entradas)),
      http.delete('/api/entrenador/vocabulario/10', () => {
        entradas = entradas.filter((e) => e.id !== 10)
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    await userEvent.click(screen.getByRole('button', { name: 'Mi vocabulario (2)' }))
    const lista = await screen.findByRole('list', { name: 'Mi vocabulario' })
    expect(within(lista).getByText('sentadila → SENTADILLA · 5 veces')).toBeInTheDocument()
    const segunda = within(lista).getByRole('listitem', { name: 'arr → Press de banca' })
    expect(within(segunda).getByText('arr → Press de banca · 1 vez')).toBeInTheDocument()
    expect(within(segunda).getByText('Desactivado')).toBeInTheDocument()

    await userEvent.click(within(lista).getByRole('button', { name: 'Borrar sentadila → SENTADILLA' }))
    expect(await screen.findByText('Borraste sentadila → SENTADILLA')).toBeInTheDocument()
    await waitFor(() => expect(screen.getByRole('button', { name: 'Mi vocabulario (1)' })).toBeInTheDocument())
    expect(within(lista).queryByText('sentadila → SENTADILLA · 5 veces')).not.toBeInTheDocument()
  })

  it('no muestra "Mi vocabulario" si está vacío, y el ADMIN no pide el endpoint', async () => {
    let pedidos = 0
    const sesionAdmin = http.post('/api/auth/refresh', () =>
      HttpResponse.json({ accessToken: token({ sub: '1', rol: 'ADMIN' }), tipo: 'Bearer', expiraEn: 900 }),
    )
    servidor.use(
      sesionAdmin,
      catalogoContado().handler,
      http.get('/api/entrenador/vocabulario', () => {
        pedidos++
        return HttpResponse.json([])
      }),
    )
    renderizar('/ejercicios')
    await nombresEnLaLista()

    expect(screen.queryByRole('button', { name: /Mi vocabulario/ })).not.toBeInTheDocument()
    expect(pedidos).toBe(0)
  })
})
