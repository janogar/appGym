import { MantineProvider } from '@mantine/core'
import { Notifications, notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { createMemoryRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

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

// El catálogo activo: REMO (id 9) no está porque está desactivado.
const catalogo = http.get('/api/ejercicios', () =>
  HttpResponse.json([
    { id: 1, nombre: 'SENTADILLA', tipo: 'P', activo: true },
    { id: 2, nombre: 'Press de banca', tipo: 'P', activo: true },
    { id: 3, nombre: 'Salto al cajón', tipo: 'PLIO', activo: true },
  ]),
)

function renderizar(ruta: string) {
  const router = createMemoryRouter(rutas, { initialEntries: [ruta] })
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  render(
    <MantineProvider env="test">
      <Notifications />
      <QueryClientProvider client={queryClient}>
        <RouterProvider router={router} />
      </QueryClientProvider>
    </MantineProvider>,
  )
  return router
}

beforeEach(() => {
  servidor.use(http.get('/api/entrenador/vocabulario', () => HttpResponse.json([])))
})

afterEach(() => {
  vi.restoreAllMocks()
  localStorage.clear()
  borrarToken()
  notifications.clean()
})

function problema(status: number, detail: string) {
  return HttpResponse.json({ title: 'Error', status, detail }, { status })
}

type Plantilla = components['schemas']['PlantillaResponse']
type Semana = components['schemas']['PlantillaResponseSemana']

/** Las semanas de la plantilla, que en los tests siempre están. */
function semanas(plantilla: Plantilla): Semana[] {
  return plantilla.semanas ?? []
}

/** Los días de una semana, que en los tests siempre están. */
function dias(plantilla: Plantilla, semana: number) {
  return semanas(plantilla)[semana].dias ?? []
}

/** La plantilla de dos semanas de los tests. */
function plantilla(): Plantilla {
  return {
    id: 10,
    nombre: 'Fuerza A',
    entrenadorId: 3,
    activa: true,
    creadaEn: '2026-11-20T15:00:00Z',
    semanas: [
      {
        id: 100,
        numero: 1,
        dias: [
          // Desordenados a propósito: se muestran por número.
          { id: 1001, numero: 3, ejercicios: [] },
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
                  { id: 9001, orden: 2, tipoCarga: 'KILOS_FIJOS', repeticiones: 8, repeticionesParte2: 4, kilos: 20 },
                ],
              },
              {
                id: 5001,
                orden: 2,
                ejercicioId: 2,
                ejercicioNombre: 'Press de banca',
                series: [
                  {
                    id: 9002,
                    orden: 1,
                    tipoCarga: 'PORCENTAJE_RM',
                    repeticiones: 5,
                    porcentaje: 72.5,
                    ejercicioBaseId: 1,
                    ejercicioBaseNombre: 'SENTADILLA',
                  },
                  { id: 9003, orden: 2, tipoCarga: 'SIN_CARGA', segundos: 30 },
                ],
              },
            ],
          },
        ],
      },
      {
        id: 101,
        numero: 2,
        dias: [
          {
            id: 1002,
            numero: 2,
            nombre: 'Potencia',
            ejercicios: [
              {
                id: 5002,
                orden: 1,
                ejercicioId: 9,
                ejercicioNombre: 'REMO',
                series: [{ id: 9004, orden: 1, tipoCarga: 'SIN_CARGA', repeticiones: 10 }],
              },
            ],
          },
        ],
      },
    ],
  }
}


/** La plantilla, contando cuántas veces se pidió. */
function lectura() {
  const pedidos = { cantidad: 0 }
  const handler = http.get('/api/plantillas/10', () => {
    pedidos.cantidad++
    return HttpResponse.json(plantilla())
  })
  return { pedidos, handler }
}

/** Un cambio que guarda el cuerpo que llegó y responde con la plantilla dada. */
function cambio(
  metodo: 'post' | 'put' | 'patch' | 'delete',
  ruta: string,
  respuesta: Plantilla = plantilla(),
  status = 200,
) {
  const recibido: { cuerpo?: unknown; veces: number } = { veces: 0 }
  const handler = http[metodo](`/api/plantillas/10${ruta}`, async ({ request }) => {
    recibido.veces++
    const texto = await request.text()
    recibido.cuerpo = texto === '' ? undefined : JSON.parse(texto)
    return HttpResponse.json(respuesta, { status })
  })
  return { recibido, handler }
}

async function abrirEditor(ruta = '/plantillas/10', ...handlers: Parameters<typeof servidor.use>) {
  const { pedidos, handler } = lectura()
  servidor.use(sesionDeEntrenador, catalogo, handler, ...handlers)
  const router = renderizar(ruta)
  // La página baja en su propio chunk (decisión 119): con la suite entera, la primera vez tarda más de 1 s.
  await screen.findByRole('heading', { name: 'Fuerza A' }, { timeout: 5000 })
  return { router, pedidos }
}

/** El editor con otra plantilla en lugar de la de siempre. */
async function abrirCon(otra: Plantilla, ...handlers: Parameters<typeof servidor.use>) {
  servidor.use(sesionDeEntrenador, catalogo, http.get('/api/plantillas/10', () => HttpResponse.json(otra)), ...handlers)
  const router = renderizar('/plantillas/10')
  await screen.findByRole('heading', { name: 'Fuerza A' })
  return router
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

describe('ver la plantilla', () => {
  it('muestra la semana 1 con sus días por número y las series en renglones cortos', async () => {
    await abrirEditor()

    expect(screen.getByRole('radio', { name: 'Sem 1' })).toBeChecked()
    expect(screen.getByText('Guardado')).toBeInTheDocument()
    const grupos = screen.getAllByRole('group', { name: /^Día \d$/ })
    expect(grupos.map((d) => d.getAttribute('aria-label'))).toEqual(['Día 1', 'Día 3'])
    expect(within(dia(1)).getByText('Fuerza')).toBeInTheDocument()
    expect(within(dia(3)).getByText('Sin nombre')).toBeInTheDocument()
    expect(within(dia(1)).getByText('Bajar lento')).toBeInTheDocument()
    expect(series('SENTADILLA')).toEqual(['1. 8 reps · 75 %', '2. 8+4 reps · 20 kg'])
    expect(series('Press de banca')).toEqual(['1. 5 reps · 72,5 % de SENTADILLA', '2. 30 s · sin carga'])
    expect(screen.queryByText('Desactivado')).not.toBeInTheDocument()
  })

  it('cambia de semana con ?semana= y marca el ejercicio desactivado', async () => {
    const { router } = await abrirEditor()

    await userEvent.click(screen.getByRole('radio', { name: 'Sem 2' }))
    expect(router.state.location.search).toBe('?semana=2')
    expect(await screen.findByRole('group', { name: 'Día 2' })).toBeInTheDocument()
    expect(screen.queryByRole('group', { name: 'Día 1' })).not.toBeInTheDocument()
    expect(within(dia(2)).getByText('Potencia')).toBeInTheDocument()
    expect(within(screen.getByRole('listitem', { name: 'REMO' })).getByText('Desactivado')).toBeInTheDocument()
    expect(series('REMO')).toEqual(['1. 10 reps · sin carga'])
  })

  it('abre en la semana de la URL', async () => {
    await abrirEditor('/plantillas/10?semana=2')
    expect(screen.getByRole('radio', { name: 'Sem 2' })).toBeChecked()
    expect(screen.getByRole('group', { name: 'Día 2' })).toBeInTheDocument()
  })
})

describe('agregar', () => {
  it('agrega un día eligiendo entre los números libres', async () => {
    const conDia = plantilla()
    dias(conDia, 0).push({ id: 1003, numero: 2, ejercicios: [] })
    const { recibido, handler } = cambio('post', '/semanas/100/dias', conDia, 201)
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(screen.getByRole('button', { name: '+ Día' }))
    const opciones = await screen.findAllByRole('menuitem', { hidden: true })
    expect(opciones.map((opcion) => opcion.textContent)).toEqual(['Día 2', 'Día 4', 'Día 5', 'Día 6', 'Día 7'])
    await userEvent.click(screen.getByRole('menuitem', { name: 'Día 2', hidden: true }))

    expect(await screen.findByRole('group', { name: 'Día 2' })).toBeInTheDocument()
    expect(recibido.cuerpo).toEqual({ numero: 2, ejercicios: [] })
  })

  it('agrega un ejercicio con 3x6 en un solo POST', async () => {
    const conEjercicio = plantilla()
    dias(conEjercicio, 0)[0].ejercicios?.push({
      id: 5003,
      orden: 1,
      ejercicioId: 3,
      ejercicioNombre: 'Salto al cajón',
      observacion: 'Explosivo',
      series: [1, 2, 3].map((orden) => ({
        id: 9100 + orden,
        orden,
        tipoCarga: 'KILOS_FIJOS' as const,
        repeticiones: 6,
        kilos: 42.5,
      })),
    })
    const { recibido, handler } = cambio('post', '/dias/1001/ejercicios', conEjercicio, 201)
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    expect(within(cajon).queryByLabelText(/^Repeticiones/)).not.toBeInTheDocument()

    // Sin datos, no manda nada.
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))
    expect(within(cajon).getByText('Elegí un ejercicio')).toBeInTheDocument()
    expect(within(cajon).getByText('Escribí series × volumen, por ejemplo 3x6, 3x30s o 4x3+1')).toBeInTheDocument()
    expect(within(cajon).getByText('Ingresá un porcentaje mayor que 0 y hasta 115')).toBeInTheDocument()
    expect(recibido.veces).toBe(0)

    // El "Ejercicio base" tiene las mismas opciones: se elige en la lista del "Ejercicio".
    const ejercicio = within(cajon).getByRole('combobox', { name: 'Ejercicio' })
    await userEvent.click(ejercicio)
    await userEvent.type(ejercicio, 'salto')
    const opciones = document.getElementById(ejercicio.getAttribute('aria-controls') ?? '') as HTMLElement
    await userEvent.click(await within(opciones).findByRole('option', { name: 'Salto al cajón PLIO', hidden: true }))
    await userEvent.type(within(cajon).getByLabelText(/Observación/), 'Explosivo')
    await userEvent.type(within(cajon).getByLabelText(/Series × repeticiones/), '3x6')
    expect(within(cajon).getByText('3 series de 6 repeticiones')).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Kilos fijos' }))
    await userEvent.type(within(cajon).getByRole('textbox', { name: /^Kilos/ }), '42,5')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))

    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Agregar ejercicio' })).not.toBeInTheDocument())
    const serie = { tipoCarga: 'KILOS_FIJOS', repeticiones: 6, kilos: 42.5 }
    expect(recibido.cuerpo).toEqual({
      ejercicioId: 3,
      observacion: 'Explosivo',
      textoConfirmado: 'salto',
      series: [serie, serie, serie],
    })
    expect(series('Salto al cajón')).toEqual(['1. 6 reps · 42,5 kg', '2. 6 reps · 42,5 kg', '3. 6 reps · 42,5 kg'])
  })

  it('"+ Serie" copia la última con los campos de su tipo', async () => {
    const { recibido, handler } = cambio('post', '/ejercicios/5000/series', plantilla(), 201)
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(screen.getByRole('button', { name: 'Agregar una serie a SENTADILLA' }))
    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({ tipoCarga: 'KILOS_FIJOS', repeticiones: 8, repeticionesParte2: 4, kilos: 20 })
  })

  it('"+ Varias" agrega 3x6 con la carga de la última serie precargada', async () => {
    const conVarias = plantilla()
    dias(conVarias, 0)[1].ejercicios?.[0].series?.push(
      ...[3, 4, 5].map((orden) => ({ id: 9010 + orden, orden, tipoCarga: 'KILOS_FIJOS' as const, repeticiones: 6, kilos: 20 })),
    )
    const { recibido, handler } = cambio('post', '/ejercicios/5000/series/varias', conVarias, 201)
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(screen.getByRole('button', { name: 'Agregar varias series a SENTADILLA' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar series a SENTADILLA' })
    const campo = within(cajon).getByLabelText(/Series × repeticiones/)
    expect(campo).toHaveValue('1x8+4')
    expect(within(cajon).getByText('1 serie de 8 + 4 repeticiones')).toBeInTheDocument()
    expect(within(cajon).getByRole('radio', { name: 'Kilos fijos' })).toBeChecked()
    expect(within(cajon).getByRole('textbox', { name: /^Kilos/ })).toHaveValue('20')

    // Sin el número de series, no manda nada.
    await userEvent.clear(campo)
    await userEvent.type(campo, '6')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))
    expect(within(cajon).getByText('Escribí series × volumen, por ejemplo 3x6, 3x30s o 4x3+1')).toBeInTheDocument()
    expect(recibido.veces).toBe(0)

    await userEvent.clear(campo)
    await userEvent.type(campo, '3x6')
    expect(within(cajon).getByText('3 series de 6 repeticiones')).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))

    await waitFor(() => expect(screen.queryByRole('dialog', { name: /Agregar series/ })).not.toBeInTheDocument())
    const serie = { tipoCarga: 'KILOS_FIJOS', repeticiones: 6, kilos: 20 }
    expect(recibido.cuerpo).toEqual({ series: [serie, serie, serie] })
    expect(series('SENTADILLA')).toHaveLength(5)
  })

  it('"+ Serie" en un ejercicio sin series abre el cajón de varias', async () => {
    const sinSeries = plantilla()
    dias(sinSeries, 0)[0].ejercicios?.push({ id: 5003, orden: 1, ejercicioId: 3, ejercicioNombre: 'Salto al cajón', series: [] })
    servidor.use(sesionDeEntrenador, catalogo, http.get('/api/plantillas/10', () => HttpResponse.json(sinSeries)))
    renderizar('/plantillas/10')
    await screen.findByRole('heading', { name: 'Fuerza A' })

    await userEvent.click(screen.getByRole('button', { name: 'Agregar una serie a Salto al cajón' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar series a Salto al cajón' })
    expect(within(cajon).getByLabelText(/Series × repeticiones/)).toHaveValue('')
  })

  it('duplica la semana completa al final, con sus bloques, y la abre', async () => {
    const conBloque = plantilla()
    dias(conBloque, 0)[1].ejercicios![1].combinadoConAnterior = true
    const conTres = structuredClone(conBloque)
    semanas(conTres).push({ ...structuredClone(semanas(conTres)[0]), id: 102, numero: 3 })
    const { recibido, handler } = cambio('post', '/semanas', conTres, 201)
    const router = await abrirCon(conBloque, handler)

    await elegirEnMenu('Acciones de la semana 1', 'Duplicar')
    const modal = await screen.findByRole('dialog', { name: 'Duplicar semana 1' })
    await userEvent.click(within(modal).getByRole('button', { name: 'Duplicar' }))

    await waitFor(() => expect(screen.queryByRole('dialog', { name: /Duplicar semana/ })).not.toBeInTheDocument())
    await waitFor(() => expect(router.state.location.search).toBe('?semana=3'))
    await waitFor(() => expect(screen.getByRole('radio', { name: 'Sem 3' })).toBeChecked())
    expect(recibido.cuerpo).toEqual({
      dias: [
        {
          numero: 1,
          nombre: 'Fuerza',
          ejercicios: [
            {
              ejercicioId: 1,
              observacion: 'Bajar lento',
              combinadoConAnterior: false,
              series: [
                { tipoCarga: 'PORCENTAJE_RM', repeticiones: 8, porcentaje: 75 },
                { tipoCarga: 'KILOS_FIJOS', repeticiones: 8, repeticionesParte2: 4, kilos: 20 },
              ],
            },
            {
              ejercicioId: 2,
              combinadoConAnterior: true,
              series: [
                { tipoCarga: 'PORCENTAJE_RM', repeticiones: 5, porcentaje: 72.5, ejercicioBaseId: 1 },
                { tipoCarga: 'SIN_CARGA', segundos: 30 },
              ],
            },
          ],
        },
        { numero: 3, ejercicios: [] },
      ],
    })
  })

  it('duplica la semana con +% y +kg y deja sin carga, bloques y observaciones igual', async () => {
    const conBloque = plantilla()
    dias(conBloque, 0)[1].ejercicios![1].combinadoConAnterior = true
    const conTres = structuredClone(conBloque)
    semanas(conTres).push({ ...structuredClone(semanas(conTres)[0]), id: 102, numero: 3 })
    const { recibido, handler } = cambio('post', '/semanas', conTres, 201)
    const router = await abrirCon(conBloque, handler)

    await elegirEnMenu('Acciones de la semana 1', 'Duplicar')
    const modal = await screen.findByRole('dialog', { name: 'Duplicar semana 1' })
    await userEvent.type(within(modal).getByLabelText(/Ajuste en % del RM/), '2,5')
    await userEvent.type(within(modal).getByLabelText(/Ajuste en kilos fijos/), '5')
    await userEvent.click(within(modal).getByRole('button', { name: 'Duplicar' }))

    await waitFor(() => expect(screen.queryByRole('dialog', { name: /Duplicar semana/ })).not.toBeInTheDocument())
    await waitFor(() => expect(router.state.location.search).toBe('?semana=3'))
    expect(recibido.cuerpo).toEqual({
      dias: [
        {
          numero: 1,
          nombre: 'Fuerza',
          ejercicios: [
            {
              ejercicioId: 1,
              observacion: 'Bajar lento',
              combinadoConAnterior: false,
              series: [
                { tipoCarga: 'PORCENTAJE_RM', repeticiones: 8, porcentaje: 77.5 },
                { tipoCarga: 'KILOS_FIJOS', repeticiones: 8, repeticionesParte2: 4, kilos: 25 },
              ],
            },
            {
              ejercicioId: 2,
              combinadoConAnterior: true,
              series: [
                { tipoCarga: 'PORCENTAJE_RM', repeticiones: 5, porcentaje: 75, ejercicioBaseId: 1 },
                { tipoCarga: 'SIN_CARGA', segundos: 30 },
              ],
            },
          ],
        },
        { numero: 3, ejercicios: [] },
      ],
    })
  })

  it('duplica con descarga (negativos) y con 0 copia igual', async () => {
    const conTres = plantilla()
    semanas(conTres).push({ ...structuredClone(semanas(conTres)[0]), id: 102, numero: 3 })
    const { recibido, handler } = cambio('post', '/semanas', conTres, 201)
    const { router } = await abrirEditor('/plantillas/10', handler)

    await elegirEnMenu('Acciones de la semana 1', 'Duplicar')
    let modal = await screen.findByRole('dialog', { name: 'Duplicar semana 1' })
    await userEvent.type(within(modal).getByLabelText(/Ajuste en % del RM/), '-5')
    await userEvent.type(within(modal).getByLabelText(/Ajuste en kilos fijos/), '-2,5')
    await userEvent.click(within(modal).getByRole('button', { name: 'Duplicar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({
      dias: [
        {
          numero: 1,
          nombre: 'Fuerza',
          ejercicios: [
            {
              ejercicioId: 1,
              observacion: 'Bajar lento',
              combinadoConAnterior: false,
              series: [
                { tipoCarga: 'PORCENTAJE_RM', repeticiones: 8, porcentaje: 70 },
                { tipoCarga: 'KILOS_FIJOS', repeticiones: 8, repeticionesParte2: 4, kilos: 17.5 },
              ],
            },
            {
              ejercicioId: 2,
              combinadoConAnterior: false,
              series: [
                { tipoCarga: 'PORCENTAJE_RM', repeticiones: 5, porcentaje: 67.5, ejercicioBaseId: 1 },
                { tipoCarga: 'SIN_CARGA', segundos: 30 },
              ],
            },
          ],
        },
        { numero: 3, ejercicios: [] },
      ],
    })

    await waitFor(() => expect(screen.queryByRole('dialog', { name: /Duplicar semana/ })).not.toBeInTheDocument())
    // El editor pasa a la semana nueva después de cerrar el modal: si se elige antes "Sem 1", esa navegación la pisa.
    await waitFor(() => expect(router.state.location.search).toBe('?semana=3'))
    // El selector de semanas marca la nueva un instante después de la URL: hasta entonces "Sem 1" sigue marcada y tocarla no cambia nada.
    await waitFor(() => expect(screen.getByRole('radio', { name: 'Sem 3' })).toBeChecked())
    await userEvent.click(screen.getByRole('radio', { name: 'Sem 1' }))
    await elegirEnMenu('Acciones de la semana 1', 'Duplicar')
    modal = await screen.findByRole('dialog', { name: 'Duplicar semana 1' })
    await userEvent.type(within(modal).getByLabelText(/Ajuste en % del RM/), '0')
    await userEvent.type(within(modal).getByLabelText(/Ajuste en kilos fijos/), '0')
    await userEvent.click(within(modal).getByRole('button', { name: 'Duplicar' }))

    await waitFor(() => expect(recibido.veces).toBe(2))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: /Duplicar semana/ })).not.toBeInTheDocument())
    expect(recibido.cuerpo).toEqual({
      dias: [
        {
          numero: 1,
          nombre: 'Fuerza',
          ejercicios: [
            {
              ejercicioId: 1,
              observacion: 'Bajar lento',
              combinadoConAnterior: false,
              series: [
                { tipoCarga: 'PORCENTAJE_RM', repeticiones: 8, porcentaje: 75 },
                { tipoCarga: 'KILOS_FIJOS', repeticiones: 8, repeticionesParte2: 4, kilos: 20 },
              ],
            },
            {
              ejercicioId: 2,
              combinadoConAnterior: false,
              series: [
                { tipoCarga: 'PORCENTAJE_RM', repeticiones: 5, porcentaje: 72.5, ejercicioBaseId: 1 },
                { tipoCarga: 'SIN_CARGA', segundos: 30 },
              ],
            },
          ],
        },
        { numero: 3, ejercicios: [] },
      ],
    })
  })

  it('bloquea la duplicación con aviso si alguna serie supera 115 % o queda en 0 o menos', async () => {
    const conTres = plantilla()
    semanas(conTres).push({ ...structuredClone(semanas(conTres)[0]), id: 102, numero: 3 })
    const { recibido, handler } = cambio('post', '/semanas', conTres, 201)
    await abrirEditor('/plantillas/10', handler)

    await elegirEnMenu('Acciones de la semana 1', 'Duplicar')
    const modal = await screen.findByRole('dialog', { name: 'Duplicar semana 1' })
    const campoPorcentaje = within(modal).getByLabelText(/Ajuste en % del RM/)
    const campoKilos = within(modal).getByLabelText(/Ajuste en kilos fijos/)
    const boton = within(modal).getByRole('button', { name: 'Duplicar' })

    // 75 + 41 = 116 > 115 (1 serie fuera)
    await userEvent.type(campoPorcentaje, '41')
    expect(within(modal).getByRole('alert')).toHaveTextContent('1 serie queda fuera de los límites')
    await userEvent.click(boton)
    expect(recibido.veces).toBe(0)

    // 20 - 20 = 0 (2 series fuera en total)
    await userEvent.type(campoKilos, '-20')
    expect(within(modal).getByRole('alert')).toHaveTextContent('2 series quedan fuera de los límites')
    await userEvent.click(boton)
    expect(recibido.veces).toBe(0)

    // 75 - 75 = 0 y 72.5 - 75 = -2.5 (2 series fuera)
    await userEvent.clear(campoPorcentaje)
    await userEvent.clear(campoKilos)
    await userEvent.type(campoPorcentaje, '-75')
    expect(within(modal).getByRole('alert')).toHaveTextContent('2 series quedan fuera de los límites')
    await userEvent.click(boton)
    expect(recibido.veces).toBe(0)

    // Texto inválido en el campo
    await userEvent.clear(campoPorcentaje)
    await userEvent.type(campoPorcentaje, 'abc')
    await userEvent.click(boton)
    expect(within(modal).getByText('Ingresá un número (con coma decimal; puede ser negativo)')).toBeInTheDocument()
    expect(recibido.veces).toBe(0)

    // 75 + 40 = 115 (límite válido)
    await userEvent.clear(campoPorcentaje)
    await userEvent.type(campoPorcentaje, '40')
    expect(within(modal).queryByRole('alert')).not.toBeInTheDocument()
    await userEvent.click(boton)

    await waitFor(() => expect(recibido.veces).toBe(1))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: /Duplicar semana/ })).not.toBeInTheDocument())
    expect(recibido.cuerpo).toMatchObject({
      dias: [
        {
          ejercicios: [
            { series: [{ porcentaje: 115 }, { kilos: 20 }] },
            { series: [{ porcentaje: 112.5 }, { segundos: 30 }] },
          ],
        },
        { numero: 3, ejercicios: [] },
      ],
    })
  })
})

