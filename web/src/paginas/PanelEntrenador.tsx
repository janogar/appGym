import { Alert, Anchor, Badge, Button, Card, Group, Loader, SimpleGrid, Stack, Text, Title } from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { fechaCorta, porcentaje } from './formatoProgreso'
import { kilos } from './formatoRM'
import { fechaDe, rutaDelAviso, textoDe } from '../sesion/push'

type JugadorPanel = components['schemas']['PanelEntrenadorResponseJugador']
type ComentarioSinLeer = components['schemas']['PanelEntrenadorResponseComentarioSinLeer']
type RmNuevo = components['schemas']['PanelEntrenadorResponseRmNuevo']

interface ComentarioConJugador {
  jugadorId: number
  jugadorNombre: string
  comentario: ComentarioSinLeer
}

interface RmConJugador {
  jugadorId: number
  jugadorNombre: string
  rm: RmNuevo
}

interface PedidoLeido {
  jugadorId: number
  planId: number
  diaId: number
  comentarioId: number
}

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

function nombreDe(jugador: JugadorPanel): string {
  return [jugador.nombre, jugador.apellido].filter(Boolean).join(' ')
}

function badgeDeHoy(jugador: JugadorPanel): { etiqueta: string; color: string } {
  if (jugador.planActivoId === undefined || jugador.planActivoId === null) {
    return { etiqueta: 'Sin plan', color: 'gray' }
  }
  if (!jugador.tieneDiaHoy) {
    return { etiqueta: 'Descanso hoy', color: 'gray' }
  }
  if (jugador.entrenoHoy) {
    return { etiqueta: 'Entrenó hoy', color: 'green' }
  }
  return { etiqueta: 'Pendiente hoy', color: 'yellow' }
}

/** Tarjeta de un jugador activo en el panel del entrenador (decisión 125). */
function TarjetaJugador({ jugador }: { jugador: JugadorPanel }) {
  const nombre = nombreDe(jugador)
  const hoy = badgeDeHoy(jugador)
  const cantidadRm = jugador.rmNuevos?.length ?? 0
  const cantidadComentarios = jugador.comentariosSinLeer?.length ?? 0
  const planificados = jugador.diasPlanificadosSemana ?? 0
  const entrenados = jugador.diasEntrenadosSemana ?? 0

  return (
    <Card withBorder padding="sm" role="listitem" aria-label={nombre}>
      <Stack gap={6}>
        <Group justify="space-between" align="flex-start" wrap="wrap" gap="xs">
          <Stack gap={2} style={{ minWidth: 0, flex: 1 }}>
            <Anchor component={Link} to={`/jugadores/${jugador.id}/plan`} fw={600}>
              {nombre}
            </Anchor>
            <Text size="sm" c="dimmed">
              {jugador.planActivoNombre ?? 'Sin plan activo'}
            </Text>
          </Stack>
          <Badge color={hoy.color} variant="light">
            {hoy.etiqueta}
          </Badge>
        </Group>
        <Text size="sm" className="vk-num">
          Semana: {entrenados}/{planificados} días · Cumplimiento: {porcentaje(jugador.cumplimientoSemana)}
        </Text>
        {jugador.cumplimientoSemana !== undefined && jugador.cumplimientoSemana !== null && (
          <div aria-hidden="true" className="vk-progress-track">
            <div
              className="vk-progress-fill"
              data-estado={
                jugador.cumplimientoBajo ? 'bajo' : jugador.cumplimientoSemana >= 100 ? 'completo' : undefined
              }
              style={{ width: `${Math.min(100, Math.max(0, Math.round(jugador.cumplimientoSemana)))}%` }}
            />
          </div>
        )}
        {(jugador.cumplimientoBajo || cantidadRm > 0 || cantidadComentarios > 0) && (
          <Group gap="xs" wrap="wrap">
            {jugador.cumplimientoBajo && (
              <Badge color="red" variant="light">
                Cumplimiento bajo
              </Badge>
            )}
            {cantidadRm > 0 && (
              <Badge color="teal" variant="light">
                {cantidadRm === 1 ? '1 RM nuevo' : `${cantidadRm} RM nuevos`}
              </Badge>
            )}
            {cantidadComentarios > 0 && (
              <Badge color="cyan" variant="light">
                {cantidadComentarios === 1 ? '1 comentario sin leer' : `${cantidadComentarios} comentarios sin leer`}
              </Badge>
            )}
          </Group>
        )}
      </Stack>
    </Card>
  )
}

