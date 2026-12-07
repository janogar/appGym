import { Accordion, Alert, Badge, Button, Group, Loader, Stack, Text, Title } from '@mantine/core'
import { useQuery } from '@tanstack/react-query'
import { lazy, Suspense, useState } from 'react'
import { useSearchParams } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { hoyEnLaApi } from '../fechas'
import { useSesion } from '../sesion/contexto'
import { type AccionRM, CajonRM } from './CajonRM'
import { fechaLarga, kilos, type RangoRM } from './formatoRM'

type RMEjercicio = components['schemas']['RMEjercicioResponse']
type Registro = components['schemas']['RMEjercicioResponseItem']

// Así el gráfico (recharts) baja recién al abrir una fila (decisión 119).
const GraficoRM = lazy(() => import('./GraficoRM').then((m) => ({ default: m.GraficoRM })))

/** El rango de ?rango=: "1a" si falta o no es válido (decisión 157). */
function rangoDeLaUrl(valor: string | null): RangoRM {
  return valor === '3m' || valor === '1a' || valor === 'todo' ? valor : '1a'
}

/** "100 kg · 12/11/2026". */
function rm(registro: Registro): string {
  return `${kilos(registro.peso)} · ${fechaLarga(registro.fecha)}`
}

/** El historial, del más nuevo al más viejo, con el vigente marcado (decisión 28). Sin manejadores, en lectura. */
function Historial({
  ejercicio,
  alEditar,
  alBorrar,
}: {
  ejercicio: RMEjercicio
  alEditar?: (registro: Registro) => void
  alBorrar?: (registro: Registro) => void
}) {
  return (
    <Stack gap="xs" role="list" aria-label={`Historial de ${ejercicio.ejercicioNombre}`}>
      {(ejercicio.historial ?? []).map((registro) => (
        <Group key={registro.id} justify="space-between" wrap="nowrap" role="listitem">
          {/* En un celular, el badge baja de línea antes que cortar el peso o la fecha. */}
          <Group gap={6} style={{ flex: 1, minWidth: 0 }}>
            <Text style={{ whiteSpace: 'nowrap' }}>{rm(registro)}</Text>
            {registro.id === ejercicio.vigente?.id && (
              <Badge color="teal" variant="light" style={{ flexShrink: 0 }}>
                Vigente
              </Badge>
            )}
          </Group>
          {alEditar && alBorrar && (
            <Group gap={4} wrap="nowrap" style={{ flexShrink: 0 }}>
              <Button variant="subtle" size="compact-sm" onClick={() => alEditar(registro)}>
                Editar
              </Button>
              <Button variant="subtle" color="red" size="compact-sm" onClick={() => alBorrar(registro)}>
                Borrar
              </Button>
            </Group>
          )}
        </Group>
      ))}
    </Stack>
  )
}

/**
 * La lista de RM de un jugador: una fila por ejercicio con el vigente, el gráfico y el historial desplegables
 * (decisiones 99 y 157). Sin `edicion`, en lectura: sin "Cargar RM", "Editar" ni "Borrar".
 */
