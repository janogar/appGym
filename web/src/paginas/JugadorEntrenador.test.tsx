import { MantineProvider } from '@mantine/core'
import { Notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { createMemoryRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'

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

// La página baja en su propio chunk (decisión 119), con recharts: se carga antes de los tests para
// que el primero no pase su espera bajando el módulo.
beforeAll(() => import('./JugadorEntrenador'))
// El gráfico de RM también baja en su propio chunk (decisión 119).
beforeAll(() => import('./GraficoRM'))

beforeEach(() => {
  // El lun 30/11 al mediodía de Buenos Aires, sin tocar los timers (MSW y Testing Library los usan).
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2026-11-30T15:00:00Z'))
})

afterEach(() => {
  vi.useRealTimers()
  borrarToken()
  sessionStorage.clear()
})

const ANA = { id: 10, nombre: 'Ana', apellido: 'Pérez', email: 'ana@ejemplo.com', rol: 'JUGADOR', activo: true }

// Del más nuevo al más viejo (decisión 73).
const PLANES = [
  { id: 5, jugadorId: 10, nombre: 'Fuerza 2', fechaInicio: '2026-11-30', activo: true, semanas: 1 },
  { id: 4, jugadorId: 10, nombre: 'Fuerza 1', fechaInicio: '2026-10-05', activo: false, semanas: 1 },
]

type Serie = Record<string, unknown>

function serie(id: number, datos: Serie): Serie {
  return { id, orden: id, hecha: false, ...datos }
}

// Lun 30/11 Piernas, con resultados y el comentario de Ana; jue 3/12 Torso, futuro y movido por el entrenador.
const PLAN_ACTIVO = {
  id: 5,
  jugadorId: 10,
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
          comentario: {
            id: 1,
            texto: 'Me costó la última serie',
            creadoEn: '2026-11-30T13:00:00Z',
            editadoEn: '2026-11-30T14:00:00Z',
          },
          ejercicios: [
            {
              id: 5010,
              orden: 1,
              ejercicioId: 1,
              ejercicioNombre: 'Sentadilla',
              series: [
                serie(50101, {
                  tipoCarga: 'PORCENTAJE_RM',
                  repeticiones: 5,
                  porcentaje: 75,
                  ejercicioBaseId: 1,
                  ejercicioBaseNombre: 'Sentadilla',
                  kilos: 82.5,
                  hecha: true,
                  resultado: { id: 9, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 80, repeticiones: 5 },
                }),
                serie(50102, {
                  tipoCarga: 'PORCENTAJE_RM',
                  repeticiones: 5,
                  porcentaje: 80,
                  ejercicioBaseId: 1,
                  ejercicioBaseNombre: 'Sentadilla',
                  kilos: 88,
                }),
              ],
            },
            {
              id: 5011,
              orden: 2,
              ejercicioId: 4,
              ejercicioNombre: 'Hip thrust',
              series: [
                serie(50111, {
                  tipoCarga: 'PORCENTAJE_RM',
                  repeticiones: 10,
                  porcentaje: 70,
                  ejercicioBaseId: 4,
                  ejercicioBaseNombre: 'Hip thrust',
                  kilos: null,
                }),
              ],
            },
          ],
        },
        {
          id: 502,
          numero: 2,
          nombre: 'Torso',
          fechaOriginal: '2026-12-02',
          fechaActual: '2026-12-03',
          movidoPorEntrenador: true,
          comentario: null,
          ejercicios: [
            {
              id: 5020,
              orden: 1,
              ejercicioId: 3,
              ejercicioNombre: 'Press banca',
              series: [serie(50201, { tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 40 })],
            },
          ],
        },
      ],
    },
  ],
}

// Un plan terminado: el último día se abre solo.
const PLAN_ANTERIOR = {
  id: 4,
  jugadorId: 10,
  nombre: 'Fuerza 1',
  fechaInicio: '2026-10-05',
  activo: false,
  semanas: [
    {
      id: 40,
      numero: 1,
      dias: [
        {
          id: 401,
          numero: 1,
          nombre: 'Básico',
          fechaOriginal: '2026-10-05',
          fechaActual: '2026-10-05',
          comentario: null,
          ejercicios: [
            {
              id: 4010,
              orden: 1,
              ejercicioId: 5,
              ejercicioNombre: 'Peso muerto',
              series: [
                serie(40101, {
                  tipoCarga: 'KILOS_FIJOS',
                  repeticiones: 5,
                  kilos: 60,
                  hecha: true,
                  resultado: { id: 7, fecha: '2026-10-05', registradoEn: '2026-10-05T14:00:00Z', peso: 65, repeticiones: 5 },
                }),
              ],
            },
          ],
        },
      ],
    },
  ],
}

/** Los handlers de Ana con sus dos planes; cada plan completo pedido queda en `pedidos`. */
function conAna({ jugador = ANA, planes = PLANES }: { jugador?: object; planes?: object[] } = {}) {
  const pedidos: string[] = []
  const completos: Record<string, object> = { 5: PLAN_ACTIVO, 4: PLAN_ANTERIOR }
  return {
    pedidos,
    handlers: [
      sesionDeEntrenador,
      http.get('/api/jugadores/10', () => HttpResponse.json(jugador)),
      http.get('/api/jugadores/10/planes', () => HttpResponse.json(planes)),
      http.get('/api/jugadores/10/planes/:planId', ({ params }) => {
        pedidos.push(String(params.planId))
        return HttpResponse.json(completos[String(params.planId)])
      }),
    ],
  }
}

