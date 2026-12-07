import { Alert, Anchor, Badge, Button, Group, Loader, Stack, Tabs, Text, Title } from '@mantine/core'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import { usePesoCorporal } from './consultaPesoCorporal'
import { ModalFuncionesJugador } from './ModalFuncionesJugador'
import { SeccionPesoCorporal } from './PesoCorporal'
import { VistaPlan } from './Plan'
import { ConPlanElegido, type PlanDeLaLista, SeccionesDeProgreso } from './Progreso'
import { ListaRM } from './RM'
import { ListaVideos } from './Videos'

type Vista = 'plan' | 'progreso' | 'rm' | 'videos'

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : 'Ocurrió un error inesperado.'
}

/** El jugador de la ruta y el plan elegido en ?plan=. */
function useJugadorDeLaRuta() {
  const { id } = useParams()
  const [parametros, setParametros] = useSearchParams()
  const jugadorId = Number(id)
  const elegido = parametros.get('plan')
  // Otro plan abre su propio día (sin el ?dia= del anterior).
  function elegirPlan(planId: string) {
    setParametros({ plan: planId })
  }
  return { jugadorId, elegido, elegirPlan }
}

/** El nombre del jugador, "Desactivado" si lo está (decisión 14) y las pestañas Plan, Progreso y RM. */
function Encabezado({ jugadorId, vista, elegido }: { jugadorId: number; vista: Vista; elegido: string | null }) {
  const navigate = useNavigate()
  const [editandoFunciones, setEditandoFunciones] = useState(false)
  const jugador = useQuery({
    queryKey: ['jugador', jugadorId],
    queryFn: () => pedir(cliente.GET('/api/jugadores/{id}', { params: { path: { id: jugadorId } } })),
  })
  const nombre = [jugador.data?.nombre, jugador.data?.apellido].filter(Boolean).join(' ')

  function cambiarDeVista(nueva: string | null) {
    if (nueva !== null && nueva !== vista) {
      // El plan elegido sigue en la otra pestaña.
      navigate(`/jugadores/${jugadorId}/${nueva}${elegido === null ? '' : `?plan=${elegido}`}`)
    }
  }

  return (
    <Stack gap="sm">
      <Anchor component={Link} to="/jugadores" size="sm">
        ← Jugadores
      </Anchor>
      {jugador.isPending && <Loader size="sm" aria-label="Cargando el jugador" />}
      {jugador.isError && (
        <Alert color="red" role="alert">
          {mensajeDeError(jugador.error)}
        </Alert>
      )}
      {jugador.isSuccess && (
        <Group justify="space-between" wrap="nowrap">
          <Group gap="xs">
            <Title order={1} size="h2">
              {nombre}
            </Title>
            {jugador.data.activo === false && (
              <Badge color="gray" variant="light">
                Desactivado
              </Badge>
            )}
          </Group>
          {jugador.data.activo !== false && (
            <Button variant="default" size="xs" onClick={() => setEditandoFunciones(true)}>
              Funciones
            </Button>
          )}
        </Group>
      )}
      <Tabs value={vista} onChange={cambiarDeVista}>
        <Tabs.List>
          <Tabs.Tab value="plan">Plan</Tabs.Tab>
          <Tabs.Tab value="progreso">Progreso</Tabs.Tab>
          <Tabs.Tab value="rm">RM</Tabs.Tab>
          <Tabs.Tab value="videos">Videos</Tabs.Tab>
        </Tabs.List>
      </Tabs>
      <ModalFuncionesJugador
        jugador={editandoFunciones ? (jugador.data ?? null) : null}
        alCerrar={() => setEditandoFunciones(false)}
      />
    </Stack>
  )
}

const SIN_PLANES = (
  <Stack gap="xs" align="flex-start">
    <Text>Todavía no tiene planes</Text>
    <Anchor component={Link} to="/plantillas">
      Asignale una plantilla desde Plantillas
    </Anchor>
  </Stack>
)

