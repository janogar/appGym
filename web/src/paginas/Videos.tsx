import { Alert, Badge, Group, Loader, Select, Stack, Text, Title, UnstyledButton } from '@mantine/core'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { useSearchParams } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { hoyEnLaApi } from '../fechas'
import { useSesion } from '../sesion/contexto'
import { type ClipAbierto, ModalClip } from './ClipSerie'
import { fechaCorta } from './formatoProgreso'

type Clip = components['schemas']['ClipJugadorResponse']

const DIAS_DE_AVISO = 7
const MS_POR_DIA = 24 * 60 * 60 * 1000

function enUtc(fecha: string): number {
  const [anio, mes, dia] = fecha.split('-').map(Number)
  return Date.UTC(anio, mes - 1, dia)
}

/** El lunes de la semana (de lunes a domingo) de una fecha "YYYY-MM-DD". */
function lunesDe(fecha: string): string {
  const instante = new Date(enUtc(fecha))
  const atras = (instante.getUTCDay() + 6) % 7
  return new Date(instante.getTime() - atras * MS_POR_DIA).toISOString().slice(0, 10)
}

/** Días de calendario de `desde` a `hasta`. */
function diasEntre(desde: string, hasta: string): number {
  return Math.round((enUtc(hasta) - enUtc(desde)) / MS_POR_DIA)
}

/** Agrupa por semana, del lunes más nuevo al más viejo; dentro de cada una, el orden de la API. */
function porSemana(clips: readonly Clip[]): { lunes: string; clips: Clip[] }[] {
  const grupos = new Map<string, Clip[]>()
  for (const clip of clips) {
    const lunes = lunesDe(clip.fecha)
    grupos.set(lunes, [...(grupos.get(lunes) ?? []), clip])
  }
  return [...grupos.entries()]
    .sort(([a], [b]) => b.localeCompare(a))
    .map(([lunes, delGrupo]) => ({ lunes, clips: delGrupo }))
}

function TarjetaClip({
  jugadorId,
  clip,
  hoy,
  alAbrir,
}: {
  jugadorId: number
  clip: Clip
  hoy: string
  alAbrir: () => void
}) {
  const enlace = useQuery({
    queryKey: ['clip-enlace-jugador', jugadorId, clip.id],
    queryFn: () =>
      pedir(
        cliente.GET('/api/jugadores/{jugadorId}/clips/{clipId}/enlace', {
          params: { path: { jugadorId, clipId: clip.id } },
        }),
      ),
    staleTime: 4 * 60 * 1000,
  })
  const pronto = diasEntre(hoy, clip.seBorraEl) <= DIAS_DE_AVISO

  return (
    <UnstyledButton
      onClick={alAbrir}
      aria-label={`Ver clip de ${clip.ejercicioNombre} del ${fechaCorta(clip.fecha)}`}
      style={{
        border: '1px solid var(--mantine-color-default-border)',
        borderRadius: 8,
        padding: 8,
        width: 200,
        textAlign: 'left',
      }}
    >
      <Stack gap={4}>
        <div
          style={{
            height: 110,
            borderRadius: 6,
            backgroundColor: 'var(--mantine-color-default-hover)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            overflow: 'hidden',
          }}
        >
          {enlace.isSuccess ? (
            <img alt="" src={enlace.data.portada} style={{ width: '100%', height: '100%', objectFit: 'cover' }} />
          ) : enlace.isPending ? (
            <Loader size="sm" aria-label="Cargando portada" />
          ) : null}
        </div>
        <Text fw={600} size="sm" lineClamp={1}>
          {clip.ejercicioNombre}
        </Text>
        <Text size="xs" c="dimmed">
          {clip.serie} · {fechaCorta(clip.fecha)}
        </Text>
        {clip.comentario != null && (
          <Badge variant="light" color="cyan" size="sm">
            Con comentario
          </Badge>
        )}
        <Text
          size="xs"
          data-pronto={pronto ? 'true' : 'false'}
          c={pronto ? 'red' : 'dimmed'}
          fw={pronto ? 600 : undefined}
        >
          Se borra el {fechaCorta(clip.seBorraEl)}
        </Text>
      </Stack>
    </UnstyledButton>
  )
}

