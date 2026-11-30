import { Alert, Loader, Select, Stack, Text, Title } from '@mantine/core'
import { useQuery } from '@tanstack/react-query'
import { type ReactNode, useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { useSesion } from '../sesion/contexto'
import { usePesoCorporal } from './consultaPesoCorporal'
import { fechaLarga } from './formatoRM'
import { HistorialEjercicio } from './HistorialEjercicio'
import { SeccionPesoCorporal } from './PesoCorporal'
import { ProgresoPlan } from './ProgresoPlan'

export type PlanDeLaLista = components['schemas']['PlanAsignadoListaResponse']

/**
 * Los planes de un jugador con un selector (el activo por defecto; sin activo, el más nuevo) y,
 * debajo, lo que muestra `children` del plan elegido. Lo usan el progreso del jugador
 * (decisión 100) y el plan y el progreso de un jugador para el entrenador (T57).
 */
export function ConPlanElegido({
  jugadorId,
  elegido,
  alElegir,
  sinPlanes,
  children,
}: {
  jugadorId: number
  /** El id del plan elegido; null, o uno que no está en la lista, es el de por defecto. */
  elegido: string | null
  alElegir: (planId: string) => void
  sinPlanes: ReactNode
  children: (plan: PlanDeLaLista, planes: PlanDeLaLista[]) => ReactNode
}) {
  const planes = useQuery({
    queryKey: ['planes', jugadorId],
    queryFn: () =>
      pedir(cliente.GET('/api/jugadores/{jugadorId}/planes', { params: { path: { jugadorId } } })),
    enabled: jugadorId > 0,
  })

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
    return sinPlanes
  }
  // Vienen del más nuevo al más viejo (decisión 73): sin activo, el más nuevo.
  const porDefecto = planes.data.find((plan) => plan.activo) ?? planes.data[0]
  const plan = planes.data.find((p) => String(p.id) === elegido) ?? porDefecto
  return (
    <Stack>
      <Select
        label="Plan"
        allowDeselect={false}
        data={planes.data.map((p) => ({
          value: String(p.id),
          label: `${p.nombre} (desde ${fechaLarga(p.fechaInicio)})${p.activo ? ' · activo' : ''}`,
        }))}
        value={String(plan.id)}
        onChange={(valor) => valor !== null && alElegir(valor)}
      />
      {children(plan, planes.data)}
    </Stack>
  )
}

/** El progreso de un plan y el historial por ejercicio (decisión 100). */
export function SeccionesDeProgreso({
  jugadorId,
  planId,
  pesoCorporalVigente,
}: {
  jugadorId: number
  planId: number
  pesoCorporalVigente?: number | null
}) {
  return (
    <>
      <ProgresoPlan jugadorId={jugadorId} planId={planId} />
      <HistorialEjercicio jugadorId={jugadorId} planId={planId} pesoCorporalVigente={pesoCorporalVigente} />
    </>
  )
}

/** El progreso del jugador en /progreso: el plan elegido (el activo por defecto) y sus secciones (decisión 100). */
export function Progreso() {
  const { sesion } = useSesion()
  const jugadorId = sesion.estado === 'con-sesion' ? sesion.usuario.id : 0
  const [elegido, setElegido] = useState<string | null>(null)
  const pesos = usePesoCorporal(jugadorId)
  const pesoVigente = pesos.data?.[0]?.peso ?? null

  return (
    <Stack>
      <Title order={1} size="h2">
        Progreso
      </Title>
      <ConPlanElegido
        jugadorId={jugadorId}
        elegido={elegido}
        alElegir={setElegido}
        sinPlanes={<Text>Todavía no tenés planes; tu progreso va a aparecer acá</Text>}
      >
        {(plan) => (
          <SeccionesDeProgreso jugadorId={jugadorId} planId={plan.id ?? 0} pesoCorporalVigente={pesoVigente} />
        )}
      </ConPlanElegido>
      <SeccionPesoCorporal jugadorId={jugadorId} editable />
    </Stack>
  )
}