/** Avisos sin leer del entrenador (decisión 159). */
function Novedades() {
  const queryClient = useQueryClient()
  const [marcandoId, setMarcandoId] = useState<number | null>(null)

  const avisos = useQuery({
    queryKey: ['avisos', 'lista'],
    queryFn: () => pedir(cliente.GET('/api/yo/avisos')),
  })

  const marcarLeido = useMutation({
    mutationFn: (id: number) =>
      pedir(cliente.POST('/api/yo/avisos/{id}/leido', { params: { path: { id } } })),
    onMutate: (id) => setMarcandoId(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['avisos', 'lista'] })
    },
    onError: (e) => notifications.show({ color: 'red', message: mensajeDeError(e) }),
    onSettled: () => setMarcandoId(null),
  })

  if (avisos.isError) {
    return <Alert color="red">{mensajeDeError(avisos.error)}</Alert>
  }
  if (avisos.isPending) {
    return null
  }
  const sinLeer = avisos.data.filter((aviso) => !aviso.leidoEn)
  if (sinLeer.length === 0) {
    return null
  }

  return (
    <Stack gap="xs">
      <Title order={2} size="h4">
        Novedades
      </Title>
      <Stack gap="xs" role="list" aria-label="Novedades">
        {sinLeer.map((aviso) => (
          <Card key={aviso.id} withBorder padding="sm" role="listitem">
            <Group justify="space-between" align="flex-start" gap="xs" wrap="wrap">
              <Stack gap={2} style={{ minWidth: 0, flex: 1 }}>
                <Anchor component={Link} to={rutaDelAviso(aviso)} fw={600}>
                  {textoDe(aviso)}
                </Anchor>
                <Text size="sm" c="dimmed">
                  {fechaDe(aviso.creadoEn)}
                </Text>
              </Stack>
              <Button
                size="xs"
                variant="light"
                loading={marcandoId === aviso.id}
                onClick={() => marcarLeido.mutate(aviso.id ?? 0)}
              >
                Leído
              </Button>
            </Group>
          </Card>
        ))}
      </Stack>
    </Stack>
  )
}

