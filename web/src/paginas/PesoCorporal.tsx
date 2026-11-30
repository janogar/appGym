import { LineChart } from '@mantine/charts'
import { Alert, Badge, Button, Drawer, Group, Paper, Stack, Text, TextInput, Title } from '@mantine/core'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { hoyEnLaApi } from '../fechas'
import { fechaCorta, fuerzaRelativa } from './formatoProgreso'
import { fechaLarga, kilos } from './formatoRM'
import { usePesoCorporal } from './consultaPesoCorporal'

type RegistroPeso = components['schemas']['RegistroPesoCorporalResponse']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const DECIMAL = /^\d+([.,]\d+)?$/

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

/** "2026-11-12" → "12/11". */
function diaYMes(fecha: string | undefined): string {
  return fechaLarga(fecha).split('/').slice(0, 2).join('/')
}

/** 78.5 → "78,5", para precargar el peso. */
function conComa(valor: number | undefined): string {
  return valor === undefined ? '' : String(valor).replace('.', ',')
}

/** El último registro de cada fecha, de la más vieja a la más nueva, para el gráfico de línea. */
function seriePesoPorFecha(registros: RegistroPeso[]): { fecha: string; Peso: number }[] {
  const porFecha = new Map<string, number>()
  for (const r of registros) {
    if (r.fecha && !porFecha.has(r.fecha) && r.peso !== undefined) {
      porFecha.set(r.fecha, r.peso)
    }
  }
  return [...porFecha]
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([fecha, peso]) => ({ fecha: fechaCorta(fecha), Peso: peso }))
}

type AccionPeso =
  | { tipo: 'alta' }
  | { tipo: 'editar'; registro: RegistroPeso }
  | { tipo: 'borrar'; registro: RegistroPeso }

interface Errores {
  peso?: string
  fecha?: string
}

function validar(peso: string, fecha: string, hoy: string): Errores {
  const errores: Errores = {}
  const texto = peso.trim()
  if (!DECIMAL.test(texto) || Number(texto.replace(',', '.')) <= 0) {
    errores.peso = 'Ingresá un peso mayor que 0 (con coma decimal)'
  }
  if (fecha === '') {
    errores.fecha = 'Elegí una fecha'
  } else if (fecha > hoy) {
    errores.fecha = 'La fecha no puede ser futura'
  }
  return errores
}

function Formulario({
  editando,
  hoy,
  enviando,
  alEnviar,
  alCancelar,
}: {
  editando: RegistroPeso | null
  hoy: string
  enviando: boolean
  alEnviar: (datos: { peso: number; fecha: string }) => void
  alCancelar: () => void
}) {
  const [peso, setPeso] = useState(conComa(editando?.peso))
  const [fecha, setFecha] = useState(editando?.fecha ?? hoy)
  const [errores, setErrores] = useState<Errores>({})

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const encontrados = validar(peso, fecha, hoy)
    setErrores(encontrados)
    if (Object.keys(encontrados).length === 0) {
      alEnviar({ peso: Number(peso.trim().replace(',', '.')), fecha })
    }
  }

  return (
    <form onSubmit={enviar} noValidate>
      <Stack gap="sm">
        <TextInput
          label="Peso (kg)"
          inputMode="decimal"
          required
          value={peso}
          error={errores.peso}
          onChange={(evento) => setPeso(evento.currentTarget.value)}
        />
        <TextInput
          type="date"
          label="Fecha"
          required
          max={hoy}
          value={fecha}
          error={errores.fecha}
          onChange={(evento) => setFecha(evento.currentTarget.value)}
        />
        <Group grow>
          <Button variant="default" onClick={alCancelar}>
            Cancelar
          </Button>
          <Button type="submit" loading={enviando}>
            {editando === null ? 'Guardar' : 'Guardar cambios'}
          </Button>
        </Group>
      </Stack>
    </form>
  )
}