describe('editar', () => {
  it('edita una serie con un PUT solo con los campos de su tipo', async () => {
    const { recibido, handler } = cambio('put', '/series/9000')
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(screen.getByRole('button', { name: '1. 8 reps · 75 %' }))
    const cajon = await screen.findByRole('dialog', { name: 'Serie 1 de SENTADILLA' })
    expect(within(cajon).getByLabelText(/^Repeticiones/)).toHaveValue('8')
    expect(within(cajon).getByLabelText(/Porcentaje/)).toHaveValue('75')
    expect(within(cajon).getByRole('radio', { name: '% del RM' })).toBeChecked()

    // Fuera de rango no se manda (decisión 70).
    await userEvent.clear(within(cajon).getByLabelText(/Porcentaje/))
    await userEvent.type(within(cajon).getByLabelText(/Porcentaje/), '120')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
    expect(within(cajon).getByText('Ingresá un porcentaje mayor que 0 y hasta 115')).toBeInTheDocument()
    expect(recibido.veces).toBe(0)

    await userEvent.clear(within(cajon).getByLabelText(/Porcentaje/))
    await userEvent.type(within(cajon).getByLabelText(/Porcentaje/), '80,5')
    await userEvent.type(within(cajon).getByLabelText(/Parte 2/), '2')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({ tipoCarga: 'PORCENTAJE_RM', repeticiones: 8, repeticionesParte2: 2, porcentaje: 80.5 })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Serie 1 de SENTADILLA' })).not.toBeInTheDocument())
  })

  it('al cambiar a tiempo y sin carga manda solo los segundos', async () => {
    const { recibido, handler } = cambio('put', '/series/9002')
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(screen.getByRole('button', { name: '1. 5 reps · 72,5 % de SENTADILLA' }))
    const cajon = await screen.findByRole('dialog', { name: 'Serie 1 de Press de banca' })
    expect(within(cajon).getByRole('combobox', { name: 'Ejercicio base' })).toHaveValue('SENTADILLA')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Por tiempo' }))
    await userEvent.type(within(cajon).getByLabelText(/Segundos/), '45')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Sin carga' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({ tipoCarga: 'SIN_CARGA', segundos: 45 })
  })

  it('sube un ejercicio con {posicion}', async () => {
    const { recibido, handler } = cambio('post', '/ejercicios/5001/mover')
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(screen.getByRole('button', { name: 'Acciones de Press de banca' }))
    // El último no baja.
    expect(await screen.findByRole('menuitem', { name: 'Bajar', hidden: true })).toBeDisabled()
    await userEvent.click(screen.getByRole('menuitem', { name: 'Subir', hidden: true }))
    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({ posicion: 1 })
  })

  it('sin ejercicios combinados no hay recuadros ni opciones de unir o separar en el menú', async () => {
    await abrirEditor('/plantillas/10')

    expect(within(dia(1)).queryByRole('group', { name: 'Ejercicios combinados' })).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Acciones de Press de banca' }))
    expect(await screen.findByRole('menuitem', { name: 'Quitar', hidden: true })).toBeInTheDocument()
    expect(screen.queryByRole('menuitem', { name: 'Unir con el anterior', hidden: true })).not.toBeInTheDocument()
    expect(screen.queryByRole('menuitem', { name: 'Separar', hidden: true })).not.toBeInTheDocument()
    expect(screen.queryByRole('menuitem', { name: 'Sacar del bloque', hidden: true })).not.toBeInTheDocument()
    await userEvent.keyboard('{Escape}')
  })

  it('"Unir con el de arriba" arma un bloque con dos sueltos, suma un tercero al final y se puede sacar', async () => {
    const estado = plantilla()
    // Día 3 con tres ejercicios sueltos, agregados por separado.
    dias(estado, 0)[0].ejercicios = [
      { id: 6001, orden: 1, ejercicioId: 1, ejercicioNombre: 'SENTADILLA', combinadoConAnterior: false, series: [] },
      { id: 6002, orden: 2, ejercicioId: 2, ejercicioNombre: 'Press de banca', combinadoConAnterior: false, series: [] },
      { id: 6003, orden: 3, ejercicioId: 3, ejercicioNombre: 'Salto al cajón', combinadoConAnterior: false, series: [] },
    ]
    const delDia3 = (ejId: unknown) => (dias(estado, 0)[0].ejercicios ?? []).find((e) => e.id === Number(ejId))!
    const recibidos: string[] = []
    await abrirCon(
      estado,
      http.post('/api/plantillas/10/ejercicios/:ejId/unir', ({ params }) => {
        recibidos.push(`unir:${params.ejId}`)
        delDia3(params.ejId).combinadoConAnterior = true
        return HttpResponse.json(estado)
      }),
      // El último de un bloque queda suelto debajo.
      http.post('/api/plantillas/10/ejercicios/:ejId/bloque/sacar', ({ params }) => {
        recibidos.push(`sacar:${params.ejId}`)
        delDia3(params.ejId).combinadoConAnterior = false
        return HttpResponse.json(estado)
      }),
    )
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
    let menu = await menuDe('SENTADILLA')
    expect(within(menu).getByRole('menuitem', { name: 'Quitar', hidden: true })).toBeInTheDocument()
    expect(within(menu).queryByRole('menuitem', unir)).not.toBeInTheDocument()
    await userEvent.keyboard('{Escape}')

    // Dos sueltos forman un bloque nuevo.
    menu = await menuDe('Press de banca')
    await userEvent.click(within(menu).getByRole('menuitem', unir))
    await waitFor(() => expect(recuadros()).toHaveLength(1))
    expect(within(recuadros()[0]).getByText('Combinados · 2 ejercicios')).toBeInTheDocument()
    expect(recibidos).toEqual(['unir:6002'])

    // Uno que ya está en un bloque no tiene la opción.
    menu = await menuDe('Press de banca')
    expect(within(menu).getByRole('menuitem', { name: 'Sacar del bloque', hidden: true })).toBeInTheDocument()
    expect(within(menu).queryByRole('menuitem', unir)).not.toBeInTheDocument()
    await userEvent.keyboard('{Escape}')

    // El suelto de abajo entra al final del bloque de arriba.
    menu = await menuDe('Salto al cajón')
    await userEvent.click(within(menu).getByRole('menuitem', unir))
    await waitFor(() => expect(within(recuadros()[0]).getByText('Combinados · 3 ejercicios')).toBeInTheDocument())
    expect(recuadros()).toHaveLength(1)
    expect(within(recuadros()[0]).getAllByRole('listitem').map((e) => e.getAttribute('aria-label'))).toEqual([
      'SENTADILLA',
      'Press de banca',
      'Salto al cajón',
    ])

    // Y se separa con "Sacar del bloque".
    menu = await menuDe('Salto al cajón')
    await userEvent.click(within(menu).getByRole('menuitem', { name: 'Sacar del bloque', hidden: true }))
    await waitFor(() => expect(within(recuadros()[0]).getByText('Combinados · 2 ejercicios')).toBeInTheDocument())
    expect(recibidos).toEqual(['unir:6002', 'unir:6003', 'sacar:6003'])
  })

  // Es largo: con la suite entera corriendo, pasa de los 5 s por defecto.
  it('arma un día con dos bloques sin "Unir", mueve y deshace un bloque, y saca del bloque', async () => {
    const estado = plantilla()
    // Día 3 vacío para armar dos bloques desde cero.
    let proximoId = 6000
    const ordenados = (
      lista: NonNullable<NonNullable<NonNullable<typeof estado.semanas>[0]['dias']>[0]['ejercicios']>,
    ) => lista.map((e, i) => ({ ...e, orden: i + 1 }))

    const elegir = async (cajon: HTMLElement, nombre: string) => {
      const combo = within(cajon).getByRole('combobox', { name: 'Ejercicio' })
      if (document.activeElement !== combo) {
        await userEvent.click(combo)
      }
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
      sesionDeEntrenador,
      catalogo,
      http.get('/api/plantillas/10', () => HttpResponse.json(estado)),
      http.post('/api/plantillas/10/dias/1001/ejercicios', async ({ request }) => {
        const cuerpo = (await request.json()) as {
          ejercicioId: number
          combinadoConAnterior?: boolean
          series: { tipoCarga: 'PORCENTAJE_RM' | 'KILOS_FIJOS' | 'SIN_CARGA'; repeticiones?: number; porcentaje?: number }[]
        }
        recibidos.push({ ruta: 'agregarEjercicio', cuerpo })
        const nombres: Record<number, string> = { 1: 'SENTADILLA', 2: 'Press de banca', 3: 'Salto al cajón' }
        const dia3 = dias(estado, 0)[0]
        const nuevo = {
          id: ++proximoId,
          orden: (dia3.ejercicios?.length ?? 0) + 1,
          ejercicioId: cuerpo.ejercicioId,
          ejercicioNombre: nombres[cuerpo.ejercicioId],
          combinadoConAnterior: (dia3.ejercicios?.length ?? 0) > 0 && Boolean(cuerpo.combinadoConAnterior),
          series: cuerpo.series.map((s, i) => ({ id: proximoId * 10 + i, orden: i + 1, ...s })),
        }
        dia3.ejercicios = ordenados([...(dia3.ejercicios ?? []), nuevo])
        return HttpResponse.json(estado, { status: 201 })
      }),
      http.post('/api/plantillas/10/ejercicios/:ejId/bloque', async ({ params, request }) => {
        const refId = Number(params.ejId)
        const cuerpo = (await request.json()) as {
          ejercicioId: number
          series: { tipoCarga: 'PORCENTAJE_RM' | 'KILOS_FIJOS' | 'SIN_CARGA'; repeticiones?: number; porcentaje?: number }[]
        }
        recibidos.push({ ruta: `alBloque:${refId}`, cuerpo })
        const nombres: Record<number, string> = { 1: 'SENTADILLA', 2: 'Press de banca', 3: 'Salto al cajón' }
        const lista = [...(dias(estado, 0)[0].ejercicios ?? [])]
        const idx = lista.findIndex((e) => e.id === refId)
        let fin = idx
        while (fin + 1 < lista.length && lista[fin + 1].combinadoConAnterior) fin++
        const nuevo = {
          id: ++proximoId,
          orden: fin + 2,
          ejercicioId: cuerpo.ejercicioId,
          ejercicioNombre: nombres[cuerpo.ejercicioId],
          combinadoConAnterior: true,
          series: cuerpo.series.map((s, i) => ({ id: proximoId * 10 + i, orden: i + 1, ...s })),
        }
        lista.splice(fin + 1, 0, nuevo)
        dias(estado, 0)[0].ejercicios = ordenados(lista)
        return HttpResponse.json(estado, { status: 201 })
      }),
      http.post('/api/plantillas/10/ejercicios/:ejId/bloque/mover', async ({ params, request }) => {
        const refId = Number(params.ejId)
        const cuerpo = (await request.json()) as { posicion: number }
        recibidos.push({ ruta: `moverBloque:${refId}`, cuerpo })
        const lista = [...(dias(estado, 0)[0].ejercicios ?? [])]
        const bloques: typeof lista[] = []
        lista.forEach((e, i) => {
          if (i === 0 || !e.combinadoConAnterior) bloques.push([e])
          else bloques.at(-1)!.push(e)
        })
        const bIdx = bloques.findIndex((b) => b.some((e) => e.id === refId))
        const [bloque] = bloques.splice(bIdx, 1)
        bloques.splice(cuerpo.posicion - 1, 0, bloque)
        dias(estado, 0)[0].ejercicios = ordenados(bloques.flat())
        return HttpResponse.json(estado)
      }),
      http.post('/api/plantillas/10/ejercicios/:ejId/bloque/sacar', ({ params }) => {
        const refId = Number(params.ejId)
        recibidos.push({ ruta: `sacar:${refId}`, cuerpo: null })
        const lista = [...(dias(estado, 0)[0].ejercicios ?? [])]
        const idx = lista.findIndex((e) => e.id === refId)
        let inicio = idx
        while (inicio > 0 && lista[inicio].combinadoConAnterior) inicio--
        let fin = idx
        while (fin + 1 < lista.length && lista[fin + 1].combinadoConAnterior) fin++
        if (idx === inicio && inicio < fin) lista[inicio + 1].combinadoConAnterior = false
        else if (idx === fin) lista[fin].combinadoConAnterior = false
        else if (idx > inicio && idx < fin) {
          const [sacado] = lista.splice(idx, 1)
          sacado.combinadoConAnterior = false
          lista.splice(fin, 0, sacado)
        }
        dias(estado, 0)[0].ejercicios = ordenados(lista)
        return HttpResponse.json(estado)
      }),
      http.post('/api/plantillas/10/ejercicios/:ejId/bloque/deshacer', ({ params }) => {
        const refId = Number(params.ejId)
        recibidos.push({ ruta: `deshacer:${refId}`, cuerpo: null })
        const lista = [...(dias(estado, 0)[0].ejercicios ?? [])]
        const idx = lista.findIndex((e) => e.id === refId)
        let inicio = idx
        while (inicio > 0 && lista[inicio].combinadoConAnterior) inicio--
        let fin = idx
        while (fin + 1 < lista.length && lista[fin + 1].combinadoConAnterior) fin++
        for (let i = inicio; i <= fin; i++) lista[i].combinadoConAnterior = false
        dias(estado, 0)[0].ejercicios = ordenados(lista)
        return HttpResponse.json(estado)
      }),
    )

    renderizar('/plantillas/10')
    await screen.findByRole('heading', { name: 'Fuerza A' })

    // 1. "+ Bloque" en el día 3: con 1 solo ejercicio y "Terminar bloque" vacío queda suelto.
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un bloque al día 3' }))
    let cajon = await screen.findByRole('dialog', { name: 'Nuevo bloque' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    expect(within(cajon).getByText('Ejercicios en el bloque: 0')).toBeInTheDocument()
    await elegir(cajon, 'SENTADILLA')
    await userEvent.type(within(cajon).getByLabelText(/Series × repeticiones/), '3x5')
    await userEvent.type(within(cajon).getByLabelText(/Porcentaje/), '75')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar y seguir' }))
    expect(await within(cajon).findByText('Ejercicios en el bloque: 1')).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Terminar bloque' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Nuevo bloque' })).not.toBeInTheDocument())
    expect(within(dia(3)).queryByRole('group', { name: 'Ejercicios combinados' })).not.toBeInTheDocument()
    expect(recibidos[0]).toEqual({
      ruta: 'agregarEjercicio',
      cuerpo: { ejercicioId: 1, combinadoConAnterior: false, series: expect.any(Array) },
    })

    // 2. "+ Bloque" con 2 ejercicios usando "Agregar y seguir" y "Terminar bloque" con datos cargados.
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un bloque al día 3' }))
    cajon = await screen.findByRole('dialog', { name: 'Nuevo bloque' })
    await elegir(cajon, 'Press de banca')
    await userEvent.type(within(cajon).getByLabelText(/Series × repeticiones/), '3x8')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Sin carga' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar y seguir' }))
    expect(await within(cajon).findByText('Ejercicios en el bloque: 1')).toBeInTheDocument()
    await elegir(cajon, 'Salto al cajón')
    await userEvent.type(within(cajon).getByLabelText(/Series × repeticiones/), '3x5')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Terminar bloque' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Nuevo bloque' })).not.toBeInTheDocument())

    expect(recibidos[2].cuerpo).toMatchObject({ combinadoConAnterior: true })
    expect(within(dia(3)).getAllByRole('group', { name: 'Ejercicios combinados' })).toHaveLength(1)
    expect(within(dia(3)).getByText('Combinados · 2 ejercicios')).toBeInTheDocument()

    // 3. Armar segundo bloque agregando al ejercicio suelto? No, con "+ Bloque" para armar el 2.º bloque.
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un bloque al día 3' }))
    cajon = await screen.findByRole('dialog', { name: 'Nuevo bloque' })
    await elegir(cajon, 'SENTADILLA')
    await userEvent.type(within(cajon).getByLabelText(/Series × repeticiones/), '2x5')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Sin carga' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar y seguir' }))
    await elegir(cajon, 'Press de banca')
    await userEvent.type(within(cajon).getByLabelText(/Series × repeticiones/), '2x8')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Terminar bloque' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Nuevo bloque' })).not.toBeInTheDocument())

    expect(within(dia(3)).getAllByRole('group', { name: 'Ejercicios combinados' })).toHaveLength(2)

    // 4. "+ Ejercicio al bloque" en el primer recuadro -> pasa a 3 ejercicios.
    const recuadros = () => within(dia(3)).getAllByRole('group', { name: 'Ejercicios combinados' })
    await userEvent.click(within(recuadros()[0]).getByRole('button', { name: '+ Ejercicio al bloque' }))
    const cajonAlBloque = await screen.findByRole('dialog', { name: 'Agregar ejercicio al bloque' })
    await elegir(cajonAlBloque, 'Salto al cajón')
    await userEvent.type(within(cajonAlBloque).getByLabelText(/Series × repeticiones/), '2x6')
    await userEvent.click(within(cajonAlBloque).getByRole('radio', { name: 'Sin carga' }))
    await userEvent.click(within(cajonAlBloque).getByRole('button', { name: 'Agregar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Agregar ejercicio al bloque' })).not.toBeInTheDocument())
    expect(within(recuadros()[0]).getByText('Combinados · 3 ejercicios')).toBeInTheDocument()

    // 5. Mover el primer bloque (posición 2 entre 3 bloques: [suelto], [bloque1], [bloque2]) hacia arriba a posición 1.
    await elegirDeBoton(within(recuadros()[0]).getByRole('button', { name: 'Acciones del bloque' }), 'Subir')
    await waitFor(() => expect(recibidos.some((r) => r.ruta.startsWith('moverBloque:'))).toBe(true))

    // 6. Sacar el del medio del primer bloque (Salto al cajón).
    const itemsDelBloque1 = within(recuadros()[0]).getAllByRole('listitem', { name: /Press de banca|Salto al cajón/ })
    expect(itemsDelBloque1).toHaveLength(3)
    await elegirDeBoton(within(itemsDelBloque1[1]).getByRole('button', { name: 'Acciones de Salto al cajón' }), 'Sacar del bloque')
    await waitFor(() => expect(within(recuadros()[0]).getByText('Combinados · 2 ejercicios')).toBeInTheDocument())

    // 7. Deshacer el segundo bloque sin confirmación.
    await elegirDeBoton(within(recuadros()[1]).getByRole('button', { name: 'Acciones del bloque' }), 'Deshacer bloque')
    await waitFor(() => expect(recuadros()).toHaveLength(1))
  }, 15000)

  it('Subir/Bajar de ejercicios en bloque mueve adentro de a 1 y en el borde salta el bloque vecino', async () => {
    const conBloques = plantilla()
    // Día 1: [P(5000), Q(5001)], [A(5002), B(5003)]
    dias(conBloques, 0)[1].ejercicios![1].combinadoConAnterior = true
    dias(conBloques, 0)[1].ejercicios!.push(
      { id: 5002, orden: 3, ejercicioId: 3, ejercicioNombre: 'Salto al cajón', combinadoConAnterior: false, series: [] },
      { id: 5003, orden: 4, ejercicioId: 1, ejercicioNombre: 'SENTADILLA', combinadoConAnterior: true, series: [] },
    )
    const { recibido, handler } = cambio('post', '/ejercicios/5002/mover', conBloques)
    const baja = cambio('post', '/ejercicios/5001/mover', conBloques)
    await abrirCon(conBloques, handler, baja.handler)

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

    // A (5002, borde superior del 2.º bloque) -> Subir salta [P, Q] y va a posición 1.
    const segundoBloque = within(dia(1)).getAllByRole('group', { name: 'Ejercicios combinados' })[1]
    await elegirDeBoton(within(segundoBloque).getByRole('button', { name: 'Acciones de Salto al cajón' }), 'Subir')
    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({ posicion: 1 })

    // Q (5001, borde inferior del 1.º bloque) -> Bajar salta [A, B] y va a posición 4.
    const primerBloque = within(dia(1)).getAllByRole('group', { name: 'Ejercicios combinados' })[0]
    await elegirDeBoton(within(primerBloque).getByRole('button', { name: 'Acciones de Press de banca' }), 'Bajar')
    await waitFor(() => expect(baja.recibido.veces).toBe(1))
    expect(baja.recibido.cuerpo).toEqual({ posicion: 4 })
  })

  it('cambia el número de un día entre los libres', async () => {
    const movida = plantilla()
    dias(movida, 0)[0].numero = 5
    const { recibido, handler } = cambio('post', '/dias/1001/mover', movida)
    await abrirEditor('/plantillas/10', handler)

    await elegirEnMenu('Acciones del día 3', 'Cambiar a día…')
    const modal = await screen.findByRole('dialog', { name: 'Cambiar el día 3 a…' })
    expect(within(modal).getAllByRole('button').map((boton) => boton.textContent)).toContain('Día 2')
    expect(within(modal).queryByRole('button', { name: 'Día 1' })).not.toBeInTheDocument()
    await userEvent.click(within(modal).getByRole('button', { name: 'Día 5' }))

    expect(await screen.findByRole('group', { name: 'Día 5' })).toBeInTheDocument()
    expect(recibido.cuerpo).toEqual({ numero: 5 })
  })

  it('renombra un día y borra la observación vacía', async () => {
    const dia1 = cambio('patch', '/dias/1000')
    const observacion = cambio('patch', '/ejercicios/5000')
    await abrirEditor('/plantillas/10', dia1.handler, observacion.handler)

    await userEvent.click(screen.getByRole('button', { name: 'Editar el nombre del día 1' }))
    const campo = screen.getByRole('textbox', { name: 'el nombre del día 1' })
    await userEvent.clear(campo)
    await userEvent.type(campo, 'Fuerza máxima{Enter}')
    await waitFor(() => expect(dia1.recibido.veces).toBe(1))
    expect(dia1.recibido.cuerpo).toEqual({ nombre: 'Fuerza máxima' })

    await userEvent.click(screen.getByRole('button', { name: 'Editar la observación de SENTADILLA' }))
    await userEvent.clear(screen.getByRole('textbox', { name: 'la observación de SENTADILLA' }))
    await userEvent.keyboard('{Enter}')
    await waitFor(() => expect(observacion.recibido.veces).toBe(1))
    expect(observacion.recibido.cuerpo).toEqual({ observacion: '' })
  })
})

