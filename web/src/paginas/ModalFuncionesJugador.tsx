import { Alert, Button, Group, Modal, Stack, Switch, Text } from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'

type Jugador = components['schemas']['UsuarioResponse']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'

function nombreDe(jugador: Jugador): string {
  return [jugador.nombre, jugador.apellido].filter(Boolean).join(' ')
}

function Formulario({ jugador, alCerrar }: { jugador: Jugador; alCerrar: () => void }) {
  const queryClient = useQueryClient()
  const iniciales = jugador.funciones
  const [pesoCorporal, setPesoCorporal] = useState(iniciales?.pesoCorporal ?? false)
  const [rpe, setRpe] = useState(iniciales?.rpe ?? false)
  const [clips, setClips] = useState(iniciales?.clips ?? false)
  const [error, setError] = useState<string | null>(null)
  const jugadorId = jugador.id ?? 0

  const guardar = useMutation({
    mutationFn: (body: { pesoCorporal: boolean; rpe: boolean; clips: boolean }) =>
      pedir(cliente.PATCH('/api/jugadores/{id}/funciones', { params: { path: { id: jugadorId } }, body })),
    onMutate: () => setError(null),
    onSuccess: (actualizado) => {
      queryClient.setQueryData(['jugador', jugadorId], actualizado)
      void queryClient.invalidateQueries({ queryKey: ['jugadores'] })
      void queryClient.invalidateQueries({ queryKey: ['jugador', jugadorId] })
      notifications.show({ color: 'green', message: `Guardaste las funciones de ${nombreDe(jugador)}` })
      alCerrar()
    },
    onError: (e) => setError(e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO),
  })

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    guardar.mutate({ pesoCorporal, rpe, clips })
  }

  return (
    <form onSubmit={enviar}>
      <Stack gap="md">
        <Text size="sm" c="dimmed">
          {nombreDe(jugador)}
        </Text>
        {error !== null && (
          <Alert color="red" role="alert">
            {error}
          </Alert>
        )}
        <Switch
          label="Peso corporal"
          checked={pesoCorporal}
          onChange={(evento) => setPesoCorporal(evento.currentTarget.checked)}
        />
        <Switch
          label="RPE y cómo llega"
          checked={rpe}
          onChange={(evento) => setRpe(evento.currentTarget.checked)}
        />
        <Switch
          label="Clips de técnica"
          checked={clips}
          onChange={(evento) => setClips(evento.currentTarget.checked)}
        />
        <Group grow>
          <Button variant="default" onClick={alCerrar}>
            Cancelar
          </Button>
          <Button type="submit" loading={guardar.isPending}>
            Guardar
          </Button>
        </Group>
      </Stack>
    </form>
  )
}

/** Modal del entrenador para activar o desactivar las funciones de un jugador (decisión 127). */
export function ModalFuncionesJugador({ jugador, alCerrar }: { jugador: Jugador | null; alCerrar: () => void }) {
  return (
    <Modal opened={jugador !== null} onClose={alCerrar} title="Funciones" centered>
      {jugador !== null && <Formulario key={jugador.id} jugador={jugador} alCerrar={alCerrar} />}
    </Modal>
  )
}
