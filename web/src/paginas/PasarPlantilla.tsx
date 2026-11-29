import { Alert, Button, Drawer, Group, Select, Stack, Text } from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import { nombreDeUsuario, useEntrenadores } from './entrenadores'

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

/** El contenido del cajón: el entrenador de destino, entre los activos (decisión 83). */
function FormularioPase({
  plantillaId,
  entrenadorActual,
  alCerrar,
}: {
  plantillaId: number
  entrenadorActual?: number
  alCerrar: () => void
}) {
  const queryClient = useQueryClient()
  const entrenadores = useEntrenadores()
  const [destino, setDestino] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const opciones = (entrenadores.data ?? [])
    .filter((entrenador) => entrenador.activo !== false && entrenador.id !== entrenadorActual)
    .map((entrenador) => ({ value: String(entrenador.id), label: nombreDeUsuario(entrenador) }))

  const pasar = useMutation({
    mutationFn: (entrenadorId: number) =>
      pedir(
        cliente.POST('/api/plantillas/{id}/transferir', {
          params: { path: { id: plantillaId } },
          body: { entrenadorId },
        }),
      ),
    onMutate: () => setError(null),
    onSuccess: (plantilla, entrenadorId) => {
      const nuevo = entrenadores.data?.find((entrenador) => entrenador.id === entrenadorId)
      notifications.show({
        color: 'green',
        message: `La plantilla pasó a ${nuevo === undefined ? 'otro entrenador' : nombreDeUsuario(nuevo)}`,
      })
      queryClient.setQueryData(['plantilla', plantillaId], plantilla)
      void queryClient.invalidateQueries({ queryKey: ['plantillas'] })
      void queryClient.invalidateQueries({ queryKey: ['plantilla', plantillaId] })
      alCerrar()
    },
    onError: (e) => {
      setError(mensajeDeError(e))
      // Un 409 dice que la lista quedó vieja: su entrenador volvió o el destino se dio de baja.
      if (e instanceof ErrorApi && e.status === 409) {
        void queryClient.invalidateQueries({ queryKey: ['plantillas'] })
        void queryClient.invalidateQueries({ queryKey: ['plantilla', plantillaId] })
        void queryClient.invalidateQueries({ queryKey: ['usuarios'] })
      }
    },
  })

  return (
    <Stack gap="sm">
      {error !== null && (
        <Alert color="red" role="alert">
          {error}
        </Alert>
      )}
      {entrenadores.isSuccess && opciones.length === 0 ? (
        <Text c="dimmed">No hay otro entrenador activo.</Text>
      ) : (
        <Select
          label="Nuevo entrenador"
          placeholder="Elegí un entrenador"
          data={opciones}
          value={destino}
          onChange={setDestino}
          searchable
        />
      )}
      <Text size="sm" c="dimmed">
        Los planes ya asignados desde esta plantilla no cambian
      </Text>
      <Group grow>
        <Button variant="default" onClick={alCerrar}>
          Cancelar
        </Button>
        <Button
          disabled={destino === null}
          loading={pasar.isPending}
          onClick={() => destino !== null && pasar.mutate(Number(destino))}
        >
          Pasar
        </Button>
      </Group>
    </Stack>
  )
}

/** El cajón "Pasar a otro entrenador" de una plantilla inactiva (decisiones 83 y 111). */
export function PasarPlantilla({
  plantilla,
  alCerrar,
}: {
  /** La plantilla a pasar, o null con el cajón cerrado. */
  plantilla: { id?: number; nombre?: string; entrenadorId?: number } | null
  alCerrar: () => void
}) {
  return (
    <Drawer
      opened={plantilla !== null}
      onClose={alCerrar}
      position="bottom"
      // Del alto del contenido, hasta el 90 % de la pantalla (como los otros cajones).
      styles={{ content: { flex: '0 0 auto', width: '100%', height: 'auto', maxHeight: '90dvh' } }}
      title={`Pasar ${plantilla?.nombre ?? ''} a otro entrenador`}
    >
      {/* Cada apertura arranca sin destino elegido. */}
      {plantilla !== null && (
        <FormularioPase
          key={plantilla.id}
          plantillaId={plantilla.id ?? 0}
          entrenadorActual={plantilla.entrenadorId}
          alCerrar={alCerrar}
        />
      )}
    </Drawer>
  )
}