describe('quitar', () => {
  it('una semana con días pide confirmación', async () => {
    const sinLaPrimera = plantilla()
    sinLaPrimera.semanas = [{ ...semanas(sinLaPrimera)[1], numero: 1 }]
    const { recibido, handler } = cambio('delete', '/semanas/100', sinLaPrimera)
    await abrirEditor('/plantillas/10', handler)

    await elegirEnMenu('Acciones de la semana 1', 'Quitar')
    const modal = await screen.findByRole('dialog', { name: 'Quitar semana' })
    expect(within(modal).getByText('¿Quitar la semana 1 con sus 2 días?')).toBeInTheDocument()
    expect(recibido.veces).toBe(0)
    await userEvent.click(within(modal).getByRole('button', { name: 'Quitar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(await screen.findByRole('group', { name: 'Día 2' })).toBeInTheDocument()
    expect(screen.queryByRole('radio', { name: 'Sem 2' })).not.toBeInTheDocument()
  })

  it('un ejercicio con series pide confirmación y cancelar no quita', async () => {
    const { recibido, handler } = cambio('delete', '/ejercicios/5001')
    await abrirEditor('/plantillas/10', handler)

    await elegirEnMenu('Acciones de Press de banca', 'Quitar')
    const modal = await screen.findByRole('dialog', { name: 'Quitar ejercicio' })
    expect(within(modal).getByText('¿Quitar Press de banca con sus 2 series?')).toBeInTheDocument()
    await userEvent.click(within(modal).getByRole('button', { name: 'Cancelar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Quitar ejercicio' })).not.toBeInTheDocument())
    expect(recibido.veces).toBe(0)
  })

  it('un día vacío y una serie se quitan sin confirmar', async () => {
    const diaVacio = cambio('delete', '/dias/1001')
    const serie = cambio('delete', '/series/9001')
    await abrirEditor('/plantillas/10', diaVacio.handler, serie.handler)

    await elegirEnMenu('Acciones del día 3', 'Quitar')
    await waitFor(() => expect(diaVacio.recibido.veces).toBe(1))

    await userEvent.click(screen.getByRole('button', { name: '2. 8+4 reps · 20 kg' }))
    const cajon = await screen.findByRole('dialog', { name: 'Serie 2 de SENTADILLA' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Quitar' }))
    await waitFor(() => expect(serie.recibido.veces).toBe(1))
    expect(screen.queryByRole('dialog', { name: 'Quitar' })).not.toBeInTheDocument()
  })
})

describe('la plantilla', () => {
  it('se renombra con el lápiz', async () => {
    const renombrada = { ...plantilla(), nombre: 'Fuerza B' }
    const { recibido, handler } = cambio('patch', '', renombrada)
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(screen.getByRole('button', { name: 'Renombrar plantilla' }))
    const campo = screen.getByRole('textbox', { name: 'Nombre de la plantilla' })
    await userEvent.clear(campo)
    await userEvent.type(campo, 'Fuerza B{Enter}')

    expect(await screen.findByRole('heading', { name: 'Fuerza B' })).toBeInTheDocument()
    expect(recibido.cuerpo).toEqual({ nombre: 'Fuerza B' })
  })

  it('se borra después de confirmar y vuelve a /plantillas', async () => {
    let borrada = false
    const { router } = await abrirEditor(
      '/plantillas/10',
      http.delete('/api/plantillas/10', () => {
        borrada = true
        return new HttpResponse(null, { status: 204 })
      }),
      http.get('/api/plantillas', () => HttpResponse.json([])),
    )

    await elegirEnMenu('Acciones de la plantilla', 'Borrar plantilla')
    const modal = await screen.findByRole('dialog', { name: 'Borrar plantilla' })
    expect(within(modal).getByText('¿Borrar Fuerza A? Los planes que ya asignaste no cambian')).toBeInTheDocument()
    await userEvent.click(within(modal).getByRole('button', { name: 'Borrar' }))

    expect(await screen.findByText('Borraste Fuerza A')).toBeInTheDocument()
    expect(borrada).toBe(true)
    await waitFor(() => expect(router.state.location.pathname).toBe('/plantillas'))
  })

  it('un 409 va en una notificación roja y vuelve a pedir la plantilla', async () => {
    const { pedidos } = await abrirEditor(
      '/plantillas/10',
      http.post('/api/plantillas/10/ejercicios/5002/series', () =>
        problema(409, 'El ejercicio REMO está desactivado.'),
      ),
    )
    await userEvent.click(screen.getByRole('radio', { name: 'Sem 2' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Agregar una serie a REMO' }))

    expect(await screen.findByText('El ejercicio REMO está desactivado.')).toBeInTheDocument()
    await waitFor(() => expect(pedidos.cantidad).toBe(2))
    expect(screen.getByText('Guardado')).toBeInTheDocument()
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
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/ejercicios', () => HttpResponse.json(CATALOGO_BUSCADOR)),
      lectura().handler,
    )
    renderizar('/plantillas/10')
    await screen.findByRole('heading', { name: 'Fuerza A' })

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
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

  it('"+ Ejercicio" pone primero el nombre igual a lo escrito y Enter lo elige (decisión 145)', async () => {
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/ejercicios', () =>
        HttpResponse.json([
          { id: 301, nombre: 'Media sentadilla', tipo: 'P', activo: true },
          { id: 302, nombre: 'Sentadilla búlgara', tipo: 'P', activo: true },
          { id: 303, nombre: 'SENTADILLA', tipo: 'P', activo: true },
          { id: 304, nombre: 'Arranque y cargada de potencia', tipo: 'P', activo: true },
          { id: 305, nombre: 'CARGADA DE POTENCIA COLG', tipo: 'P', activo: true },
          { id: 306, nombre: 'CARGADA DE POTENCIA', tipo: 'P', activo: true },
          { id: 307, nombre: 'Saltos al cajón con contramovimiento', tipo: 'PLIO', activo: true },
          { id: 308, nombre: 'Activación saltos al cajón', tipo: 'WU', activo: true },
          { id: 309, nombre: 'SALTOS AL CAJÓN', tipo: 'PLIO', activo: true },
        ]),
      ),
      lectura().handler,
    )
    renderizar('/plantillas/10')
    await screen.findByRole('heading', { name: 'Fuerza A' })

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    const combobox = within(cajon).getByRole('combobox', { name: 'Ejercicio' })
    const casos: [string, string[]][] = [
      ['sentadilla', ['SENTADILLA P', 'Sentadilla búlgara P', 'Media sentadilla P']],
      [
        'cargada de potencia',
        ['CARGADA DE POTENCIA P', 'CARGADA DE POTENCIA COLG P', 'Arranque y cargada de potencia P'],
      ],
      [
        'saltos al cajon',
        ['SALTOS AL CAJÓN PLIO', 'Saltos al cajón con contramovimiento PLIO', 'Activación saltos al cajón WU'],
      ],
    ]
    for (const [busqueda, opciones] of casos) {
      expect(await opcionesAlBuscar(combobox, busqueda)).toEqual(opciones)
      await userEvent.keyboard('{Enter}')
      expect(combobox).toHaveValue(opciones[0].replace(/ (P|PLIO)$/, ''))
    }
  })
})

describe('reemplazar, crear un ejercicio y series por tiempo', () => {
  async function elegirOpcion(combobox: HTMLElement, busqueda: string, opcion: string) {
    await userEvent.click(combobox)
    await userEvent.type(combobox, busqueda)
    const lista = document.getElementById(combobox.getAttribute('aria-controls') ?? '') as HTMLElement
    await userEvent.click(await within(lista).findByRole('option', { name: opcion, hidden: true }))
  }

  it('"+ Ejercicio" por tiempo agrega 3 series de 30 segundos con 3x30', async () => {
    const { recibido, handler } = cambio('post', '/dias/1001/ejercicios', plantilla(), 201)
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    await elegirOpcion(within(cajon).getByRole('combobox', { name: 'Ejercicio' }), 'salto', 'Salto al cajón PLIO')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Por tiempo' }))
    await userEvent.type(within(cajon).getByLabelText(/Series × segundos/), '3x30')
    expect(within(cajon).getByText('3 series de 30 segundos')).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Sin carga' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    const serie = { tipoCarga: 'SIN_CARGA', segundos: 30 }
    expect(recibido.cuerpo).toEqual({ ejercicioId: 3, textoConfirmado: 'salto', series: [serie, serie, serie] })
  })

  it('crea un ejercicio nuevo desde el buscador y lo deja elegido para agregarlo', async () => {
    const lista = [
      { id: 1, nombre: 'SENTADILLA', tipo: 'P', activo: true },
      { id: 2, nombre: 'Press de banca', tipo: 'P', activo: true },
    ]
    const alta: { cuerpo?: unknown } = {}
    const { recibido, handler } = cambio('post', '/dias/1001/ejercicios', plantilla(), 201)
    await abrirEditor('/plantillas/10', handler)
    servidor.use(
      http.get('/api/ejercicios', () => HttpResponse.json(lista)),
      http.post('/api/ejercicios', async ({ request }) => {
        alta.cuerpo = await request.json()
        const nuevo = { id: 50, nombre: 'Plancha lateral', tipo: 'WU', activo: true }
        lista.push(nuevo)
        return HttpResponse.json(nuevo, { status: 201 })
      }),
    )

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    const ejercicio = within(cajon).getByRole('combobox', { name: 'Ejercicio' })
    await userEvent.type(ejercicio, 'Plancha lateral')
    await userEvent.click(within(cajon).getByRole('button', { name: '+ Crear "Plancha lateral"' }))
    const nuevo = within(cajon).getByRole('group', { name: 'Ejercicio nuevo' })
    expect(within(nuevo).getByRole('textbox', { name: /Nombre del ejercicio nuevo/ })).toHaveValue('Plancha lateral')
    await userEvent.click(within(nuevo).getByRole('radio', { name: 'WU' }))
    await userEvent.click(within(nuevo).getByRole('button', { name: 'Crear' }))

    await waitFor(() => expect(ejercicio).toHaveValue('Plancha lateral'))
    expect(alta.cuerpo).toEqual({ nombre: 'Plancha lateral', tipo: 'WU' })
    expect(within(cajon).queryByRole('group', { name: 'Ejercicio nuevo' })).not.toBeInTheDocument()

    await userEvent.type(within(cajon).getByLabelText(/Series × repeticiones/), '2x10')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Sin carga' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))
    await waitFor(() => expect(recibido.veces).toBe(1))
    const serie = { tipoCarga: 'SIN_CARGA', repeticiones: 10 }
    expect(recibido.cuerpo).toEqual({ ejercicioId: 50, series: [serie, serie] })
  })

  it('reemplaza un ejercicio por otro del catálogo desde su menú', async () => {
    const { recibido, handler } = cambio('post', '/ejercicios/5000/reemplazar')
    await abrirEditor('/plantillas/10', handler)

    await elegirEnMenu('Acciones de SENTADILLA', 'Reemplazar…')
    const cajon = await screen.findByRole('dialog', { name: 'Reemplazar SENTADILLA' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Reemplazar' }))
    expect(within(cajon).getByText('Elegí un ejercicio')).toBeInTheDocument()
    expect(recibido.veces).toBe(0)

    await elegirOpcion(within(cajon).getByRole('combobox', { name: 'Nuevo ejercicio' }), 'press', 'Press de banca P')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Reemplazar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({ ejercicioId: 2 })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Reemplazar SENTADILLA' })).not.toBeInTheDocument())
  })

  it('muestra ▶ en ejercicios con video y carga el modal bajo demanda', async () => {
    const conVideo = plantilla()
    semanas(conVideo)[0].dias![1].ejercicios![0].ejercicioVideo =
      'https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=20&end=55'
    await abrirCon(conVideo)

    expect(document.querySelector('iframe')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Ver video de Press de banca' })).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Ver video de SENTADILLA' }))
    const modal = await screen.findByRole('dialog', { name: 'SENTADILLA' })
    expect(within(modal).getByTitle('Video de SENTADILLA')).toHaveAttribute(
      'src',
      'https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?start=20&end=55',
    )
  })
})

describe('teclado y "Agregar y seguir"', () => {
  it('carga un día de varios ejercicios solo con el teclado y "Agregar y seguir"', async () => {
    const enviados: unknown[] = []
    await abrirEditor(
      '/plantillas/10',
      http.post('/api/plantillas/10/dias/1001/ejercicios', async ({ request }) => {
        enviados.push(await request.json())
        return HttpResponse.json(plantilla(), { status: 201 })
      }),
    )

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    const ejercicio = () => within(cajon).getByRole('combobox', { name: 'Ejercicio' })
    const seriesReps = () => within(cajon).getByLabelText(/Series × repeticiones/)

    expect(ejercicio()).toHaveAttribute('enterkeyhint', 'next')
    expect(within(cajon).getByLabelText(/Observación/)).not.toHaveAttribute('enterkeyhint')
    expect(seriesReps()).toHaveAttribute('enterkeyhint', 'next')
    expect(within(cajon).getByRole('textbox', { name: /^Porcentaje/ })).toHaveAttribute('enterkeyhint', 'done')
    expect(within(cajon).getByRole('combobox', { name: 'Ejercicio base' })).not.toHaveAttribute('enterkeyhint')

    // 1.° ejercicio: Enter desde Ejercicio hasta Porcentaje y "Agregar y seguir".
    await userEvent.click(ejercicio())
    await userEvent.type(ejercicio(), 'sent{Enter}')
    await waitFor(() => expect(seriesReps()).toHaveFocus())
    expect(ejercicio()).toHaveValue('SENTADILLA')

    await userEvent.type(seriesReps(), '3x5{Enter}')
    expect(within(cajon).getByRole('textbox', { name: /^Porcentaje/ })).toHaveFocus()
    await userEvent.type(within(cajon).getByRole('textbox', { name: /^Porcentaje/ }), '75')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar y seguir' }))

    await waitFor(() => expect(enviados).toHaveLength(1))
    expect(enviados[0]).toEqual({
      ejercicioId: 1,
      textoConfirmado: 'sent',
      series: Array.from({ length: 3 }, () => ({ tipoCarga: 'PORCENTAJE_RM', repeticiones: 5, porcentaje: 75 })),
    })
    // Sigue abierto y vacío, con el foco en Ejercicio y % del RM / Por repeticiones conservados.
    expect(screen.getByRole('dialog', { name: 'Agregar ejercicio' })).toBeInTheDocument()
    await waitFor(() => expect(ejercicio()).toHaveFocus())
    expect(ejercicio()).toHaveValue('')
    expect(seriesReps()).toHaveValue('')
    expect(within(cajon).getByRole('textbox', { name: /^Porcentaje/ })).toHaveValue('')
    expect(within(cajon).getByRole('radio', { name: '% del RM' })).toBeChecked()
    expect(within(cajon).getByRole('radio', { name: 'Por repeticiones' })).toBeChecked()

    // 2.° ejercicio: por tiempo y kilos fijos, con "Agregar y seguir" conserva ambos.
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Por tiempo' }))
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Kilos fijos' }))
    const seriesSeg = () => within(cajon).getByLabelText(/Series × segundos/)
    expect(seriesSeg()).toHaveAttribute('enterkeyhint', 'next')
    expect(within(cajon).getByRole('textbox', { name: /^Kilos/ })).toHaveAttribute('enterkeyhint', 'done')

    await userEvent.click(ejercicio())
    await userEvent.type(ejercicio(), 'press{Enter}')
    await waitFor(() => expect(seriesSeg()).toHaveFocus())
    await userEvent.type(seriesSeg(), '3x30{Enter}')
    expect(within(cajon).getByRole('textbox', { name: /^Kilos/ })).toHaveFocus()
    await userEvent.type(within(cajon).getByRole('textbox', { name: /^Kilos/ }), '40')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar y seguir' }))

    await waitFor(() => expect(enviados).toHaveLength(2))
    expect(enviados[1]).toEqual({
      ejercicioId: 2,
      textoConfirmado: 'press',
      series: Array.from({ length: 3 }, () => ({ tipoCarga: 'KILOS_FIJOS', segundos: 30, kilos: 40 })),
    })
    await waitFor(() => expect(ejercicio()).toHaveFocus())
    expect(within(cajon).getByRole('radio', { name: 'Por tiempo' })).toBeChecked()
    expect(within(cajon).getByRole('radio', { name: 'Kilos fijos' })).toBeChecked()

    // 3.° ejercicio: sin carga guarda con Enter desde las series y cierra el cajón.
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Por repeticiones' }))
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Sin carga' }))
    expect(seriesReps()).toHaveAttribute('enterkeyhint', 'done')
    await userEvent.click(ejercicio())
    await userEvent.type(ejercicio(), 'salto{Enter}')
    await waitFor(() => expect(seriesReps()).toHaveFocus())
    await userEvent.type(seriesReps(), '2x8{Enter}')

    await waitFor(() => expect(enviados).toHaveLength(3))
    expect(enviados[2]).toEqual({
      ejercicioId: 3,
      textoConfirmado: 'salto',
      series: Array.from({ length: 2 }, () => ({ tipoCarga: 'SIN_CARGA', repeticiones: 8 })),
    })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Agregar ejercicio' })).not.toBeInTheDocument())
  })

  describe('Enter en "Series × repeticiones" de "+ Ejercicio" saca el foco del campo (T111, el "3x280")', () => {
    async function abrirConControles() {
      await abrirEditor('/plantillas/10')
      await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
      const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
      await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
      return {
        cajon,
        ejercicio: () => within(cajon).getByRole('combobox', { name: 'Ejercicio' }),
        seriesReps: () => within(cajon).getByLabelText(/Series × repeticiones/),
        porcentaje: () => within(cajon).getByRole('textbox', { name: /^Porcentaje/ }),
      }
    }

    /** "3x2", Enter y "80": el 80 tiene que quedar en Porcentaje y no en las series. */
    async function escribirSeriesYPorcentaje(campos: Awaited<ReturnType<typeof abrirConControles>>, series = '3x2') {
      await userEvent.type(campos.seriesReps(), `${series}{Enter}`)
      expect(campos.porcentaje()).toHaveFocus()
      await userEvent.keyboard('80')
      expect(campos.seriesReps()).toHaveValue(series)
      expect(campos.porcentaje()).toHaveValue('80')
    }

    it('con lo escrito válido, después de elegir el ejercicio con Enter', async () => {
      const campos = await abrirConControles()
      await userEvent.click(campos.ejercicio())
      await userEvent.type(campos.ejercicio(), 'sent{Enter}')
      await waitFor(() => expect(campos.seriesReps()).toHaveFocus())
      await escribirSeriesYPorcentaje(campos)
    })

    it('con lo escrito inválido o sin ejercicio elegido', async () => {
      const campos = await abrirConControles()
      await userEvent.click(campos.seriesReps())
      await escribirSeriesYPorcentaje(campos, '3x')
      await userEvent.clear(campos.porcentaje())
      await userEvent.clear(campos.seriesReps())
      await escribirSeriesYPorcentaje(campos, 'abc')
    })

    it('con el desplegable del buscador abierto al pasar a las series con el mouse', async () => {
      const campos = await abrirConControles()
      await userEvent.click(campos.ejercicio())
      await userEvent.type(campos.ejercicio(), 'sent')
      expect(campos.ejercicio()).toHaveAttribute('aria-expanded', 'true')
      await userEvent.click(campos.seriesReps())
      await escribirSeriesYPorcentaje(campos)
    })

    it('con el desplegable abierto y un ejercicio ya elegido (Enter sin opción resaltada)', async () => {
      const campos = await abrirConControles()
      await userEvent.click(campos.ejercicio())
      await userEvent.type(campos.ejercicio(), 'sent{Enter}')
      await waitFor(() => expect(campos.seriesReps()).toHaveFocus())
      await userEvent.click(campos.ejercicio())
      await userEvent.type(campos.ejercicio(), 'zzz{Enter}')
      await waitFor(() => expect(campos.seriesReps()).toHaveFocus())
      await escribirSeriesYPorcentaje(campos)
    })
  })

  it('"+ Varias" recorre Series × volumen → Kilos con Enter y guarda al final', async () => {
    const { recibido, handler } = cambio('post', '/ejercicios/5000/series/varias', plantilla(), 201)
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(screen.getByRole('button', { name: 'Agregar varias series a SENTADILLA' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar series a SENTADILLA' })
    const campo = within(cajon).getByLabelText(/Series × repeticiones/)
    const kilos = within(cajon).getByRole('textbox', { name: /^Kilos/ })
    expect(campo).toHaveAttribute('enterkeyhint', 'next')
    expect(kilos).toHaveAttribute('enterkeyhint', 'done')

    await userEvent.clear(campo)
    await userEvent.type(campo, '2x6{Enter}')
    expect(kilos).toHaveFocus()
    await userEvent.clear(kilos)
    await userEvent.type(kilos, '25{Enter}')

    await waitFor(() => expect(recibido.veces).toBe(1))
    const serie = { tipoCarga: 'KILOS_FIJOS', repeticiones: 6, kilos: 25 }
    expect(recibido.cuerpo).toEqual({ series: [serie, serie] })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: /Agregar series/ })).not.toBeInTheDocument())
  })

  it('editar serie recorre Repeticiones → Porcentaje con Enter y guarda al final', async () => {
    const { recibido, handler } = cambio('put', '/series/9000', plantilla())
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(screen.getByRole('button', { name: '1. 8 reps · 75 %' }))
    const cajon = await screen.findByRole('dialog', { name: 'Serie 1 de SENTADILLA' })
    const reps = within(cajon).getByRole('textbox', { name: /^Repeticiones/ })
    const porcentaje = within(cajon).getByRole('textbox', { name: /^Porcentaje/ })
    expect(reps).toHaveAttribute('enterkeyhint', 'next')
    expect(within(cajon).getByRole('textbox', { name: /Parte 2/ })).not.toHaveAttribute('enterkeyhint')
    expect(porcentaje).toHaveAttribute('enterkeyhint', 'done')
    expect(within(cajon).getByRole('combobox', { name: 'Ejercicio base' })).not.toHaveAttribute('enterkeyhint')

    await userEvent.clear(reps)
    await userEvent.type(reps, '10{Enter}')
    expect(porcentaje).toHaveFocus()
    await userEvent.clear(porcentaje)
    await userEvent.type(porcentaje, '80{Enter}')

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({ tipoCarga: 'PORCENTAJE_RM', repeticiones: 10, porcentaje: 80 })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Serie 1 de SENTADILLA' })).not.toBeInTheDocument())
  })

  it('"+ Varias" y editar serie con "Sin carga" guardan directo con Enter desde las series', async () => {
    const { recibido: variasRecibido, handler: postVarias } = cambio(
      'post',
      '/ejercicios/5000/series/varias',
      plantilla(),
      201,
    )
    const { recibido: editarRecibido, handler: putSerie } = cambio('put', '/series/9000', plantilla())
    await abrirEditor('/plantillas/10', postVarias, putSerie)

    await userEvent.click(screen.getByRole('button', { name: 'Agregar varias series a SENTADILLA' }))
    const cajonVarias = await screen.findByRole('dialog', { name: 'Agregar series a SENTADILLA' })
    await userEvent.click(within(cajonVarias).getByRole('radio', { name: 'Sin carga' }))
    const campoVarias = within(cajonVarias).getByLabelText(/Series × repeticiones/)
    expect(campoVarias).toHaveAttribute('enterkeyhint', 'done')
    await userEvent.clear(campoVarias)
    await userEvent.type(campoVarias, '2x10{Enter}')

    await waitFor(() => expect(variasRecibido.veces).toBe(1))
    expect(variasRecibido.cuerpo).toEqual({
      series: [
        { tipoCarga: 'SIN_CARGA', repeticiones: 10 },
        { tipoCarga: 'SIN_CARGA', repeticiones: 10 },
      ],
    })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: /Agregar series/ })).not.toBeInTheDocument())

    await userEvent.click(screen.getByRole('button', { name: '1. 8 reps · 75 %' }))
    const cajonEditar = await screen.findByRole('dialog', { name: 'Serie 1 de SENTADILLA' })
    await userEvent.click(within(cajonEditar).getByRole('radio', { name: 'Sin carga' }))
    const reps = within(cajonEditar).getByRole('textbox', { name: /^Repeticiones/ })
    expect(reps).toHaveAttribute('enterkeyhint', 'done')
    await userEvent.clear(reps)
    await userEvent.type(reps, '12{Enter}')

    await waitFor(() => expect(editarRecibido.veces).toBe(1))
    expect(editarRecibido.cuerpo).toEqual({ tipoCarga: 'SIN_CARGA', repeticiones: 12 })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Serie 1 de SENTADILLA' })).not.toBeInTheDocument())
  })
})

describe('series al máximo ("Máximas")', () => {
  it('"+ Ejercicio" con "Máximas" usa Cantidad de series, Enter y "Agregar y seguir"', async () => {
    const enviados: unknown[] = []
    await abrirEditor(
      '/plantillas/10',
      http.post('/api/plantillas/10/dias/1001/ejercicios', async ({ request }) => {
        enviados.push(await request.json())
        return HttpResponse.json(plantilla(), { status: 201 })
      }),
    )

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Máximas' }))
    const cantidad = () => within(cajon).getByRole('textbox', { name: /Cantidad de series/ })
    expect(within(cajon).queryByLabelText(/Series ×/)).not.toBeInTheDocument()

    // Valida el rango 1..20 y muestra la descripción.
    await userEvent.type(cantidad(), '0')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))
    expect(await within(cajon).findByText('Las series van de 1 a 20')).toBeInTheDocument()

    await userEvent.clear(cantidad())
    await userEvent.type(cantidad(), '1')
    expect(within(cajon).getByText('1 serie al máximo')).toBeInTheDocument()
    await userEvent.clear(cantidad())
    await userEvent.type(cantidad(), '3')
    expect(within(cajon).getByText('3 series al máximo')).toBeInTheDocument()

    const ejercicio = () => within(cajon).getByRole('combobox', { name: 'Ejercicio' })
    await userEvent.click(ejercicio())
    await userEvent.type(ejercicio(), 'sent{Enter}')
    await waitFor(() => expect(cantidad()).toHaveFocus())
    await userEvent.keyboard('{Enter}')
    expect(within(cajon).getByRole('textbox', { name: /^Porcentaje/ })).toHaveFocus()
    await userEvent.type(within(cajon).getByRole('textbox', { name: /^Porcentaje/ }), '70')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar y seguir' }))

    await waitFor(() => expect(enviados).toHaveLength(1))
    expect(enviados[0]).toEqual({
      ejercicioId: 1,
      textoConfirmado: 'sent',
      series: Array.from({ length: 3 }, () => ({ tipoCarga: 'PORCENTAJE_RM', alMaximo: true, porcentaje: 70 })),
    })
    await waitFor(() => expect(ejercicio()).toHaveFocus())
    expect(within(cajon).getByRole('radio', { name: 'Máximas' })).toBeChecked()
    expect(cantidad()).toHaveValue('')
  })

  it('muestra "máx. reps", "+ Varias" precarga "1", "+ Serie" y "Duplicar" conservan alMaximo y editar solo muestra la carga', async () => {
    const conMaxima = plantilla()
    conMaxima.semanas![0].dias![1].ejercicios![0].series!.push({
      id: 9010,
      orden: 3,
      tipoCarga: 'PORCENTAJE_RM',
      alMaximo: true,
      porcentaje: 75,
      ejercicioBaseId: 1,
      ejercicioBaseNombre: 'SENTADILLA',
    })
    const { recibido: serieAgregada, handler: postSerie } = cambio('post', '/ejercicios/5000/series', conMaxima, 201)
    const { recibido: variasAgregadas, handler: postVarias } = cambio(
      'post',
      '/ejercicios/5000/series/varias',
      conMaxima,
      201,
    )
    const { recibido: semanaDuplicada, handler: postSemana } = cambio('post', '/semanas', conMaxima, 201)
    await abrirCon(conMaxima, postSerie, postVarias, postSemana)

    expect(screen.getByText('3. máx. reps · 75 %')).toBeInTheDocument()

    // + Serie copia la última conservando alMaximo.
    await userEvent.click(screen.getByRole('button', { name: 'Agregar una serie a SENTADILLA' }))
    await waitFor(() => expect(serieAgregada.veces).toBe(1))
    expect(serieAgregada.cuerpo).toEqual({ tipoCarga: 'PORCENTAJE_RM', alMaximo: true, porcentaje: 75 })

    // + Varias precarga "1" cuando la última es al máximo.
    await userEvent.click(screen.getByRole('button', { name: 'Agregar varias series a SENTADILLA' }))
    const cajonVarias = await screen.findByRole('dialog', { name: 'Agregar series a SENTADILLA' })
    const campoCantidad = within(cajonVarias).getByRole('textbox', { name: /Cantidad de series/ })
    expect(campoCantidad).toHaveValue('1')
    expect(within(cajonVarias).getByText('1 serie al máximo')).toBeInTheDocument()
    await userEvent.clear(campoCantidad)
    await userEvent.type(campoCantidad, '2')
    await userEvent.click(within(cajonVarias).getByRole('button', { name: 'Agregar' }))
    await waitFor(() => expect(variasAgregadas.veces).toBe(1))
    expect(variasAgregadas.cuerpo).toEqual({
      series: [
        { tipoCarga: 'PORCENTAJE_RM', alMaximo: true, porcentaje: 75 },
        { tipoCarga: 'PORCENTAJE_RM', alMaximo: true, porcentaje: 75 },
      ],
    })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: /Agregar series/ })).not.toBeInTheDocument())

    // Al editar una serie al máximo solo se muestra la carga.
    await userEvent.click(screen.getByRole('button', { name: '3. máx. reps · 75 %' }))
    const cajonEditar = await screen.findByRole('dialog', { name: 'Serie 3 de SENTADILLA' })
    expect(within(cajonEditar).getByRole('radio', { name: 'Máximas' })).toBeChecked()
    expect(within(cajonEditar).queryByRole('textbox', { name: /^Repeticiones/ })).not.toBeInTheDocument()
    expect(within(cajonEditar).queryByRole('textbox', { name: /^Segundos/ })).not.toBeInTheDocument()
    expect(within(cajonEditar).getByRole('textbox', { name: /^Porcentaje/ })).toHaveValue('75')
    await userEvent.click(within(cajonEditar).getByRole('button', { name: 'Cancelar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Serie 3 de SENTADILLA' })).not.toBeInTheDocument())

    // Duplicar semana con progresión conserva alMaximo y suma el %.
    await userEvent.click(screen.getByRole('button', { name: 'Acciones de la semana 1' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Duplicar' }))
    const modalDuplicar = await screen.findByRole('dialog', { name: 'Duplicar semana 1' })
    await userEvent.type(within(modalDuplicar).getByLabelText('Ajuste en % del RM'), '5')
    await userEvent.click(within(modalDuplicar).getByRole('button', { name: 'Duplicar' }))
    await waitFor(() => expect(semanaDuplicada.veces).toBe(1))
    const duplicada = semanaDuplicada.cuerpo as {
      dias: { ejercicios: { series: unknown[] }[] }[]
    }
    expect(duplicada.dias[0].ejercicios[0].series[2]).toEqual({
      tipoCarga: 'PORCENTAJE_RM',
      alMaximo: true,
      porcentaje: 80,
    })
  })

  it('en + Ejercicio precarga rmBaseId del catálogo y permite volver al propio ejercicio', async () => {
    const catalogoConBase = http.get('/api/ejercicios', () =>
      HttpResponse.json([
        { id: 1, nombre: 'Arranque', tipo: 'P', activo: true },
        { id: 4, nombre: 'Tirón de arranque', tipo: 'P', activo: true, rmBaseId: 1, rmBaseNombre: 'Arranque' },
      ]),
    )
    const { recibido: primerPost, handler: postEjercicio } = cambio('post', '/dias/1001/ejercicios', plantilla(), 201)
    servidor.use(sesionDeEntrenador, catalogoConBase, lectura().handler, postEjercicio)
    renderizar('/plantillas/10')
    await screen.findByRole('heading', { name: 'Fuerza A' })

    // 1. Al elegir Tirón de arranque, precarga "Arranque" en Ejercicio base y lo manda.
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    let cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    let comboEjercicio = within(cajon).getByRole('combobox', { name: 'Ejercicio' })
    await userEvent.click(comboEjercicio)
    let opciones = document.getElementById(comboEjercicio.getAttribute('aria-controls') ?? '') as HTMLElement
    await userEvent.click(await within(opciones).findByRole('option', { name: 'Tirón de arranque P', hidden: true }))

    expect(within(cajon).getByRole('combobox', { name: 'Ejercicio base' })).toHaveValue('Arranque')
    await userEvent.type(within(cajon).getByLabelText(/Series × repeticiones/), '3x3')
    await userEvent.type(within(cajon).getByRole('textbox', { name: /^Porcentaje/ }), '90')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))

    await waitFor(() => expect(primerPost.veces).toBe(1))
    expect(primerPost.cuerpo).toEqual({
      ejercicioId: 4,
      series: Array.from({ length: 3 }, () => ({
        tipoCarga: 'PORCENTAJE_RM',
        repeticiones: 3,
        porcentaje: 90,
        ejercicioBaseId: 1,
      })),
    })

    // 2. Si elige el propio ejercicio en Ejercicio base, manda ejercicioBaseId: 4 explícito.
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    comboEjercicio = within(cajon).getByRole('combobox', { name: 'Ejercicio' })
    await userEvent.click(comboEjercicio)
    opciones = document.getElementById(comboEjercicio.getAttribute('aria-controls') ?? '') as HTMLElement
    await userEvent.click(await within(opciones).findByRole('option', { name: 'Tirón de arranque P', hidden: true }))

    const comboBase = within(cajon).getByRole('combobox', { name: 'Ejercicio base' })
    await userEvent.click(comboBase)
    const opcionesBase = document.getElementById(comboBase.getAttribute('aria-controls') ?? '') as HTMLElement
    await userEvent.click(
      await within(opcionesBase).findByRole('option', { name: 'Tirón de arranque P', hidden: true }),
    )
    await userEvent.type(within(cajon).getByLabelText(/Series × repeticiones/), '2x4')
    await userEvent.type(within(cajon).getByRole('textbox', { name: /^Porcentaje/ }), '80')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))

    await waitFor(() => expect(primerPost.veces).toBe(2))
    expect(primerPost.cuerpo).toEqual({
      ejercicioId: 4,
      series: Array.from({ length: 2 }, () => ({
        tipoCarga: 'PORCENTAJE_RM',
        repeticiones: 4,
        porcentaje: 80,
        ejercicioBaseId: 4,
      })),
    })
  })
})