export function ListaRM({
  jugadorId,
  habilitada = true,
  textoVacio,
  edicion,
}: {
  jugadorId: number
  habilitada?: boolean
  textoVacio: string
  edicion?: {
    alCargar: () => void
    alEditar: (ejercicio: RMEjercicio, registro: Registro) => void
    alBorrar: (ejercicio: RMEjercicio, registro: Registro) => void
  }
}) {
  const [parametros, setParametros] = useSearchParams()
  const [abierto, setAbierto] = useState<string | null>(null)
  const rango = rangoDeLaUrl(parametros.get('rango'))
  const rms = useQuery({
    queryKey: ['rm', jugadorId],
    queryFn: () => pedir(cliente.GET('/api/jugadores/{jugadorId}/rm', { params: { path: { jugadorId } } })),
    enabled: habilitada,
  })

  function cambiarRango(nuevo: RangoRM) {
    setParametros(
      (previos) => {
        const nuevos = new URLSearchParams(previos)
        nuevos.set('rango', nuevo)
        return nuevos
      },
      { replace: true },
    )
  }

  const botonCargar = edicion && <Button onClick={edicion.alCargar}>Cargar RM</Button>

  if (rms.isPending) {
    return <Loader aria-label="Cargando" />
  }
  if (rms.isError) {
    return (
      <Alert color="red" role="alert">
        {rms.error instanceof ErrorApi ? rms.error.detalle : 'Ocurrió un error inesperado.'}
      </Alert>
    )
  }
  if (rms.data.length === 0) {
    return (
      <Stack align="flex-start">
        <Text>{textoVacio}</Text>
        {botonCargar}
      </Stack>
    )
  }
  return (
    <Stack align="stretch">
      {botonCargar && <Group>{botonCargar}</Group>}
      <Accordion variant="separated" value={abierto} onChange={setAbierto}>
        {rms.data.map((ejercicio) => (
          <Accordion.Item key={ejercicio.ejercicioId} value={String(ejercicio.ejercicioId)}>
            <Accordion.Control>
              <Text fw={600}>{ejercicio.ejercicioNombre}</Text>
              {ejercicio.vigente && (
                <Text size="sm" c="dimmed">
                  {rm(ejercicio.vigente)}
                </Text>
              )}
            </Accordion.Control>
            <Accordion.Panel>
              <Stack>
                {abierto === String(ejercicio.ejercicioId) && (
                  <Suspense fallback={<Loader size="sm" aria-label="Cargando gráfico" />}>
                    <GraficoRM
                      ejercicioNombre={ejercicio.ejercicioNombre ?? ''}
                      historial={ejercicio.historial}
                      rango={rango}
                      alCambiarRango={cambiarRango}
                    />
                  </Suspense>
                )}
                <Historial
                  ejercicio={ejercicio}
                  alEditar={edicion && ((registro) => edicion.alEditar(ejercicio, registro))}
                  alBorrar={edicion && ((registro) => edicion.alBorrar(ejercicio, registro))}
                />
              </Stack>
            </Accordion.Panel>
          </Accordion.Item>
        ))}
      </Accordion>
    </Stack>
  )
}

/** Los RM del jugador: una fila por ejercicio con el vigente y el historial desplegable (decisión 99). */
export function RM() {
  const { sesion } = useSesion()
  const jugadorId = sesion.estado === 'con-sesion' ? sesion.usuario.id : 0
  const [parametros, setParametros] = useSearchParams()
  // El aviso "Cargá tu RM" del plan llega con ?cargar=<ejercicioBaseId> y abre el alta.
  const [accion, setAccion] = useState<AccionRM | null>(() => {
    const cargar = parametros.get('cargar')
    return cargar === null ? null : { tipo: 'alta', ejercicioId: cargar === '' ? null : cargar }
  })
  const hoy = hoyEnLaApi()

  function cerrar() {
    setAccion(null)
    if (parametros.has('cargar')) {
      setParametros(
        (previos) => {
          const nuevos = new URLSearchParams(previos)
          nuevos.delete('cargar')
          return nuevos
        },
        { replace: true },
      )
    }
  }

  function elegido(ejercicio: RMEjercicio, registro: Registro) {
    return {
      id: registro.id ?? 0,
      ejercicioNombre: ejercicio.ejercicioNombre ?? '',
      peso: registro.peso ?? 0,
      fecha: registro.fecha ?? '',
    }
  }

  return (
    <Stack>
      <Title order={1} size="h2">
        Mis RM
      </Title>
      <ListaRM
        jugadorId={jugadorId}
        habilitada={sesion.estado === 'con-sesion'}
        textoVacio="Todavía no cargaste ningún RM"
        edicion={{
          alCargar: () => setAccion({ tipo: 'alta', ejercicioId: null }),
          alEditar: (ejercicio, registro) => setAccion({ tipo: 'editar', registro: elegido(ejercicio, registro) }),
          alBorrar: (ejercicio, registro) => setAccion({ tipo: 'borrar', registro: elegido(ejercicio, registro) }),
        }}
      />
      <CajonRM accion={accion} hoy={hoy} jugadorId={jugadorId} alCerrar={cerrar} />
    </Stack>
  )
}