function ContenidoCajon({
  accion,
  hoy,
  jugadorId,
  alCerrar,
}: {
  accion: AccionPeso
  hoy: string
  jugadorId: number
  alCerrar: () => void
}) {
  const [error, setError] = useState<string | null>(null)
  const queryClient = useQueryClient()

  function alTerminar() {
    void queryClient.invalidateQueries({ queryKey: ['peso-corporal', jugadorId] })
    alCerrar()
  }

  const guardar = useMutation({
    mutationFn: ({ peso, fecha }: { peso: number; fecha: string }) =>
      accion.tipo === 'editar'
        ? pedir(
            cliente.PUT('/api/jugadores/{jugadorId}/peso-corporal/{pesoId}', {
              params: { path: { jugadorId, pesoId: accion.registro.id ?? 0 } },
              body: { peso, fecha },
            }),
          )
        : pedir(
            cliente.POST('/api/jugadores/{jugadorId}/peso-corporal', {
              params: { path: { jugadorId } },
              body: { peso, fecha },
            }),
          ),
    onMutate: () => setError(null),
    onSuccess: alTerminar,
    onError: (e) => setError(mensajeDeError(e)),
  })

  const borrar = useMutation({
    mutationFn: (pesoId: number) =>
      pedir(
        cliente.DELETE('/api/jugadores/{jugadorId}/peso-corporal/{pesoId}', {
          params: { path: { jugadorId, pesoId } },
        }),
      ),
    onMutate: () => setError(null),
    onSuccess: alTerminar,
    onError: (e) => setError(mensajeDeError(e)),
  })

  return (
    <Stack gap="sm">
      {error !== null && (
        <Alert color="red" role="alert">
          {error}
        </Alert>
      )}
      {accion.tipo === 'borrar' ? (
        <>
          <Text>
            ¿Borrar el registro de {kilos(accion.registro.peso)} del {diaYMes(accion.registro.fecha)}?
          </Text>
          <Group grow>
            <Button variant="default" onClick={alCerrar}>
              Cancelar
            </Button>
            <Button color="red" loading={borrar.isPending} onClick={() => borrar.mutate(accion.registro.id ?? 0)}>
              Sí, borrar
            </Button>
          </Group>
        </>
      ) : (
        <Formulario
          editando={accion.tipo === 'editar' ? accion.registro : null}
          hoy={hoy}
          enviando={guardar.isPending}
          alEnviar={guardar.mutate}
          alCancelar={alCerrar}
        />
      )}
    </Stack>
  )
}

const TITULOS = {
  alta: 'Cargar peso corporal',
  editar: 'Editar peso corporal',
  borrar: 'Borrar peso corporal',
} as const

/**
 * Sección "Peso corporal" dentro de /progreso y /jugadores/:id/progreso (decisión 127).
 * Solo es visible cuando la función está activada o cuando existen registros previos.
 */