describe('notación escrita (decisión 138)', () => {
  async function elegirSentadillaEnMas() {
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    const ejercicio = within(cajon).getByRole('combobox', { name: 'Ejercicio' })
    await userEvent.click(ejercicio)
    await userEvent.type(ejercicio, 'sent{Enter}')
    return cajon
  }

  it('"+ Ejercicio" arma 4x50% 3x60% 2x70% 2x2 80% como 5 series y dice lo que entendió', async () => {
    const { recibido, handler } = cambio('post', '/dias/1001/ejercicios', plantilla(), 201)
    await abrirEditor('/plantillas/10', handler)
    const cajon = await elegirSentadillaEnMas()

    const campo = within(cajon).getByLabelText(/^Series/)
    expect(campo).toHaveFocus()
    await userEvent.type(campo, '4x50% 3x60% 2x70% 2x2 80%')
    expect(within(cajon).getByText('1 serie de 4 repeticiones al 50 %')).toBeInTheDocument()
    expect(within(cajon).getByText('2 series de 2 repeticiones al 80 %')).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    const pct = (repeticiones: number, porcentaje: number) => ({ tipoCarga: 'PORCENTAJE_RM', repeticiones, porcentaje })
    expect(recibido.cuerpo).toEqual({
      ejercicioId: 1,
      textoConfirmado: 'sent',
      series: [pct(4, 50), pct(3, 60), pct(2, 70), pct(2, 80), pct(2, 80)],
    })
  })

  it('"+ Ejercicio" arma 3+1 50% 2+2 60% y 4x40kg con su observación entre comillas', async () => {
    const { recibido, handler } = cambio('post', '/dias/1001/ejercicios', plantilla(), 201)
    await abrirEditor('/plantillas/10', handler)
    let cajon = await elegirSentadillaEnMas()
    await userEvent.type(within(cajon).getByLabelText(/^Series/), '3+1 50% 2+2 60%{Enter}')

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({
      ejercicioId: 1,
      textoConfirmado: 'sent',
      series: [
        { tipoCarga: 'PORCENTAJE_RM', repeticiones: 3, repeticionesParte2: 1, porcentaje: 50 },
        { tipoCarga: 'PORCENTAJE_RM', repeticiones: 2, repeticionesParte2: 2, porcentaje: 60 },
      ],
    })

    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Agregar ejercicio' })).not.toBeInTheDocument())
    cajon = await elegirSentadillaEnMas()
    await userEvent.type(within(cajon).getByLabelText(/^Series/), '4x40kg "pausa"')
    expect(within(cajon).getByText('Observación: pausa')).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))

    await waitFor(() => expect(recibido.veces).toBe(2))
    expect(recibido.cuerpo).toEqual({
      ejercicioId: 1,
      observacion: 'pausa',
      textoConfirmado: 'sent',
      series: [{ tipoCarga: 'KILOS_FIJOS', repeticiones: 4, kilos: 40 }],
    })
  })

  it('dice qué no entendió, no deja la observación doble y cambia a los controles y vuelve', async () => {
    const { recibido, handler } = cambio('post', '/dias/1001/ejercicios', plantilla(), 201)
    await abrirEditor('/plantillas/10', handler)
    const cajon = await elegirSentadillaEnMas()
    const campo = within(cajon).getByLabelText(/^Series/)

    await userEvent.type(campo, '3x2 80')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))
    expect(within(cajon).getByText('“3x2 80” sin %: ¿falta el %?')).toBeInTheDocument()

    await userEvent.clear(campo)
    await userEvent.type(campo, '3x6 "lento"')
    await userEvent.type(within(cajon).getByLabelText(/Observación/), 'otra')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar' }))
    expect(
      within(cajon).getByText('Escribiste la observación dos veces: dejala en la línea o en el campo'),
    ).toBeInTheDocument()
    expect(recibido.veces).toBe(0)

    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    expect(within(cajon).getByLabelText(/Series × repeticiones/)).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Escribir las series' }))
    expect(within(cajon).getByLabelText(/^Series/)).toBeInTheDocument()
  })

  it('"Editar series" abre la línea ya escrita y guarda todas las series con la observación', async () => {
    const { recibido, handler } = cambio('put', '/ejercicios/5000/series', plantilla())
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(screen.getByRole('button', { name: 'Editar las series de SENTADILLA' }))
    const cajon = await screen.findByRole('dialog', { name: 'Series de SENTADILLA' })
    const campo = within(cajon).getByLabelText(/^Series/)
    expect(campo).toHaveValue('8x75% 8+4 20kg')
    expect(within(cajon).queryByRole('note')).not.toBeInTheDocument()

    await userEvent.clear(campo)
    await userEvent.type(campo, '4x50% 3x60% 2x2 80% "pausa"')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    const pct = (repeticiones: number, porcentaje: number) => ({ tipoCarga: 'PORCENTAJE_RM', repeticiones, porcentaje })
    expect(recibido.cuerpo).toEqual({
      observacion: 'pausa',
      series: [pct(4, 50), pct(3, 60), pct(2, 80), pct(2, 80)],
    })
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Series de SENTADILLA' })).not.toBeInTheDocument())
  })

  it('al editar sin comillas no manda la observación y avisa si una serie tomaba otro RM', async () => {
    const { recibido, handler } = cambio('put', '/ejercicios/5001/series', plantilla())
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(screen.getByRole('button', { name: 'Editar las series de Press de banca' }))
    const cajon = await screen.findByRole('dialog', { name: 'Series de Press de banca' })
    expect(within(cajon).getByRole('note')).toHaveTextContent('toma el RM de otro ejercicio')

    await userEvent.type(within(cajon).getByLabelText(/^Series/), ' 3xmax{Enter}')
    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({
      series: [
        { tipoCarga: 'PORCENTAJE_RM', repeticiones: 5, porcentaje: 72.5 },
        { tipoCarga: 'SIN_CARGA', segundos: 30 },
        { tipoCarga: 'SIN_CARGA', alMaximo: true },
        { tipoCarga: 'SIN_CARGA', alMaximo: true },
        { tipoCarga: 'SIN_CARGA', alMaximo: true },
      ],
    })
  })
})

