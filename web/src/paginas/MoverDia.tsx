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
  /** Su fecha original, solo si se ofrece el atajo para volver a ella. */
  original: { fecha: string; etiqueta: string } | null
}

/**
 * El atajo a la fecha original y la fecha nueva con el selector nativo (decisión 98). Sin
 * `minimo`, vale cualquier fecha, también pasada (la del entrenador, decisión 74).
 */
export function FormularioMoverDia({
  dia,
  minimo,
  enviando,
  error,
  alMover,
}: {
  dia: DiaAMover
  minimo?: string
  enviando: boolean
  error: string | null
  alMover: (fecha: string) => void
}) {
  const [fecha, setFecha] = useState('')
  const [errorFecha, setErrorFecha] = useState<string | null>(null)

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (fecha === '') {
      setErrorFecha('Elegí una fecha')
    } else if (minimo !== undefined && fecha < minimo) {
      setErrorFecha('Elegí hoy o una fecha posterior')
    } else {
      setErrorFecha(null)
      alMover(fecha)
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
          disabled={enviando}
          onClick={() => dia.original !== null && alMover(dia.original.fecha)}
        >
          Volver al {dia.original.etiqueta}
        </Button>
      )}
      <form onSubmit={enviar} noValidate>
        <Stack gap="sm">
          <TextInput
            type="date"
            label="Nueva fecha"
            min={minimo}
            value={fecha}
            error={errorFecha}
            onChange={(evento) => setFecha(evento.currentTarget.value)}
          />
          <Button type="submit" loading={enviando}>
            Mover
          </Button>
        </Stack>
      </form>
    </Stack>
  )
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

  return (
    <FormularioMoverDia
      dia={dia}
      minimo={hoy}
      enviando={mover.isPending}
      error={error}
      alMover={(fecha) => mover.mutate(fecha)}
    />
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
