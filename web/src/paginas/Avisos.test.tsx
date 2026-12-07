import { MantineProvider } from '@mantine/core'
import { Notifications, notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { createMemoryRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { borrarToken } from '../api/sesion'
import { rutas } from '../rutas'
import { servidor } from '../test/setup'

function token(payload: Record<string, unknown>): string {
  const base64Url = (texto: string) =>
    btoa(texto).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
  return `${base64Url('{"alg":"HS256"}')}.${base64Url(JSON.stringify(payload))}.firma`
}

function sesionDe(rol: 'ENTRENADOR' | 'JUGADOR') {
  return http.post('/api/auth/refresh', () =>
    HttpResponse.json({ accessToken: token({ sub: '3', rol }), tipo: 'Bearer', expiraEn: 900 }),
  )
}

function renderizar(ruta = '/avisos') {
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

// Un celular simulado: Notification, PushManager y el service worker en window/navigator.
interface Celular {
  permiso: NotificationPermission
  pedirPermiso: ReturnType<typeof vi.fn>
  subscribe: ReturnType<typeof vi.fn>
  suscripcion: { current: unknown }
}

function suscripcionFalsa() {
  return {
    endpoint: 'https://push.ejemplo/abc',
    toJSON: () => ({ endpoint: 'https://push.ejemplo/abc', keys: { p256dh: 'clave-p256', auth: 'clave-auth' } }),
    unsubscribe: vi.fn(async () => true),
  }
}

function instalarCelular(opciones: {
  permiso?: NotificationPermission
  permisoAlPedir?: NotificationPermission
  conSuscripcion?: boolean
}): Celular {
  const suscripcion: { current: unknown } = { current: opciones.conSuscripcion ? suscripcionFalsa() : null }
  const subscribe = vi.fn(async () => {
    suscripcion.current = suscripcionFalsa()
    return suscripcion.current
  })
  const registro = { pushManager: { getSubscription: vi.fn(async () => suscripcion.current), subscribe } }
  const pedirPermiso = vi.fn(async () => opciones.permisoAlPedir ?? 'granted')
  vi.stubGlobal('Notification', { permission: opciones.permiso ?? 'default', requestPermission: pedirPermiso })
  vi.stubGlobal('PushManager', class {})
  Object.defineProperty(navigator, 'serviceWorker', {
    configurable: true,
    value: {
      getRegistration: vi.fn(async () => registro),
      register: vi.fn(async () => registro),
      ready: Promise.resolve(registro),
    },
  })
  return { permiso: opciones.permiso ?? 'default', pedirPermiso, subscribe, suscripcion }
}

const PREFERENCIAS_ENTRENADOR = {
  tipos: [
    { tipo: 'ENTRENAMIENTO_EMPEZADO', activo: true },
    { tipo: 'DIA_TERMINADO', activo: true },
    { tipo: 'RM_NUEVO', activo: false },
    { tipo: 'CLIP_SUBIDO', activo: true },
    { tipo: 'COMENTARIO', activo: true },
    { tipo: 'DOLOR_ALTO', activo: true },
  ],
}

const PREFERENCIAS_JUGADOR = {
  tipos: [
    { tipo: 'CLIP_COMENTADO', activo: true },
    { tipo: 'PLAN_ASIGNADO', activo: true },
  ],
}

function servidorBase(opciones: { clave?: string | null; preferencias?: unknown; avisos?: unknown[] } = {}) {
  servidor.use(
    http.get('/api/push/clave-publica', () =>
      HttpResponse.json({ clavePublica: opciones.clave === undefined ? 'AQID' : opciones.clave }),
    ),
    http.get('/api/yo/preferencias-avisos', () => HttpResponse.json(opciones.preferencias ?? PREFERENCIAS_ENTRENADOR)),
    http.get('/api/yo/avisos', () => HttpResponse.json(opciones.avisos ?? [])),
  )
}

afterEach(() => {
  borrarToken()
  notifications.clean()
  vi.unstubAllGlobals()
  Reflect.deleteProperty(navigator, 'serviceWorker')
  Reflect.deleteProperty(navigator, 'userAgent')
  Reflect.deleteProperty(navigator, 'standalone')
})

describe('Avisos: este celular', () => {
  it('sin soporte de push dice que el navegador no lo permite', async () => {
    servidor.use(sesionDe('ENTRENADOR'))
    servidorBase()
    renderizar()

    expect(await screen.findByText('Este navegador no permite avisos en el celular.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Activar avisos en este celular' })).not.toBeInTheDocument()
  })

  it('en un iPhone sin instalar explica cómo agregar la app a inicio, aun sin soporte', async () => {
    Object.defineProperty(navigator, 'userAgent', {
      configurable: true,
      value: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X)',
    })
    servidor.use(sesionDe('JUGADOR'))
    servidorBase({ preferencias: PREFERENCIAS_JUGADOR })
    renderizar()

    expect(await screen.findByText(/Compartir → Agregar a inicio/)).toBeInTheDocument()
    expect(screen.queryByText('Este navegador no permite avisos en el celular.')).not.toBeInTheDocument()
  })

  it('un iPhone con la app instalada sigue con el flujo normal', async () => {
    Object.defineProperty(navigator, 'userAgent', { configurable: true, value: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_0)' })
    Object.defineProperty(navigator, 'standalone', { configurable: true, value: true })
    instalarCelular({})
    servidor.use(sesionDe('JUGADOR'))
    servidorBase({ preferencias: PREFERENCIAS_JUGADOR })
    renderizar()

    expect(await screen.findByRole('button', { name: 'Activar avisos en este celular' })).toBeInTheDocument()
  })

  it('sin claves en el servidor avisa que no están configurados', async () => {
    instalarCelular({})
    servidor.use(sesionDe('ENTRENADOR'))
    servidorBase({ clave: null })
    renderizar()

    expect(await screen.findByText('Los avisos no están configurados en el servidor.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Activar avisos en este celular' })).not.toBeInTheDocument()
  })

  it('con el permiso bloqueado lo explica y no ofrece activar', async () => {
    instalarCelular({ permiso: 'denied' })
    servidor.use(sesionDe('ENTRENADOR'))
    servidorBase()
    renderizar()

    expect(await screen.findByText(/El navegador bloqueó los avisos/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Activar avisos en este celular' })).not.toBeInTheDocument()
  })

  it('con permiso y suscripción muestra "activados" y el aviso de prueba', async () => {
    instalarCelular({ permiso: 'granted', conSuscripcion: true })
    servidor.use(sesionDe('ENTRENADOR'))
    servidorBase()
    renderizar()

    expect(await screen.findByText('Los avisos están activados en este celular.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Mandar aviso de prueba' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Activar avisos en este celular' })).not.toBeInTheDocument()
  })

  it('con permiso pero sin suscripción lo ve desactivado', async () => {
    instalarCelular({ permiso: 'granted', conSuscripcion: false })
    servidor.use(sesionDe('ENTRENADOR'))
    servidorBase()
    renderizar()

    expect(await screen.findByText('Los avisos están desactivados en este celular.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Activar avisos en este celular' })).toBeInTheDocument()
  })

  it('activar pide el permiso, suscribe con la clave pública y manda la suscripción', async () => {
    const celular = instalarCelular({})
    let cuerpo: unknown = null
    servidor.use(
      sesionDe('ENTRENADOR'),
      http.post('/api/yo/suscripciones-push', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json({ id: 1, endpoint: 'https://push.ejemplo/abc' }, { status: 201 })
      }),
    )
    servidorBase()
    renderizar()

    await userEvent.click(await screen.findByRole('button', { name: 'Activar avisos en este celular' }))

    expect(await screen.findByText('Los avisos están activados en este celular.')).toBeInTheDocument()
    expect(celular.pedirPermiso).toHaveBeenCalledTimes(1)
    expect(celular.subscribe).toHaveBeenCalledTimes(1)
    const opciones = celular.subscribe.mock.calls[0][0] as { userVisibleOnly: boolean; applicationServerKey: Uint8Array }
    expect(opciones.userVisibleOnly).toBe(true)
    expect(Array.from(opciones.applicationServerKey)).toEqual([1, 2, 3])
    expect(cuerpo).toEqual({ endpoint: 'https://push.ejemplo/abc', p256dh: 'clave-p256', auth: 'clave-auth' })
  })

  it('si el usuario rechaza el permiso queda bloqueado y no suscribe', async () => {
    const celular = instalarCelular({ permisoAlPedir: 'denied' })
    servidor.use(sesionDe('ENTRENADOR'))
    servidorBase()
    renderizar()

    await userEvent.click(await screen.findByRole('button', { name: 'Activar avisos en este celular' }))

    expect(await screen.findByText(/El navegador bloqueó los avisos/)).toBeInTheDocument()
    expect(celular.subscribe).not.toHaveBeenCalled()
  })

  it('si falla al activar muestra el error', async () => {
    instalarCelular({})
    servidor.use(
      sesionDe('ENTRENADOR'),
      http.post('/api/yo/suscripciones-push', () =>
        HttpResponse.json({ title: 'Bad Request', status: 400, detail: 'Suscripción inválida' }, { status: 400 }),
      ),
    )
    servidorBase()
    renderizar()

    await userEvent.click(await screen.findByRole('button', { name: 'Activar avisos en este celular' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Suscripción inválida')
  })

  it('el aviso de prueba muestra cuántos se mandaron', async () => {
    instalarCelular({ permiso: 'granted', conSuscripcion: true })
    servidor.use(
      sesionDe('ENTRENADOR'),
      http.post('/api/yo/suscripciones-push/prueba', () => HttpResponse.json({ enviadas: 1 })),
    )
    servidorBase()
    renderizar()

    await userEvent.click(await screen.findByRole('button', { name: 'Mandar aviso de prueba' }))

    expect(await screen.findByText('Aviso de prueba enviado a 1 celular(es).')).toBeInTheDocument()
  })

  it('el aviso de prueba con 409 muestra el detalle del servidor', async () => {
    instalarCelular({ permiso: 'granted', conSuscripcion: true })
    servidor.use(
      sesionDe('ENTRENADOR'),
      http.post('/api/yo/suscripciones-push/prueba', () =>
        HttpResponse.json(
          { title: 'Conflict', status: 409, detail: 'Los avisos push no están configurados en el servidor' },
          { status: 409 },
        ),
      ),
    )
    servidorBase()
    renderizar()

    await userEvent.click(await screen.findByRole('button', { name: 'Mandar aviso de prueba' }))

    expect(await screen.findByText('Los avisos push no están configurados en el servidor')).toBeInTheDocument()
  })
})

describe('Avisos: interruptores', () => {
  it('el entrenador ve seis interruptores y el PUT lleva los apagados resultantes', async () => {
    let cuerpo: unknown = null
    servidor.use(
      sesionDe('ENTRENADOR'),
      http.put('/api/yo/preferencias-avisos', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json({
          tipos: PREFERENCIAS_ENTRENADOR.tipos.map((p) =>
            p.tipo === 'DIA_TERMINADO' || p.tipo === 'RM_NUEVO' ? { ...p, activo: false } : p,
          ),
        })
      }),
    )
    servidorBase()
    renderizar()

    const interruptores = await screen.findAllByRole('switch')
    expect(interruptores.map((i) => i.getAttribute('aria-label') ?? (i as HTMLInputElement).labels?.[0]?.textContent)).toEqual([
      'Empezó a entrenar',
      'Terminó el día',
      'RM nuevo',
      'Video subido',
      'Comentario del día',
      'Dolor alto',
    ])
    expect(screen.getByRole('switch', { name: 'RM nuevo' })).not.toBeChecked()

    await userEvent.click(screen.getByRole('switch', { name: 'Terminó el día' }))

    await waitFor(() => expect(screen.getByRole('switch', { name: 'Terminó el día' })).not.toBeChecked())
    expect(cuerpo).toEqual({ apagados: ['DIA_TERMINADO', 'RM_NUEVO'] })
  })

  it('apagar "Dolor alto" lo suma a los apagados', async () => {
    let cuerpo: unknown = null
    servidor.use(
      sesionDe('ENTRENADOR'),
      http.put('/api/yo/preferencias-avisos', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json({
          tipos: PREFERENCIAS_ENTRENADOR.tipos.map((p) =>
            p.tipo === 'DOLOR_ALTO' ? { ...p, activo: false } : p,
          ),
        })
      }),
    )
    servidorBase()
    renderizar()

    await userEvent.click(await screen.findByRole('switch', { name: 'Dolor alto' }))

    await waitFor(() => expect(cuerpo).toEqual({ apagados: ['RM_NUEVO', 'DOLOR_ALTO'] }))
  })

  it('volver a prender un tipo lo saca de los apagados', async () => {
    let cuerpo: unknown = null
    servidor.use(
      sesionDe('ENTRENADOR'),
      http.put('/api/yo/preferencias-avisos', async ({ request }) => {
        cuerpo = await request.json()
        return HttpResponse.json({ tipos: PREFERENCIAS_ENTRENADOR.tipos.map((p) => ({ ...p, activo: true })) })
      }),
    )
    servidorBase()
    renderizar()

    await userEvent.click(await screen.findByRole('switch', { name: 'RM nuevo' }))

    await waitFor(() => expect(cuerpo).toEqual({ apagados: [] }))
    await waitFor(() => expect(screen.getByRole('switch', { name: 'RM nuevo' })).toBeChecked())
  })

  it('el jugador ve dos interruptores', async () => {
    servidor.use(sesionDe('JUGADOR'))
    servidorBase({ preferencias: PREFERENCIAS_JUGADOR })
    renderizar()

    expect(await screen.findByRole('switch', { name: 'Comentario en tu video' })).toBeChecked()
    expect(screen.getByRole('switch', { name: 'Plan nuevo' })).toBeChecked()
    expect(screen.getAllByRole('switch')).toHaveLength(2)
  })
})

describe('Avisos: lista', () => {
  const AVISOS_ENTRENADOR = [
    {
      id: 1,
      tipo: 'DIA_TERMINADO',
      jugadorId: 10,
      jugadorNombre: 'Ana Pérez',
      planId: 100,
      diaId: 1002,
      creadoEn: '2026-12-07T10:00:00Z',
    },
    {
      id: 2,
      tipo: 'RM_NUEVO',
      jugadorId: 10,
      jugadorNombre: 'Ana Pérez',
      ejercicioId: 50,
      ejercicioNombre: 'Sentadilla',
      creadoEn: '2026-12-07T09:00:00Z',
      leidoEn: '2026-12-07T09:30:00Z',
    },
    { id: 3, tipo: 'CLIP_SUBIDO', jugadorId: 11, jugadorNombre: 'Luis Gómez', clipId: 7, creadoEn: '2026-12-06T09:00:00Z' },
    {
      id: 4,
      tipo: 'COMENTARIO',
      jugadorId: 11,
      jugadorNombre: 'Luis Gómez',
      planId: 101,
      diaId: 2001,
      creadoEn: '2026-12-06T08:00:00Z',
    },
    {
      id: 5,
      tipo: 'ENTRENAMIENTO_EMPEZADO',
      jugadorId: 12,
      jugadorNombre: 'Eva Ruiz',
      planId: 102,
      diaId: 3001,
      creadoEn: '2026-12-06T07:00:00Z',
    },
  ]

  it('sin avisos dice que no hay', async () => {
    servidor.use(sesionDe('ENTRENADOR'))
    servidorBase()
    renderizar()

    expect(await screen.findByText('No tenés avisos.')).toBeInTheDocument()
  })

  it('el entrenador ve cada aviso con su texto y un link al caso', async () => {
    servidor.use(sesionDe('ENTRENADOR'))
    servidorBase({ avisos: AVISOS_ENTRENADOR })
    renderizar()

    const items = await screen.findAllByRole('listitem')
    expect(items).toHaveLength(5)
    const hrefs = items.map((item) => [
      within(item).getByText(/Ana|Luis|Eva/).textContent,
      within(item).getByRole('link', { name: 'Ver' }).getAttribute('href'),
    ])
    expect(hrefs).toEqual([
      ['Ana Pérez terminó el día', '/jugadores/10/plan?plan=100&dia=1002'],
      ['Ana Pérez tiene un RM nuevo en Sentadilla', '/jugadores/10/rm'],
      ['Luis Gómez subió un video', '/jugadores/11/videos'],
      ['Luis Gómez dejó un comentario', '/jugadores/11/plan?plan=101&dia=2001'],
      ['Eva Ruiz empezó a entrenar', '/jugadores/12/plan?plan=102&dia=3001'],
    ])
  })

  it('el jugador ve sus avisos con links a /videos y /plan', async () => {
    servidor.use(sesionDe('JUGADOR'))
    servidorBase({
      preferencias: PREFERENCIAS_JUGADOR,
      avisos: [
        { id: 8, tipo: 'CLIP_COMENTADO', jugadorId: 3, jugadorNombre: 'Yo', clipId: 7, creadoEn: '2026-12-07T10:00:00Z' },
        { id: 9, tipo: 'PLAN_ASIGNADO', jugadorId: 3, jugadorNombre: 'Yo', planId: 100, creadoEn: '2026-12-07T09:00:00Z' },
      ],
    })
    renderizar()

    const items = await screen.findAllByRole('listitem')
    expect(within(items[0]).getByText('Tu entrenador comentó tu video')).toBeInTheDocument()
    expect(within(items[0]).getByRole('link', { name: 'Ver' })).toHaveAttribute('href', '/videos')
    expect(within(items[1]).getByText('Tenés un plan nuevo')).toBeInTheDocument()
    expect(within(items[1]).getByRole('link', { name: 'Ver' })).toHaveAttribute('href', '/plan')
  })

  it('un día sin plan o día en el aviso lleva al plan del jugador', async () => {
    servidor.use(sesionDe('ENTRENADOR'))
    servidorBase({
      avisos: [{ id: 6, tipo: 'DIA_TERMINADO', jugadorId: 10, jugadorNombre: 'Ana Pérez', creadoEn: '2026-12-07T10:00:00Z' }],
    })
    renderizar()

    expect(await screen.findByRole('link', { name: 'Ver' })).toHaveAttribute('href', '/jugadores/10/plan')
  })

  it('"Leído" marca el aviso y los leídos no tienen el botón', async () => {
    const leidos: string[] = []
    let marcado = false
    servidor.use(
      sesionDe('ENTRENADOR'),
      http.get('/api/yo/avisos', () =>
        HttpResponse.json(
          AVISOS_ENTRENADOR.slice(0, 2).map((a) =>
            a.id === 1 && marcado ? { ...a, leidoEn: '2026-12-07T11:00:00Z' } : a,
          ),
        ),
      ),
      http.post('/api/yo/avisos/:id/leido', ({ params }) => {
        leidos.push(String(params.id))
        marcado = true
        return HttpResponse.json({ ...AVISOS_ENTRENADOR[0], leidoEn: '2026-12-07T11:00:00Z' })
      }),
    )
    servidor.use(
      http.get('/api/push/clave-publica', () => HttpResponse.json({ clavePublica: 'AQID' })),
      http.get('/api/yo/preferencias-avisos', () => HttpResponse.json(PREFERENCIAS_ENTRENADOR)),
    )
    renderizar()

    const items = await screen.findAllByRole('listitem')
    expect(within(items[0]).getByRole('button', { name: 'Leído' })).toBeInTheDocument()
    expect(within(items[1]).queryByRole('button', { name: 'Leído' })).not.toBeInTheDocument()

    await userEvent.click(within(items[0]).getByRole('button', { name: 'Leído' }))

    await waitFor(() => expect(screen.queryByRole('button', { name: 'Leído' })).not.toBeInTheDocument())
    expect(leidos).toEqual(['1'])
  })
})