describe('el cajón "+ Ejercicio" recuerda el modo (decisión 146)', () => {
  it('abre en escrito sin valor guardado, recuerda controles al reabrir y tras recargar, y vuelve a escrito', async () => {
    await abrirEditor('/plantillas/10')

    // 1. Sin valor guardado abre en modo escrito.
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    let cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    expect(within(cajon).getByLabelText(/^Series/)).toBeInTheDocument()

    // 2. Cambiar a "Usar los controles", cerrar y volver a abrir deja los controles.
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    expect(within(cajon).getByLabelText(/Series × repeticiones/)).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Cancelar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Agregar ejercicio' })).not.toBeInTheDocument())

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    expect(within(cajon).getByLabelText(/Series × repeticiones/)).toBeInTheDocument()

    // 3. También tras recargar abre en controles.
    cleanup()
    await abrirEditor('/plantillas/10')
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    expect(within(cajon).getByLabelText(/Series × repeticiones/)).toBeInTheDocument()

    // 4. Volver a "Escribir las series" guarda escrito.
    await userEvent.click(within(cajon).getByRole('button', { name: 'Escribir las series' }))
    expect(within(cajon).getByLabelText(/^Series/)).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Cancelar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Agregar ejercicio' })).not.toBeInTheDocument())

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    expect(within(cajon).getByLabelText(/^Series/)).toBeInTheDocument()
  })

  it('abre en modo escrito si localStorage tiene otro valor', async () => {
    localStorage.setItem('editor:modo-ejercicio', 'otro')
    await abrirEditor('/plantillas/10')

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    expect(within(cajon).getByLabelText(/^Series/)).toBeInTheDocument()
  })

  it('tolera que localStorage falle al leer y al guardar', async () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new Error('sin acceso')
    })
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('sin espacio')
    })
    await abrirEditor('/plantillas/10')

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    expect(within(cajon).getByLabelText(/^Series/)).toBeInTheDocument()

    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    expect(within(cajon).getByLabelText(/Series × repeticiones/)).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Escribir las series' }))
    expect(within(cajon).getByLabelText(/^Series/)).toBeInTheDocument()
  })
})

