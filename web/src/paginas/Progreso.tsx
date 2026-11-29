import { Alert, Loader, Select, Stack, Text, Title } from '@mantine/core'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import { useSesion } from '../sesion/contexto'
import { fechaLarga } from './formatoRM'
import { HistorialEjercicio } from './HistorialEjercicio'
import { ProgresoPlan } from './ProgresoPlan'

/** El progreso del jugador en /progreso: el plan elegido (el activo por defecto) y sus secciones (decisión 100). */
export function Progreso() {
  const { sesion } = useSesion()
  const jugadorId = sesion.estado === 'con-sesion' ? sesion.usuario.id : 0
  const [elegido, setElegido] = useState<string | null>(null)
  const planes = useQuery({
    queryKey: ['planes', jugadorId],
    queryFn: () =>
      pedir(cliente.GET('/api/jugadores/{jugadorId}/planes', { params: { path: { jugadorId } } })),
    enabled: sesion.estado === 'con-sesion',
  })

  function contenido() {
    if (planes.isPending) {
      return <Loader aria-label="Cargando" />
    }
    if (planes.isError) {
      return (
        <Alert color="red" role="alert">
          {planes.error instanceof ErrorApi ? planes.error.detalle : 'Ocurrió un error inesperado.'}
        </Alert>
      )
    }
    if (planes.data.length === 0) {
      return <Text>Todavía no tenés planes; tu progreso va a aparecer acá</Text>
    }
    // Vienen del más nuevo al más viejo (decisión 73): sin activo, el más nuevo.
    const porDefecto = planes.data.find((plan) => plan.activo) ?? planes.data[0]
    const planId = elegido === null ? (porDefecto.id ?? 0) : Number(elegido)
    return (
      <Stack>
        <Select
          label="Plan"
          allowDeselect={false}
          data={planes.data.map((plan) => ({
            value: String(plan.id),
            label: `${plan.nombre} (desde ${fechaLarga(plan.fechaInicio)})${plan.activo ? ' · activo' : ''}`,
          }))}
          value={String(planId)}
          onChange={setElegido}
        />
        <ProgresoPlan jugadorId={jugadorId} planId={planId} />
        <HistorialEjercicio jugadorId={jugadorId} planId={planId} />
      </Stack>
    )
  }

  return (
    <Stack>
      <Title order={1} size="h2">
        Progreso
      </Title>
      {contenido()}
    </Stack>
  )
}
