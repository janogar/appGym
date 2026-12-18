import {
  Accordion,
  ActionIcon,
  Alert,
  Anchor,
  Button,
  Group,
  Indicator,
  Popover,
  ScrollArea,
  Stack,
  Text,
  Title,
  UnstyledButton,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { fechaDe, rutaDelAviso, textoDe } from './push'
import type { Rol } from './token'

type Aviso = components['schemas']['AvisoResponse']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

interface GrupoDeJugador {
  jugadorId: number | undefined
  nombre: string
  avisos: Aviso[]
}

// Sin leer agrupados por jugador, los grupos del aviso más reciente al más viejo.
function agruparPorJugador(avisos: readonly Aviso[]): GrupoDeJugador[] {
  const grupos = new Map<number | undefined, GrupoDeJugador>()
  const masNuevosPrimero = [...avisos].sort((a, b) => (b.creadoEn ?? '').localeCompare(a.creadoEn ?? ''))
  for (const aviso of masNuevosPrimero) {
    const grupo = grupos.get(aviso.jugadorId)
    if (grupo) {
      grupo.avisos.push(aviso)
    } else {
      grupos.set(aviso.jugadorId, {
        jugadorId: aviso.jugadorId,
        nombre: aviso.jugadorNombre ?? '',
        avisos: [aviso],
      })
    }
  }
  return [...grupos.values()]
}

function IconoCampana({ size = 17 }: { size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={2}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      style={{ flexShrink: 0, display: 'block' }}
    >
      <path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9" />
      <path d="M10.3 21a1.94 1.94 0 0 0 3.4 0" />
    </svg>
  )
}

function FilaDeAviso({ aviso, alTocar }: { aviso: Aviso; alTocar: (aviso: Aviso) => void }) {
  return (
    <UnstyledButton onClick={() => alTocar(aviso)} py={6} px="xs" style={{ width: '100%', borderRadius: 4 }}>
      <Text size="sm" fw={600}>
        {textoDe(aviso)}
      </Text>
      <Text size="xs" c="dimmed">
        {fechaDe(aviso.creadoEn)}
      </Text>
    </UnstyledButton>
  )
}

/** Campana de avisos del encabezado: sin leer, agrupados por jugador para el entrenador (decisión 159). */
export function Campana({ rol }: { rol: Rol }) {
  const queryClient = useQueryClient()
  const navegar = useNavigate()
  const [abierta, setAbierta] = useState(false)

  const avisos = useQuery({
    queryKey: ['avisos', 'lista'],
    queryFn: () => pedir(cliente.GET('/api/yo/avisos')),
    refetchInterval: 60_000,
    refetchIntervalInBackground: false,
  })

  const invalidar = () => {
    void queryClient.invalidateQueries({ queryKey: ['avisos', 'lista'] })
  }

  const marcarLeido = useMutation({
    mutationFn: (id: number) =>
      pedir(cliente.POST('/api/yo/avisos/{id}/leido', { params: { path: { id } } })),
    onSuccess: invalidar,
    onError: (e) => notifications.show({ color: 'red', message: mensajeDeError(e) }),
  })

  const marcarTodos = useMutation({
    mutationFn: () => pedir(cliente.POST('/api/yo/avisos/leidos')),
    onSuccess: invalidar,
    onError: (e) => notifications.show({ color: 'red', message: mensajeDeError(e) }),
  })

  const sinLeer = (avisos.data ?? []).filter((aviso) => !aviso.leidoEn)
  const cantidad = sinLeer.length

  function abrirAviso(aviso: Aviso) {
    marcarLeido.mutate(aviso.id ?? 0)
    setAbierta(false)
    void navegar(rutaDelAviso(aviso))
  }

  const filas = (lista: readonly Aviso[]) => (
    <Stack gap={0}>
      {lista.map((aviso) => (
        <FilaDeAviso key={aviso.id} aviso={aviso} alTocar={abrirAviso} />
      ))}
    </Stack>
  )

  let contenido
  if (avisos.isError) {
    contenido = (
      <Alert color="red" p="xs">
        {mensajeDeError(avisos.error)}
      </Alert>
    )
  } else if (avisos.isPending) {
    contenido = (
      <Text size="sm" c="dimmed">
        Cargando…
      </Text>
    )
  } else if (cantidad === 0) {
    contenido = (
      <Text size="sm" c="dimmed">
        No tenés avisos sin leer.
      </Text>
    )
  } else if (rol === 'ENTRENADOR') {
    contenido = (
      <Accordion multiple variant="separated" chevronPosition="right">
        {agruparPorJugador(sinLeer).map((grupo) => (
          <Accordion.Item key={grupo.jugadorId ?? 'sin-jugador'} value={String(grupo.jugadorId ?? 'sin-jugador')}>
            <Accordion.Control>{`${grupo.nombre} · ${grupo.avisos.length}`}</Accordion.Control>
            <Accordion.Panel>{filas(grupo.avisos)}</Accordion.Panel>
          </Accordion.Item>
        ))}
      </Accordion>
    )
  } else {
    contenido = filas(sinLeer)
  }

  return (
    <Popover
      opened={abierta}
      onChange={setAbierta}
      position="bottom-end"
      width="min(360px, calc(100vw - 16px))"
      shadow="md"
    >
      <Popover.Target>
        <Indicator
          label={cantidad > 99 ? '99+' : cantidad}
          size={16}
          color="red"
          disabled={cantidad === 0}
          offset={4}
        >
          <ActionIcon
            variant="default"
            size="lg"
            aria-label={cantidad === 0 ? 'Avisos' : `Avisos, ${cantidad} sin leer`}
            onClick={() => setAbierta((valor) => !valor)}
          >
            <IconoCampana />
          </ActionIcon>
        </Indicator>
      </Popover.Target>
      <Popover.Dropdown p="sm">
        <Stack gap="xs">
          <Group justify="space-between" wrap="nowrap">
            <Title order={2} size="h5">
              Avisos
            </Title>
            {cantidad > 0 && (
              <Button
                size="compact-xs"
                variant="subtle"
                loading={marcarTodos.isPending}
                onClick={() => marcarTodos.mutate()}
              >
                Marcar todos leídos
              </Button>
            )}
          </Group>
          <ScrollArea.Autosize mah="70vh" type="auto">
            {contenido}
          </ScrollArea.Autosize>
          <Anchor component={Link} to="/avisos" size="sm" onClick={() => setAbierta(false)}>
            Ver todos
          </Anchor>
        </Stack>
      </Popover.Dropdown>
    </Popover>
  )
}