describe('"Importar escritura" de un día (decisión 139)', () => {
  const EJEMPLO = `Arranque 4x50% 3x60% 2x70% 2x2 80%
Envión 3+1 50% 2+2 60%
Clean pull max 70%

Bloque
Sentadilla 5x5 75%
Remo con barra 3x8 40kg
Plancha 3x30s

Bloque X4
Saltos al cajón 5
Abdominales 15`

  // Todos los del ejemplo menos Abdominales; "Saltos al cajón" se parece a "Salto al cajón".
  function catalogoDelEjemplo() {
    const lista = [
      { id: 1, nombre: 'SENTADILLA', tipo: 'P', activo: true },
      { id: 3, nombre: 'Salto al cajón', tipo: 'PLIO', activo: true },
      { id: 11, nombre: 'Arranque', tipo: 'P', activo: true },
      { id: 12, nombre: 'Envión', tipo: 'P', activo: true },
      { id: 13, nombre: 'Clean pull', tipo: 'P', activo: true },
      { id: 14, nombre: 'Remo con barra', tipo: 'P', activo: true },
      { id: 15, nombre: 'Plancha', tipo: 'WU', activo: true },
    ]
    return [
      http.get('/api/ejercicios', () => HttpResponse.json(lista)),
      http.post('/api/ejercicios', async ({ request }) => {
        const cuerpo = (await request.json()) as { nombre: string; tipo: string }
        const nuevo = { id: 16, ...cuerpo, activo: true }
        lista.push(nuevo)
        return HttpResponse.json(nuevo, { status: 201 })
      }),
    ]
  }

  async function abrirConEjemplo(...handlers: Parameters<typeof servidor.use>) {
    servidor.use(sesionDeEntrenador, ...catalogoDelEjemplo(), lectura().handler, ...handlers)
    renderizar('/plantillas/10')
    await screen.findByRole('heading', { name: 'Fuerza A' })
  }

  /** Pega el ejemplo, resuelve los dos renglones que faltan y llega a "Así queda". */
  async function pegarYResolver(cajon: HTMLElement) {
    const campo = within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' })
    await userEvent.clear(campo)
    await userEvent.click(campo)
    await userEvent.paste(EJEMPLO)
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))

    const renglones = within(cajon).getByRole('list', { name: 'Renglones' })
    expect(within(renglones).getAllByText(/^✓/)).toHaveLength(6)
    expect(within(cajon).getByText('Faltan 2 renglones')).toBeInTheDocument()
    expect(within(cajon).getByRole('button', { name: 'Guardar' })).toBeDisabled()

    const saltos = within(renglones).getByRole('listitem', { name: 'Renglón 11' })
    expect(within(saltos).getByText('? ¿Es Salto al cajón?')).toBeInTheDocument()
    await userEvent.click(within(saltos).getByRole('button', { name: 'Confirmar Salto al cajón' }))

    const abdominales = within(renglones).getByRole('listitem', { name: 'Renglón 12' })
    expect(within(abdominales).getByText('✗ No está en el catálogo o está desactivado')).toBeInTheDocument()
    await userEvent.click(within(abdominales).getByRole('button', { name: 'Crear' }))
    const nuevo = within(abdominales).getByRole('group', { name: 'Ejercicio nuevo' })
    expect(within(nuevo).getByRole('textbox', { name: /Nombre del ejercicio nuevo/ })).toHaveValue('Abdominales')
    await userEvent.click(within(nuevo).getByRole('button', { name: 'Crear' }))

    await waitFor(() => expect(within(cajon).queryByText(/^Falta/)).not.toBeInTheDocument())
    expect(within(renglones).getAllByText(/^✓/)).toHaveLength(8)
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
  }

  /** Lo que muestra "Así queda": cada ejercicio con sus series, y los bloques. */
  function asiQueda(cajon: HTMLElement) {
    const dia = within(cajon).getByRole('list', { name: 'Así queda el día' })
    return {
      ejercicios: within(dia)
        .getAllByRole('listitem')
        .map((item) => item.textContent),
      bloques: within(dia)
        .getAllByRole('group', { name: 'Ejercicios combinados' })
        .map((bloque) => within(bloque).getAllByRole('listitem').map((item) => item.getAttribute('aria-label'))),
    }
  }

  const pct = (repeticiones: number, porcentaje: number, repeticionesParte2?: number) =>
    repeticionesParte2 === undefined
      ? { tipoCarga: 'PORCENTAJE_RM', repeticiones, porcentaje }
      : { tipoCarga: 'PORCENTAJE_RM', repeticiones, repeticionesParte2, porcentaje }
  const veces = <T,>(n: number, serie: T) => Array.from({ length: n }, () => serie)
  const CUERPO_DEL_EJEMPLO = {
    ejercicios: [
      { ejercicioId: 11, combinadoConAnterior: false, series: [pct(4, 50), pct(3, 60), pct(2, 70), pct(2, 80), pct(2, 80)] },
      { ejercicioId: 12, combinadoConAnterior: false, series: [pct(3, 50, 1), pct(2, 60, 2)] },
      { ejercicioId: 13, combinadoConAnterior: false, series: [{ tipoCarga: 'PORCENTAJE_RM', alMaximo: true, porcentaje: 70 }] },
      { ejercicioId: 1, combinadoConAnterior: false, series: veces(5, pct(5, 75)) },
      { ejercicioId: 14, combinadoConAnterior: true, series: veces(3, { tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 40 }) },
      { ejercicioId: 15, combinadoConAnterior: true, series: veces(3, { tipoCarga: 'SIN_CARGA', segundos: 30 }) },
      {
        ejercicioId: 3,
        combinadoConAnterior: false,
        textoConfirmado: 'Saltos al cajón',
        series: veces(4, { tipoCarga: 'SIN_CARGA', repeticiones: 5 }),
      },
      { ejercicioId: 16, combinadoConAnterior: true, series: veces(4, { tipoCarga: 'SIN_CARGA', repeticiones: 15 }) },
    ],
  }

  it('el ejemplo pegado en un día vacío queda como en "Así queda" y se guarda en un solo pedido', async () => {
    const { recibido, handler } = cambio('put', '/dias/1001/ejercicios')
    await abrirConEjemplo(handler)

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })
    const campo = within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' })
    expect(campo).toHaveValue('')
    expect(campo).toHaveAttribute('placeholder', EJEMPLO)

    await userEvent.click(within(cajon).getByRole('button', { name: '¿Cómo se escribe?' }))
    expect(within(cajon).getByRole('note', { name: 'Cómo se escribe' })).toBeInTheDocument()
    await pegarYResolver(cajon)

    expect(asiQueda(cajon)).toEqual({
      ejercicios: [
        'Arranque1. 4 reps · 50 %2. 3 reps · 60 %3. 2 reps · 70 %4. 2 reps · 80 %5. 2 reps · 80 %',
        'Envión1. 3+1 reps · 50 %2. 2+2 reps · 60 %',
        'Clean pull1. máx. reps · 70 %',
        `SENTADILLA${[1, 2, 3, 4, 5].map((n) => `${n}. 5 reps · 75 %`).join('')}`,
        `Remo con barra${[1, 2, 3].map((n) => `${n}. 8 reps · 40 kg`).join('')}`,
        `Plancha${[1, 2, 3].map((n) => `${n}. 30 s · sin carga`).join('')}`,
        `Salto al cajón${[1, 2, 3, 4].map((n) => `${n}. 5 reps · sin carga`).join('')}`,
        `Abdominales${[1, 2, 3, 4].map((n) => `${n}. 15 reps · sin carga`).join('')}`,
      ],
      bloques: [
        ['SENTADILLA', 'Remo con barra', 'Plancha'],
        ['Salto al cajón', 'Abdominales'],
      ],
    })
    expect(within(cajon).queryByRole('note')).not.toBeInTheDocument()
    expect(recibido.veces).toBe(0)

    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar y guardar' }))
    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual(CUERPO_DEL_EJEMPLO)
    await waitFor(() =>
      expect(screen.queryByRole('dialog', { name: 'Importar escritura · Día 3' })).not.toBeInTheDocument(),
    )
  })

  it('en un día con ejercicios abre el día pasado a texto y avisa que el ejemplo los reemplaza', async () => {
    const { recibido, handler } = cambio('put', '/dias/1000/ejercicios')
    await abrirConEjemplo(handler)

    await userEvent.click(within(dia(1)).getByRole('button', { name: 'Importar escritura al día 1' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 1' })
    const campo = within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' })
    expect(campo).toHaveValue('SENTADILLA 8x75% 8+4 20kg "Bajar lento"\nPress de banca 5x72,5% 30s')
    // Press de banca toma el RM de SENTADILLA.
    expect(within(cajon).getByRole('note')).toHaveTextContent('toma el RM de otro ejercicio')

    await pegarYResolver(cajon)
    expect(asiQueda(cajon).bloques).toEqual([
      ['SENTADILLA', 'Remo con barra', 'Plancha'],
      ['Salto al cajón', 'Abdominales'],
    ])
    expect(within(cajon).getByRole('note')).toHaveTextContent('Reemplaza los 2 ejercicios que tiene el día.')

    // "Volver a cambiar" vuelve al texto con lo elegido ya escrito.
    await userEvent.click(within(cajon).getByRole('button', { name: 'Volver a cambiar' }))
    expect(within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' })).toHaveValue(
      EJEMPLO.replace('Saltos al cajón', 'Salto al cajón'),
    )
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar y guardar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual(CUERPO_DEL_EJEMPLO)
  })

  it('un renglón mal escrito queda en ⚠ con el error y "Corregir el texto" vuelve a escribir', async () => {
    await abrirConEjemplo()

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))
    expect(within(cajon).getByText('Escribí al menos un ejercicio')).toBeInTheDocument()

    await userEvent.type(within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' }), 'Sentadilla 3x2 80')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))
    expect(within(cajon).getByText('⚠ “3x2 80” sin %: ¿falta el %?')).toBeInTheDocument()
    expect(within(cajon).getByText('Falta 1 renglón')).toBeInTheDocument()
    expect(within(cajon).getByRole('button', { name: 'Guardar' })).toBeDisabled()

    await userEvent.click(within(cajon).getByRole('button', { name: 'Corregir el texto' }))
    const campo = within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' }) as HTMLTextAreaElement
    expect(campo).toHaveValue('Sentadilla 3x2 80')
    expect(campo).toHaveFocus()
    expect(campo.selectionStart).toBe(0)
    expect(campo.selectionEnd).toBe(0)
  })

  it('"Corregir el texto" pone el foco y el cursor al principio del primer renglón con error', async () => {
    await abrirConEjemplo()

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })
    const texto = 'Arranque 4x50%\n\nBloque\nSentadilla 3x2 80\nRemo 3x8 40k'
    await userEvent.type(
      within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' }),
      texto.replaceAll('\n', '{Enter}'),
    )
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))

    const botonesCorregir = within(cajon).getAllByRole('button', { name: 'Corregir el texto' })
    expect(botonesCorregir).toHaveLength(2)
    await userEvent.click(botonesCorregir[1])

    const campo = within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' }) as HTMLTextAreaElement
    const inicioPrimerError = 'Arranque 4x50%\n\nBloque\n'.length
    expect(campo).toHaveFocus()
    expect(campo.selectionStart).toBe(inicioPrimerError)
    expect(campo.selectionEnd).toBe(inicioPrimerError)
  })
})