/**
 * Los clips de un jugador agrupados por semana, con filtro por ejercicio (?ejercicioId=).
 * Reproduce en el modal; borra el jugador y comenta el entrenador.
 */
export function ListaVideos({
  jugadorId,
  puedeBorrar = false,
  puedeComentar = false,
  textoVacio,
}: {
  jugadorId: number
  puedeBorrar?: boolean
  puedeComentar?: boolean
  textoVacio: string
}) {
  const [parametros, setParametros] = useSearchParams()
  const [abierto, setAbierto] = useState<ClipAbierto | null>(null)
  const hoy = hoyEnLaApi()
  const clips = useQuery({
    queryKey: ['clips-jugador', jugadorId],
    queryFn: () =>
      pedir(cliente.GET('/api/jugadores/{jugadorId}/clips', { params: { path: { jugadorId } } })),
  })
  const ejercicioId = parametros.get('ejercicioId')

  function elegirEjercicio(valor: string | null) {
    setParametros(
      (previos) => {
        const nuevos = new URLSearchParams(previos)
        if (valor === null) {
          nuevos.delete('ejercicioId')
        } else {
          nuevos.set('ejercicioId', valor)
        }
        return nuevos
      },
      { replace: true },
    )
  }

  if (clips.isPending) {
    return <Loader aria-label="Cargando" />
  }
  if (clips.isError) {
    return (
      <Alert color="red" role="alert">
        {clips.error instanceof ErrorApi ? clips.error.detalle : 'Ocurrió un error inesperado.'}
      </Alert>
    )
  }
  if (clips.data.length === 0) {
    return <Text>{textoVacio}</Text>
  }

  const ejercicios = [...new Map(clips.data.map((c) => [String(c.ejercicioId), c.ejercicioNombre])).entries()]
    .map(([value, label]) => ({ value, label }))
    .sort((a, b) => a.label.localeCompare(b.label, 'es'))
  const visibles = clips.data.filter((c) => ejercicioId === null || String(c.ejercicioId) === ejercicioId)

  return (
    <Stack>
      <Select
        label="Ejercicio"
        placeholder="Todos"
        data={ejercicios}
        value={ejercicioId}
        onChange={elegirEjercicio}
        clearable
        allowDeselect
        style={{ maxWidth: 320 }}
      />
      <Text size="xs" c="dimmed">
        Los videos se guardan 30 días.
      </Text>
      {visibles.length === 0 && <Text>Sin videos de este ejercicio</Text>}
      {porSemana(visibles).map((grupo) => (
        <Stack key={grupo.lunes} gap="xs">
          <Title order={2} size="h4">
            Semana del {fechaCorta(grupo.lunes)}
          </Title>
          <Group align="flex-start" gap="sm">
            {grupo.clips.map((clip) => (
              <TarjetaClip
                key={clip.id}
                jugadorId={jugadorId}
                clip={clip}
                hoy={hoy}
                alAbrir={() => setAbierto({ clip, titulo: `${clip.ejercicioNombre} · ${clip.serie}` })}
              />
            ))}
          </Group>
        </Stack>
      ))}
      <ModalClip
        abierto={abierto}
        jugadorId={jugadorId}
        puedeComentar={puedeComentar}
        puedeBorrar={puedeBorrar}
        alCerrar={() => setAbierto(null)}
      />
    </Stack>
  )
}

/** Los videos del jugador (decisión de clips): ve y borra los que tiene aunque la función esté apagada. */
export function Videos() {
  const { sesion } = useSesion()
  const jugadorId = sesion.estado === 'con-sesion' ? sesion.usuario.id : 0
  return (
    <Stack>
      <Title order={1} size="h2">
        Mis videos
      </Title>
      <ListaVideos jugadorId={jugadorId} puedeBorrar textoVacio="Todavía no subiste ningún video" />
    </Stack>
  )
}
