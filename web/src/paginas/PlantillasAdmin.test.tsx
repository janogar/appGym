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
import type { components } from '../api/esquema'
import { rutas } from '../rutas'
import { servidor } from '../test/setup'

/** Un access token con el payload dado; la web no verifica la firma. */
function token(payload: Record<string, unknown>): string {
  const base64Url = (texto: string) =>
    btoa(texto).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
  return `${base64Url('{"alg":"HS256"}')}.${base64Url(JSON.stringify(payload))}.firma`
}

// El ADMIN logueado tiene el id 1.
const sesionDeAdmin = http.post('/api/auth/refresh', () =>
  HttpResponse.json({ accessToken: token({ sub: '1', rol: 'ADMIN' }), tipo: 'Bearer', expiraEn: 900 }),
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

type Usuario = components['schemas']['UsuarioAdminResponse']

const MARTA: Usuario = { id: 3, nombre: 'Marta', apellido: 'Gómez', email: 'marta@ejemplo.com', rol: 'ENTRENADOR', activo: true }
const PEDRO: Usuario = { id: 4, nombre: 'Pedro', apellido: 'Ruiz', email: 'pedro@ejemplo.com', rol: 'ENTRENADOR', activo: false }
const NICO: Usuario = { id: 5, nombre: 'Nico', apellido: 'Sosa', email: 'nico@ejemplo.com', rol: 'ENTRENADOR', activo: true }
const ZOE: Usuario = { id: 1, nombre: 'Zoe', apellido: 'Admin', email: 'zoe@ejemplo.com', rol: 'ADMIN', activo: true }
const ENTRENADORES = [MARTA, NICO, PEDRO]

/** GET /api/usuarios: con ?rol=ENTRENADOR, solo los entrenadores. */
const usuarios = http.get('/api/usuarios', ({ request }) => {
  const rol = new URL(request.url).searchParams.get('rol')
  return HttpResponse.json(rol === 'ENTRENADOR' ? ENTRENADORES : [ZOE, ...ENTRENADORES])
})

// En el orden de la API, de la más nueva a la más vieja.
const HIPERTROFIA = { id: 11, nombre: 'Hipertrofia', entrenadorId: 3, activa: true, creadaEn: '2026-11-28T12:00:00Z', cantidadSemanas: 1 }
const FUERZA = { id: 10, nombre: 'Fuerza A', entrenadorId: 4, activa: false, creadaEn: '2026-11-20T15:00:00Z', cantidadSemanas: 2 }
const BASE = { id: 9, nombre: 'Base', entrenadorId: 3, activa: true, creadaEn: '2026-11-10T15:00:00Z', cantidadSemanas: 4 }
const RESUMENES = [HIPERTROFIA, FUERZA, BASE]

/** La lista de plantillas, contando cuántas veces se pidió. */
function listaContada(respuesta: unknown[] = RESUMENES) {
  const pedidos = { cantidad: 0 }
  const handler = http.get('/api/plantillas', () => {
    pedidos.cantidad++
    return HttpResponse.json(respuesta)
  })
  return { pedidos, handler }
}

// El ejercicio 2 no está entre los activos del catálogo: se muestra desactivado.
const catalogo = http.get('/api/ejercicios', () =>
  HttpResponse.json([{ id: 1, nombre: 'SENTADILLA', tipo: 'P', activo: true }]),
)

function completa(datos: { entrenadorId: number; activa: boolean }) {
  return {
    id: 10,
    nombre: 'Fuerza A',
    creadaEn: '2026-11-20T15:00:00Z',
    ...datos,
    semanas: [
      {
        id: 100,
        numero: 1,
        dias: [
          {
            id: 1000,
            numero: 1,
            nombre: 'Fuerza',
            ejercicios: [
              {
                id: 5000,
                orden: 1,
                ejercicioId: 1,
                ejercicioNombre: 'SENTADILLA',
                observacion: 'Bajar lento',
                series: [
                  {
                    id: 9000,
                    orden: 1,
                    tipoCarga: 'PORCENTAJE_RM',
                    repeticiones: 8,
                    porcentaje: 75,
                    ejercicioBaseId: 1,
                    ejercicioBaseNombre: 'SENTADILLA',
                  },
                ],
              },
              {
                id: 5001,
                orden: 2,
                ejercicioId: 2,
                ejercicioNombre: 'Remo viejo',
                series: [{ id: 9001, orden: 1, tipoCarga: 'SIN_CARGA', repeticiones: 10 }],
              },
            ],
          },
          { id: 1001, numero: 3, ejercicios: [] },
        ],
      },
      { id: 101, numero: 2, dias: [{ id: 1002, numero: 2, nombre: 'Potencia', ejercicios: [] }] },
    ],
  }
}

async function tarjetas(): Promise<HTMLElement[]> {
  return within(await screen.findByRole('list', { name: 'Plantillas' })).getAllByRole('listitem')
}

async function elegirOpcion(cajon: HTMLElement, etiqueta: string, opcion: string): Promise<string[]> {
  const select = within(cajon).getByRole('combobox', { name: etiqueta })
  await userEvent.click(select)
  const lista = document.getElementById(select.getAttribute('aria-controls') ?? '') as HTMLElement
  const opciones = within(lista).getAllByRole('option', { hidden: true })
  await userEvent.click(within(lista).getByRole('option', { name: opcion, hidden: true }))
  return opciones.map((elemento) => elemento.textContent ?? '')
}

describe('plantillas del ADMIN', () => {
  it('lista las de todos con su entrenador, las inactivas primero y sin "Nueva plantilla"', async () => {
    servidor.use(sesionDeAdmin, usuarios, listaContada().handler)
    renderizar('/plantillas')

    expect(await screen.findByRole('heading', { name: 'Plantillas' })).toBeInTheDocument()
    await screen.findByText('de Pedro Ruiz')
    const lista = await tarjetas()
    expect(lista.map((tarjeta) => tarjeta.getAttribute('aria-label'))).toEqual(['Fuerza A', 'Hipertrofia', 'Base'])
    expect(lista[0]).toHaveTextContent('de Pedro Ruiz')
    expect(lista[0]).toHaveTextContent('2 semanas · Creada el 20/11')
    expect(within(lista[0]).getByText('Inactiva')).toBeInTheDocument()
    expect(lista[1]).toHaveTextContent('de Marta Gómez')
    expect(within(lista[1]).queryByText('Inactiva')).not.toBeInTheDocument()
    expect(within(lista[0]).getByRole('link')).toHaveAttribute('href', '/plantillas/10')
    // Solo la inactiva tiene el menú "⋯".
    expect(within(lista[0]).getByRole('button', { name: 'Acciones de Fuerza A' })).toBeInTheDocument()
    expect(within(lista[1]).queryByRole('button', { name: 'Acciones de Hipertrofia' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Nueva plantilla' })).not.toBeInTheDocument()
    expect(screen.queryByRole('menuitem', { name: 'Asignar', hidden: true })).not.toBeInTheDocument()
  })

  it('filtra por entrenador (en ?entrenador=) y por inactivas', async () => {
    servidor.use(sesionDeAdmin, usuarios, listaContada().handler)
    const router = renderizar('/plantillas')

    await screen.findByText('de Pedro Ruiz')
    const opciones = await elegirOpcion(document.body, 'Entrenador', 'Marta Gómez')
    expect(opciones).toEqual(['Marta Gómez', 'Nico Sosa', 'Pedro Ruiz (dado de baja)'])
    await waitFor(() => expect(router.state.location.search).toBe('?entrenador=3'))
    expect((await tarjetas()).map((tarjeta) => tarjeta.getAttribute('aria-label'))).toEqual(['Hipertrofia', 'Base'])

    await userEvent.click(screen.getByRole('switch', { name: 'Solo inactivas' }))
    expect(await screen.findByText('No hay plantillas con esos filtros')).toBeInTheDocument()

    // El botón de borrar del Select de Mantine es aria-hidden.
    await userEvent.click(screen.getByLabelText('Quitar el filtro'))
    await waitFor(() => expect(router.state.location.search).toBe(''))
    expect((await tarjetas()).map((tarjeta) => tarjeta.getAttribute('aria-label'))).toEqual(['Fuerza A'])
  })

  it('entra con el filtro de la URL', async () => {
    servidor.use(sesionDeAdmin, usuarios, listaContada().handler)
    renderizar('/plantillas?entrenador=4')

    await screen.findByText('de Pedro Ruiz')
    expect((await tarjetas()).map((tarjeta) => tarjeta.getAttribute('aria-label'))).toEqual(['Fuerza A'])
  })

  it('sin plantillas lo dice', async () => {
    servidor.use(sesionDeAdmin, usuarios, listaContada([]).handler)
    renderizar('/plantillas')

    expect(await screen.findByText('Todavía no hay plantillas')).toBeInTheDocument()
  })

  it('lee una plantilla sin ningún botón de edición', async () => {
    servidor.use(
      sesionDeAdmin,
      usuarios,
      catalogo,
      http.get('/api/plantillas/10', () => HttpResponse.json(completa({ entrenadorId: 4, activa: false }))),
    )
    const router = renderizar('/plantillas/10')

    expect(await screen.findByRole('heading', { name: 'Fuerza A' })).toBeInTheDocument()
    expect(await screen.findByText('de Pedro Ruiz')).toBeInTheDocument()
    expect(screen.getByText('Inactiva')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: '← Plantillas' })).toHaveAttribute('href', '/plantillas')

    // Lo mismo que ve el entrenador: los días, las series y el desactivado.
    const dia = screen.getByRole('group', { name: 'Día 1' })
    expect(within(dia).getByText('Fuerza')).toBeInTheDocument()
    expect(within(dia).getByText('Bajar lento')).toBeInTheDocument()
    expect(
      within(screen.getByRole('list', { name: 'Series de SENTADILLA' }))
        .getAllByRole('listitem')
        .map((serie) => serie.textContent),
    ).toEqual(['1. 8 reps · 75 %'])
    expect(await within(dia).findByText('Desactivado')).toBeInTheDocument()

    // Sin lápiz, sin "+", sin menús "⋯" y sin series que abran un cajón.
    for (const nombre of ['Renombrar plantilla', 'Asignar', '+ Semana', '+ Día', '+ Ejercicio', '+ Serie']) {
      expect(screen.queryByRole('button', { name: nombre })).not.toBeInTheDocument()
    }
    expect(screen.queryByRole('button', { name: /^Acciones/ })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Agregar/ })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /^1\. 8 reps/ })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /^Editar/ })).not.toBeInTheDocument()
    expect(screen.queryByText('Guardado')).not.toBeInTheDocument()

    // Las semanas siguen en ?semana=.
    await userEvent.click(screen.getByText('Sem 2'))
    expect(await screen.findByText('Potencia')).toBeInTheDocument()
    expect(router.state.location.search).toBe('?semana=2')
  })

  it('una plantilla activa no ofrece el pase', async () => {
    servidor.use(
      sesionDeAdmin,
      usuarios,
      catalogo,
      http.get('/api/plantillas/10', () => HttpResponse.json(completa({ entrenadorId: 3, activa: true }))),
    )
    renderizar('/plantillas/10')

    expect(await screen.findByText('de Marta Gómez')).toBeInTheDocument()
    expect(screen.queryByText('Inactiva')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Pasar a otro entrenador' })).not.toBeInTheDocument()
  })

  it('pasa una inactiva desde la tarjeta: el 409 va en el cajón y vuelve a pedir la lista', async () => {
    const { pedidos, handler } = listaContada()
    let respuesta: Response = problema(409, 'El entrenador destino está dado de baja.')
    let cuerpo: unknown
    servidor.use(
      sesionDeAdmin,
      usuarios,
      handler,
      http.post('/api/plantillas/10/transferir', async ({ request }) => {
        cuerpo = await request.json()
        return respuesta
      }),
    )
    renderizar('/plantillas')

    await screen.findByText('de Pedro Ruiz')
    await userEvent.click(screen.getByRole('button', { name: 'Acciones de Fuerza A' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Pasar a otro entrenador', hidden: true }))
    const cajon = await screen.findByRole('dialog', { name: 'Pasar Fuerza A a otro entrenador' })
    expect(within(cajon).getByText('Los planes ya asignados desde esta plantilla no cambian')).toBeInTheDocument()
    expect(within(cajon).getByRole('button', { name: 'Pasar' })).toBeDisabled()

    // Solo los entrenadores activos.
    expect(await elegirOpcion(cajon, 'Nuevo entrenador', 'Nico Sosa')).toEqual(['Marta Gómez', 'Nico Sosa'])
    await userEvent.click(within(cajon).getByRole('button', { name: 'Pasar' }))
    expect(await within(cajon).findByRole('alert')).toHaveTextContent('El entrenador destino está dado de baja.')
    expect(cuerpo).toEqual({ entrenadorId: 5 })
    await waitFor(() => expect(pedidos.cantidad).toBe(2))

    respuesta = HttpResponse.json(completa({ entrenadorId: 5, activa: true }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Pasar' }))
    expect(await screen.findByText('La plantilla pasó a Nico Sosa')).toBeInTheDocument()
    await waitFor(() =>
      expect(screen.queryByRole('dialog', { name: 'Pasar Fuerza A a otro entrenador' })).not.toBeInTheDocument(),
    )
    await waitFor(() => expect(pedidos.cantidad).toBe(3))
  })

  it('pasa una inactiva desde la lectura y la vuelve a pedir', async () => {
    let pasada = false
    servidor.use(
      sesionDeAdmin,
      usuarios,
      catalogo,
      http.get('/api/plantillas/10', () =>
        HttpResponse.json(completa(pasada ? { entrenadorId: 3, activa: true } : { entrenadorId: 4, activa: false })),
      ),
      http.post('/api/plantillas/10/transferir', () => {
        pasada = true
        return HttpResponse.json(completa({ entrenadorId: 3, activa: true }))
      }),
    )
    renderizar('/plantillas/10')

    await screen.findByText('de Pedro Ruiz')
    await userEvent.click(screen.getByRole('button', { name: 'Pasar a otro entrenador' }))
    const cajon = await screen.findByRole('dialog', { name: 'Pasar Fuerza A a otro entrenador' })
    await elegirOpcion(cajon, 'Nuevo entrenador', 'Marta Gómez')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Pasar' }))

    expect(await screen.findByText('La plantilla pasó a Marta Gómez')).toBeInTheDocument()
    expect(await screen.findByText('de Marta Gómez')).toBeInTheDocument()
    expect(screen.queryByText('Inactiva')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Pasar a otro entrenador' })).not.toBeInTheDocument()
  })

  it('"Ver plantillas" de un entrenador en /usuarios lleva a su lista', async () => {
    servidor.use(sesionDeAdmin, usuarios, listaContada().handler)
    const router = renderizar('/usuarios')

    const marta = await screen.findByRole('listitem', { name: 'Marta Gómez' })
    await userEvent.click(within(marta).getByRole('button', { name: 'Acciones de Marta Gómez' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Ver plantillas', hidden: true }))

    await waitFor(() => expect(router.state.location.pathname).toBe('/plantillas'))
    expect(router.state.location.search).toBe('?entrenador=3')
    expect((await tarjetas()).map((tarjeta) => tarjeta.getAttribute('aria-label'))).toEqual(['Hipertrofia', 'Base'])
  })
})