describe('vocabulario aprendido en el editor (decisión 140)', () => {
  it('sentadila: 0 -> ? , 1 -> ? elegido y 2 -> ✓ aprendido que sale solo', async () => {
    const vocabulario: {
      id: number
      texto: string
      ejercicioId: number
      ejercicioNombre: string
      ejercicioActivo: boolean
      confirmaciones: number
      actualizadoEn: string
    }[] = []
    const recibidos: unknown[] = []
    await abrirEditor(
      '/plantillas/10',
      http.get('/api/entrenador/vocabulario', () => HttpResponse.json(vocabulario)),
      http.put('/api/plantillas/10/dias/1001/ejercicios', async ({ request }) => {
        const cuerpo = (await request.json()) as {
          ejercicios: { ejercicioId: number; textoConfirmado?: string }[]
        }
        recibidos.push(cuerpo)
        for (const item of cuerpo.ejercicios) {
          if (item.textoConfirmado) {
            const texto = item.textoConfirmado.trim().toLowerCase()
            const existente = vocabulario.find((v) => v.texto === texto && v.ejercicioId === item.ejercicioId)
            if (existente) {
              existente.confirmaciones += 1
              existente.actualizadoEn = `2026-12-01T10:0${existente.confirmaciones}:00Z`
            } else {
              vocabulario.push({
                id: vocabulario.length + 1,
                texto,
                ejercicioId: item.ejercicioId,
                ejercicioNombre: 'SENTADILLA',
                ejercicioActivo: true,
                confirmaciones: 1,
                actualizadoEn: '2026-12-01T10:00:00Z',
              })
            }
          }
        }
        return HttpResponse.json(plantilla())
      }),
    )

    // 1. Primera vez (0 confirmaciones): ofrece parecido y manda textoConfirmado al guardar.
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    let cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })
    await userEvent.type(within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' }), 'Sentadila 3x5')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))
    expect(within(cajon).getByText('? ¿Es SENTADILLA?')).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar SENTADILLA' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar y guardar' }))
    await waitFor(() => expect(recibidos).toHaveLength(1))
    await waitFor(() =>
      expect(screen.queryByRole('dialog', { name: 'Importar escritura · Día 3' })).not.toBeInTheDocument(),
    )
    expect(recibidos[0]).toEqual({
      ejercicios: [
        {
          ejercicioId: 1,
          combinadoConAnterior: false,
          textoConfirmado: 'Sentadila',
          series: Array.from({ length: 3 }, () => ({ tipoCarga: 'SIN_CARGA', repeticiones: 5 })),
        },
      ],
    })

    // 2. Segunda vez (1 confirmación): sigue ? con el ejercicio elegido arriba.
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })
    await userEvent.type(within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' }), 'Sentadila 3x5')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))
    expect(within(cajon).getByText('? ¿Es SENTADILLA?')).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar SENTADILLA' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar y guardar' }))
    await waitFor(() => expect(recibidos).toHaveLength(2))
    await waitFor(() =>
      expect(screen.queryByRole('dialog', { name: 'Importar escritura · Día 3' })).not.toBeInTheDocument(),
    )

    // 3. Tercera vez (2 confirmaciones): sale solo con ✓ y la marca "aprendido", sin confirmar.
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })
    await userEvent.type(within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' }), 'Sentadila 3x5')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))
    expect(await within(cajon).findByText('✓ SENTADILLA')).toBeInTheDocument()
    expect(within(cajon).getByText('aprendido')).toBeInTheDocument()
    expect(within(cajon).getByRole('button', { name: 'Guardar' })).toBeEnabled()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar y guardar' }))
    await waitFor(() => expect(recibidos).toHaveLength(3))
    expect(recibidos[2]).toEqual({
      ejercicios: [
        {
          ejercicioId: 1,
          combinadoConAnterior: false,
          textoConfirmado: 'Sentadila',
          series: Array.from({ length: 3 }, () => ({ tipoCarga: 'SIN_CARGA', repeticiones: 5 })),
        },
      ],
    })
  })

  it('"Cambiar" en un renglón aprendido permite elegir otro ejercicio y manda la corrección', async () => {
    const { recibido, handler } = cambio('put', '/dias/1001/ejercicios')
    await abrirEditor(
      '/plantillas/10',
      http.get('/api/entrenador/vocabulario', () =>
        HttpResponse.json([
          {
            id: 1,
            texto: 'sq',
            ejercicioId: 1,
            ejercicioNombre: 'SENTADILLA',
            ejercicioActivo: true,
            confirmaciones: 3,
            actualizadoEn: '2026-12-01T10:00:00Z',
          },
        ]),
      ),
      handler,
    )

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })
    await userEvent.type(within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' }), 'sq 3x5')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))
    expect(within(cajon).getByText('✓ SENTADILLA')).toBeInTheDocument()

    await userEvent.click(within(cajon).getByRole('button', { name: 'Cambiar' }))
    const combo = within(cajon).getByRole('combobox', { name: 'Ejercicio para "sq"' })
    await userEvent.type(combo, 'Press')
    await userEvent.click(await screen.findByRole('option', { name: 'Press de banca P', hidden: true }))

    expect(within(cajon).getByText('✓ Press de banca')).toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar y guardar' }))

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({
      ejercicios: [
        {
          ejercicioId: 2,
          combinadoConAnterior: false,
          textoConfirmado: 'sq',
          series: Array.from({ length: 3 }, () => ({ tipoCarga: 'SIN_CARGA', repeticiones: 5 })),
        },
      ],
    })
  })

  it('"+ Ejercicio" envía textoConfirmado al buscar por un texto no exacto, y no si coincide exacto', async () => {
    const { recibido, handler } = cambio('post', '/dias/1001/ejercicios', plantilla(), 201)
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    const combo = within(cajon).getByRole('combobox', { name: 'Ejercicio' })
    await userEvent.type(combo, 'press')
    const lista = document.getElementById(combo.getAttribute('aria-controls') ?? '') as HTMLElement
    await userEvent.click(await within(lista).findByRole('option', { name: 'Press de banca P', hidden: true }))
    await userEvent.type(within(cajon).getByLabelText(/^Series/), '3x8{Enter}')

    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({
      ejercicioId: 2,
      textoConfirmado: 'press',
      series: Array.from({ length: 3 }, () => ({ tipoCarga: 'SIN_CARGA', repeticiones: 8 })),
    })

    // Con texto exacto (sin tildes ni mayúsculas) no manda textoConfirmado.
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un ejercicio al día 3' }))
    const segundo = await screen.findByRole('dialog', { name: 'Agregar ejercicio' })
    const combo2 = within(segundo).getByRole('combobox', { name: 'Ejercicio' })
    await userEvent.type(combo2, 'sentadilla')
    const lista2 = document.getElementById(combo2.getAttribute('aria-controls') ?? '') as HTMLElement
    await userEvent.click(await within(lista2).findByRole('option', { name: 'SENTADILLA P', hidden: true }))
    await userEvent.type(within(segundo).getByLabelText(/^Series/), '3x5{Enter}')

    await waitFor(() => expect(recibido.veces).toBe(2))
    expect(recibido.cuerpo).toEqual({
      ejercicioId: 1,
      series: Array.from({ length: 3 }, () => ({ tipoCarga: 'SIN_CARGA', repeticiones: 5 })),
    })
  })
})