export function SeccionPesoCorporal({ jugadorId, editable }: { jugadorId: number; editable: boolean }) {
  const [accion, setAccion] = useState<AccionPeso | null>(null)
  const hoy = hoyEnLaApi()
  const jugador = useQuery({
    queryKey: ['jugador', jugadorId],
    queryFn: () => pedir(cliente.GET('/api/jugadores/{id}', { params: { path: { id: jugadorId } } })),
    enabled: jugadorId > 0,
  })
  const pesos = usePesoCorporal(jugadorId)
  const registros = pesos.data ?? []
  const vigente = registros[0] ?? null
  const rms = useQuery({
    queryKey: ['rm', jugadorId],
    queryFn: () => pedir(cliente.GET('/api/jugadores/{jugadorId}/rm', { params: { path: { jugadorId } } })),
    enabled: vigente !== null && jugadorId > 0,
  })

  if (pesos.isError) {
    return (
      <Alert color="red" role="alert">
        {mensajeDeError(pesos.error)}
      </Alert>
    )
  }
  if (!jugador.data || !pesos.data) {
    return null
  }

  const activa = jugador.data.funciones?.pesoCorporal === true
  if (!activa && registros.length === 0) {
    return null
  }

  const puedeEditar = editable && activa
  const rmsConVigente = (rms.data ?? []).filter((rm) => rm.vigente?.peso !== undefined && rm.vigente.peso > 0)

  return (
    <Paper withBorder p="sm" radius="md">
      <Stack gap="sm">
        <Group justify="space-between" wrap="nowrap">
          <Title order={2} size="h4">
            Peso corporal
          </Title>
          {puedeEditar && (
            <Button size="xs" onClick={() => setAccion({ tipo: 'alta' })}>
              Cargar peso
            </Button>
          )}
        </Group>

        {!activa && registros.length > 0 && (
          <Text size="sm" c="dimmed">
            Función desactivada · solo lectura
          </Text>
        )}

        {vigente === null ? (
          <Text c="dimmed">
            {editable ? 'Todavía no cargaste tu peso corporal' : 'Todavía no cargó su peso corporal'}
          </Text>
        ) : (
          <>
            <Group gap="xs">
              <Text fw={600}>Peso actual: {kilos(vigente.peso)}</Text>
              <Text size="sm" c="dimmed">
                ({fechaLarga(vigente.fecha)})
              </Text>
            </Group>

            <LineChart
              h={200}
              data={seriePesoPorFecha(registros)}
              dataKey="fecha"
              series={[{ name: 'Peso', color: 'teal.6' }]}
              unit=" kg"
              curveType="linear"
              tickLine="y"
            />

            {vigente.peso !== undefined && vigente.peso > 0 && (
              <Stack gap={4}>
                <Text fw={600} size="sm">
                  Fuerza relativa (RM vigentes)
                </Text>
                {rms.isError && (
                  <Alert color="red" role="alert">
                    {mensajeDeError(rms.error)}
                  </Alert>
                )}
                {rms.isSuccess && rmsConVigente.length === 0 && (
                  <Text size="sm" c="dimmed">
                    Sin RM vigentes todavía
                  </Text>
                )}
                {rmsConVigente.length > 0 && (
                  <Stack gap={4} role="list" aria-label="Fuerza relativa de RM vigentes">
                    {rmsConVigente.map((rm) => (
                      <Group key={rm.ejercicioId} justify="space-between" wrap="nowrap" role="listitem">
                        <Text size="sm">{rm.ejercicioNombre}</Text>
                        <Text size="sm" style={{ whiteSpace: 'nowrap' }}>
                          {kilos(rm.vigente?.peso)} · {fuerzaRelativa(rm.vigente?.peso ?? 0, vigente.peso ?? 1)}
                        </Text>
                      </Group>
                    ))}
                  </Stack>
                )}
              </Stack>
            )}

            <Stack gap={4}>
              <Text fw={600} size="sm">
                Historial
              </Text>
              <Stack gap="xs" role="list" aria-label="Historial de peso corporal">
                {registros.map((r, indice) => (
                  <Group key={r.id} justify="space-between" wrap="nowrap" role="listitem">
                    <Group gap={6} style={{ flex: 1, minWidth: 0 }}>
                      <Text size="sm" style={{ whiteSpace: 'nowrap' }}>
                        {kilos(r.peso)} · {fechaLarga(r.fecha)}
                      </Text>
                      {indice === 0 && (
                        <Badge color="teal" variant="light" style={{ flexShrink: 0 }}>
                          Vigente
                        </Badge>
                      )}
                    </Group>
                    {puedeEditar && (
                      <Group gap={4} wrap="nowrap" style={{ flexShrink: 0 }}>
                        <Button
                          variant="subtle"
                          size="compact-sm"
                          onClick={() => setAccion({ tipo: 'editar', registro: r })}
                        >
                          Editar
                        </Button>
                        <Button
                          variant="subtle"
                          color="red"
                          size="compact-sm"
                          onClick={() => setAccion({ tipo: 'borrar', registro: r })}
                        >
                          Borrar
                        </Button>
                      </Group>
                    )}
                  </Group>
                ))}
              </Stack>
            </Stack>
          </>
        )}
      </Stack>

      <Drawer
        opened={accion !== null}
        onClose={() => setAccion(null)}
        position="bottom"
        styles={{ content: { flex: '0 0 auto', width: '100%', height: 'auto', maxHeight: '90dvh' } }}
        title={accion === null ? '' : TITULOS[accion.tipo]}
      >
        {accion !== null && (
          <ContenidoCajon
            key={accion.tipo === 'alta' ? 'alta' : `${accion.tipo}-${accion.registro.id}`}
            accion={accion}
            hoy={hoy}
            jugadorId={jugadorId}
            alCerrar={() => setAccion(null)}
          />
        )}
      </Drawer>
    </Paper>
  )
}