/** Panel del entrenador "Hoy / esta semana" (T83, decisión 125). */
export function PanelEntrenador() {
  const queryClient = useQueryClient()
  const [marcandoId, setMarcandoId] = useState<number | null>(null)

  const panel = useQuery({
    queryKey: ['entrenador', 'panel'],
    queryFn: () => pedir(cliente.GET('/api/entrenador/panel')),
  })

  const marcarLeido = useMutation({
    mutationFn: ({ jugadorId, planId, diaId }: PedidoLeido) =>
      pedir(
        cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/comentario/leido', {
          params: { path: { jugadorId, planId, diaId } },
        }),
      ),
    onMutate: ({ comentarioId }) => setMarcandoId(comentarioId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['entrenador', 'panel'] })
    },
    onError: (e) => notifications.show({ color: 'red', message: mensajeDeError(e) }),
    onSettled: () => setMarcandoId(null),
  })

  function contenido() {
    if (panel.isPending) {
      return <Loader aria-label="Cargando" />
    }
    if (panel.isError) {
      return (
        <Alert color="red" role="alert">
          {mensajeDeError(panel.error)}
        </Alert>
      )
    }

    const jugadores = panel.data.jugadores ?? []
    if (jugadores.length === 0) {
      return (
        <Stack align="flex-start" gap="xs">
          <Text>Todavía no tenés jugadores activos</Text>
          <Group>
            <Button component={Link} to="/jugadores">
              Ir a jugadores
            </Button>
            <Button variant="default" component={Link} to="/codigos">
              Invitar
            </Button>
          </Group>
        </Stack>
      )
    }

    const comentariosSinLeer: ComentarioConJugador[] = jugadores.flatMap((jugador) =>
      (jugador.comentariosSinLeer ?? []).map((comentario) => ({
        jugadorId: jugador.id ?? 0,
        jugadorNombre: nombreDe(jugador),
        comentario,
      })),
    )

    const rmNuevos: RmConJugador[] = jugadores.flatMap((jugador) =>
      (jugador.rmNuevos ?? []).map((rm) => ({
        jugadorId: jugador.id ?? 0,
        jugadorNombre: nombreDe(jugador),
        rm,
      })),
    )

    const entrenaronHoy = jugadores.filter((j) => j.entrenoHoy).length

    return (
      <Stack gap="lg">
        <SimpleGrid cols={{ base: 2, sm: 4 }} spacing="xs" aria-label="Resumen">
          <Card withBorder padding="sm" className="vk-kpi-card" data-acento="volt">
            <Text size="xs" c="dimmed" fw={600}>
              Activos
            </Text>
            <Text fz="xl" fw={800} className="vk-num">
              {jugadores.length}
            </Text>
          </Card>
          <Card withBorder padding="sm" className="vk-kpi-card" data-acento="done">
            <Text size="xs" c="dimmed" fw={600}>
              Entrenaron hoy
            </Text>
            <Text fz="xl" fw={800} c="teal" className="vk-num">
              {entrenaronHoy}
            </Text>
          </Card>
          <Card withBorder padding="sm" className="vk-kpi-card" data-acento="volt">
            <Text size="xs" c="dimmed" fw={600}>
              RM nuevos
            </Text>
            <Text fz="xl" fw={800} className="vk-num">
              {rmNuevos.length}
            </Text>
          </Card>
          <Card withBorder padding="sm" className="vk-kpi-card" data-acento="cyan">
            <Text size="xs" c="dimmed" fw={600}>
              Comentarios
            </Text>
            <Text fz="xl" fw={800} c="cyan" className="vk-num">
              {comentariosSinLeer.length}
            </Text>
          </Card>
        </SimpleGrid>

        {comentariosSinLeer.length > 0 && (
          <Stack gap="xs">
            <Title order={2} size="h4">
              Comentarios sin leer
            </Title>
            <Stack gap="xs" role="list" aria-label="Comentarios sin leer">
              {comentariosSinLeer.map(({ jugadorId, jugadorNombre, comentario }) => {
                const comentarioId = comentario.id ?? 0
                const planId = comentario.planId ?? 0
                const diaId = comentario.diaId ?? 0
                return (
                  <Card key={comentarioId} withBorder padding="sm" role="listitem">
                    <Stack gap={6}>
                      <Group justify="space-between" align="flex-start" gap="xs" wrap="wrap">
                        <Stack gap={2} style={{ minWidth: 0, flex: 1 }}>
                          <Group gap="xs" wrap="wrap">
                            <Anchor
                              component={Link}
                              to={`/jugadores/${jugadorId}/plan?plan=${planId}&dia=${diaId}`}
                              fw={600}
                            >
                              {jugadorNombre}
                            </Anchor>
                            <Text size="sm" c="dimmed">
                              {fechaCorta(comentario.fechaDia)}
                              {comentario.nombreDia ? ` · ${comentario.nombreDia}` : ''}
                            </Text>
                            {comentario.editadoEn && (
                              <Badge color="gray" variant="light" size="sm">
                                Editado
                              </Badge>
                            )}
                          </Group>
                          <Text size="sm" style={{ whiteSpace: 'pre-wrap' }}>
                            {comentario.texto}
                          </Text>
                        </Stack>
                        <Button
                          size="xs"
                          variant="light"
                          loading={marcandoId === comentarioId}
                          onClick={() =>
                            marcarLeido.mutate({ jugadorId, planId, diaId, comentarioId })
                          }
                        >
                          Leído
                        </Button>
                      </Group>
                    </Stack>
                  </Card>
                )
              })}
            </Stack>
          </Stack>
        )}

        {rmNuevos.length > 0 && (
          <Stack gap="xs">
            <Title order={2} size="h4">
              RM nuevos esta semana
            </Title>
            <Stack gap="xs" role="list" aria-label="RM nuevos esta semana">
              {rmNuevos.map(({ jugadorId, jugadorNombre, rm }) => (
                <Card key={rm.id} withBorder padding="sm" role="listitem">
                  <Group justify="space-between" wrap="wrap" gap="xs">
                    <Group gap="xs" wrap="wrap">
                      <Anchor component={Link} to={`/jugadores/${jugadorId}/rm`} fw={600}>
                        {jugadorNombre}
                      </Anchor>
                      <Text size="sm">{rm.ejercicioNombre}</Text>
                    </Group>
                    <Group gap="xs">
                      <Badge color="teal" variant="light">
                        {kilos(rm.peso)}
                      </Badge>
                      <Text size="sm" c="dimmed">
                        {fechaCorta(rm.fecha)}
                      </Text>
                    </Group>
                  </Group>
                </Card>
              ))}
            </Stack>
          </Stack>
        )}

        <Stack gap="xs">
          <Title order={2} size="h4">
            Jugadores
          </Title>
          <SimpleGrid cols={{ base: 1, md: 2 }} spacing="sm" role="list" aria-label="Jugadores">
            {jugadores.map((jugador) => (
              <TarjetaJugador key={jugador.id} jugador={jugador} />
            ))}
          </SimpleGrid>
        </Stack>
      </Stack>
    )
  }

  return (
    <Stack>
      <Stack gap={2}>
        <Title order={1} size="h2">
          Hoy
        </Title>
        {panel.isSuccess && (
          <Text size="sm" c="dimmed">
            Hoy {fechaCorta(panel.data.hoy)} · Semana del {fechaCorta(panel.data.inicioSemana)} al{' '}
            {fechaCorta(panel.data.finSemana)}
          </Text>
        )}
      </Stack>
      <Novedades />
      {contenido()}
    </Stack>
  )
}