describe('minutos en las series (decisión 150)', () => {
  it('muestra "5 min" y "1 min 30 s" en el editor y vuelve a escribir 5m al pasar a texto', async () => {
    const conMinutos = plantilla()
    ;(dias(conMinutos, 0)[1].ejercicios ?? [])[1].series = [
      { id: 9002, orden: 1, tipoCarga: 'SIN_CARGA', segundos: 300 },
      { id: 9003, orden: 2, tipoCarga: 'SIN_CARGA', segundos: 90 },
    ]
    await abrirCon(conMinutos)

    expect(series('Press de banca')).toEqual(['1. 5 min · sin carga', '2. 1 min 30 s · sin carga'])

    await userEvent.click(within(dia(1)).getByRole('button', { name: 'Importar escritura al día 1' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 1' })
    expect(within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' })).toHaveValue(
      'SENTADILLA 8x75% 8+4 20kg "Bajar lento"\nPress de banca 5m 90s',
    )
  })

  it('importar "Press de banca 5m" y "SENTADILLA 1m30s" muestra "5 min" / "1 min 30 s" y guarda 300 s y 90 s', async () => {
    const { recibido, handler } = cambio('put', '/dias/1001/ejercicios')
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })
    await userEvent.type(
      within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' }),
      'Press de banca 5m\nSENTADILLA 1m30s',
    )
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    expect(within(cajon).getByText('1. 5 min · sin carga')).toBeInTheDocument()
    expect(within(cajon).getByText('1. 1 min 30 s · sin carga')).toBeInTheDocument()

    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar y guardar' }))
    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({
      ejercicios: [
        { ejercicioId: 2, combinadoConAnterior: false, series: [{ tipoCarga: 'SIN_CARGA', segundos: 300 }] },
        { ejercicioId: 1, combinadoConAnterior: false, series: [{ tipoCarga: 'SIN_CARGA', segundos: 90 }] },
      ],
    })
  })
})

describe('bloques con vueltas en la escritura (decisión 151)', () => {
  const veces = <T,>(n: number, item: T) => Array.from({ length: n }, () => ({ ...item }))

  it('importa el ejemplo de la decisión 151, muestra "3 vueltas", guarda 3 series iguales y vuelve a Bloque X3', async () => {
    const catalogo = [
      { id: 21, nombre: 'Sentadilla de arranque', tipo: 'P', activo: true },
      { id: 22, nombre: 'Abdominales con disco', tipo: 'WU', activo: true },
      { id: 23, nombre: 'Activación escapular con mancuernas', tipo: 'WU', activo: true },
    ]
    const { recibido, handler } = cambio('put', '/dias/1001/ejercicios')
    servidor.use(
      sesionDeEntrenador,
      http.get('/api/ejercicios', () => HttpResponse.json(catalogo)),
      lectura().handler,
      handler,
    )
    renderizar('/plantillas/10')
    await screen.findByRole('heading', { name: 'Fuerza A' })

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })

    await userEvent.click(within(cajon).getByRole('button', { name: '¿Cómo se escribe?' }))
    expect(within(cajon).getByRole('note', { name: 'Cómo se escribe' })).toHaveTextContent('Bloque X3')

    const texto = `Bloque X3
Sentadilla de arranque 4x20kg
Abdominales con disco 10x10kg
Activación escapular con mancuernas 6x3kg`
    const campo = within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' })
    await userEvent.click(campo)
    await userEvent.paste(texto)
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))

    expect(within(cajon).getByText('3 vueltas')).toBeInTheDocument()
    expect(within(cajon).getAllByText(/^✓/)).toHaveLength(3)
    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))

    const asiQueda = within(cajon).getByRole('list', { name: 'Así queda el día' })
    const bloque = within(asiQueda).getByRole('group', { name: 'Ejercicios combinados' })
    expect(within(bloque).getByText('3 vueltas')).toBeInTheDocument()
    expect(within(bloque).getAllByRole('listitem').map((item) => item.textContent)).toEqual([
      'Sentadilla de arranque1. 4 reps · 20 kg2. 4 reps · 20 kg3. 4 reps · 20 kg',
      'Abdominales con disco1. 10 reps · 10 kg2. 10 reps · 10 kg3. 10 reps · 10 kg',
      'Activación escapular con mancuernas1. 6 reps · 3 kg2. 6 reps · 3 kg3. 6 reps · 3 kg',
    ])

    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar y guardar' }))
    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({
      ejercicios: [
        {
          ejercicioId: 21,
          combinadoConAnterior: false,
          series: veces(3, { tipoCarga: 'KILOS_FIJOS', repeticiones: 4, kilos: 20 }),
        },
        {
          ejercicioId: 22,
          combinadoConAnterior: true,
          series: veces(3, { tipoCarga: 'KILOS_FIJOS', repeticiones: 10, kilos: 10 }),
        },
        {
          ejercicioId: 23,
          combinadoConAnterior: true,
          series: veces(3, { tipoCarga: 'KILOS_FIJOS', repeticiones: 6, kilos: 3 }),
        },
      ],
    })
    await waitFor(() =>
      expect(screen.queryByRole('dialog', { name: 'Importar escritura · Día 3' })).not.toBeInTheDocument(),
    )
  })

  it('al abrir "Importar escritura" en un bloque con 3 series iguales por ejercicio lo escribe como Bloque X3', async () => {
    const conVueltas = plantilla()
    ;(dias(conVueltas, 0)[1] as { ejercicios: unknown[] }).ejercicios = [
      {
        id: 501,
        orden: 1,
        ejercicioId: 21,
        ejercicioNombre: 'Sentadilla de arranque',
        combinadoConAnterior: false,
        series: [1, 2, 3].map((orden) => ({ id: 100 + orden, orden, tipoCarga: 'KILOS_FIJOS', repeticiones: 4, kilos: 20 })),
      },
      {
        id: 502,
        orden: 2,
        ejercicioId: 22,
        ejercicioNombre: 'Abdominales con disco',
        combinadoConAnterior: true,
        series: [1, 2, 3].map((orden) => ({ id: 200 + orden, orden, tipoCarga: 'KILOS_FIJOS', repeticiones: 10, kilos: 10 })),
      },
      {
        id: 503,
        orden: 3,
        ejercicioId: 23,
        ejercicioNombre: 'Activación escapular con mancuernas',
        combinadoConAnterior: true,
        series: [1, 2, 3].map((orden) => ({ id: 300 + orden, orden, tipoCarga: 'KILOS_FIJOS', repeticiones: 6, kilos: 3 })),
      },
    ]
    await abrirCon(conVueltas)

    const recuadro = within(dia(1)).getByRole('group', { name: 'Ejercicios combinados' })
    expect(within(recuadro).getByText('3 vueltas')).toBeInTheDocument()

    await userEvent.click(within(dia(1)).getByRole('button', { name: 'Importar escritura al día 1' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 1' })
    expect(within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' })).toHaveValue(`Bloque X3
Sentadilla de arranque 4x20kg
Abdominales con disco 10x10kg
Activación escapular con mancuernas 6x3kg`)
  })

  it('muestra error si un renglón de Bloque X3 tiene más de una serie y "Corregir el texto" enfoca esa línea', async () => {
    await abrirEditor('/plantillas/10')

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })
    const texto = 'Bloque X3\nSENTADILLA 3x5 60%'
    const campo = within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' })
    await userEvent.click(campo)
    await userEvent.paste(texto)
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))

    expect(within(cajon).getByText('⚠ Dentro de un Bloque X3 va una serie por renglón')).toBeInTheDocument()
    expect(within(cajon).getByRole('button', { name: 'Guardar' })).toBeDisabled()

    await userEvent.click(within(cajon).getByRole('button', { name: 'Corregir el texto' }))
    const campoCorregido = within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' }) as HTMLTextAreaElement
    expect(campoCorregido).toHaveFocus()
    expect(campoCorregido.selectionStart).toBe('Bloque X3\n'.length)
    expect(campoCorregido.selectionEnd).toBe('Bloque X3\n'.length)
  })

  it('muestra "N vueltas" en RecuadroBloque solo cuando todos los ejercicios tienen N (2+) series iguales', async () => {
    const estado = plantilla()
    ;(dias(estado, 0)[1] as { ejercicios: unknown[] }).ejercicios = [
      // Bloque 1: 2 series iguales por ejercicio -> muestra "2 vueltas".
      {
        id: 501,
        orden: 1,
        ejercicioId: 1,
        ejercicioNombre: 'SENTADILLA',
        combinadoConAnterior: false,
        series: [1, 2].map((orden) => ({ id: 100 + orden, orden, tipoCarga: 'PORCENTAJE_RM', repeticiones: 4, porcentaje: 70 })),
      },
      {
        id: 502,
        orden: 2,
        ejercicioId: 2,
        ejercicioNombre: 'Press de banca',
        combinadoConAnterior: true,
        series: [1, 2].map((orden) => ({ id: 200 + orden, orden, tipoCarga: 'SIN_CARGA', repeticiones: 10 })),
      },
      // Bloque 2: series distintas en el primer ejercicio -> no muestra vueltas.
      {
        id: 503,
        orden: 3,
        ejercicioId: 1,
        ejercicioNombre: 'SENTADILLA',
        combinadoConAnterior: false,
        series: [
          { id: 301, orden: 1, tipoCarga: 'PORCENTAJE_RM', repeticiones: 4, porcentaje: 70 },
          { id: 302, orden: 2, tipoCarga: 'PORCENTAJE_RM', repeticiones: 4, porcentaje: 75 },
        ],
      },
      {
        id: 504,
        orden: 4,
        ejercicioId: 3,
        ejercicioNombre: 'Salto al cajón',
        combinadoConAnterior: true,
        series: [1, 2].map((orden) => ({ id: 400 + orden, orden, tipoCarga: 'SIN_CARGA', repeticiones: 6 })),
      },
      // Bloque 3: solo 1 serie por ejercicio -> no muestra vueltas.
      {
        id: 505,
        orden: 5,
        ejercicioId: 2,
        ejercicioNombre: 'Press de banca',
        combinadoConAnterior: false,
        series: [{ id: 501, orden: 1, tipoCarga: 'SIN_CARGA', repeticiones: 8 }],
      },
      {
        id: 506,
        orden: 6,
        ejercicioId: 3,
        ejercicioNombre: 'Salto al cajón',
        combinadoConAnterior: true,
        series: [{ id: 601, orden: 1, tipoCarga: 'SIN_CARGA', repeticiones: 8 }],
      },
    ]
    await abrirCon(estado)

    const recuadros = within(dia(1)).getAllByRole('group', { name: 'Ejercicios combinados' })
    expect(recuadros).toHaveLength(3)
    expect(within(recuadros[0]).getByText('2 vueltas')).toBeInTheDocument()
    expect(within(recuadros[1]).queryByText(/vueltas/i)).not.toBeInTheDocument()
    expect(within(recuadros[2]).queryByText(/vueltas/i)).not.toBeInTheDocument()
  })
})

describe('circuitos en la escritura (decisión 153)', () => {
  it('importa Circuito X5 y Circuito (vueltas libres), muestra sus reglas, previsualiza y envía circuito/vueltas', async () => {
    const { recibido, handler } = cambio('put', '/dias/1001/ejercicios')
    await abrirEditor('/plantillas/10', handler)

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })

    await userEvent.click(within(cajon).getByRole('button', { name: '¿Cómo se escribe?' }))
    const reglas = within(cajon).getByRole('note', { name: 'Cómo se escribe' })
    expect(reglas).toHaveTextContent('Circuito X5')
    expect(reglas).toHaveTextContent('Circuito (vueltas libres)')

    const texto = `Circuito X5
SENTADILLA 4x20kg
Press de banca 10

Circuito
Salto al cajón 8`
    const campo = within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' })
    await userEvent.click(campo)
    await userEvent.paste(texto)
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))

    expect(within(cajon).getByText('Circuito · 5 vueltas')).toBeInTheDocument()
    expect(within(cajon).getByText('Circuito · vueltas libres')).toBeInTheDocument()
    expect(within(cajon).getAllByText(/^✓/)).toHaveLength(3)

    await userEvent.click(within(cajon).getByRole('button', { name: 'Guardar' }))
    const asiQueda = within(cajon).getByRole('list', { name: 'Así queda el día' })
    const grupos = within(asiQueda).getAllByRole('group', { name: 'Circuito' })
    expect(grupos).toHaveLength(2)
    expect(within(grupos[0]).getByText('Circuito · 2 ejercicios')).toBeInTheDocument()
    expect(within(grupos[0]).getByText('5 vueltas')).toBeInTheDocument()
    expect(within(grupos[0]).getAllByRole('listitem').map((item) => item.textContent)).toEqual([
      'SENTADILLA1. 4 reps · 20 kg',
      'Press de banca1. 10 reps · sin carga',
    ])
    expect(within(grupos[1]).getByText('Circuito · 1 ejercicio')).toBeInTheDocument()
    expect(within(grupos[1]).getByText('Vueltas libres')).toBeInTheDocument()

    await userEvent.click(within(cajon).getByRole('button', { name: 'Confirmar y guardar' }))
    await waitFor(() => expect(recibido.veces).toBe(1))
    expect(recibido.cuerpo).toEqual({
      ejercicios: [
        {
          ejercicioId: 1,
          combinadoConAnterior: false,
          circuito: true,
          vueltas: 5,
          series: [{ tipoCarga: 'KILOS_FIJOS', repeticiones: 4, kilos: 20 }],
        },
        {
          ejercicioId: 2,
          combinadoConAnterior: true,
          series: [{ tipoCarga: 'SIN_CARGA', repeticiones: 10 }],
        },
        {
          ejercicioId: 3,
          combinadoConAnterior: false,
          circuito: true,
          series: [{ tipoCarga: 'SIN_CARGA', repeticiones: 8 }],
        },
      ],
    })
  })

  it('valida una serie por ejercicio dentro de Circuito X5 y Circuito', async () => {
    await abrirEditor('/plantillas/10')

    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Importar escritura al día 3' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 3' })
    const campo = within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' })
    await userEvent.click(campo)
    await userEvent.paste('Circuito X5\nSENTADILLA 3x5 60%\n\nCircuito\nPress de banca 2x10')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Revisar' }))

    expect(within(cajon).getByText('⚠ Dentro de un Circuito X5 va una serie por renglón')).toBeInTheDocument()
    expect(within(cajon).getByText('⚠ Dentro de un Circuito va una serie por renglón')).toBeInTheDocument()
    expect(within(cajon).getByRole('button', { name: 'Guardar' })).toBeDisabled()
  })

  it('al abrir "Importar escritura" en un día con circuitos los vuelve a escribir como Circuito X5 y Circuito', async () => {
    const conCircuitos = plantilla()
    ;(dias(conCircuitos, 0)[1] as { ejercicios: unknown[] }).ejercicios = [
      {
        id: 501,
        orden: 1,
        ejercicioId: 1,
        ejercicioNombre: 'SENTADILLA',
        combinadoConAnterior: false,
        circuito: true,
        vueltas: 5,
        series: [{ id: 101, orden: 1, tipoCarga: 'KILOS_FIJOS', repeticiones: 4, kilos: 20 }],
      },
      {
        id: 502,
        orden: 2,
        ejercicioId: 2,
        ejercicioNombre: 'Press de banca',
        combinadoConAnterior: true,
        series: [{ id: 201, orden: 1, tipoCarga: 'SIN_CARGA', repeticiones: 10 }],
      },
      {
        id: 503,
        orden: 3,
        ejercicioId: 3,
        ejercicioNombre: 'Salto al cajón',
        combinadoConAnterior: false,
        circuito: true,
        vueltas: null,
        series: [{ id: 301, orden: 1, tipoCarga: 'SIN_CARGA', repeticiones: 8 }],
      },
    ]
    await abrirCon(conCircuitos)

    await userEvent.click(within(dia(1)).getByRole('button', { name: 'Importar escritura al día 1' }))
    const cajon = await screen.findByRole('dialog', { name: 'Importar escritura · Día 1' })
    expect(within(cajon).getByRole('textbox', { name: 'Un ejercicio por renglón' })).toHaveValue(`Circuito X5
SENTADILLA 4x20kg
Press de banca 10

Circuito
Salto al cajón 8`)
  })
})

describe('circuitos en el editor (decisión 153)', () => {
  it('"+ Circuito" crea circuitos con vueltas fijas y libres, valida 1 serie, agrega al circuito y muestra su recuadro', async () => {
    const estado = plantilla()
    let proximoId = 6000
    const ordenados = (
      lista: NonNullable<NonNullable<NonNullable<typeof estado.semanas>[0]['dias']>[0]['ejercicios']>,
    ) => lista.map((e, i) => ({ ...e, orden: i + 1 }))
    const nombres: Record<number, string> = { 1: 'SENTADILLA', 2: 'Press de banca', 3: 'Salto al cajón' }

    const elegir = async (cajon: HTMLElement, nombre: string) => {
      const combo = within(cajon).getByRole('combobox', { name: 'Ejercicio' })
      await userEvent.click(combo)
      await userEvent.type(combo, `${nombre}{Enter}`)
    }
    const menuDeBoton = async (boton: HTMLElement) => {
      await userEvent.click(boton)
      const menu = await waitFor(() => {
        const id = boton.getAttribute('aria-controls')
        const el = id ? document.getElementById(id) : null
        expect(el).not.toBeNull()
        return el!
      })
      return menu
    }

    const recibidos: { ruta: string; cuerpo: unknown }[] = []
    servidor.use(
      sesionDeEntrenador,
      catalogo,
      http.get('/api/plantillas/10', () => HttpResponse.json(estado)),
      http.post('/api/plantillas/10/dias/1001/ejercicios', async ({ request }) => {
        const cuerpo = (await request.json()) as {
          ejercicioId: number
          combinadoConAnterior?: boolean
          circuito?: boolean
          vueltas?: number
          series: { tipoCarga: 'PORCENTAJE_RM' | 'KILOS_FIJOS' | 'SIN_CARGA'; repeticiones?: number; segundos?: number; kilos?: number }[]
        }
        recibidos.push({ ruta: 'agregarEjercicio', cuerpo })
        const dia3 = dias(estado, 0)[0]
        const nuevo = {
          id: ++proximoId,
          orden: (dia3.ejercicios?.length ?? 0) + 1,
          ejercicioId: cuerpo.ejercicioId,
          ejercicioNombre: nombres[cuerpo.ejercicioId],
          combinadoConAnterior: (dia3.ejercicios?.length ?? 0) > 0 && Boolean(cuerpo.combinadoConAnterior),
          circuito: Boolean(cuerpo.circuito),
          vueltas: cuerpo.vueltas,
          series: cuerpo.series.map((s, i) => ({ id: proximoId * 10 + i, orden: i + 1, ...s })),
        }
        dia3.ejercicios = ordenados([...(dia3.ejercicios ?? []), nuevo])
        return HttpResponse.json(estado, { status: 201 })
      }),
      http.post('/api/plantillas/10/ejercicios/:ejId/bloque', async ({ params, request }) => {
        const refId = Number(params.ejId)
        const cuerpo = (await request.json()) as {
          ejercicioId: number
          series: { tipoCarga: 'PORCENTAJE_RM' | 'KILOS_FIJOS' | 'SIN_CARGA'; repeticiones?: number; kilos?: number }[]
        }
        recibidos.push({ ruta: `alBloque:${refId}`, cuerpo })
        const lista = [...(dias(estado, 0)[0].ejercicios ?? [])]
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
          series: cuerpo.series.map((s, i) => ({ id: proximoId * 10 + i, orden: i + 1, ...s })),
        }
        lista.splice(fin + 1, 0, nuevo)
        dias(estado, 0)[0].ejercicios = ordenados(lista)
        return HttpResponse.json(estado, { status: 201 })
      }),
    )

    renderizar('/plantillas/10')
    await screen.findByRole('heading', { name: 'Fuerza A' })

    // 1. "+ Circuito" con vueltas fijas: valida vueltas y 1 sola serie por ejercicio (escrito y controles).
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un circuito al día 3' }))
    let cajon = await screen.findByRole('dialog', { name: 'Nuevo circuito' })
    await elegir(cajon, 'SENTADILLA')
    await userEvent.type(within(cajon).getByLabelText(/^Series/), '3x5 60%')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Terminar circuito' }))
    expect(within(cajon).getByText('Ingresá un número entero mayor que 0')).toBeInTheDocument()
    expect(within(cajon).getByText('Cada ejercicio de un circuito lleva una sola serie')).toBeInTheDocument()
    expect(recibidos).toHaveLength(0)

    await userEvent.type(within(cajon).getByLabelText(/Cantidad de vueltas/), '5')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Usar los controles' }))
    expect(within(cajon).queryByLabelText(/Series ×/)).not.toBeInTheDocument()
    await userEvent.type(within(cajon).getByLabelText(/Repeticiones/), '8')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Kilos fijos' }))
    await userEvent.type(within(cajon).getByRole('textbox', { name: /Kilos/ }), '20')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Agregar y seguir' }))

    expect(await within(cajon).findByText('Ejercicios en el circuito: 1 · 5 vueltas')).toBeInTheDocument()
    expect(within(cajon).queryByLabelText(/Cantidad de vueltas/)).not.toBeInTheDocument()
    expect(recibidos[0]).toEqual({
      ruta: 'agregarEjercicio',
      cuerpo: {
        ejercicioId: 1,
        combinadoConAnterior: false,
        circuito: true,
        vueltas: 5,
        series: [{ tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 20 }],
      },
    })

    await elegir(cajon, 'Press de banca')
    await userEvent.type(within(cajon).getByLabelText(/Repeticiones/), '10')
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Sin carga' }))
    await userEvent.click(within(cajon).getByRole('button', { name: 'Terminar circuito' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Nuevo circuito' })).not.toBeInTheDocument())
    expect(recibidos[1]).toEqual({
      ruta: 'agregarEjercicio',
      cuerpo: {
        ejercicioId: 2,
        combinadoConAnterior: true,
        series: [{ tipoCarga: 'SIN_CARGA', repeticiones: 10 }],
      },
    })

    const circuitos = () => within(dia(3)).getAllByRole('group', { name: 'Circuito' })
    expect(circuitos()).toHaveLength(1)
    expect(within(circuitos()[0]).getByText('Circuito · 2 ejercicios')).toBeInTheDocument()
    expect(within(circuitos()[0]).getByText('5 vueltas')).toBeInTheDocument()
    // Dentro de un circuito no hay "+ Serie" ni "+ Varias", y "Editar series" valida 1 sola serie.
    expect(within(circuitos()[0]).queryByRole('button', { name: /\+ Serie/i })).not.toBeInTheDocument()
    expect(within(circuitos()[0]).queryByRole('button', { name: /\+ Varias/i })).not.toBeInTheDocument()
    await userEvent.click(within(circuitos()[0]).getByRole('button', { name: 'Editar las series de Press de banca' }))
    const cajonEditar = await screen.findByRole('dialog', { name: 'Series de Press de banca' })
    await userEvent.clear(within(cajonEditar).getByLabelText(/^Series/))
    await userEvent.type(within(cajonEditar).getByLabelText(/^Series/), '2x10{Enter}')
    expect(within(cajonEditar).getByText('Cada ejercicio de un circuito lleva una sola serie')).toBeInTheDocument()
    await userEvent.click(within(cajonEditar).getByRole('button', { name: 'Cancelar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Series de Press de banca' })).not.toBeInTheDocument())

    // 2. "+ Circuito" con vueltas libres y 1 ejercicio (modo escrito).
    await userEvent.click(within(dia(3)).getByRole('button', { name: 'Agregar un circuito al día 3' }))
    cajon = await screen.findByRole('dialog', { name: 'Nuevo circuito' })
    await userEvent.click(within(cajon).getByRole('radio', { name: 'Vueltas libres' }))
    expect(within(cajon).queryByLabelText(/Cantidad de vueltas/)).not.toBeInTheDocument()
    await userEvent.click(within(cajon).getByRole('button', { name: 'Escribir las series' }))
    await elegir(cajon, 'Salto al cajón')
    await userEvent.type(within(cajon).getByLabelText(/^Series/), '30s')
    await userEvent.click(within(cajon).getByRole('button', { name: 'Terminar circuito' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Nuevo circuito' })).not.toBeInTheDocument())

    expect(recibidos[2]).toEqual({
      ruta: 'agregarEjercicio',
      cuerpo: {
        ejercicioId: 3,
        combinadoConAnterior: false,
        circuito: true,
        series: [{ tipoCarga: 'SIN_CARGA', segundos: 30 }],
      },
    })
    expect(circuitos()).toHaveLength(2)
    expect(within(circuitos()[1]).getByText('Circuito · 1 ejercicio')).toBeInTheDocument()
    expect(within(circuitos()[1]).getByText('Vueltas libres')).toBeInTheDocument()

    // Un circuito de 1 ejercicio no ofrece "Unir con el de arriba".
    const menuSalto = await menuDeBoton(within(circuitos()[1]).getByRole('button', { name: 'Acciones de Salto al cajón' }))
    expect(within(menuSalto).queryByRole('menuitem', { name: 'Unir con el de arriba', hidden: true })).not.toBeInTheDocument()
    await userEvent.keyboard('{Escape}')

    // 3. "+ Ejercicio al circuito" valida 1 serie y agrega al circuito existente.
    await userEvent.click(within(circuitos()[1]).getByRole('button', { name: '+ Ejercicio al circuito' }))
    const cajonAlCircuito = await screen.findByRole('dialog', { name: 'Agregar ejercicio al circuito' })
    await elegir(cajonAlCircuito, 'Press de banca')
    await userEvent.type(within(cajonAlCircuito).getByLabelText(/^Series/), '2x8')
    await userEvent.click(within(cajonAlCircuito).getByRole('button', { name: 'Agregar' }))
    expect(within(cajonAlCircuito).getByText('Cada ejercicio de un circuito lleva una sola serie')).toBeInTheDocument()
    await userEvent.clear(within(cajonAlCircuito).getByLabelText(/^Series/))
    await userEvent.type(within(cajonAlCircuito).getByLabelText(/^Series/), '8x15kg')
    await userEvent.click(within(cajonAlCircuito).getByRole('button', { name: 'Agregar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Agregar ejercicio al circuito' })).not.toBeInTheDocument())
    expect(within(circuitos()[1]).getByText('Circuito · 2 ejercicios')).toBeInTheDocument()
    expect(recibidos[3]).toEqual({
      ruta: 'alBloque:6003',
      cuerpo: { ejercicioId: 2, series: [{ tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 15 }] },
    })
  }, 15000)

  it('"Cambiar vueltas" y "Deshacer circuito" en el menú del bloque actualizan y desarman el circuito', async () => {
    const estado = plantilla()
    dias(estado, 0)[1].ejercicios = [
      {
        id: 501,
        orden: 1,
        ejercicioId: 1,
        ejercicioNombre: 'SENTADILLA',
        combinadoConAnterior: false,
        circuito: true,
        vueltas: 5,
        series: [{ id: 101, orden: 1, tipoCarga: 'KILOS_FIJOS', repeticiones: 8, kilos: 40 }],
      },
      {
        id: 502,
        orden: 2,
        ejercicioId: 2,
        ejercicioNombre: 'Press de banca',
        combinadoConAnterior: true,
        series: [{ id: 201, orden: 1, tipoCarga: 'SIN_CARGA', repeticiones: 10 }],
      },
    ]

    const vueltasEnviadas: unknown[] = []
    let deshechos = 0
    servidor.use(
      sesionDeEntrenador,
      catalogo,
      http.get('/api/plantillas/10', () => HttpResponse.json(estado)),
      http.patch('/api/plantillas/10/ejercicios/501/circuito/vueltas', async ({ request }) => {
        const cuerpo = (await request.json()) as { vueltas?: number }
        vueltasEnviadas.push(cuerpo)
        dias(estado, 0)[1].ejercicios![0].vueltas = cuerpo.vueltas
        return HttpResponse.json(estado)
      }),
      http.post('/api/plantillas/10/ejercicios/501/circuito/deshacer', () => {
        deshechos++
        for (const e of dias(estado, 0)[1].ejercicios!) {
          e.combinadoConAnterior = false
          e.circuito = false
          e.vueltas = undefined
        }
        return HttpResponse.json(estado)
      }),
    )

    renderizar('/plantillas/10')
    await screen.findByRole('heading', { name: 'Fuerza A' })

    const recuadro = () => within(dia(1)).getByRole('group', { name: 'Circuito' })
    expect(within(recuadro()).getByText('5 vueltas')).toBeInTheDocument()

    // Pasar de 5 vueltas a vueltas libres.
    await userEvent.click(within(recuadro()).getByRole('button', { name: 'Acciones del bloque' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Cambiar vueltas', hidden: true }))
    let modal = await screen.findByRole('dialog', { name: 'Cambiar vueltas' })
    expect(within(modal).getByLabelText(/Cantidad de vueltas/)).toHaveValue('5')
    await userEvent.click(within(modal).getByRole('radio', { name: 'Vueltas libres' }))
    await userEvent.click(within(modal).getByRole('button', { name: 'Guardar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Cambiar vueltas' })).not.toBeInTheDocument())
    expect(vueltasEnviadas[0]).toEqual({})
    expect(within(recuadro()).getByText('Vueltas libres')).toBeInTheDocument()

    // Volver de vueltas libres a 4 vueltas.
    await userEvent.click(within(recuadro()).getByRole('button', { name: 'Acciones del bloque' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Cambiar vueltas', hidden: true }))
    modal = await screen.findByRole('dialog', { name: 'Cambiar vueltas' })
    expect(within(modal).getByRole('radio', { name: 'Vueltas libres' })).toBeChecked()
    await userEvent.click(within(modal).getByRole('radio', { name: 'Vueltas fijas' }))
    await userEvent.type(within(modal).getByLabelText(/Cantidad de vueltas/), '4')
    await userEvent.click(within(modal).getByRole('button', { name: 'Guardar' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Cambiar vueltas' })).not.toBeInTheDocument())
    expect(vueltasEnviadas[1]).toEqual({ vueltas: 4 })
    expect(within(recuadro()).getByText('4 vueltas')).toBeInTheDocument()

    // Deshacer circuito sin confirmación.
    await userEvent.click(within(recuadro()).getByRole('button', { name: 'Acciones del bloque' }))
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Deshacer circuito', hidden: true }))
    await waitFor(() => expect(within(dia(1)).queryByRole('group', { name: 'Circuito' })).not.toBeInTheDocument())
    expect(deshechos).toBe(1)
    expect(within(dia(1)).getByRole('listitem', { name: 'SENTADILLA' })).toBeInTheDocument()
    expect(within(dia(1)).getByRole('listitem', { name: 'Press de banca' })).toBeInTheDocument()
  })
})