/** La tarjeta de un ejercicio. */
function tarjeta(ejercicio: string): HTMLElement {
  return screen.getByRole('heading', { name: ejercicio }).closest('.mantine-Card-root') as HTMLElement
}

async function abrirEjercicio(ejercicio: string) {
  await userEvent.click(screen.getByRole('button', { name: ejercicio }))
}

async function elegirPlan(nombre: RegExp) {
  await userEvent.click(await screen.findByRole('combobox', { name: 'Plan' }))
  await userEvent.click(await screen.findByRole('option', { name: nombre, hidden: true }))
}

describe('plan de un jugador para el entrenador', () => {
  it('desde /jugadores, tocar la tarjeta lleva a su plan', async () => {
    const { handlers } = conAna()
    servidor.use(...handlers, http.get('/api/jugadores', () => HttpResponse.json([ANA])))
    const router = renderizar('/jugadores')

    await userEvent.click(await screen.findByRole('link', { name: 'Ver a Ana Pérez' }))

    // La página baja en su propio chunk (decisión 119): la ruta cambia cuando ya cargó.
    expect(await screen.findByRole('heading', { name: 'Ana Pérez', level: 1 })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/jugadores/10/plan')
  })

  it('muestra el plan activo en lectura, con los resultados y el comentario del jugador', async () => {
    const { pedidos, handlers } = conAna()
    servidor.use(...handlers)
    renderizar('/jugadores/10/plan?dia=501')

    expect(await screen.findByRole('heading', { name: 'Ana Pérez', level: 1 })).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: 'Plan' })).toHaveValue('Fuerza 2 (desde 30/11/2026) · activo')
    expect(await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /lun 30\/11 · Piernas.*1\/3/ })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /jue 3\/12 · Torso.*Pendiente/ })).toBeInTheDocument()
    expect(pedidos).toEqual(['5'])

    // La serie hecha con su resultado; la otra, sin.
    const sentadilla = tarjeta('Sentadilla')
    expect(within(sentadilla).queryByRole('table')).not.toBeInTheDocument()
    await abrirEjercicio('Sentadilla')
    const filas = within(sentadilla).getAllByRole('row')
    expect(within(filas[1]).getByLabelText('hecha')).toBeInTheDocument()
    expect(within(filas[1]).getByText('Hecho: 80 kg × 5')).toBeInTheDocument()
    expect(within(filas[2]).queryByText(/Hecho/)).not.toBeInTheDocument()

    // Tocar una serie no abre el cajón del resultado.
    expect(within(sentadilla).queryByRole('button', { name: /Serie|Hecho|Ejercicio hecho/ })).not.toBeInTheDocument()
    await userEvent.click(filas[2])
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()

    // El aviso sin RM es texto, sin link al alta.
    const hipThrust = tarjeta('Hip thrust')
    expect(within(hipThrust).getByText('Falta su RM de Hip thrust para ver los kilos')).toBeInTheDocument()
    expect(within(hipThrust).queryByRole('link')).not.toBeInTheDocument()

    // El comentario del jugador, sin editar.
    const comentario = screen.getByRole('region', { name: 'Comentario del jugador' })
    expect(within(comentario).getByText('Me costó la última serie')).toBeInTheDocument()
    expect(within(comentario).getByText('Editado el 30/11')).toBeInTheDocument()
    expect(within(comentario).queryByRole('button')).not.toBeInTheDocument()
    expect(screen.queryByRole('textbox', { name: 'Comentario' })).not.toBeInTheDocument()
  })

  it('un día movido por el entrenador no tiene "Mover día" y uno sin comentario lo dice', async () => {
    const { handlers } = conAna()
    servidor.use(...handlers)
    const router = renderizar('/jugadores/10/plan?plan=5')

    await userEvent.click(await screen.findByRole('button', { name: /jue 3\/12 · Torso/ }))

    expect(router.state.location.search).toBe('?plan=5&dia=502')
    expect(await screen.findByRole('heading', { name: 'jue 3/12 · Torso' })).toBeInTheDocument()
    expect(screen.getByText('Movido por el entrenador')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Mover día' })).not.toBeInTheDocument()
    const comentario = screen.getByRole('region', { name: 'Comentario del jugador' })
    expect(within(comentario).getByText('Sin comentario')).toBeInTheDocument()
  })

  it('al elegir un plan anterior lo pide completo y lo deja en ?plan=', async () => {
    const { pedidos, handlers } = conAna()
    servidor.use(...handlers)
    const router = renderizar('/jugadores/10/plan?dia=501')

    expect(await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })).toBeInTheDocument()
    await elegirPlan(/Fuerza 1/)

    expect(router.state.location.search).toBe('?plan=4')
    await userEvent.click(await screen.findByRole('button', { name: /lun 5\/10 · Básico.*Completo/ }))
    expect(await screen.findByRole('heading', { name: 'lun 5/10 · Básico' })).toBeInTheDocument()
    await abrirEjercicio('Peso muerto')
    expect(within(tarjeta('Peso muerto')).getByText('Hecho: 65 kg × 5')).toBeInTheDocument()
    expect(router.state.location.search).toBe('?plan=4&dia=401')
    expect(pedidos).toEqual(['5', '4'])
  })

  it('la pestaña Progreso lleva al progreso del plan elegido', async () => {
    const progresos: string[] = []
    const { handlers } = conAna()
    servidor.use(
      ...handlers,
      http.get('/api/jugadores/10/planes/:planId/progreso', ({ params }) => {
        progresos.push(String(params.planId))
        return HttpResponse.json({
          planId: 4,
          seriesPlanificadas: 10,
          seriesHechas: 4,
          porcentaje: 40,
          semanas: [],
        })
      }),
      http.get('/api/ejercicios', () => HttpResponse.json([])),
      http.get('/api/jugadores/10/peso-corporal', () => HttpResponse.json([])),
    )
    const router = renderizar('/jugadores/10/plan?plan=4')

    await userEvent.click(await screen.findByRole('tab', { name: 'Progreso' }))

    // La página baja en su propio chunk (decisión 119): la ruta cambia cuando ya cargó.
    expect(await screen.findByText('40 %')).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/jugadores/10/progreso')
    expect(router.state.location.search).toBe('?plan=4')
    expect(screen.getByText('4 de 10 series hasta hoy')).toBeInTheDocument()
    expect(progresos).toEqual(['4'])
    expect(screen.getByRole('tab', { name: 'Progreso' })).toHaveAttribute('aria-selected', 'true')
  })

  it('un jugador desactivado se ve igual, con la etiqueta (decisión 14)', async () => {
    const { handlers } = conAna({ jugador: { ...ANA, activo: false } })
    servidor.use(...handlers)
    renderizar('/jugadores/10/plan?dia=501')

    expect(await screen.findByText('Desactivado')).toBeInTheDocument()
    expect(await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })).toBeInTheDocument()
  })

  it('sin planes muestra el mensaje con el link a Plantillas', async () => {
    const { pedidos, handlers } = conAna({ planes: [] })
    servidor.use(...handlers)
    renderizar('/jugadores/10/plan')

    expect(await screen.findByText('Todavía no tiene planes')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Asignale una plantilla desde Plantillas' })).toHaveAttribute(
      'href',
      '/plantillas',
    )
    expect(screen.queryByRole('combobox', { name: 'Plan' })).not.toBeInTheDocument()
    expect(pedidos).toEqual([])
  })

  it('sin plan activo abre el más nuevo con el aviso', async () => {
    const { handlers } = conAna({ planes: [{ ...PLANES[1] }] })
    servidor.use(...handlers)
    renderizar('/jugadores/10/plan')

    expect(await screen.findByText('No tiene un plan activo')).toBeInTheDocument()
    expect(await screen.findByRole('button', { name: /lun 5\/10 · Básico/ })).toBeInTheDocument()
  })

  it('no abre ningún día hasta que el entrenador elige uno (decisión 132)', async () => {
    const { handlers } = conAna()
    servidor.use(...handlers)
    const router = renderizar('/jugadores/10/plan')

    expect(await screen.findByRole('button', { name: /lun 30\/11 · Piernas/ })).toHaveAttribute('aria-pressed', 'false')
    expect(screen.getByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'lun 30/11 · Piernas' })).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: /lun 30\/11 · Piernas/ }))
    expect(await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })).toBeInTheDocument()
    expect(router.state.location.search).toBe('?dia=501')
    // En lectura hay PDF, pero no se marca nada.
    expect(screen.getByRole('button', { name: 'Descargar PDF' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /^Marcar hecha/ })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Ejercicio hecho' })).not.toBeInTheDocument()
  })

  it('un error de la API se muestra con su detalle', async () => {
    const { handlers } = conAna()
    // El primero que coincide es el que responde.
    servidor.use(
      http.get('/api/jugadores/10/planes', () =>
        HttpResponse.json({ title: 'Error', status: 403, detail: 'No es tu jugador' }, { status: 403 }),
      ),
      ...handlers,
    )
    renderizar('/jugadores/10/plan')

    expect(await screen.findByRole('alert')).toHaveTextContent('No es tu jugador')
  })

  it('el botón Funciones en el encabezado actualiza las funciones y no aparece si está desactivado', async () => {
    const { handlers } = conAna({
      jugador: { ...ANA, funciones: { pesoCorporal: false, rpe: false, clips: false } },
    })
    let cuerpo: unknown
    servidor.use(
      ...handlers,
      http.patch('/api/jugadores/10/funciones', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json({ ...ANA, funciones: { pesoCorporal: true, rpe: false, clips: false } })
      }),
    )
    renderizar('/jugadores/10/plan')

    await userEvent.click(await screen.findByRole('button', { name: 'Funciones' }))
    const modal = await screen.findByRole('dialog', { name: 'Funciones' })
    await userEvent.click(within(modal).getByRole('switch', { name: 'Peso corporal' }))
    await userEvent.click(within(modal).getByRole('button', { name: 'Guardar' }))

    expect(await screen.findByText('Guardaste las funciones de Ana Pérez')).toBeInTheDocument()
    expect(cuerpo).toEqual({ pesoCorporal: true, rpe: false, clips: false })
  })

  it('en progreso muestra el peso corporal, la fuerza relativa y sin botones de edición, incluso sin planes', async () => {
    const { handlers } = conAna({
      jugador: { ...ANA, funciones: { pesoCorporal: true, rpe: false, clips: false } },
      planes: [],
    })
    servidor.use(
      ...handlers,
      http.get('/api/jugadores/10/peso-corporal', () =>
        HttpResponse.json([
          { id: 2, peso: 80, fecha: '2026-11-30', creadoEn: '2026-11-30T14:00:00Z' },
          { id: 1, peso: 81.5, fecha: '2026-11-23', creadoEn: '2026-11-23T14:00:00Z' },
        ]),
      ),
      http.get('/api/jugadores/10/rm', () =>
        HttpResponse.json([
          {
            ejercicioId: 1,
            ejercicioNombre: 'Sentadilla',
            vigente: { id: 11, peso: 120, fecha: '2026-11-28' },
            historial: [{ id: 11, peso: 120, fecha: '2026-11-28' }],
          },
        ]),
      ),
    )
    renderizar('/jugadores/10/progreso')

    expect(await screen.findByText('Todavía no tiene planes')).toBeInTheDocument()
    expect(await screen.findByRole('heading', { name: 'Peso corporal' })).toBeInTheDocument()
    expect(screen.getByText('Peso actual: 80 kg')).toBeInTheDocument()
    expect(screen.getByText('120 kg · 1,50 × PC')).toBeInTheDocument()
    expect(within(screen.getByRole('list', { name: 'Historial de peso corporal' })).getAllByRole('listitem')).toHaveLength(2)
    expect(screen.queryByRole('button', { name: 'Cargar peso' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Borrar' })).not.toBeInTheDocument()
  })

  it('muestra "Cómo llegó" y el RPE de la serie al entrenador según la función rpe', async () => {
    const planConEstadoYRpe = {
      ...PLAN_ACTIVO,
      semanas: [
        {
          ...PLAN_ACTIVO.semanas[0],
          dias: [
            {
              ...PLAN_ACTIVO.semanas[0].dias[0],
              estado: {
                id: 3,
                sueno: 4,
                fatiga: 2,
                dolor: 1,
                creadoEn: '2026-11-30T12:00:00Z',
                editadoEn: '2026-11-30T13:00:00Z',
              },
              ejercicios: [
                {
                  ...PLAN_ACTIVO.semanas[0].dias[0].ejercicios[0],
                  series: [
                    {
                      ...PLAN_ACTIVO.semanas[0].dias[0].ejercicios[0].series[0],
                      resultado: {
                        id: 9,
                        fecha: '2026-11-30',
                        registradoEn: '2026-11-30T14:00:00Z',
                        peso: 80,
                        repeticiones: 5,
                        rpe: 8,
                      },
                    },
                    PLAN_ACTIVO.semanas[0].dias[0].ejercicios[0].series[1],
                  ],
                },
                PLAN_ACTIVO.semanas[0].dias[0].ejercicios[1],
              ],
            },
            PLAN_ACTIVO.semanas[0].dias[1],
          ],
        },
      ],
    }
    const { handlers } = conAna({
      jugador: { ...ANA, funciones: { pesoCorporal: false, rpe: true, clips: false } },
    })
    servidor.use(
      http.get('/api/jugadores/10/planes/5', () => HttpResponse.json(planConEstadoYRpe)),
      ...handlers,
    )
    renderizar('/jugadores/10/plan?dia=501')

    const seccion = await screen.findByRole('region', { name: 'Cómo llegó' })
    expect(within(seccion).getByText('Sueño 4/5 · Fatiga 2/5 · Dolor 1/5')).toBeInTheDocument()
    expect(within(seccion).getByText('Editado el 30/11')).toBeInTheDocument()
    await abrirEjercicio('Sentadilla')
    expect(screen.getByText('Hecho: 80 kg × 5 · RPE 8')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: /jue 3\/12 · Torso/ }))
    expect(within(screen.getByRole('region', { name: 'Cómo llegó' })).getByText('Sin cargar')).toBeInTheDocument()
  })

  it('con rpe apagado y sin estado previo no muestra "Cómo llegó" al entrenador', async () => {
    const { handlers } = conAna({
      jugador: { ...ANA, funciones: { pesoCorporal: false, rpe: false, clips: false } },
    })
    servidor.use(...handlers)
    renderizar('/jugadores/10/plan?dia=501')

    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
    expect(screen.queryByRole('region', { name: 'Cómo llegó' })).not.toBeInTheDocument()
  })

  it('muestra "Cómo terminó" al entrenador, con las zonas en texto y sin botones', async () => {
    const planConSensacion = {
      ...PLAN_ACTIVO,
      semanas: [
        {
          ...PLAN_ACTIVO.semanas[0],
          dias: [
            {
              ...PLAN_ACTIVO.semanas[0].dias[0],
              sensacion: {
                id: 4,
                cansancio: 3,
                esfuerzo: 7,
                dolor: 4,
                zonas: ['RODILLA', 'TOBILLO'],
                creadoEn: '2026-11-30T12:00:00Z',
                editadoEn: '2026-11-30T13:00:00Z',
              },
            },
            PLAN_ACTIVO.semanas[0].dias[1],
          ],
        },
      ],
    }
    const { handlers } = conAna({
      jugador: { ...ANA, funciones: { pesoCorporal: false, rpe: true, clips: false } },
    })
    servidor.use(
      http.get('/api/jugadores/10/planes/5', () => HttpResponse.json(planConSensacion)),
      ...handlers,
    )
    renderizar('/jugadores/10/plan?dia=501')

    const seccion = await screen.findByRole('region', { name: 'Cómo terminó' })
    expect(within(seccion).getByText('Cansancio 3/5 · Esfuerzo 7/10 · Dolor 4/5 · rodilla, tobillo')).toBeInTheDocument()
    expect(within(seccion).getByText('Editado el 30/11')).toBeInTheDocument()
    expect(within(seccion).queryByRole('button')).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: /jue 3\/12 · Torso/ }))
    expect(screen.queryByRole('region', { name: 'Cómo terminó' })).not.toBeInTheDocument()
  })

  it('con rpe apagado y sin sensación no muestra "Cómo terminó" al entrenador', async () => {
    const { handlers } = conAna({
      jugador: { ...ANA, funciones: { pesoCorporal: false, rpe: false, clips: false } },
    })
    servidor.use(...handlers)
    renderizar('/jugadores/10/plan?dia=501')

    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
    expect(screen.queryByRole('region', { name: 'Cómo terminó' })).not.toBeInTheDocument()
  })

  it('muestra ▶ en el plan de lectura del jugador y carga el iframe recién al abrir el modal', async () => {
    const conVideo = structuredClone(PLAN_ACTIVO) as Record<string, unknown>
    const dias = (conVideo.semanas as Array<{ dias: Array<{ ejercicios: Array<Record<string, unknown>> }> }>)[0].dias
    dias[0].ejercicios[0].ejercicioVideo = 'https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=15&end=45'
    const { handlers } = conAna()
    servidor.use(http.get('/api/jugadores/10/planes/5', () => HttpResponse.json(conVideo)), ...handlers)
    renderizar('/jugadores/10/plan?dia=501')

    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
    expect(document.querySelector('iframe')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Ver video de Prensa' })).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Ver video de Sentadilla' }))
    const modal = await screen.findByRole('dialog', { name: 'Sentadilla' })
    expect(within(modal).getByTitle('Video de Sentadilla')).toHaveAttribute(
      'src',
      'https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?start=15&end=45',
    )
  })

  it('en lectura muestra "estimado" y "Kilos estimados: falta su RM de …" sin link', async () => {
    const conEstimado = structuredClone(PLAN_ACTIVO) as Record<string, unknown>
    const dias = (conEstimado.semanas as Array<{ dias: Array<{ ejercicios: unknown[] }> }>)[0].dias
    dias[0].ejercicios.push({
      id: 5012,
      orden: 3,
      ejercicioId: 8,
      ejercicioNombre: 'Sentadilla frontal',
      series: [
        serie(50121, {
          tipoCarga: 'PORCENTAJE_RM',
          repeticiones: 5,
          porcentaje: 75,
          ejercicioBaseId: 8,
          ejercicioBaseNombre: 'Sentadilla frontal',
          kilos: 60,
          kilosEstimados: true,
        }),
      ],
    })
    const { handlers } = conAna()
    servidor.use(http.get('/api/jugadores/10/planes/5', () => HttpResponse.json(conEstimado)), ...handlers)
    renderizar('/jugadores/10/plan?dia=501')

    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
    const frontal = tarjeta('Sentadilla frontal')
    expect(within(frontal).getByText('Kilos estimados: falta su RM de Sentadilla frontal')).toBeInTheDocument()
    await abrirEjercicio('Sentadilla frontal')
    expect(frontal).toHaveTextContent(/60 kg \(75 %, estimado\)/)
    expect(within(frontal).queryByRole('link')).not.toBeInTheDocument()
  })

  it('muestra "Hecho: 1 rep" en singular y "Hecho: 8 reps" en plural cuando no hay peso', async () => {
    const conResultadosSinPeso = structuredClone(PLAN_ACTIVO) as Record<string, unknown>
    const dias = (conResultadosSinPeso.semanas as Array<{ dias: Array<{ ejercicios: Array<{ series: unknown[] }> }> }>)[0].dias
    dias[0].ejercicios[0].series = [
      serie(50101, {
        tipoCarga: 'SIN_CARGA',
        repeticiones: 1,
        hecha: true,
        resultado: { id: 9, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 0, repeticiones: 1 },
      }),
      serie(50102, {
        tipoCarga: 'SIN_CARGA',
        repeticiones: 8,
        hecha: true,
        resultado: { id: 10, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 0, repeticiones: 8 },
      }),
    ]
    const { handlers } = conAna()
    servidor.use(http.get('/api/jugadores/10/planes/5', () => HttpResponse.json(conResultadosSinPeso)), ...handlers)
    renderizar('/jugadores/10/plan?dia=501')

    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
    const sentadilla = tarjeta('Sentadilla')
    expect(within(sentadilla).getByText('✓')).toBeInTheDocument()
    await abrirEjercicio('Sentadilla')
    expect(within(sentadilla).getByText('Hecho: 1 rep')).toBeInTheDocument()
    expect(within(sentadilla).getByText('Hecho: 8 reps')).toBeInTheDocument()
  })

  it('muestra cada ejercicio suelto cerrado con su resumen y estado, y lo abre y cierra al tocarlo', async () => {
    const { handlers } = conAna()
    servidor.use(...handlers)
    renderizar('/jugadores/10/plan?dia=501')

    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
    const recuadrosIndividuales = screen.getAllByRole('group', { name: 'Ejercicio individual' })
    expect(recuadrosIndividuales).toHaveLength(2)
    expect(within(recuadrosIndividuales[0]).getByText('Individual')).toBeInTheDocument()
    expect(within(recuadrosIndividuales[1]).getByText('Individual')).toBeInTheDocument()

    const sentadilla = tarjeta('Sentadilla')
    expect(within(sentadilla).getByText('5x75% 5x80%')).toBeInTheDocument()
    expect(within(sentadilla).getByText('1/2')).toBeInTheDocument()
    expect(within(sentadilla).queryByRole('table')).not.toBeInTheDocument()

    const hipThrust = tarjeta('Hip thrust')
    expect(within(hipThrust).getByText('10x70%')).toBeInTheDocument()
    expect(within(hipThrust).getByText('0/1')).toBeInTheDocument()
    expect(within(hipThrust).getByText('Falta su RM de Hip thrust para ver los kilos')).toBeInTheDocument()

    const boton = within(sentadilla).getByRole('button', { name: 'Sentadilla' })
    expect(boton).toHaveAttribute('aria-expanded', 'false')
    await userEvent.click(boton)
    expect(boton).toHaveAttribute('aria-expanded', 'true')
    expect(within(sentadilla).getByRole('table')).toBeInTheDocument()

    await userEvent.click(boton)
    expect(boton).toHaveAttribute('aria-expanded', 'false')
    expect(within(sentadilla).queryByRole('table')).not.toBeInTheDocument()
  })

  it('muestra cada bloque cerrado con sus ejercicios y vueltas, y lo abre en una sola tabla y cierra al tocarlo', async () => {
    const planConBloque = structuredClone(PLAN_ACTIVO)
    const ejercicios = planConBloque.semanas[0].dias[0].ejercicios as Record<string, unknown>[]
    ejercicios[0].observacion = 'Pausa abajo'
    ejercicios[0].series = [
      serie(50101, {
        tipoCarga: 'PORCENTAJE_RM',
        repeticiones: 5,
        porcentaje: 75,
        ejercicioBaseId: 1,
        ejercicioBaseNombre: 'Sentadilla',
        kilos: 82.5,
        hecha: true,
        resultado: { id: 9, fecha: '2026-11-30', registradoEn: '2026-11-30T14:00:00Z', peso: 80, repeticiones: 5 },
      }),
      serie(50102, {
        tipoCarga: 'PORCENTAJE_RM',
        repeticiones: 5,
        porcentaje: 75,
        ejercicioBaseId: 1,
        ejercicioBaseNombre: 'Sentadilla',
        kilos: 82.5,
      }),
    ]
    ejercicios[1].combinadoConAnterior = true
    ejercicios[1].series = [
      serie(50111, {
        tipoCarga: 'PORCENTAJE_RM',
        repeticiones: 10,
        porcentaje: 70,
        ejercicioBaseId: 4,
        ejercicioBaseNombre: 'Hip thrust',
        kilos: null,
      }),
      serie(50112, {
        tipoCarga: 'PORCENTAJE_RM',
        repeticiones: 10,
        porcentaje: 70,
        ejercicioBaseId: 4,
        ejercicioBaseNombre: 'Hip thrust',
        kilos: null,
      }),
    ]
    const { handlers } = conAna()
    servidor.use(...handlers)
    servidor.use(http.get('/api/jugadores/10/planes/5', () => HttpResponse.json(planConBloque)))
    renderizar('/jugadores/10/plan?dia=501')

    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
    const bloque = screen.getByRole('group', { name: 'Ejercicios combinados' })
    expect(within(bloque).getByText('2 vueltas')).toBeInTheDocument()
    expect(within(bloque).getByText('2x5 75%')).toBeInTheDocument()
    expect(within(bloque).getByText('1/2')).toBeInTheDocument()
    expect(within(bloque).getByText('Pausa abajo')).toBeInTheDocument()
    expect(within(bloque).getByText('2x10 70%')).toBeInTheDocument()
    expect(within(bloque).getByText('0/2')).toBeInTheDocument()
    expect(within(bloque).getByText('Falta su RM de Hip thrust para ver los kilos')).toBeInTheDocument()
    expect(within(bloque).queryByRole('table')).not.toBeInTheDocument()

    const boton = within(bloque).getByRole('button', { name: 'Combinados · 2 ejercicios' })
    expect(boton).toHaveAttribute('aria-expanded', 'false')
    await userEvent.click(boton)
    expect(boton).toHaveAttribute('aria-expanded', 'true')
    expect(within(bloque).getAllByRole('table')).toHaveLength(1)
    expect(within(bloque).getByText('Hecho: 80 kg × 5')).toBeInTheDocument()
    expect(within(bloque).queryByRole('button', { name: /Hecho|Bloque terminado/ })).not.toBeInTheDocument()

    await userEvent.click(boton)
    expect(boton).toHaveAttribute('aria-expanded', 'false')
    expect(within(bloque).queryByRole('table')).not.toBeInTheDocument()
  })

  it('recargar /jugadores/:id/plan mantiene abiertos los mismos ejercicios y bloques, y cerrar el día los olvida (decisión 152)', async () => {
    const planConBloqueYSuelto = structuredClone(PLAN_ACTIVO)
    const ejercicios = planConBloqueYSuelto.semanas[0].dias[0].ejercicios as Record<string, unknown>[]
    ejercicios[1].combinadoConAnterior = true
    ejercicios.push({
      id: 5012,
      orden: 3,
      ejercicioId: 5,
      ejercicioNombre: 'Peso muerto',
      series: [serie(50121, { tipoCarga: 'KILOS_FIJOS', repeticiones: 5, kilos: 90 })],
    })
    ejercicios.push({
      id: 5013,
      orden: 4,
      ejercicioId: 6,
      ejercicioNombre: 'Plancha',
      series: [serie(50131, { tipoCarga: 'SIN_CARGA', segundos: 30 })],
    })
    const { handlers } = conAna()
    servidor.use(...handlers)
    servidor.use(http.get('/api/jugadores/10/planes/5', () => HttpResponse.json(planConBloqueYSuelto)))
    renderizar('/jugadores/10/plan?dia=501')

    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })
    await userEvent.click(screen.getByRole('button', { name: 'Combinados · 2 ejercicios' }))
    await userEvent.click(screen.getByRole('button', { name: 'Peso muerto' }))

    expect(screen.getByRole('button', { name: 'Combinados · 2 ejercicios' })).toHaveAttribute('aria-expanded', 'true')
    expect(screen.getByRole('button', { name: 'Peso muerto' })).toHaveAttribute('aria-expanded', 'true')
    expect(screen.getByRole('button', { name: 'Plancha' })).toHaveAttribute('aria-expanded', 'false')

    // Simula recargar la pestaña en la misma ruta del entrenador.
    cleanup()
    renderizar('/jugadores/10/plan?dia=501')
    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

    const bloque = screen.getByRole('group', { name: 'Ejercicios combinados' })
    expect(within(bloque).getByRole('button', { name: 'Combinados · 2 ejercicios' })).toHaveAttribute(
      'aria-expanded',
      'true',
    )
    expect(within(bloque).getByRole('table')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Peso muerto' })).toHaveAttribute('aria-expanded', 'true')
    expect(within(tarjeta('Peso muerto')).getByRole('table')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Plancha' })).toHaveAttribute('aria-expanded', 'false')
    expect(within(tarjeta('Plancha')).queryByRole('table')).not.toBeInTheDocument()

    // Cerrar el día olvida los ejercicios y bloques abiertos.
    await userEvent.click(screen.getByRole('button', { name: /lun 30\/11 · Piernas/ }))
    expect(await screen.findByText('Elegí un día para ver sus ejercicios.')).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: /lun 30\/11 · Piernas/ }))
    await screen.findByRole('heading', { name: 'lun 30/11 · Piernas' })

    expect(screen.getByRole('button', { name: 'Combinados · 2 ejercicios' })).toHaveAttribute('aria-expanded', 'false')
    expect(screen.getByRole('button', { name: 'Peso muerto' })).toHaveAttribute('aria-expanded', 'false')
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('muestra un circuito en lectura con resultado "5 vueltas en 18:32" y tiempos por vuelta, sin botones de edición', async () => {
    const planConCircuito = structuredClone(PLAN_ACTIVO)
    planConCircuito.semanas[0].dias[0].ejercicios = [
      {
        id: 5030,
        orden: 1,
        ejercicioId: 12,
        ejercicioNombre: 'Burpees',
        circuito: true,
        vueltas: 5,
        resultadoCircuito: {
          id: 95,
          fecha: '2026-11-30',
          registradoEn: '2026-11-30T14:00:00Z',
          vueltasCompletadas: 5,
          duracionSegundos: 1112,
          tiemposVueltas: [220, 225, 222, 223, 222],
        },
        series: [serie(50301, { tipoCarga: 'SIN_CARGA', repeticiones: 10, hecha: true })],
      },
      {
        id: 5031,
        orden: 2,
        ejercicioId: 13,
        ejercicioNombre: 'Kettlebell swing',
        combinadoConAnterior: true,
        series: [serie(50311, { tipoCarga: 'KILOS_FIJOS', repeticiones: 15, kilos: 16, hecha: true })],
      },
    ] as never
    const { handlers } = conAna()
    servidor.use(http.get('/api/jugadores/10/planes/5', () => HttpResponse.json(planConCircuito)), ...handlers)
    renderizar('/jugadores/10/plan?dia=501')

    const circuito = await screen.findByRole('group', { name: 'Circuito' })
    expect(within(circuito).getByText('Circuito · 2 ejercicios')).toBeInTheDocument()
    expect(within(circuito).getByText('5 vueltas')).toBeInTheDocument()
    expect(within(circuito).getByText('✓')).toBeInTheDocument()
    expect(within(circuito).getByText('Burpees')).toBeInTheDocument()
    expect(within(circuito).getByText('Kettlebell swing')).toBeInTheDocument()
    expect(within(circuito).getByText('5 vueltas en 18:32')).toBeInTheDocument()
    expect(within(circuito).getByText('Vuelta 1: 03:40')).toBeInTheDocument()
    expect(within(circuito).getByText('Vuelta 2: 03:45')).toBeInTheDocument()
    expect(within(circuito).getByText('Vuelta 5: 03:42')).toBeInTheDocument()
    expect(within(circuito).queryByRole('button')).not.toBeInTheDocument()
  })

  it('muestra un circuito sin resultado en lectura sin "Empezar" ni controles de edición', async () => {
    const planSinResultado = structuredClone(PLAN_ACTIVO)
    planSinResultado.semanas[0].dias[0].ejercicios = [
      {
        id: 5030,
        orden: 1,
        ejercicioId: 12,
        ejercicioNombre: 'Burpees',
        circuito: true,
        vueltas: null,
        resultadoCircuito: null,
        series: [serie(50301, { tipoCarga: 'SIN_CARGA', repeticiones: 10 })],
      },
    ] as never
    const { handlers } = conAna()
    servidor.use(http.get('/api/jugadores/10/planes/5', () => HttpResponse.json(planSinResultado)), ...handlers)
    renderizar('/jugadores/10/plan?dia=501')

    const circuito = await screen.findByRole('group', { name: 'Circuito' })
    expect(within(circuito).getByText('Circuito · 1 ejercicio')).toBeInTheDocument()
    expect(within(circuito).getByText('Vueltas libres')).toBeInTheDocument()
    expect(within(circuito).getByText('Burpees')).toBeInTheDocument()
    expect(within(circuito).queryByRole('timer')).not.toBeInTheDocument()
    expect(within(circuito).queryByRole('button')).not.toBeInTheDocument()
  })

  const RMS_DE_ANA = [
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

  function rmsDeAna(respuesta: object[] = RMS_DE_ANA) {
    return http.get('/api/jugadores/10/rm', () => HttpResponse.json(respuesta))
  }

  it('la pestaña RM lleva a los RM del jugador, conservando el plan elegido', async () => {
    const { handlers } = conAna()
    servidor.use(...handlers, rmsDeAna())
    const router = renderizar('/jugadores/10/plan?plan=4')

    await userEvent.click(await screen.findByRole('tab', { name: 'RM' }))

    expect(await screen.findByRole('button', { name: /^Hip thrust/ })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/jugadores/10/rm')
    expect(router.state.location.search).toBe('?plan=4')
    expect(screen.getByRole('tab', { name: 'RM' })).toHaveAttribute('aria-selected', 'true')
  })

  it('en RM muestra la lista y el gráfico en lectura, sin botones de edición', async () => {
    const { handlers } = conAna()
    servidor.use(...handlers, rmsDeAna())
    renderizar('/jugadores/10/rm')

    await userEvent.click(await screen.findByRole('button', { name: /^Hip thrust/ }))

    expect(await screen.findByRole('img', { name: 'Evolución del RM de Hip thrust' })).toBeInTheDocument()
    expect(screen.getByRole('radio', { name: '1 año' })).toBeChecked()
    const lista = await screen.findByRole('list', { name: 'Historial de Hip thrust' })
    const primero = within(lista).getAllByRole('listitem')[0]
    expect(primero).toHaveTextContent('100 kg · 12/11/2026')
    expect(within(primero).getByText('Vigente')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Cargar RM' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Borrar' })).not.toBeInTheDocument()
  })

  it('el rango del gráfico se cambia y queda en ?rango=', async () => {
    const { handlers } = conAna()
    servidor.use(...handlers, rmsDeAna())
    const router = renderizar('/jugadores/10/rm')

    await userEvent.click(await screen.findByRole('button', { name: /^Hip thrust/ }))
    await userEvent.click(await screen.findByRole('radio', { name: 'Todo' }))

    await waitFor(() => expect(router.state.location.search).toContain('rango=todo'))
    expect(screen.getByRole('radio', { name: 'Todo' })).toBeChecked()
  })

  it('sin RM muestra el mensaje sin botón para cargar', async () => {
    const { handlers } = conAna()
    servidor.use(...handlers, rmsDeAna([]))
    renderizar('/jugadores/10/rm')

    expect(await screen.findByText('Todavía no cargó ningún RM')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Cargar RM' })).not.toBeInTheDocument()
  })
})
