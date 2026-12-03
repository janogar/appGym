import { MantineProvider } from '@mantine/core'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { MemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { MAXIMO_CLIP_BYTES, subirClipConProgreso } from '../api/subidaClip'
import { ContextoSesion, type EstadoSesion } from '../sesion/contexto'
import { servidor } from '../test/setup'
import { VistaPlan } from './Plan'

const HOY = '2026-12-01'

function planBase() {
  return {
    id: 5,
    jugadorId: 10,
    plantillaId: 1,
    nombre: 'Fuerza',
    fechaInicio: HOY,
    activo: true,
    asignadoEn: '2026-11-30T12:00:00Z',
    semanas: [
      {
        id: 1,
        numero: 1,
        dias: [
          {
            id: 20,
            numero: 1,
            nombre: 'Día 1',
            fechaOriginal: HOY,
            fechaActual: HOY,
            movidoPorEntrenador: false,
            ejercicios: [
              {
                id: 30,
                orden: 1,
                ejercicioId: 1,
                ejercicioNombre: 'Sentadilla',
                combinadoConAnterior: false,
                series: [
                  {
                    id: 40,
                    orden: 1,
                    tipoCarga: 'KILOS_FIJOS' as const,
                    repeticiones: 5,
                    kilos: 100,
                    hecha: false,
                  },
                ],
              },
            ],
          },
        ],
      },
    ],
  }
}

function sesionDe(rol: 'JUGADOR' | 'ENTRENADOR'): EstadoSesion {
  return {
    estado: 'con-sesion',
    usuario: {
      id: rol === 'JUGADOR' ? 10 : 2,
      rol,
      debeCambiarPassword: false,
    },
  }
}

function montarPlan({
  rol = 'JUGADOR',
  usaClips = true,
  soloLectura = false,
}: {
  rol?: 'JUGADOR' | 'ENTRENADOR'
  usaClips?: boolean
  soloLectura?: boolean
} = {}) {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  render(
    <MantineProvider>
      <QueryClientProvider client={queryClient}>
        <ContextoSesion.Provider value={{ sesion: sesionDe(rol), entrar: () => {}, salir: async () => {} }}>
          <MemoryRouter initialEntries={['/?dia=20']}>
            <VistaPlan plan={planBase()} jugadorId={10} usaClips={usaClips} soloLectura={soloLectura} />
          </MemoryRouter>
        </ContextoSesion.Provider>
      </QueryClientProvider>
    </MantineProvider>,
  )
}

describe('Clips de técnica en el plan', () => {
  beforeEach(() => {
    vi.useFakeTimers({ shouldAdvanceTime: true, toFake: ['Date'] })
    vi.setSystemTime(new Date(`${HOY}T15:00:00Z`))
  })

  it('el jugador con clips activos ve el botón de subir y rechaza archivos mayores a 100 MB', async () => {
    const user = userEvent.setup()
    servidor.use(http.get('/api/jugadores/10/planes/5/clips', () => HttpResponse.json([])))

    montarPlan({ usaClips: true })

    await user.click(screen.getByRole('button', { name: 'Sentadilla' }))
    await user.click(screen.getByRole('button', { name: 'Serie 1 de Sentadilla' }))
    expect(await screen.findByRole('button', { name: 'Subir clip (hasta 30 s)' })).toBeInTheDocument()

    const archivoGrande = new File(['x'], 'grande.mp4', { type: 'video/mp4' })
    Object.defineProperty(archivoGrande, 'size', { value: MAXIMO_CLIP_BYTES + 1 })
    const input = document.querySelector('input[type="file"]') as HTMLInputElement
    await user.upload(input, archivoGrande)

    expect(await screen.findByRole('alert')).toHaveTextContent('El clip no puede pesar más de 100 MB.')
  })

  it('muestra el clip en la serie, reproduce con enlace firmado y permite borrar al jugador', async () => {
    const user = userEvent.setup()
    let clips = [
      {
        id: 7,
        serieId: 40,
        duracionSegundos: 14,
        tamanoBytes: 3 * 1024 * 1024,
        creadoEn: '2026-12-01T14:00:00Z',
        comentario: 'Buen descenso',
        comentadoEn: '2026-12-01T14:30:00Z',
      },
    ]
    servidor.use(
      http.get('/api/jugadores/10/planes/5/clips', () => HttpResponse.json(clips)),
      http.get('/api/jugadores/10/planes/5/clips/7/enlace', () =>
        HttpResponse.json({
          video: '/api/clips/7/video?vence=9999&firma=abc',
          portada: '/api/clips/7/portada?vence=9999&firma=def',
          venceEn: '2026-12-01T15:05:00Z',
        }),
      ),
      http.delete('/api/jugadores/10/planes/5/clips/7', () => {
        clips = []
        return new HttpResponse(null, { status: 204 })
      }),
    )

    montarPlan({ usaClips: false })

    await user.click(screen.getByRole('button', { name: 'Sentadilla' }))
    const botonClip = await screen.findByRole('button', { name: /Clip/ })
    await user.click(botonClip)

    await waitFor(() => {
      const video = document.querySelector('video')
      expect(video).not.toBeNull()
      expect(video?.getAttribute('src')).toBe('/api/clips/7/video?vence=9999&firma=abc')
      expect(video?.hasAttribute('playsinline')).toBe(true)
    })
    expect(screen.getByText('Buen descenso')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Borrar clip' }))
    await user.click(screen.getByRole('button', { name: 'Sí, borrar' }))

    await waitFor(() => {
      expect(screen.queryByRole('button', { name: /Clip/ })).not.toBeInTheDocument()
    })
  })

  it('el entrenador puede dejar y quitar su comentario sobre el clip', async () => {
    const user = userEvent.setup()
    let clip = {
      id: 7,
      serieId: 40,
      duracionSegundos: 10,
      tamanoBytes: 2 * 1024 * 1024,
      creadoEn: '2026-12-01T14:00:00Z',
      comentario: null as string | null,
      comentadoEn: null as string | null,
    }
    servidor.use(
      http.get('/api/jugadores/10/planes/5/clips', () => HttpResponse.json([clip])),
      http.get('/api/jugadores/10/planes/5/clips/7/enlace', () =>
        HttpResponse.json({
          video: '/api/clips/7/video?vence=9999&firma=abc',
          portada: '/api/clips/7/portada?vence=9999&firma=def',
          venceEn: '2026-12-01T15:05:00Z',
        }),
      ),
      http.put('/api/jugadores/10/planes/5/clips/7/comentario', async ({ request }) => {
        const body = (await request.json()) as { texto: string }
        clip = { ...clip, comentario: body.texto, comentadoEn: '2026-12-01T15:00:00Z' }
        return HttpResponse.json(clip)
      }),
      http.delete('/api/jugadores/10/planes/5/clips/7/comentario', () => {
        clip = { ...clip, comentario: null, comentadoEn: null }
        return new HttpResponse(null, { status: 204 })
      }),
    )

    montarPlan({ rol: 'ENTRENADOR', soloLectura: true })

    await user.click(screen.getByRole('button', { name: 'Sentadilla' }))
    await user.click(await screen.findByRole('button', { name: 'Clip' }))
    const campo = await screen.findByLabelText('Comentario del entrenador')
    await user.type(campo, 'Cuidá las rodillas')
    await user.click(screen.getByRole('button', { name: 'Guardar comentario' }))

    expect(await screen.findByRole('button', { name: 'Quitar comentario' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Quitar comentario' }))

    await waitFor(() => {
      expect(screen.queryByRole('button', { name: 'Quitar comentario' })).not.toBeInTheDocument()
    })
  })

  it('subirClipConProgreso reporta progreso con XMLHttpRequest', async () => {
    const progresos: number[] = []
    class FakeXhr {
      status = 201
      statusText = 'Created'
      timeout = 0
      responseText = JSON.stringify({
        id: 9,
        serieId: 40,
        duracionSegundos: 8,
        tamanoBytes: 1024,
        creadoEn: '2026-12-01T15:00:00Z',
        comentario: null,
        comentadoEn: null,
      })
      upload: { onprogress?: (e: ProgressEvent) => void } = {}
      onload?: () => void
      onerror?: () => void
      onabort?: () => void
      open() {}
      setRequestHeader() {}
      send() {
        this.upload.onprogress?.({ lengthComputable: true, loaded: 50, total: 100 } as ProgressEvent)
        this.upload.onprogress?.({ lengthComputable: true, loaded: 100, total: 100 } as ProgressEvent)
        this.onload?.()
      }
    }
    vi.stubGlobal('XMLHttpRequest', FakeXhr)
    try {
      const archivo = new File(['video'], 'clip.mp4', { type: 'video/mp4' })
      const respuesta = await subirClipConProgreso(10, 5, 40, archivo, (pct) => progresos.push(pct))
      expect(respuesta.id).toBe(9)
      expect(progresos).toEqual([50, 100])
    } finally {
      vi.unstubAllGlobals()
    }
  })
})
