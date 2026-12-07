import { Alert, Anchor, Button, Card, Group, Loader, Stack, Switch, Text, Title } from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { esIphoneSinInstalar, rutaDelAviso, soportaPush, suscribir, suscripcionActual } from '../sesion/push'

type Aviso = components['schemas']['AvisoResponse']
type TipoAviso = NonNullable<Aviso['tipo']>
type Preferencias = components['schemas']['PreferenciasAvisosResponse']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

const ETIQUETA_DEL_TIPO: Record<TipoAviso, string> = {
  ENTRENAMIENTO_EMPEZADO: 'Empezó a entrenar',
  DIA_TERMINADO: 'Terminó el día',
  RM_NUEVO: 'RM nuevo',
  CLIP_SUBIDO: 'Video subido',
  COMENTARIO: 'Comentario del día',
  CLIP_COMENTADO: 'Comentario en tu video',
  PLAN_ASIGNADO: 'Plan nuevo',
}

/** El mismo texto que arma el servidor para el push. */
function textoDe(aviso: Aviso): string {
  const jugador = aviso.jugadorNombre ?? ''
  switch (aviso.tipo) {
    case 'ENTRENAMIENTO_EMPEZADO':
      return `${jugador} empezó a entrenar`
    case 'DIA_TERMINADO':
      return `${jugador} terminó el día`
    case 'RM_NUEVO':
      return aviso.ejercicioNombre
        ? `${jugador} tiene un RM nuevo en ${aviso.ejercicioNombre}`
        : `${jugador} tiene un RM nuevo`
    case 'CLIP_SUBIDO':
      return `${jugador} subió un video`
    case 'COMENTARIO':
      return `${jugador} dejó un comentario`
    case 'CLIP_COMENTADO':
      return 'Tu entrenador comentó tu video'
    case 'PLAN_ASIGNADO':
      return 'Tenés un plan nuevo'
    default:
      return 'Aviso'
  }
}

function fechaDe(iso: string | undefined): string {
  return iso ? new Date(iso).toLocaleString('es-AR', { dateStyle: 'short', timeStyle: 'short' }) : ''
}

/** Estado de los avisos push en este celular (decisión 159). */
function EsteCelular() {
  const queryClient = useQueryClient()
  const [permiso, setPermiso] = useState<NotificationPermission | null>(() =>
    typeof Notification === 'undefined' ? null : Notification.permission,
  )

  const clave = useQuery({
    queryKey: ['avisos', 'clave'],
    queryFn: () => pedir(cliente.GET('/api/push/clave-publica')),
  })
  const suscripcion = useQuery({
    queryKey: ['avisos', 'suscripcion'],
    queryFn: suscripcionActual,
  })

  const activar = useMutation({
    mutationFn: async (clavePublica: string) => {
      const resultado = await Notification.requestPermission()
      setPermiso(resultado)
      if (resultado !== 'granted') {
        return
      }
      const datos = await suscribir(clavePublica)
      await pedir(cliente.POST('/api/yo/suscripciones-push', { body: datos }))
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['avisos', 'suscripcion'] })
    },
  })

  const prueba = useMutation({
    mutationFn: () => pedir(cliente.POST('/api/yo/suscripciones-push/prueba')),
    onSuccess: (respuesta) =>
      notifications.show({
        color: 'green',
        message: `Aviso de prueba enviado a ${respuesta.enviadas ?? 0} celular(es).`,
      }),
    onError: (e) => notifications.show({ color: 'red', message: mensajeDeError(e) }),
  })

  function contenido() {
    if (esIphoneSinInstalar()) {
      return (
        <Text size="sm">
          Para recibir avisos en el iPhone, primero instalá la app: tocá Compartir → Agregar a inicio y abrila desde el
          ícono.
        </Text>
      )
    }
    if (!soportaPush()) {
      return <Text size="sm">Este navegador no permite avisos en el celular.</Text>
    }
    if (clave.isPending || suscripcion.isPending) {
      return <Loader aria-label="Cargando" />
    }
    if (clave.isError) {
      return (
        <Alert color="red" role="alert">
          {mensajeDeError(clave.error)}
        </Alert>
      )
    }
    const clavePublica = clave.data.clavePublica
    if (clavePublica === null || clavePublica === undefined) {
      return <Text size="sm">Los avisos no están configurados en el servidor.</Text>
    }
    if (permiso === 'denied') {
      return (
        <Text size="sm">
          El navegador bloqueó los avisos de esta página. Para activarlos, permitilos en los ajustes del navegador.
        </Text>
      )
    }
    if (permiso === 'granted' && suscripcion.data) {
      return (
        <Stack gap="xs" align="flex-start">
          <Text size="sm">Los avisos están activados en este celular.</Text>
          <Button variant="light" loading={prueba.isPending} onClick={() => prueba.mutate()}>
            Mandar aviso de prueba
          </Button>
        </Stack>
      )
    }
    return (
      <Stack gap="xs" align="flex-start">
        <Text size="sm">Los avisos están desactivados en este celular.</Text>
        {activar.isError && (
          <Alert color="red" role="alert">
            {mensajeDeError(activar.error)}
          </Alert>
        )}
        <Button loading={activar.isPending} onClick={() => activar.mutate(clavePublica)}>
          Activar avisos en este celular
        </Button>
      </Stack>
    )
  }

  return (
    <Stack gap="xs">
      <Title order={2} size="h4">
        Este celular
      </Title>
      {contenido()}
    </Stack>
  )
}

