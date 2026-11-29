import { Alert, Badge, Button, Card, Drawer, Group, Loader, Stack, Text, Title } from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { fechaEnLaApi } from '../fechas'
import { fechaCorta } from './formatoProgreso'
import { Confirmacion } from './Jugadores'

type Codigo = components['schemas']['CodigoInvitacionResponse']
type Estado = NonNullable<Codigo['estado']>

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'

const ESTADOS: Record<Estado, { etiqueta: string; color: string }> = {
  PENDIENTE: { etiqueta: 'Pendiente', color: 'blue' },
  USADO: { etiqueta: 'Usado', color: 'teal' },
  VENCIDO: { etiqueta: 'Vencido', color: 'gray' },
  REVOCADO: { etiqueta: 'Revocado', color: 'red' },
}

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

/** Un instante de la API como "1/12", en la zona de la API (decisión 96). */
function diaYMes(instante: string | undefined): string {
  return instante === undefined ? '' : fechaCorta(fechaEnLaApi(new Date(instante)))
}

/** El link del registro con el código, armado con el origen de la página (decisión 103). */
function linkDe(codigo: string): string {
  return `${window.location.origin}/registro?codigo=${codigo}`
}

const PUEDE_COMPARTIR = () => typeof navigator.share === 'function'

/** Comparte el link con la Web Share API o, si el navegador no la tiene, lo copia al portapapeles. */
async function compartir(codigo: string) {
  const link = linkDe(codigo)
  if (PUEDE_COMPARTIR()) {
    try {
      await navigator.share({ text: `Te invito a Erreme: ${link}` })
    } catch {
      // Cancelar el diálogo de compartir no es un error para mostrar.
    }
    return
  }
  try {
    await navigator.clipboard.writeText(link)
    notifications.show({ color: 'green', message: 'Link copiado' })
  } catch {
    notifications.show({ color: 'red', message: 'No se pudo copiar el link' })
  }
}

function BotonCompartir({ codigo, ...props }: { codigo: string; variant?: string; size?: string }) {
  return (
    <Button {...props} onClick={() => void compartir(codigo)}>
      {PUEDE_COMPARTIR() ? 'Compartir' : 'Copiar link'}
    </Button>
  )
}

/** El dato de cada estado: vencimiento, quién lo usó o la fecha. */
function detalle(codigo: Codigo, nombres: Map<number, string>): string {
  switch (codigo.estado) {
    case 'PENDIENTE':
      return `Vence el ${diaYMes(codigo.venceEn)}`
    case 'USADO': {
      const nombre = codigo.usadoPorId === undefined ? undefined : nombres.get(codigo.usadoPorId)
      return nombre === undefined ? `Usado el ${diaYMes(codigo.usadoEn)}` : `Lo usó ${nombre}`
    }
    case 'VENCIDO':
      return `Venció el ${diaYMes(codigo.venceEn)}`
    case 'REVOCADO':
      return `Revocado el ${diaYMes(codigo.revocadoEn)}`
    default:
      return ''
  }
}