/** El plan elegido, completo (también uno inactivo, decisión 73), en lectura. */
function PlanElegido({
  jugadorId,
  plan,
  planes,
}: {
  jugadorId: number
  plan: PlanDeLaLista
  planes: PlanDeLaLista[]
}) {
  const planId = plan.id ?? 0
  // La misma clave que el Encabezado: ya está en la caché.
  const jugador = useQuery({
    queryKey: ['jugador', jugadorId],
    queryFn: () => pedir(cliente.GET('/api/jugadores/{id}', { params: { path: { id: jugadorId } } })),
  })
  // Solo el plan activo de un jugador activo se edita (decisiones 14, 73 y 108).
  const editable = plan.activo === true && jugador.data?.activo === true
  // La misma clave que el historial por ejercicio (HistorialEjercicio).
  const completo = useQuery({
    queryKey: ['plan', jugadorId, planId],
    queryFn: () =>
      pedir(
        cliente.GET('/api/jugadores/{jugadorId}/planes/{planId}', { params: { path: { jugadorId, planId } } }),
      ),
  })

  return (
    <>
      {!planes.some((p) => p.activo) && <Alert color="cyan">No tiene un plan activo</Alert>}
      {editable && (
        <Group>
          <Button variant="light" component={Link} to={`/jugadores/${jugadorId}/planes/${planId}/editar`}>
            Editar plan
          </Button>
        </Group>
      )}
      {completo.isPending && <Loader aria-label="Cargando el plan" />}
      {completo.isError && (
        <Alert color="red" role="alert">
          {mensajeDeError(completo.error)}
        </Alert>
      )}
      {completo.isSuccess && (
        <VistaPlan
          plan={completo.data}
          jugadorId={jugadorId}
          usaRpe={jugador.data?.funciones?.rpe === true}
          soloLectura
        />
      )}
    </>
  )
}

/** El plan de un jugador para su entrenador, en /jugadores/:id/plan, en lectura (T57). */
export function PlanDeJugador() {
  const { jugadorId, elegido, elegirPlan } = useJugadorDeLaRuta()
  return (
    <Stack>
      <Encabezado jugadorId={jugadorId} vista="plan" elegido={elegido} />
      <ConPlanElegido jugadorId={jugadorId} elegido={elegido} alElegir={elegirPlan} sinPlanes={SIN_PLANES}>
        {/* Cada plan arranca con su propio estado (la semana elegida). */}
        {(plan, planes) => <PlanElegido key={plan.id} jugadorId={jugadorId} plan={plan} planes={planes} />}
      </ConPlanElegido>
    </Stack>
  )
}

/** El progreso de un jugador para su entrenador, en /jugadores/:id/progreso (T57). */
export function ProgresoDeJugador() {
  const { jugadorId, elegido, elegirPlan } = useJugadorDeLaRuta()
  const pesos = usePesoCorporal(jugadorId)
  const pesoVigente = pesos.data?.[0]?.peso ?? null
  return (
    <Stack>
      <Encabezado jugadorId={jugadorId} vista="progreso" elegido={elegido} />
      <ConPlanElegido jugadorId={jugadorId} elegido={elegido} alElegir={elegirPlan} sinPlanes={SIN_PLANES}>
        {(plan) => (
          <SeccionesDeProgreso jugadorId={jugadorId} planId={plan.id ?? 0} pesoCorporalVigente={pesoVigente} />
        )}
      </ConPlanElegido>
      <SeccionPesoCorporal jugadorId={jugadorId} editable={false} />
    </Stack>
  )
}

/** Los RM de un jugador para su entrenador, en /jugadores/:id/rm, en lectura (decisión 157). */
export function RMDeJugador() {
  const { jugadorId, elegido } = useJugadorDeLaRuta()
  return (
    <Stack>
      <Encabezado jugadorId={jugadorId} vista="rm" elegido={elegido} />
      <ListaRM jugadorId={jugadorId} textoVacio="Todavía no cargó ningún RM" />
    </Stack>
  )
}

/** Los videos de un jugador para su entrenador, en /jugadores/:id/videos: los ve y los comenta, no los borra. */
export function VideosDeJugador() {
  const { jugadorId, elegido } = useJugadorDeLaRuta()
  return (
    <Stack>
      <Encabezado jugadorId={jugadorId} vista="videos" elegido={elegido} />
      <ListaVideos jugadorId={jugadorId} puedeComentar textoVacio="Todavía no subió ningún video" />
    </Stack>
  )
}
