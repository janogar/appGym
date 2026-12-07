import { Alert, Button, FileButton, Group, Loader, Modal, Progress, Stack, Text, Textarea } from '@mantine/core'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { subirClipConProgreso } from '../api/subidaClip'
import { fechaEnLaApi } from '../fechas'

export type ClipTecnica = components['schemas']['ClipTecnicaResponse']

/** Lo que el modal necesita de un clip: sirve el de un plan (ClipTecnica) y el de /videos (ClipJugadorResponse). */
export interface ClipMostrable {
  id: number
  comentario?: string | null
  creadoEn: string
  duracionSegundos?: number
  tamanoBytes?: number
}

export interface ClipAbierto {
  clip: ClipMostrable
  titulo: string
}

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const MEGAS = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 1 })

function tamanoLegible(bytes: number): string {
  return `${MEGAS.format(bytes / (1024 * 1024))} MB`
}

function diaYMes(instante: string): string {
  const [, mes, dia] = fechaEnLaApi(new Date(instante)).split('-').map(Number)
  return `${dia}/${mes}`
}

/**
 * Sección dentro del cajón del resultado para subir el clip de la serie (si
 * la función clips está activa) o abrir el clip ya subido.
 */
export function SeccionClipJugador({
  jugadorId,
  planId,
  serieId,
  clip,
  usaClips,
  planActivo,
  alVerClip,
}: {
  jugadorId: number
  planId: number
  serieId: number
  clip: ClipTecnica | undefined
  usaClips: boolean
  planActivo: boolean
  alVerClip: (clip: ClipTecnica) => void
}) {
  const [progreso, setProgreso] = useState<number | null>(null)
  const [error, setError] = useState<string | null>(null)
  const queryClient = useQueryClient()

  const subir = useMutation({
    mutationFn: (archivo: File) =>
      subirClipConProgreso(jugadorId, planId, serieId, archivo, (pct) => setProgreso(pct)),
    onMutate: () => {
      setError(null)
      setProgreso(0)
    },
    onSuccess: () => {
      setProgreso(null)
      void queryClient.invalidateQueries({ queryKey: ['clips', jugadorId, planId] })
    },
    onError: (e: Error) => {
      setProgreso(null)
      setError(e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO)
    },
  })

  if (clip !== undefined) {
    return (
      <Stack gap="xs">
        <Group justify="space-between" align="center">
          <Text size="sm" c="dimmed">
            Clip de técnica ({clip.duracionSegundos} s · {tamanoLegible(clip.tamanoBytes)})
          </Text>
          <Button variant="light" size="xs" onClick={() => alVerClip(clip)}>
            Ver clip
          </Button>
        </Group>
        {clip.comentario != null && (
          <Alert color="cyan" title="Comentario del entrenador">
            <Text size="sm" style={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>
              {clip.comentario}
            </Text>
          </Alert>
        )}
      </Stack>
    )
  }

  if (!usaClips || !planActivo) {
    return null
  }

  return (
    <Stack gap="xs">
      {error !== null && (
        <Alert color="red" role="alert">
          {error}
        </Alert>
      )}
      {progreso !== null ? (
        <Stack gap={4}>
          <Text size="sm" c="dimmed">
            {progreso < 100 ? `Subiendo clip… ${progreso} %` : 'Procesando video…'}
          </Text>
          <Progress value={progreso} animated={progreso === 100} aria-label="Progreso de subida" />
        </Stack>
      ) : (
        <FileButton
          accept="video/*"
          onChange={(archivo) => {
            if (archivo !== null) {
              subir.mutate(archivo)
            }
          }}
        >
          {(props) => (
            <Button variant="light" {...props}>
              Subir clip (hasta 30 s)
            </Button>
          )}
        </FileButton>
      )}
    </Stack>
  )
}

/**
 * Modal para reproducir un clip con enlace firmado (5 min), ver o editar el
 * comentario del entrenador y borrar el clip (solo el jugador).
 */
export function ModalClip({
  abierto,
  jugadorId,
  planId,
  puedeComentar,
  puedeBorrar,
  alCerrar,
}: {
  abierto: ClipAbierto | null
  jugadorId: number
  /** Sin plan (la página /videos) usa los endpoints del jugador. */
  planId?: number
  puedeComentar: boolean
  puedeBorrar: boolean
  alCerrar: () => void
}) {
  const clip = abierto?.clip ?? null
  const [confirmandoBorrado, setConfirmandoBorrado] = useState(false)
  const [textoComentario, setTextoComentario] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const queryClient = useQueryClient()

  const enlace = useQuery({
    queryKey: ['clip-enlace', jugadorId, planId, clip?.id],
    queryFn: () =>
      planId === undefined
        ? pedir(
            cliente.GET('/api/jugadores/{jugadorId}/clips/{clipId}/enlace', {
              params: { path: { jugadorId, clipId: clip!.id } },
            }),
          )
        : pedir(
            cliente.GET('/api/jugadores/{jugadorId}/planes/{planId}/clips/{clipId}/enlace', {
              params: { path: { jugadorId, planId, clipId: clip!.id } },
            }),
          ),
    enabled: clip !== null,
    staleTime: 0,
    gcTime: 0,
  })

  function refrescar() {
    void queryClient.invalidateQueries({ queryKey: ['clips', jugadorId, ...(planId === undefined ? [] : [planId])] })
    void queryClient.invalidateQueries({ queryKey: ['clips-jugador', jugadorId] })
  }

  const borrarClip = useMutation({
    mutationFn: () =>
      planId === undefined
        ? cliente.DELETE('/api/jugadores/{jugadorId}/clips/{clipId}', {
            params: { path: { jugadorId, clipId: clip!.id } },
          })
        : cliente.DELETE('/api/jugadores/{jugadorId}/planes/{planId}/clips/{clipId}', {
            params: { path: { jugadorId, planId, clipId: clip!.id } },
          }),
    onMutate: () => setError(null),
    onSuccess: () => {
      refrescar()
      cerrar()
    },
    onError: (e: Error) => setError(e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO),
  })

  const guardarComentario = useMutation<unknown, Error, string>({
    mutationFn: (texto: string) =>
      planId === undefined
        ? pedir(
            cliente.PUT('/api/jugadores/{jugadorId}/clips/{clipId}/comentario', {
              params: { path: { jugadorId, clipId: clip!.id } },
              body: { texto },
            }),
          )
        : pedir(
            cliente.PUT('/api/jugadores/{jugadorId}/planes/{planId}/clips/{clipId}/comentario', {
              params: { path: { jugadorId, planId, clipId: clip!.id } },
              body: { texto },
            }),
          ),
    onMutate: () => setError(null),
    onSuccess: () => {
      setTextoComentario(null)
      refrescar()
    },
    onError: (e: Error) => setError(e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO),
  })

  const quitarComentario = useMutation({
    mutationFn: () =>
      planId === undefined
        ? cliente.DELETE('/api/jugadores/{jugadorId}/clips/{clipId}/comentario', {
            params: { path: { jugadorId, clipId: clip!.id } },
          })
        : cliente.DELETE('/api/jugadores/{jugadorId}/planes/{planId}/clips/{clipId}/comentario', {
            params: { path: { jugadorId, planId, clipId: clip!.id } },
          }),
    onMutate: () => setError(null),
    onSuccess: () => {
      setTextoComentario(null)
      refrescar()
    },
    onError: (e: Error) => setError(e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO),
  })

  function cerrar() {
    setConfirmandoBorrado(false)
    setTextoComentario(null)
    setError(null)
    alCerrar()
  }

  function enviarComentario(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const valor = (textoComentario ?? clip?.comentario ?? '').trim()
    if (valor.length === 0) {
      setError('Escribí un comentario.')
      return
    }
    guardarComentario.mutate(valor)
  }

  // Buscamos el clip actualizado en caché para reflejar el comentario recién guardado.
  const clipsEnCache = queryClient.getQueryData<ClipMostrable[]>(
    planId === undefined ? ['clips-jugador', jugadorId] : ['clips', jugadorId, planId],
  )
  const clipActual = (clip !== null && clipsEnCache?.find((c) => c.id === clip.id)) || clip
  const valorCampo = textoComentario ?? clipActual?.comentario ?? ''

  return (
    <Modal opened={abierto !== null} onClose={cerrar} title={abierto?.titulo ?? 'Clip de técnica'} size="lg" centered>
      {clipActual !== null && (
        <Stack gap="sm">
          {error !== null && (
            <Alert color="red" role="alert">
              {error}
            </Alert>
          )}
          {enlace.isPending && <Loader aria-label="Cargando clip" />}
          {enlace.isError && (
            <Alert color="red" role="alert">
              {enlace.error instanceof ErrorApi ? enlace.error.detalle : ERROR_INESPERADO}
            </Alert>
          )}
          {enlace.isSuccess && (
            <video
              controls
              playsInline
              preload="metadata"
              poster={enlace.data.portada}
              src={enlace.data.video}
              style={{ width: '100%', maxHeight: '60dvh', borderRadius: 8, backgroundColor: '#000' }}
            />
          )}
          <Text size="xs" c="dimmed">
            {clipActual.duracionSegundos !== undefined && `${clipActual.duracionSegundos} s · `}
            {clipActual.tamanoBytes !== undefined && `${tamanoLegible(clipActual.tamanoBytes)} · `}Subido el{' '}
            {diaYMes(clipActual.creadoEn)}
          </Text>

          {puedeComentar ? (
            <form onSubmit={enviarComentario} noValidate>
              <Stack gap="xs">
                <Textarea
                  label="Comentario del entrenador"
                  placeholder="Dejá una observación sobre la técnica"
                  value={valorCampo}
                  onChange={(e) => setTextoComentario(e.currentTarget.value)}
                  rows={2}
                  maxLength={1000}
                />
                <Group justify="flex-end">
                  {clipActual.comentario != null && (
                    <Button
                      variant="subtle"
                      color="red"
                      size="xs"
                      loading={quitarComentario.isPending}
                      onClick={() => quitarComentario.mutate()}
                    >
                      Quitar comentario
                    </Button>
                  )}
                  <Button type="submit" size="xs" loading={guardarComentario.isPending}>
                    Guardar comentario
                  </Button>
                </Group>
              </Stack>
            </form>
          ) : (
            clipActual.comentario != null && (
              <Alert color="cyan" title="Comentario del entrenador">
                <Text size="sm" style={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>
                  {clipActual.comentario}
                </Text>
              </Alert>
            )
          )}

          {puedeBorrar && (
            confirmandoBorrado ? (
              <Group justify="space-between" align="center">
                <Text size="sm">¿Borrar este clip?</Text>
                <Group gap="xs">
                  <Button variant="default" size="xs" onClick={() => setConfirmandoBorrado(false)}>
                    Cancelar
                  </Button>
                  <Button color="red" size="xs" loading={borrarClip.isPending} onClick={() => borrarClip.mutate()}>
                    Sí, borrar
                  </Button>
                </Group>
              </Group>
            ) : (
              <Group justify="flex-end">
                <Button variant="subtle" color="red" size="xs" onClick={() => setConfirmandoBorrado(true)}>
                  Borrar clip
                </Button>
              </Group>
            )
          )}
        </Stack>
      )}
    </Modal>
  )
}