/** Un interruptor por tipo de aviso; apaga o prende los que el usuario no quiere. */
function Interruptores() {
  const queryClient = useQueryClient()

  const preferencias = useQuery({
    queryKey: ['avisos', 'preferencias'],
    queryFn: () => pedir(cliente.GET('/api/yo/preferencias-avisos')),
  })

  const guardar = useMutation({
    mutationFn: (apagados: TipoAviso[]) =>
      pedir(cliente.PUT('/api/yo/preferencias-avisos', { body: { apagados } })),
    onSuccess: (respuesta) => queryClient.setQueryData<Preferencias>(['avisos', 'preferencias'], respuesta),
    onError: (e) => notifications.show({ color: 'red', message: mensajeDeError(e) }),
  })

  function cambiar(tipo: TipoAviso, activo: boolean) {
    const apagados = (preferencias.data?.tipos ?? [])
      .filter((p) => p.tipo !== undefined && (p.tipo === tipo ? !activo : !p.activo))
      .map((p) => p.tipo as TipoAviso)
    guardar.mutate(apagados)
  }

  function contenido() {
    if (preferencias.isPending) {
      return <Loader aria-label="Cargando" />
    }
    if (preferencias.isError) {
      return (
        <Alert color="red" role="alert">
          {mensajeDeError(preferencias.error)}
        </Alert>
      )
    }
    return (preferencias.data.tipos ?? []).map((p) =>
      p.tipo === undefined ? null : (
        <Switch
          key={p.tipo}
          label={ETIQUETA_DEL_TIPO[p.tipo]}
          checked={p.activo ?? false}
          disabled={guardar.isPending}
          onChange={(evento) => cambiar(p.tipo as TipoAviso, evento.currentTarget.checked)}
        />
      ),
    )
  }

  return (
    <Stack gap="xs">
      <Title order={2} size="h4">
        Qué avisos querés recibir
      </Title>
      {contenido()}
    </Stack>
  )
}

function ListaDeAvisos() {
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

  if (avisos.isPending) {
    return <Loader aria-label="Cargando" />
  }
  if (avisos.isError) {
    return (
      <Alert color="red" role="alert">
        {mensajeDeError(avisos.error)}
      </Alert>
    )
  }
  if (avisos.data.length === 0) {
    return <Text>No tenés avisos.</Text>
  }
  return (
    <Stack gap="xs" role="list">
      {avisos.data.map((aviso) => {
        const leido = aviso.leidoEn !== undefined && aviso.leidoEn !== null
        return (
          <Card key={aviso.id} withBorder padding="sm" role="listitem" style={{ opacity: leido ? 0.6 : 1 }}>
            <Group justify="space-between" align="center" wrap="wrap" gap="xs">
              <Stack gap={2} style={{ minWidth: 0, flex: 1 }}>
                <Text fw={leido ? 400 : 600}>{textoDe(aviso)}</Text>
                <Text size="sm" c="dimmed" className="vk-num">
                  {fechaDe(aviso.creadoEn)}
                </Text>
              </Stack>
              <Group gap="xs">
                <Anchor component={Link} to={rutaDelAviso(aviso)}>
                  Ver
                </Anchor>
                {!leido && (
                  <Button
                    size="compact-sm"
                    variant="light"
                    loading={marcandoId === aviso.id}
                    onClick={() => marcarLeido.mutate(aviso.id as number)}
                  >
                    Leído
                  </Button>
                )}
              </Group>
            </Group>
          </Card>
        )
      })}
    </Stack>
  )
}

/** Avisos del usuario: este celular, qué tipos recibir y la lista (T145, decisión 159). */
export function Avisos() {
  return (
    <Stack gap="lg">
      <Title order={1} size="h2">
        Avisos
      </Title>
      <EsteCelular />
      <Interruptores />
      <Stack gap="xs">
        <Title order={2} size="h4">
          Últimos avisos
        </Title>
        <ListaDeAvisos />
      </Stack>
    </Stack>
  )
}
