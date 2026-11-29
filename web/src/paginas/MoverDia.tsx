import { Alert, Button, Drawer, Stack, Text, TextInput } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'

/** Los datos del día que el cajón necesita, ya calculados por la pantalla del plan. */
export interface DiaAMover {
  id: number
  /** "mié 2/12 · Torso". */
  titulo: string
  /** Su fecha original, solo si es distinta de la actual y no es pasada (el atajo). */
  original: { fecha: string; etiqueta: string } | null
}

function Contenido({
  dia,
  hoy,
  jugadorId,
  planId,
  alMover,
}: {
  dia: DiaAMover
  hoy: string
  jugadorId: number
  planId: number
  alMover: () => void
}) {
  const [fecha, setFecha] = useState('')
  const [errorFecha, setErrorFecha] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const queryClient = useQueryClient()

  const mover = useMutation({
    mutationFn: (nueva: string) =>
      pedir(
        cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/mover', {
          params: { path: { jugadorId, planId, diaId: dia.id } },
          body: { fecha: nueva },
        }),
      ),
    onMutate: () => setError(null),
    onSuccess: (plan) => {
      // La respuesta es el plan completo: no hace falta volver a pedirlo.
      queryClient.setQueryData(['plan', jugadorId], plan)
      alMover()
    },
    onError: (e: Error) => {
      setError(e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO)
      // Un 400 o un 409 dicen que el plan que se ve quedó viejo (resultados, día movido por el entrenador).
      if (e instanceof ErrorApi && (e.status === 400 || e.status === 409)) {
        void queryClient.invalidateQueries({ queryKey: ['plan', jugadorId] })
      }
    },
  })

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (fecha === '') {
      setErrorFecha('Elegí una fecha')
    } else if (fecha < hoy) {
      setErrorFecha('Elegí hoy o una fecha posterior')
    } else {
      setErrorFecha(null)
      mover.mutate(fecha)
    }
  }

  return (
    <Stack gap="sm">
      <Text size="sm" c="dimmed">
        {dia.titulo}
      </Text>
      {error !== null && (
        <Alert color="red" role="alert">
          {error}
        </Alert>
      )}
      {dia.original !== null && (
        <Button
          variant="light"
          disabled={mover.isPending}
          onClick={() => dia.original !== null && mover.mutate(dia.original.fecha)}
        >
          Volver al {dia.original.etiqueta}
        </Button>
      )}
      <form onSubmit={enviar} noValidate>
        <Stack gap="sm">
          {/* El selector de fecha nativo del navegador (decisión 98). */}
          <TextInput
            type="date"
            label="Nueva fecha"
            min={hoy}
            value={fecha}
            error={errorFecha}
            onChange={(evento) => setFecha(evento.currentTarget.value)}
          />
          <Button type="submit" loading={mover.isPending}>
            Mover
          </Button>
        </Stack>
      </form>
    </Stack>
  )
}

/** El cajón para mover un día a otra fecha (decisiones 74 y 98). */
export function CajonMoverDia({
  dia,
  hoy,
  jugadorId,
  planId,
  alCerrar,
  alMover,
}: {
  dia: DiaAMover | null
  hoy: string
  jugadorId: number
  planId: number
  alCerrar: () => void
  alMover: () => void
}) {
  return (
    <Drawer
      opened={dia !== null}
      onClose={alCerrar}
      position="bottom"
      // Del alto del contenido, hasta el 90 % de la pantalla (como el cajón del resultado).
      styles={{ content: { flex: '0 0 auto', width: '100%', height: 'auto', maxHeight: '90dvh' } }}
      title="Mover día"
    >
      {dia !== null && (
        // Cada día arranca con su propio estado (fecha y error).
        <Contenido key={dia.id} dia={dia} hoy={hoy} jugadorId={jugadorId} planId={planId} alMover={alMover} />
      )}
    </Drawer>
  )
}
