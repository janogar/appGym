import { MantineProvider } from '@mantine/core'
import { Notifications, notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { createMemoryRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'

import type { components } from '../api/esquema'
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

const catalogo = http.get('/api/ejercicios', () =>
  HttpResponse.json([
    { id: 1, nombre: 'Sentadilla', tipo: 'P', activo: true },
    { id: 3, nombre: 'Press banca', tipo: 'P', activo: true },
  ]),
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

// Las páginas bajan en su propio chunk (decisión 119): el editor y la vista del plan (la que trae
// recharts) se cargan antes de los tests para que ninguno pase su espera bajando el módulo.
beforeAll(() => Promise.all([import('./EditorPlanAsignado'), import('./JugadorEntrenador')]))

beforeEach(() => {
  // El lun 30/11 al mediodía de Buenos Aires, sin tocar los timers (MSW y Testing Library los usan).
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2026-11-30T15:00:00Z'))
  servidor.use(http.get('/api/entrenador/vocabulario', () => HttpResponse.json([])))
})

afterEach(() => {
  vi.useRealTimers()
  localStorage.clear()
  borrarToken()
  notifications.clean()
})

function problema(status: number, detail: string) {
  return HttpResponse.json({ title: 'Error', status, detail }, { status })
}

type Plan = components['schemas']['PlanAsignadoResponse']

const ANA = { id: 10, nombre: 'Ana', apellido: 'Pérez', email: 'ana@ejemplo.com', rol: 'JUGADOR', activo: true }

const PLANES = [
  { id: 5, jugadorId: 10, nombre: 'Fuerza 2', fechaInicio: '2026-11-30', activo: true, semanas: 2 },
  { id: 4, jugadorId: 10, nombre: 'Fuerza 1', fechaInicio: '2026-10-05', activo: false, semanas: 1 },
]

/**
 * El plan activo de Ana: el lun 30/11 con una serie hecha y su comentario; el día 3, movido
 * por el entrenador del mié 2/12 al jue 3/12; y una segunda semana con un día vacío.
 */
function plan(): Plan {
  return {
    id: 5,
    jugadorId: 10,
    plantillaId: 7,
    nombre: 'Fuerza 2',
    fechaInicio: '2026-11-30',
    activo: true,
    semanas: [
      {
        id: 50,
        numero: 1,
        dias: [
          {
            id: 501,
            numero: 1,
            nombre: 'Piernas',
            fechaOriginal: '2026-11-30',
            fechaActual: '2026-11-30',
            movidoPorEntrenador: false,
            comentario: { id: 1, texto: 'Me costó', creadoEn: '2026-11-30T13:00:00Z' },
            ejercicios: [
              {
                id: 5010,
                orden: 1,
                ejercicioId: 1,
                ejercicioNombre: 'Sentadilla',
                series: [
                  {
                    id: 50101,
                    orden: 1,
                    tipoCarga: 'PORCENTAJE_RM',
                    repeticiones: 5,
                    porcentaje: 75,
                    ejercicioBaseId: 1,
                    ejercicioBaseNombre: 'Sentadilla',
                    kilos: 82.5,
                    hecha: true,
                    resultado: { id: 9, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 80, repeticiones: 5 },
                  },
                  {
                    id: 50102,
                    orden: 2,
                    tipoCarga: 'PORCENTAJE_RM',
                    repeticiones: 5,
                    porcentaje: 80,
                    ejercicioBaseId: 1,
                    ejercicioBaseNombre: 'Sentadilla',
                    kilos: 88,
                    hecha: false,
                  },
                ],
              },
            ],
          },
          {
            id: 502,
            numero: 3,
            nombre: 'Torso',
            fechaOriginal: '2026-12-02',
            fechaActual: '2026-12-03',
            movidoPorEntrenador: true,
            ejercicios: [
              {
                id: 5020,
                orden: 1,
                ejercicioId: 3,
                ejercicioNombre: 'Press banca',
                series: [{ id: 50201, orden: 1, tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 40, hecha: false }],
              },
            ],
          },
        ],
      },
      {
        id: 51,
        numero: 2,
        dias: [
          {
            id: 511,
            numero: 1,
            fechaOriginal: '2026-12-07',
            fechaActual: '2026-12-07',
            movidoPorEntrenador: false,
            ejercicios: [],
          },
        ],
      },
    ],
  }
}

/** El día de la primera semana con ese número, en el plan dado. */
function diaDe(p: Plan, numero: number) {
  return (p.semanas?.[0].dias ?? []).find((d) => d.numero === numero) as NonNullable<
    NonNullable<Plan['semanas']>[number]['dias']
  >[number]
}

/** Los handlers de Ana; `estado.plan` es lo que devuelve la lectura del plan 5. */
function conAna({ jugador = ANA, inicial = plan() }: { jugador?: object; inicial?: Plan } = {}) {
  const estado = { plan: inicial, lecturas: 0 }
  const anterior = { ...plan(), id: 4, nombre: 'Fuerza 1', fechaInicio: '2026-10-05', activo: false }
  return {
    estado,
    handlers: [
      sesionDeEntrenador,
      catalogo,
      http.get('/api/jugadores/10', () => HttpResponse.json(jugador)),
      // La lista sigue al plan 5: deja de estar activo si se le asigna otro.
      http.get('/api/jugadores/10/planes', () =>
        HttpResponse.json(PLANES.map((p) => (p.id === 5 ? { ...p, activo: estado.plan.activo } : p))),
      ),
      http.get('/api/jugadores/10/planes/5', () => {
        estado.lecturas++
        return HttpResponse.json(estado.plan)
      }),
      http.get('/api/jugadores/10/planes/4', () => HttpResponse.json(anterior)),
    ],
  }
}

/** Un cambio que guarda el cuerpo que llegó y responde con el plan dado. */
function cambio(metodo: 'post' | 'put' | 'patch' | 'delete', ruta: string, respuesta: Plan = plan()) {
  const recibido: { cuerpo?: unknown; veces: number } = { veces: 0 }
  const handler = http[metodo](`/api/jugadores/10/planes/5${ruta}`, async ({ request }) => {
    recibido.veces++
    const texto = await request.text()
    recibido.cuerpo = texto === '' ? undefined : JSON.parse(texto)
    return HttpResponse.json(respuesta)
  })
  return { recibido, handler }
}

async function abrirEditor(...handlers: Parameters<typeof servidor.use>) {
  const ana = conAna()
  servidor.use(...ana.handlers, ...handlers)
  const router = renderizar('/jugadores/10/planes/5/editar')
  await screen.findByRole('heading', { name: 'Fuerza 2' })
  return { router, estado: ana.estado }
}

function dia(numero: number) {
  return screen.getByRole('group', { name: `Día ${numero}` })
}

function series(nombre: string): string[] {
  return within(screen.getByRole('list', { name: `Series de ${nombre}` }))
    .getAllByRole('listitem')
    .map((fila) => within(fila).getAllByRole('button')[0].textContent ?? '')
}

async function elegirEnMenu(menu: string, item: string) {
  await userEvent.click(screen.getByRole('button', { name: menu }))
  await userEvent.click(await screen.findByRole('menuitem', { name: item, hidden: true }))
}

describe('editar el plan asignado', () => {
  it('muestra los días con su número y su fecha, el movido y las series hechas', async () => {
    await abrirEditor()

    expect(screen.getByText('Ana Pérez')).toBeInTheDocument()
    expect(screen.getByText('Guardado')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: '← Ver plan' })).toHaveAttribute('href', '/jugadores/10/plan?plan=5')
    expect(within(dia(1)).getByText('Día 1 · lun 30/11')).toBeInTheDocument()
    expect(within(dia(1)).getByText('Piernas')).toBeInTheDocument()
    expect(within(dia(1)).queryByText('Movido por vos')).not.toBeInTheDocument()
    expect(within(dia(3)).getByText('Día 3 · jue 3/12')).toBeInTheDocument()
    expect(within(dia(3)).getByText('Movido por vos')).toBeInTheDocument()
    expect(series('Sentadilla')).toEqual(['1. 5 reps · 75 %✓', '2. 5 reps · 80 %'])
    expect(within(dia(1)).getAllByRole('img', { name: 'Hecha' })).toHaveLength(1)

    await userEvent.click(screen.getByRole('button', { name: 'Acciones del día 1' }))
    expect(await screen.findByRole('menuitem', { name: 'Mover a otra fecha…', hidden: true })).toBeInTheDocument()
    expect(screen.queryByRole('menuitem', { name: 'Cambiar a día…', hidden: true })).not.toBeInTheDocument()
  })

  it('renombra el plan con el lápiz', async () => {
    const { recibido, handler } = cambio('patch', '', { ...plan(), nombre: 'Fuerza 3' })
    await abrirEditor(handler)

    await userEvent.click(screen.getByRole('button', { name: 'Renombrar plan' }))
    const campo = screen.getByRole('textbox', { name: 'Nombre del plan' })
    await userEvent.clear(campo)
    await userEvent.type(campo, 'Fuerza 3{Enter}')

    expect(await screen.findByRole('heading', { name: 'Fuerza 3' })).toBeInTheDocument()
    expect(recibido.cuerpo).toEqual({ nombre: 'Fuerza 3' })
  })

  it('reemplaza un ejercicio sin series hechas; con series hechas, la opción está deshabilitada', async () => {
    const { recibido, handler } = cambio('post', '/ejercicios/5020/reemplazar')
    servidor.use(...conAna().handlers, handler)
    renderizar('/jugadores/10/planes/5/editar')
    await screen.findByRole('heading', { name: 'Fuerza 2' })

    // Sentadilla tiene una serie hecha.
    await userEvent.click(screen.getByRole('button', { name: 'Acciones de Sentadilla' }))
    expect(
      await screen.findByRole('menuitem', { name: 'Reemplazar… (tiene series hechas)', hidden: true }),
    ).toBeDisabled()
    await userEvent.keyboard('{Escape}')

    await elegirEnMenu('Acciones de Press banca', 'Reemplazar…')
    const cajon = await screen.findByRole('dialog', { name: 'Reemplazar Press banca' })
    const nuevo = within(cajon).getByRole('combobox', { name: 'Nuevo ejercicio' })
    await userEvent.click(nuevo)
    await userEvent.type(nuevo, 'sentadilla')
    const lista = document.getElementById(nuevo.getAttribute('aria-controls') ?? '') as HTMLElement
    await userEvent.click(await within(lista).findByRole('option', { name: 'Sentadilla P', hidden: true }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Reemplazar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({ ejercicioId: 1 })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Reemplazar Press banca' })).not.toBeInTheDocument())
  })

  it('"+ Serie" agrega una copia de la última', async () => {
    const conSerie = plan()
    diaDe(conSerie, 3).ejercicios?.[0].series?.push({ id: 50202, orden: 2, tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 40 })
    const { recibido, handler } = cambio('post', '/ejercicios/5020/series', conSerie)
    await abrirEditor(handler)

    await userEvent.click(screen.getByRole('button', { name: 'Agregar una serie a Press banca' }))

    await waitFor(() => expect(series('Press banca')).toHaveLength(2))
    expect(recibido.cuerpo).toEqual({ tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 40 })
  })

  it('"+ Ejercicio" con 3x6 agrega 3 series de 6 en un solo POST', async () => {
    const conEjercicio = plan()
    const seis = { tipoCarga: 'SIN_CARGA' as const, repeticiones: 6, hecha: false }
    diaDe(conEjercicio, 3).ejercicios?.push({
      id: 5021,
      orden: 2,
      ejercicioId: 1,
      ejercicioNombre: 'Sentadilla',
      series: [1, 2, 3].map((orden) => ({ id: 50210 + orden, orden, ...seis })),
    })
    const { recibido, handler } = cambio('post', '/dias/502/ejercicios', conEjercicio)
    await abrirEditor(handler)

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    const ejercicio = within(cajon).getByRole('combobox', { name: 'Ejercicio' })
    await userEvent.click(ejercicio)
    const opciones = document.getElementById(ejercicio.getAttribute('aria-controls') ?? '') as HTMLElement
    await userEvent.click(await within(opciones).findByRole('option', { name: 'Sentadilla P', hidden: true }))
    await userEvent.type(within(cajon).getByLabelText(/Series × repeticiones/), '3x6')
    expect(within(cajon).getByText('3 series de 6 repeticiones')).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Sin carga' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))

    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Agregar ejercicio' })).not.toBeInTheDocument())
    const serie = { tipoCarga: 'SIN_CARGA', repeticiones: 6 }
    expect(recibido.cuerpo).toEqual({ ejercicioId: 1, series: [serie, serie, serie] })
  })

  it('"+ Varias" con 3x6 agrega 3 series de 6 con la carga de la última', async () => {
    const conVarias = plan()
    diaDe(conVarias, 3).ejercicios?.[0].series?.push(
      ...[2, 3, 4].map((orden) => ({ id: 50200 + orden, orden, tipoCarga: 'KILOS_FIJOS' as const, repeticiones: 6, kilos: 40 })),
    )
    const { recibido, handler } = cambio('post', '/ejercicios/5020/series/varias', conVarias)
    await abrirEditor(handler)

    await userEvent.click(screen.getByRole('button', { name: 'Agregar varias series a Press banca' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar series a Press banca' })
    const campo = within(cajon).getByLabelText(/Series × repeticiones/)
    expect(campo).toHaveValue('1x8')
    await userEvent.clear(campo)
    await userEvent.type(campo, '3x6')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))

    await waitFor(() => expect(series('Press banca')).toHaveLength(4))
    const serie = { tipoCarga: 'KILOS_FIJOS', repeticiones: 6, kilos: 40 }
    expect(recibido.cuerpo).toEqual({ series: [serie, serie, serie] })
  })

  it('arma un día con dos bloques sin "Unir", agrega al bloque, mueve, saca y deshace en el plan asignado', async () => {
    const estado = plan()
    let proximoId = 7000
    const ordenados = (lista: NonNullable<NonNullable<Plan['semanas']>[0]['dias']>[0]['ejercicios']) =>
      (lista ?? []).map((e, i) => ({ ...e, orden: i + 1 }))
    const elegir = async (cajon: HTMLElement, nombre: string) => {
      const combo = within(cajon).getByRole('combobox', { name: 'Ejercicio' })
      await userEvent.click(combo)
      await userEvent.type(combo, `${nombre}{Enter}`)
      await waitFor(() => expect(within(cajon).getByLabelText(/Series ×/)).toHaveFocus())
    }
    const elegirDeBoton = async (boton: HTMLElement, item: string) => {
      await userEvent.click(boton)
      const menu = await waitFor(() => {
        const id = boton.getAttribute('aria-controls')
        const el = id ? document.getElementById(id) : null
        expect(el).not.toBeNull()
        return el!
      })
      await userEvent.click(within(menu).getByRole('menuitem', { name: item, hidden: true }))
    }

    const recibidos: { ruta: string; cuerpo: unknown }[] = []
    servidor.use(
      ...conAna({ inicial: estado }).handlers,
      http.post('/api/jugadores/10/planes/5/dias/502/ejercicios', async ({ request }) => {
        const cuerpo = (await request.json()) as {
          ejercicioId: number
          combinadoConAnterior?: boolean
          series: { tipoCarga: 'PORCENTAJE_RM' | 'KILOS_FIJOS' | 'SIN_CARGA'; repeticiones?: number }[]
        }
        recibidos.push({ ruta: 'agregarEjercicio', cuerpo })
        const nombres: Record<number, string> = { 1: 'Sentadilla', 3: 'Press banca' }
        const d3 = diaDe(estado, 3)
        const nuevo = {
          id: ++proximoId,
          orden: (d3.ejercicios?.length ?? 0) + 1,
          ejercicioId: cuerpo.ejercicioId,
          ejercicioNombre: nombres[cuerpo.ejercicioId],
          combinadoConAnterior: (d3.ejercicios?.length ?? 0) > 0 && Boolean(cuerpo.combinadoConAnterior),
          series: cuerpo.series.map((s, i) => ({ id: proximoId * 10 + i, orden: i + 1, ...s, hecha: false })),
        }
        d3.ejercicios = ordenados([...(d3.ejercicios ?? []), nuevo])
        return HttpResponse.json(estado, { status: 201 })
      }),
      http.post('/api/jugadores/10/planes/5/ejercicios/:ejId/bloque', async ({ params, request }) => {
        const refId = Number(params.ejId)
        const cuerpo = (await request.json()) as {
          ejercicioId: number
          series: { tipoCarga: 'PORCENTAJE_RM' | 'KILOS_FIJOS' | 'SIN_CARGA'; repeticiones?: number }[]
        }
        recibidos.push({ ruta: `alBloque:${refId}`, cuerpo })
        const nombres: Record<number, string> = { 1: 'Sentadilla', 3: 'Press banca' }
        const lista = [...(diaDe(estado, 3).ejercicios ?? [])]
        const idx = lista.findIndex((e) => e.id === refId)
        let fin = idx
        while (fin + 1 < lista.length && lista[fin + 1].combinadoConAnterior) fin++
        const nuevo = {
          id: ++proximoId,
          orden: fin + 2,
          ejercicioId: cuerpo.ejercicioId,
          ejercicioNombre: nombres[cuerpo.ejercicioId],
          combinadoConAnterior: true,
          series: cuerpo.series.map((s, i) => ({ id: proximoId * 10 + i, orden: i + 1, ...s, hecha: false })),
        }
        lista.splice(fin + 1, 0, nuevo)
        diaDe(estado, 3).ejercicios = ordenados(lista)
        return HttpResponse.json(estado, { status: 201 })
      }),
      http.post('/api/jugadores/10/planes/5/ejercicios/:ejId/bloque/mover', async ({ params, request }) => {
        const refId = Number(params.ejId)
        const cuerpo = (await request.json()) as { posicion: number }
        recibidos.push({ ruta: `moverBloque:${refId}`, cuerpo })
        const lista = [...(diaDe(estado, 3).ejercicios ?? [])]
        const bloques: typeof lista[] = []
        lista.forEach((e, i) => {
          if (i === 0 || !e.combinadoConAnterior) bloques.push([e])
          else bloques.at(-1)!.push(e)
        })
        const bIdx = bloques.findIndex((b) => b.some((e) => e.id === refId))
        const [bloque] = bloques.splice(bIdx, 1)
        bloques.splice(cuerpo.posicion - 1, 0, bloque)
        diaDe(estado, 3).ejercicios = ordenados(bloques.flat())
        return HttpResponse.json(estado)
      }),
      http.post('/api/jugadores/10/planes/5/ejercicios/:ejId/bloque/sacar', ({ params }) => {
        const refId = Number(params.ejId)
        recibidos.push({ ruta: `sacar:${refId}`, cuerpo: null })
        const lista = [...(diaDe(estado, 3).ejercicios ?? [])]
        const idx = lista.findIndex((e) => e.id === refId)
        let inicio = idx
        while (inicio > 0 && lista[inicio].combinadoConAnterior) inicio--
        let fin = idx
        while (fin + 1 < lista.length && lista[fin + 1].combinadoConAnterior) fin++
        if (idx === inicio && inicio < fin) lista[inicio + 1].combinadoConAnterior = false
        else if (idx === fin) lista[fin].combinadoConAnterior = false
        diaDe(estado, 3).ejercicios = ordenados(lista)
        return HttpResponse.json(estado)
      }),
      http.post('/api/jugadores/10/planes/5/ejercicios/:ejId/bloque/deshacer', ({ params }) => {
        const refId = Number(params.ejId)
        recibidos.push({ ruta: `deshacer:${refId}`, cuerpo: null })
        const lista = [...(diaDe(estado, 3).ejercicios ?? [])]
        const idx = lista.findIndex((e) => e.id === refId)
        let inicio = idx
        while (inicio > 0 && lista[inicio].combinadoConAnterior) inicio--
        let fin = idx
        while (fin + 1 < lista.length && lista[fin + 1].combinadoConAnterior) fin++
        for (let i = inicio; i <= fin; i++) lista[i].combinadoConAnterior = false
        diaDe(estado, 3).ejercicios = ordenados(lista)
        return HttpResponse.json(estado)
      }),
    )

    renderizar('/jugadores/10/planes/5/editar')
    await screen.findByRole('heading', { name: 'Fuerza 2' })

    // Armar 2 bloques en el día 3 con "+ Bloque".
    for (let b = 0; b < 2; b++) {
      await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un bloque al día 3' }))
      const cajon = await screen.findByRole('dialog', { name: 'Nuevo bloque' })
      if (b === 0) {
        await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
      }
      await userEvent.click(within(cajon).getByRole('radio', { name: 'Sin carga' }))
      await elegir(cajon, 'Sentadilla')
      await userEvent.type(within(cajon).getByLabelText(/Series × repeticiones/), '2x5')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar y seguir' }))
      expect(await within(cajon).findByText('Ejercicios en el bloque: 1')).toBeInTheDocument()
      await elegir(cajon, 'Press banca')
      await userEvent.type(within(cajon).getByLabelText(/Series × repeticiones/), '2x8')
      await userEvent.click(within(cajon).getByRole('button', { name: 'Terminar bloque' }))
      await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Nuevo bloque' })).not.toBeInTheDocument())
    }

    const recuadros = () => within(dia(3)).getAllByRole('group', { name: 'Ejercicios combinados' })
    expect(recuadros()).toHaveLength(2)

    // "+ Ejercicio al bloque" en el primer bloque (pasa a 3 ejercicios).
    await userEvent.click(within(recuadros()[0]).getByRole('button', { name: '+ Ejercicio al bloque' }))
    const cajonAlBloque = await screen.findByRole('dialog', { name: 'Agregar ejercicio al bloque' })
    await userEvent.click(within(cajonAlBloque).getByRole('radio', { name: 'Sin carga' }))
    await elegir(cajonAlBloque, 'Sentadilla')
    await userEvent.type(within(cajonAlBloque).getByLabelText(/Series × repeticiones/), '2x6')
    await userEvent.click(within(cajonAlBloque).getByRole('button', { name: 'Agregar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Agregar ejercicio al bloque' })).not.toBeInTheDocument())
    expect(within(recuadros()[0]).getByText('Combinados · 3 ejercicios')).toBeInTheDocument()

    // Mover el 2.º bloque hacia arriba (posición 2, saltando el 1.º bloque).
    await elegirDeBoton(within(recuadros()[1]).getByRole('button', { name: 'Acciones del bloque' }), 'Subir')
    await waitFor(() => expect(recibidos.some((r) => r.ruta.startsWith('moverBloque:'))).toBe(true))

    // Sacar el último del bloque de 2 (pasa a suelto y desaparece ese recuadro).
    await elegirDeBoton(within(recuadros()[0]).getByRole('button', { name: 'Acciones de Press banca' }), 'Sacar del bloque')
    await waitFor(() => expect(recuadros()).toHaveLength(1))

    // Deshacer el bloque restante.
    await elegirDeBoton(within(recuadros()[0]).getByRole('button', { name: 'Acciones del bloque' }), 'Deshacer bloque')
    await waitFor(() => expect(within(dia(3)).queryByRole('group', { name: 'Ejercicios combinados' })).not.toBeInTheDocument())

    // No existen Unir con el anterior / Separar.
    await userEvent.click(within(dia(3)).getAllByRole('button', { name: 'Acciones de Press banca' })[0])
    expect(screen.queryByRole('menuitem', { name: 'Unir con el anterior', hidden: true })).not.toBeInTheDocument()
    expect(screen.queryByRole('menuitem', { name: 'Separar', hidden: true })).not.toBeInTheDocument()
    await userEvent.keyboard('{Escape}')
  })

  it('"Unir con el de arriba" arma un bloque con dos sueltos y suma un tercero al final en el plan asignado', async () => {
    const estado = plan()
    // Día 3 con tres ejercicios sueltos, agregados por separado.
    diaDe(estado, 3).ejercicios?.push(
      { id: 5021, orden: 2, ejercicioId: 1, ejercicioNombre: 'Sentadilla', combinadoConAnterior: false, series: [] },
      { id: 5022, orden: 3, ejercicioId: 2, ejercicioNombre: 'Remo', combinadoConAnterior: false, series: [] },
    )
    const recibidos: string[] = []
    servidor.use(
      ...conAna({ inicial: estado }).handlers,
      http.post('/api/jugadores/10/planes/5/ejercicios/:ejId/unir', ({ params }) => {
        recibidos.push(`unir:${params.ejId}`)
        diaDe(estado, 3).ejercicios!.find((e) => e.id === Number(params.ejId))!.combinadoConAnterior = true
        return HttpResponse.json(estado)
      }),
    )
    renderizar('/jugadores/10/planes/5/editar')
    await screen.findByRole('heading', { name: 'Fuerza 2' })
    const menuDe = async (nombre: string) => {
      const boton = within(dia(3)).getByRole('button', { name: `Acciones de ${nombre}` })
      await userEvent.click(boton)
      return waitFor(() => {
        const id = boton.getAttribute('aria-controls')
        const el = id ? document.getElementById(id) : null
        expect(el).not.toBeNull()
        return el!
      })
    }
    const recuadros = () => within(dia(3)).queryAllByRole('group', { name: 'Ejercicios combinados' })
    const unir = { name: 'Unir con el de arriba', hidden: true }

    // El primero del día no tiene con quién unirse.
    let menu = await menuDe('Press banca')
    expect(within(menu).getByRole('menuitem', { name: 'Quitar', hidden: true })).toBeInTheDocument()
    expect(within(menu).queryByRole('menuitem', unir)).not.toBeInTheDocument()
    await userEvent.keyboard('{Escape}')

    menu = await menuDe('Sentadilla')
    await userEvent.click(within(menu).getByRole('menuitem', unir))
    await waitFor(() => expect(recuadros()).toHaveLength(1))
    expect(within(recuadros()[0]).getByText('Combinados · 2 ejercicios')).toBeInTheDocument()

    // Ya en el bloque, no se ofrece.
    menu = await menuDe('Sentadilla')
    expect(within(menu).queryByRole('menuitem', unir)).not.toBeInTheDocument()
    await userEvent.keyboard('{Escape}')

    menu = await menuDe('Remo')
    await userEvent.click(within(menu).getByRole('menuitem', unir))
    await waitFor(() => expect(within(recuadros()[0]).getByText('Combinados · 3 ejercicios')).toBeInTheDocument())
    expect(recuadros()).toHaveLength(1)
    expect(recibidos).toEqual(['unir:5021', 'unir:5022'])
  })

  it('mueve un día a una fecha pasada', async () => {
    const movido = plan()
    Object.assign(diaDe(movido, 1), { fechaActual: '2026-11-20', movidoPorEntrenador: true })
    const { recibido, handler } = cambio('post', '/dias/501/mover', movido)
    await abrirEditor(handler)

    await elegirEnMenu('Acciones del día 1', 'Mover a otra fecha…')
    const cajon = await screen.findByRole('dialog', { name: 'Mover a otra fecha' })
    // Su fecha no cambió: no hay atajo.
    expect(within(cajon).queryByRole('button', { name: /^Volver al/ })).not.toBeInTheDocument()
    const fecha = within(cajon).getByLabelText('Nueva fecha')
    expect(fecha).not.toHaveAttribute('min')
    fireEvent.change(fecha, { target: { value: '2026-11-20' } })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Mover' }))

    expect(await within(dia(1)).findByText('Día 1 · vie 20/11')).toBeInTheDocument()
    expect(within(dia(1)).getByText('Movido por vos')).toBeInTheDocument()
    expect(recibido.cuerpo).toEqual({ fecha: '2026-11-20' })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Mover a otra fecha' })).not.toBeInTheDocument())
  })

  it('"Volver al…" devuelve el día a su fecha original', async () => {
    const devuelto = plan()
    Object.assign(diaDe(devuelto, 3), { fechaActual: '2026-12-02' })
    const { recibido, handler } = cambio('post', '/dias/502/mover', devuelto)
    await abrirEditor(handler)

    await elegirEnMenu('Acciones del día 3', 'Mover a otra fecha…')
    const cajon = await screen.findByRole('dialog', { name: 'Mover a otra fecha' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Volver al mié 2/12' }))

    expect(await within(dia(3)).findByText('Día 3 · mié 2/12')).toBeInTheDocument()
    expect(within(dia(3)).queryByText('Movido por vos')).not.toBeInTheDocument()
    expect(recibido.cuerpo).toEqual({ fecha: '2026-12-02' })
  })

  it('duplica una semana con +% y +kg dejando sin carga, bloques y observaciones igual', async () => {
    const conExtra = plan()
    diaDe(conExtra, 1).ejercicios![0].observacion = 'Controlado'
    diaDe(conExtra, 1).ejercicios?.push({
      id: 5011,
      orden: 2,
      ejercicioId: 3,
      ejercicioNombre: 'Press banca',
      combinadoConAnterior: true,
      series: [{ id: 50111, orden: 1, tipoCarga: 'SIN_CARGA', segundos: 30, hecha: false }],
    })
    const conTres = structuredClone(conExtra)
    conTres.semanas!.push({ ...structuredClone(conTres.semanas![0]), id: 52, numero: 3 })
    const { recibido, handler } = cambio('post', '/semanas', conTres)
    const ana = conAna({ inicial: conExtra })
    servidor.use(...ana.handlers, handler)
    const router = renderizar('/jugadores/10/planes/5/editar')
    await screen.findByRole('heading', { name: 'Fuerza 2' })

    await elegirEnMenu('Acciones de la semana 1', 'Duplicar')
    const modal = await screen.findByRole('dialog', { name: 'Duplicar semana 1' })
    await userEvent.type(within(modal).getByLabelText(/Ajuste en % del RM/), '+2,5')
    await userEvent.type(within(modal).getByLabelText(/Ajuste en kilos fijos/), '+5')
    await userEvent.click(within(modal).getByRole('button', { name: 'Duplicar' }))

    await waitFor(() => expect(screen.queryByRole('dialog', { name: /Duplicar semana/ })).not.toBeInTheDocument())
    await waitFor(() => expect(router.state.location.search).toBe('?semana=3'))
    await waitFor(() => expect(screen.getByRole('radio', { name: 'Sem 3' })).toBeChecked())
    expect(recibido.cuerpo).toEqual({
      dias: [
        {
          numero: 1,
          nombre: 'Piernas',
          ejercicios: [
            {
              ejercicioId: 1,
              observacion: 'Controlado',
              combinadoConAnterior: false,
              series: [
                { tipoCarga: 'PORCENTAJE_RM', repeticiones: 5, porcentaje: 77.5 },
                { tipoCarga: 'PORCENTAJE_RM', repeticiones: 5, porcentaje: 82.5 },
              ],
            },
            {
              ejercicioId: 3,
              combinadoConAnterior: true,
              series: [{ tipoCarga: 'SIN_CARGA', segundos: 30 }],
            },
          ],
        },
        {
          numero: 3,
          nombre: 'Torso',
          ejercicios: [
            {
              ejercicioId: 3,
              combinadoConAnterior: false,
              series: [{ tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 45 }],
            },
          ],
        },
      ],
    })
  })

  it('duplicar una semana bloquea con aviso si alguna serie supera 115 % o queda en 0 o menos', async () => {
    const { recibido, handler } = cambio('post', '/semanas', plan())
    await abrirEditor(handler)

    await elegirEnMenu('Acciones de la semana 1', 'Duplicar')
    const modal = await screen.findByRole('dialog', { name: 'Duplicar semana 1' })
    const campoPorcentaje = within(modal).getByLabelText(/Ajuste en % del RM/)
    const campoKilos = within(modal).getByLabelText(/Ajuste en kilos fijos/)
    const boton = within(modal).getByRole('button', { name: 'Duplicar' })

    // 80 + 36 = 116 > 115 (1 serie fuera)
    await userEvent.type(campoPorcentaje, '36')
    expect(within(modal).getByRole('alert')).toHaveTextContent('1 serie queda fuera de los límites')
    await userEvent.click(boton)
    expect(recibido.veces).toBe(0)

    // 40 - 40 = 0 (1 serie fuera)
    await userEvent.clear(campoPorcentaje)
    await userEvent.type(campoKilos, '-40')
    expect(within(modal).getByRole('alert')).toHaveTextContent('1 serie queda fuera de los límites')
    await userEvent.click(boton)
    expect(recibido.veces).toBe(0)
  })
})

describe('quitar con series hechas', () => {
  it('un ejercicio avisa que los resultados quedan en el historial', async () => {
    const { recibido, handler } = cambio('delete', '/ejercicios/5010')
    await abrirEditor(handler)

    await elegirEnMenu('Acciones de Sentadilla', 'Quitar')
    const modal = await screen.findByRole('dialog', { name: 'Quitar ejercicio' })
    expect(within(modal).getByText('¿Quitar Sentadilla con sus 2 series?')).toBeInTheDocument()
    expect(
      within(modal).getByText('Tiene 1 serie hecha: su resultado queda en el historial del jugador, pero no en el plan.'),
    ).toBeInTheDocument()
    await userEvent.click(within(modal).getByRole('button', { name: 'Quitar' }))
    await waitFor(() => expect(recibido.veces).toBe(1))
  })

  it('un día con series hechas y comentario avisa las dos cosas', async () => {
    await abrirEditor()

    await elegirEnMenu('Acciones del día 1', 'Quitar')
    const modal = await screen.findByRole('dialog', { name: 'Quitar día' })
    expect(within(modal).getByText('¿Quitar el día 1 con su ejercicio?')).toBeInTheDocument()
    expect(
      within(modal).getByText(
        'Tiene 1 serie hecha: su resultado queda en el historial del jugador, pero no en el plan. El comentario del jugador se borra.',
      ),
    ).toBeInTheDocument()
  })

  it('una sola serie hecha pide confirmación antes de quitarla', async () => {
    const { recibido, handler } = cambio('delete', '/series/50101')
    await abrirEditor(handler)

    await userEvent.click(screen.getByRole('button', { name: /^1\. 5 reps · 75 %/ }))
    const cajon = await screen.findByRole('dialog', { name: 'Serie 1 de Sentadilla' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Quitar' }))

    const modal = await screen.findByRole('dialog', { name: 'Quitar serie' })
    expect(within(modal).getByText('¿Quitar la serie 1 de Sentadilla?')).toBeInTheDocument()
    expect(recibido.veces).toBe(0)
    await userEvent.click(within(modal).getByRole('button', { name: 'Quitar' }))
    await waitFor(() => expect(recibido.veces).toBe(1))
  })
})

describe('un plan que ya no se edita', () => {
  it('un 409 de plan inactivo avisa y vuelve a la vista del plan', async () => {
    const { router, estado } = await abrirEditor(
      http.post('/api/jugadores/10/planes/5/ejercicios/5020/series', () => {
        // Mientras tanto se le asignó otro plan.
        estado.plan = { ...plan(), activo: false }
        return problema(409, 'El plan no está activo: no se puede editar.')
      }),
    )

    await userEvent.click(screen.getByRole('button', { name: 'Agregar una serie a Press banca' }))

    expect(
      await screen.findByText('Este plan ya no se puede editar: El plan no está activo: no se puede editar.'),
    ).toBeInTheDocument()
    await waitFor(() => expect(router.state.location.pathname).toBe('/jugadores/10/plan'))
    expect(router.state.location.search).toBe('?plan=5')
    expect(await screen.findByRole('heading', { name: 'Ana Pérez', level: 1 })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Editar plan' })).not.toBeInTheDocument()
  })

  it('un 409 de un ejercicio desactivado se avisa y sigue en el editor', async () => {
    const { router, estado } = await abrirEditor(
      http.post('/api/jugadores/10/planes/5/ejercicios/5020/series', () =>
        problema(409, 'El ejercicio Press banca está desactivado.'),
      ),
    )
    const lecturas = estado.lecturas

    await userEvent.click(screen.getByRole('button', { name: 'Agregar una serie a Press banca' }))

    expect(await screen.findByText('El ejercicio Press banca está desactivado.')).toBeInTheDocument()
    await waitFor(() => expect(estado.lecturas).toBe(lecturas + 1))
    expect(router.state.location.pathname).toBe('/jugadores/10/planes/5/editar')
  })

  it('un plan inactivo abierto por URL se ve solo con el link a la vista', async () => {
    const ana = conAna({ inicial: { ...plan(), activo: false } })
    servidor.use(...ana.handlers)
    renderizar('/jugadores/10/planes/5/editar')

    expect(await screen.findByText('Este plan no está activo; solo se puede ver')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: '← Ver plan' })).toHaveAttribute('href', '/jugadores/10/plan?plan=5')
    expect(screen.queryByRole('button', { name: '+ Semana' })).not.toBeInTheDocument()
    expect(screen.queryByRole('group', { name: 'Día 1' })).not.toBeInTheDocument()
  })
})

describe('"Editar plan" en la vista del plan', () => {
  it('está en el plan activo de un jugador activo y lleva al editor', async () => {
    const ana = conAna()
    servidor.use(...ana.handlers)
    const router = renderizar('/jugadores/10/plan')

    await userEvent.click(await screen.findByRole('link', { name: 'Editar plan' }))

    // La página baja en su propio chunk (decisión 119): la ruta cambia cuando ya cargó.
    expect(await screen.findByRole('heading', { name: 'Fuerza 2' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/jugadores/10/planes/5/editar')
  })

  it('no está en un plan inactivo', async () => {
    const ana = conAna()
    servidor.use(...ana.handlers)
    renderizar('/jugadores/10/plan?plan=4&dia=501')

    expect(await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Editar plan' })).not.toBeInTheDocument()
  })

  it('no está en el plan de un jugador desactivado', async () => {
    const ana = conAna({ jugador: { ...ANA, activo: false } })
    servidor.use(...ana.handlers)
    renderizar('/jugadores/10/plan?dia=501')

    expect(await screen.findByText('Desactivado')).toBeInTheDocument()
    expect(await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Editar plan' })).not.toBeInTheDocument()
  })
})

describe('buscador de ejercicios', () => {
  // Dos con "cajón" y "activación", uno con cada palabra y 25 de relleno (T77).
  const CATALOGO_BUSCADOR = [
    { id: 101, nombre: 'Salto al cajón (activación)', tipo: 'PLIO', activo: true },
    { id: 102, nombre: 'Activación en cajón bajo', tipo: 'WU', activo: true },
    { id: 103, nombre: 'Salto al cajón', tipo: 'PLIO', activo: true },
    { id: 104, nombre: 'Activación de glúteos', tipo: 'WU', activo: true },
    ...Array.from({ length: 25 }, (_, i) => ({ id: 200 + i, nombre: `Remo ${i + 10}`, tipo: 'P', activo: true })),
  ]

  /** Las opciones del `Select` (nombre y tipo) después de escribir la búsqueda. */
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

  it('el ejercicio y el ejercicio base buscan por palabras, con el tipo al lado y hasta 20', async () => {
    // El catálogo del buscador va antes que el de conAna: gana el primero.
    servidor.use(http.get('/api/ejercicios', () => HttpResponse.json(CATALOGO_BUSCADOR)), ...conAna().handlers)
    renderizar('/jugadores/10/planes/5/editar')
    await screen.findByRole('heading', { name: 'Fuerza 2' })

    await userEvent.click(within(dia(1)).getByRole('button', { name: 'Agregar un ejercicio al día 1' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    for (const nombre of ['Ejercicio', 'Ejercicio base']) {
      const combobox = within(cajon).getByRole('combobox', { name: nombre })
      expect(await opcionesAlBuscar(combobox, 'cajon activacion')).toEqual([
        'Activación en cajón bajo WU',
        'Salto al cajón (activación) PLIO',
      ])
      expect(await opcionesAlBuscar(combobox, '')).toHaveLength(20)
      await userEvent.keyboard('{Escape}')
    }
  })

  it('muestra ▶ en ejercicios del plan con video y abre el modal al tocarlo', async () => {
    const conVideo = plan()
    conVideo.semanas![0].dias![0].ejercicios![0].ejercicioVideo =
      'https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=8&end=24'
    servidor.use(...conAna({ inicial: conVideo }).handlers)
    renderizar('/jugadores/10/planes/5/editar')
    await screen.findByRole('heading', { name: 'Fuerza 2' })

    expect(document.querySelector('iframe')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Ver video de Press banca' })).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Ver video de Sentadilla' }))
    const modal = await screen.findByRole('dialog', { name: 'Sentadilla' })
    expect(within(modal).getByTitle('Video de Sentadilla')).toHaveAttribute(
      'src',
      'https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?start=8&end=24',
    )
  })

  it('"+ Ejercicio" en el plan asignado navega con Enter y soporta "Agregar y seguir"', async () => {
    const enviados: unknown[] = []
    await abrirEditor(
      http.post('/api/jugadores/10/planes/5/dias/502/ejercicios', async ({ request }) => {
        enviados.push(await request.json())
        return HttpResponse.json(plan())
      }),
    )

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    const ejercicio = () => within(cajon).getByRole('combobox', { name: 'Ejercicio' })
    const seriesReps = () => within(cajon).getByLabelText(/Series × repeticiones/)

    await userEvent.click(within(cajon).getByRole('radio', { name: 'Kilos fijos' }))
    await userEvent.click(ejercicio())
    await userEvent.type(ejercicio(), 'sent{Enter}')
    await waitFor(() => expect(seriesReps()).toHaveFocus())
    await userEvent.type(seriesReps(), '2x5{Enter}')
    expect(within(cajon).getByRole('textbox', { name: /^Kilos/ })).toHaveFocus()
    await userEvent.type(within(cajon).getByRole('textbox', { name: /^Kilos/ }), '60')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar y seguir' }))

    await waitFor(() => expect(enviados).toHaveLength(1))
    expect(enviados[0]).toEqual({
      ejercicioId: 1,
      textoConfirmado: 'sent',
      series: [
        { tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 60 },
        { tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 60 },
      ],
    })
    await waitFor(() => expect(ejercicio()).toHaveFocus())
    expect(within(cajon).getByRole('radio', { name: 'Kilos fijos' })).toBeChecked()

    await userEvent.type(ejercicio(), 'press{Enter}')
    await waitFor(() => expect(seriesReps()).toHaveFocus())
    await userEvent.type(seriesReps(), '3x8{Enter}')
    expect(within(cajon).getByRole('textbox', { name: /^Kilos/ })).toHaveFocus()
    await userEvent.type(within(cajon).getByRole('textbox', { name: /^Kilos/ }), '45{Enter}')

    await waitFor(() => expect(enviados).toHaveLength(2))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Agregar ejercicio' })).not.toBeInTheDocument())
  })

  it('lee y edita una serie al máximo en el plan asignado', async () => {
    const conMaxima = plan()
    conMaxima.semanas![0].dias![0].ejercicios![0].series!.push({
      id: 50109,
      orden: 3,
      tipoCarga: 'KILOS_FIJOS',
      alMaximo: true,
      kilos: 60,
      hecha: false,
    })
    let enviado: unknown
    servidor.use(
      ...conAna({ inicial: conMaxima }).handlers,
      http.put('/api/jugadores/10/planes/5/series/50109', async ({ request }) => {
        enviado = await request.json()
        return HttpResponse.json(conMaxima)
      }),
    )
    renderizar('/jugadores/10/planes/5/editar')
    await screen.findByRole('heading', { name: 'Fuerza 2' })

    expect(screen.getByText('3. máx. reps · 60 kg')).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: '3. máx. reps · 60 kg' }))
    const cajon = await screen.findByRole('dialog', { name: 'Serie 3 de Sentadilla' })
    expect(within(cajon).getByRole('radio', { name: 'Máximas' })).toBeChecked()
    expect(within(cajon).queryByRole('textbox', { name: /^Repeticiones/ })).not.toBeInTheDocument()
    const kilos = within(cajon).getByRole('textbox', { name: /^Kilos/ })
    await userEvent.clear(kilos)
    await userEvent.type(kilos, '65')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    await waitFor(() => expect(enviado).toEqual({ tipoCarga: 'KILOS_FIJOS', alMaximo: true, kilos: 65 }))
  })
})

describe('notación escrita en el plan asignado (decisión 138)', () => {
  it('"+ Ejercicio" arma 4x40kg "pausa" con la observación de la línea', async () => {
    const { recibido, handler } = cambio('post', '/dias/502/ejercicios', plan())
    await abrirEditor(handler)

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    const ejercicio = within(cajon).getByRole('combobox', { name: 'Ejercicio' })
    await userEvent.click(ejercicio)
    const opciones = document.getElementById(ejercicio.getAttribute('aria-controls') ?? '') as HTMLElement
    await userEvent.click(await within(opciones).findByRole('option', { name: 'Sentadilla P', hidden: true }))
    await userEvent.type(within(cajon).getByLabelText(/^Series/), '4x40kg "pausa"')
    expect(within(cajon).getByText('1 serie de 4 repeticiones con 40 kg')).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({
      ejercicioId: 1,
      observacion: 'pausa',
      series: [{ tipoCarga: 'KILOS_FIJOS', repeticiones: 4, kilos: 40 }],
    })
  })

  it('"Editar series" abre la línea ya escrita y reemplaza todas las series', async () => {
    const { recibido, handler } = cambio('put', '/ejercicios/5020/series', plan())
    await abrirEditor(handler)

    await userEvent.click(screen.getByRole('button', { name: 'Editar las series de Press banca' }))
    const cajon = await screen.findByRole('dialog', { name: 'Series de Press banca' })
    const campo = within(cajon).getByLabelText(/^Series/)
    expect(campo).toHaveValue('8x40kg')

    await userEvent.clear(campo)
    await userEvent.type(campo, '3+1 50% 2+2 60%')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({
      series: [
        { tipoCarga: 'PORCENTAJE_RM', repeticiones: 3, repeticionesParte2: 1, porcentaje: 50 },
        { tipoCarga: 'PORCENTAJE_RM', repeticiones: 2, repeticionesParte2: 2, porcentaje: 60 },
      ],
    })
  })

  it('un ejercicio con series hechas no se edita con la línea', async () => {
    await abrirEditor()

    expect(screen.getByRole('button', { name: 'Editar las series de Sentadilla' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Editar las series de Sentadilla' })).toHaveTextContent(
      'tiene series hechas',
    )
    expect(screen.getByRole('button', { name: 'Editar las series de Press banca' })).toBeEnabled()
  })
})

describe('"Importar escritura" en el plan asignado (decisión 139)', () => {
  it('reemplaza un día sin series hechas; en uno con series hechas no está el botón', async () => {
    const { recibido, handler } = cambio('put', '/dias/502/ejercicios', plan())
    await abrirEditor(handler)

    expect(within(dia(1)).queryByRole('button', { name: /Importar escritura/ })).not.toBeInTheDocument()
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })
    const campo = within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' })
    expect(campo).toHaveValue('Press banca 8x40kg')

    await userEvent.clear(campo)
    await userEvent.click(campo)
    await userEvent.paste('Bloque\nSentadila 5x5 75%\nPress banca 3x8 40kg "lento"')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar Sentadilla' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
    expect(within(cajon).getByRole('note')).toHaveTextContent('Reemplaza el ejercicio que tiene el día.')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar y guardar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({
      ejercicios: [
        {
          ejercicioId: 1,
          combinadoConAnterior: false,
          textoConfirmado: 'Sentadila',
          series: Array.from({ length: 5 }, () => ({ tipoCarga: 'PORCENTAJE_RM', repeticiones: 5, porcentaje: 75 })),
        },
        {
          ejercicioId: 3,
          combinadoConAnterior: true,
          observacion: 'lento',
          series: Array.from({ length: 3 }, () => ({ tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 40 })),
        },
      ],
    })
  })

  it('importa y vuelve a texto un circuito en el plan asignado', async () => {
    const conCircuito = plan()
    diaDe(conCircuito, 3).ejercicios = [
      {
        id: 5020,
        orden: 1,
        ejercicioId: 3,
        ejercicioNombre: 'Press banca',
        combinadoConAnterior: false,
        circuito: true,
        vueltas: 4,
        series: [{ id: 50201, orden: 1, tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 40, hecha: false }],
      },
    ]
    const { recibido, handler } = cambio('put', '/dias/502/ejercicios', conCircuito)
    servidor.use(...conAna({ inicial: conCircuito }).handlers, handler)
    renderizar('/jugadores/10/planes/5/editar')
    await screen.findByRole('heading', { name: 'Fuerza 2' })

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })
    const campo = within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' })
    expect(campo).toHaveValue('Circuito X4\nPress banca 8x40kg')

    await userEvent.clear(campo)
    await userEvent.click(campo)
    await userEvent.paste('Circuito\nSentadilla 10\nPress banca 8x40kg')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))
    expect(within(cajon).getByText('Circuito · vueltas libres')).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar y guardar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({
      ejercicios: [
        {
          ejercicioId: 1,
          combinadoConAnterior: false,
          circuito: true,
          series: [{ tipoCarga: 'SIN_CARGA', repeticiones: 10 }],
        },
        {
          ejercicioId: 3,
          combinadoConAnterior: true,
          series: [{ tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 40 }],
        },
      ],
    })
  })

  it('"+ Circuito", recuadro, "+ Ejercicio al circuito", "Cambiar vueltas" y "Deshacer circuito" en el plan asignado', async () => {
    const estado = plan()
    let proximoId = 6000
    const ordenados = (
      lista: NonNullable<NonNullable<NonNullable<Plan['semanas']>[0]['dias']>[0]['ejercicios']>,
    ) => lista.map((e, i) => ({ ...e, orden: i + 1 }))
    const nombres: Record<number, string> = { 1: 'Sentadilla', 3: 'Press banca' }

    const elegir = async (cajon: HTMLElement, nombre: string) => {
      const combo = within(cajon).getByRole('combobox', { name: 'Ejercicio' })
      await userEvent.click(combo)
      await userEvent.type(combo, `${nombre}{Enter}`)
    }

    const recibidos: { ruta: string; cuerpo: unknown }[] = []
    servidor.use(
      ...conAna({ inicial: estado }).handlers,
      http.post('/api/jugadores/10/planes/5/dias/502/ejercicios', async ({ request }) => {
        const cuerpo = (await request.json()) as {
          ejercicioId: number
          combinadoConAnterior?: boolean
          circuito?: boolean
          vueltas?: number
          series: { tipoCarga: 'PORCENTAJE_RM' | 'KILOS_FIJOS' | 'SIN_CARGA'; repeticiones?: number; kilos?: number }[]
        }
        recibidos.push({ ruta: 'agregarEjercicio', cuerpo })
        const d3 = diaDe(estado, 3)
        const nuevo = {
          id: ++proximoId,
          orden: (d3.ejercicios?.length ?? 0) + 1,
          ejercicioId: cuerpo.ejercicioId,
          ejercicioNombre: nombres[cuerpo.ejercicioId],
          combinadoConAnterior: (d3.ejercicios?.length ?? 0) > 0 && Boolean(cuerpo.combinadoConAnterior),
          circuito: Boolean(cuerpo.circuito),
          vueltas: cuerpo.vueltas,
          series: cuerpo.series.map((s, i) => ({ id: proximoId * 10 + i, orden: i + 1, ...s, hecha: false })),
        }
        d3.ejercicios = ordenados([...(d3.ejercicios ?? []), nuevo])
        return HttpResponse.json(estado, { status: 201 })
      }),
      http.post('/api/jugadores/10/planes/5/ejercicios/:ejId/bloque', async ({ params, request }) => {
        const refId = Number(params.ejId)
        const cuerpo = (await request.json()) as {
          ejercicioId: number
          series: { tipoCarga: 'PORCENTAJE_RM' | 'KILOS_FIJOS' | 'SIN_CARGA'; repeticiones?: number; kilos?: number }[]
        }
        recibidos.push({ ruta: `alBloque:${refId}`, cuerpo })
        const lista = [...(diaDe(estado, 3).ejercicios ?? [])]
        const idx = lista.findIndex((e) => e.id === refId)
        let fin = idx
        while (fin + 1 < lista.length && lista[fin + 1].combinadoConAnterior) fin++
        const nuevo = {
          id: ++proximoId,
          orden: fin + 2,
          ejercicioId: cuerpo.ejercicioId,
          ejercicioNombre: nombres[cuerpo.ejercicioId],
          combinadoConAnterior: true,
          circuito: false,
          series: cuerpo.series.map((s, i) => ({ id: proximoId * 10 + i, orden: i + 1, ...s, hecha: false })),
        }
        lista.splice(fin + 1, 0, nuevo)
        diaDe(estado, 3).ejercicios = ordenados(lista)
        return HttpResponse.json(estado, { status: 201 })
      }),
      http.patch('/api/jugadores/10/planes/5/ejercicios/:ejId/circuito/vueltas', async ({ params, request }) => {
        const cuerpo = (await request.json()) as { vueltas?: number }
        recibidos.push({ ruta: `vueltas:${params.ejId}`, cuerpo })
        const primero = diaDe(estado, 3).ejercicios!.find((e) => e.id === Number(params.ejId))!
        primero.vueltas = cuerpo.vueltas
        return HttpResponse.json(estado)
      }),
      http.post('/api/jugadores/10/planes/5/ejercicios/:ejId/circuito/deshacer', ({ params }) => {
        recibidos.push({ ruta: `deshacerCircuito:${params.ejId}`, cuerpo: null })
        const lista = diaDe(estado, 3).ejercicios!
        const idx = lista.findIndex((e) => e.id === Number(params.ejId))
        let fin = idx
        while (fin + 1 < lista.length && lista[fin + 1].combinadoConAnterior) fin++
        for (let i = idx; i <= fin; i++) {
          lista[i].combinadoConAnterior = false
          lista[i].circuito = false
          lista[i].vueltas = undefined
        }
        return HttpResponse.json(estado)
      }),
    )

    renderizar('/jugadores/10/planes/5/editar')
    await screen.findByRole('heading', { name: 'Fuerza 2' })

    // 1. "+ Circuito" con vueltas fijas (1 ejercicio, controles con una sola serie).
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un circuito al día 3' }))
    let cajon = await screen.findByRole('dialog', { name: 'Nuevo circuito' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    await userEvent.type(within(cajon).getByLabelText(/Cantidad de vueltas/), '3')
    await elegir(cajon, 'Sentadilla')
    await userEvent.type(within(cajon).getByLabelText(/Repeticiones/), '6')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Sin carga' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Terminar circuito' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Nuevo circuito' })).not.toBeInTheDocument())

    expect(recibidos[0]).toEqual({
      ruta: 'agregarEjercicio',
      cuerpo: {
        ejercicioId: 1,
        combinadoConAnterior: false,
        circuito: true,
        vueltas: 3,
        series: [{ tipoCarga: 'SIN_CARGA', repeticiones: 6 }],
      },
    })
    const circuitos = () => within(dia(3)).getAllByRole('group', { name: 'Circuito' })
    expect(circuitos()).toHaveLength(1)
    expect(within(circuitos()[0]).getByText('Circuito · 1 ejercicio')).toBeInTheDocument()
    expect(within(circuitos()[0]).getByText('3 vueltas')).toBeInTheDocument()

    // 2. "+ Ejercicio al circuito" (valida 1 sola serie en modo escrito y agrega el 2.º ejercicio).
    await userEvent.click(within(circuitos()[0]).getByRole('button', { name: '+ Ejercicio al circuito' }))
    const cajonAl = await screen.findByRole('dialog', { name: 'Agregar ejercicio al circuito' })
    await userEvent.click(within(cajonAl).getByRole('button', { name: 'Escribir las series' }))
    await elegir(cajonAl, 'Press banca')
    await userEvent.type(within(cajonAl).getByLabelText(/^Series/), '2x10')
    await userEvent.click(within(cajonAl).getByRole('button', { name: 'Agregar' }))
    expect(within(cajonAl).getByText('Cada ejercicio de un circuito lleva una sola serie')).toBeInTheDocument()
    await userEvent.clear(within(cajonAl).getByLabelText(/^Series/))
    await userEvent.type(within(cajonAl).getByLabelText(/^Series/), '10x40kg')
    await userEvent.click(within(cajonAl).getByRole('button', { name: 'Agregar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Agregar ejercicio al circuito' })).not.toBeInTheDocument())
    expect(within(circuitos()[0]).getByText('Circuito · 2 ejercicios')).toBeInTheDocument()

    // 3. "Cambiar vueltas" a vueltas libres.
    await userEvent.click(within(circuitos()[0]).getByRole('button', { name: 'Acciones del bloque' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Cambiar vueltas', hidden: true }))
    const modal = await screen.findByRole('dialog', { name: 'Cambiar vueltas' })
    await userEvent.click(within(modal).getByRole('radio', { name: 'Vueltas libres' }))
    await userEvent.click(within(modal).getByRole('button', { name: 'Guardar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Cambiar vueltas' })).not.toBeInTheDocument())
    expect(within(circuitos()[0]).getByText('Vueltas libres')).toBeInTheDocument()
    expect(recibidos[2]).toEqual({ ruta: 'vueltas:6001', cuerpo: {} })

    // 4. "+ Circuito" con vueltas libres.
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un circuito al día 3' }))
    cajon = await screen.findByRole('dialog', { name: 'Nuevo circuito' })
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Vueltas libres' }))
    await elegir(cajon, 'Sentadilla')
    await userEvent.type(within(cajon).getByLabelText(/^Series/), '1x12')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Terminar circuito' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Nuevo circuito' })).not.toBeInTheDocument())
    expect(circuitos()).toHaveLength(2)

    // 5. "Deshacer circuito" en el primer circuito.
    await userEvent.click(within(circuitos()[0]).getByRole('button', { name: 'Acciones del bloque' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Deshacer circuito', hidden: true }))
    await waitFor(() => expect(circuitos()).toHaveLength(1))
    expect(recibidos[4]).toEqual({ ruta: 'deshacerCircuito:6001', cuerpo: null })
  }, 15000)
})