/** Los códigos de invitación del entrenador: generar, compartir y revocar (decisiones 16, 62 y 103). */
export function Codigos() {
  const queryClient = useQueryClient()
  const codigos = useQuery({
    queryKey: ['codigos'],
    queryFn: () => pedir(cliente.GET('/api/codigos-invitacion')),
  })
  // Para mostrar quién usó cada código.
  const jugadores = useQuery({
    queryKey: ['jugadores'],
    queryFn: () => pedir(cliente.GET('/api/jugadores')),
  })
  const [generado, setGenerado] = useState<string | null>(null)
  const [aRevocar, setARevocar] = useState<Codigo | null>(null)

  const generar = useMutation({
    mutationFn: () => pedir(cliente.POST('/api/codigos-invitacion')),
    onSuccess: (codigo) => {
      setGenerado(codigo.codigo ?? null)
      void queryClient.invalidateQueries({ queryKey: ['codigos'] })
    },
    onError: (e) => notifications.show({ color: 'red', message: mensajeDeError(e) }),
  })

  const revocar = useMutation({
    mutationFn: (codigo: Codigo) =>
      pedir(cliente.POST('/api/codigos-invitacion/{id}/revocar', { params: { path: { id: codigo.id ?? 0 } } })),
    onSuccess: (_respuesta, codigo) =>
      notifications.show({ color: 'green', message: `Revocaste el código ${codigo.codigo}` }),
    // El 409 (ya se usó) dice que la lista quedó vieja: se vuelve a pedir igual.
    onError: (e) => notifications.show({ color: 'red', message: mensajeDeError(e) }),
    onSettled: () => {
      void queryClient.invalidateQueries({ queryKey: ['codigos'] })
      setARevocar(null)
    },
  })

  const nombres = new Map(
    (jugadores.data ?? []).map((jugador) => [
      jugador.id ?? 0,
      [jugador.nombre, jugador.apellido].filter(Boolean).join(' '),
    ]),
  )

  const botonGenerar = (
    <Button loading={generar.isPending} onClick={() => generar.mutate()}>
      Generar código
    </Button>
  )

  function lista() {
    if (codigos.isPending) {
      return <Loader aria-label="Cargando" />
    }
    if (codigos.isError) {
      return (
        <Alert color="red" role="alert">
          {mensajeDeError(codigos.error)}
        </Alert>
      )
    }
    if (codigos.data.length === 0) {
      return (
        <Stack align="flex-start">
          <Text>Todavía no generaste códigos</Text>
          {botonGenerar}
        </Stack>
      )
    }
    return (
      <Stack>
        <Group>{botonGenerar}</Group>
        <Stack gap="xs" role="list" aria-label="Códigos">
          {codigos.data.map((codigo) => {
            const estado = codigo.estado === undefined ? undefined : ESTADOS[codigo.estado]
            return (
              <Card key={codigo.id} withBorder padding="sm" role="listitem" aria-label={codigo.codigo}>
                <Group justify="space-between" gap="xs">
                  <Stack gap={2}>
                    <Group gap={6}>
                      <Text fw={600} ff="monospace">
                        {codigo.codigo}
                      </Text>
                      {estado !== undefined && (
                        <Badge color={estado.color} variant="light">
                          {estado.etiqueta}
                        </Badge>
                      )}
                    </Group>
                    <Text size="sm" c="dimmed">
                      {detalle(codigo, nombres)}
                    </Text>
                  </Stack>
                  {codigo.estado === 'PENDIENTE' && (
                    <Group gap={4} wrap="nowrap">
                      <BotonCompartir codigo={codigo.codigo ?? ''} variant="subtle" size="compact-sm" />
                      <Button variant="subtle" color="red" size="compact-sm" onClick={() => setARevocar(codigo)}>
                        Revocar
                      </Button>
                    </Group>
                  )}
                </Group>
              </Card>
            )
          })}
        </Stack>
      </Stack>
    )
  }

  return (
    <Stack>
      <Title order={1} size="h2">
        Invitaciones
      </Title>
      {lista()}
      <Drawer
        opened={generado !== null}
        onClose={() => setGenerado(null)}
        position="bottom"
        // Del alto del contenido, hasta el 90 % de la pantalla (como los otros cajones).
        styles={{ content: { flex: '0 0 auto', width: '100%', height: 'auto', maxHeight: '90dvh' } }}
        title="Código generado"
      >
        {generado !== null && (
          <Stack gap="sm" align="center">
            <Text fz={32} fw={700} ff="monospace">
              {generado}
            </Text>
            <Text size="sm" c="dimmed" ta="center" style={{ overflowWrap: 'anywhere' }}>
              {linkDe(generado)}
            </Text>
            <Group grow w="100%">
              <Button variant="default" onClick={() => setGenerado(null)}>
                Cerrar
              </Button>
              <BotonCompartir codigo={generado} />
            </Group>
          </Stack>
        )}
      </Drawer>
      <Confirmacion
        abierto={aRevocar !== null}
        titulo="Revocar código"
        boton="Revocar"
        rojo
        enviando={revocar.isPending}
        alConfirmar={() => aRevocar !== null && revocar.mutate(aRevocar)}
        alCerrar={() => setARevocar(null)}
      >
        <Text>¿Revocar el código {aRevocar?.codigo}? El link deja de servir.</Text>
      </Confirmacion>
    </Stack>
  )
}
