import { LineChart } from '@mantine/charts'
import { Alert, Group, Loader, Paper, Select, Stack, Text, Title } from '@mantine/core'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import {
  filtroEjercicios,
  LIMITE_EJERCICIOS,
  type OpcionEjercicio,
  opcionConTipo,
  opcionEjercicio,
  porNombre,
} from '../busqueda'
import { fechaCorta, fuerzaRelativa } from './formatoProgreso'
import { fechaLarga, kilos } from './formatoRM'

type Resultado = components['schemas']['HistorialEjercicioPlanResponseResultado']

/** Los ejercicios del plan, sin repetir, en el orden en que aparecen. */
function ejerciciosDelPlan(plan: components['schemas']['PlanAsignadoResponse'] | undefined): OpcionEjercicio[] {
  const vistos = new Map<string, string>()
  for (const semana of plan?.semanas ?? []) {
    for (const dia of semana.dias ?? []) {
      for (const ejercicio of dia.ejercicios ?? []) {
        const id = String(ejercicio.ejercicioId)
        if (!vistos.has(id)) {
          vistos.set(id, ejercicio.ejercicioNombre ?? '')
        }
      }
    }
  }
  return [...vistos].map(([value, label]) => ({ value, label }))
}

/** "100 kg × 3", "100 kg × 3 + 2", "45 s" o "20 kg · 45 s", y la altura del salto si la hay. */
function descripcion(resultado: Resultado): string {
  const peso = resultado.peso ?? 0
  let texto: string
  if (resultado.duracionSegundos !== undefined && resultado.duracionSegundos !== null) {
    texto = peso > 0 ? `${kilos(peso)} · ${resultado.duracionSegundos} s` : `${resultado.duracionSegundos} s`
  } else {
    const parte2 = resultado.repeticionesParte2 ? ` + ${resultado.repeticionesParte2}` : ''
    texto = `${kilos(peso)} × ${resultado.repeticiones ?? 0}${parte2}`
  }
  if (resultado.alturaSaltoCm !== undefined && resultado.alturaSaltoCm !== null) {
    texto += ` · ${resultado.alturaSaltoCm} cm`
  }
  return texto
}

/** La nota en gris de un resultado que no es de una serie del plan elegido. */
function nota(resultado: Resultado, planId: number): string | null {
  if (resultado.planId === undefined || resultado.planId === null) {
    return 'De una serie quitada'
  }
  return resultado.planId === planId ? null : 'De otro plan'
}

/** El peso más alto de cada fecha, de la más vieja a la más nueva, para el gráfico de línea. */
function pesoPorFecha(resultados: Resultado[]): { fecha: string; Peso: number }[] {
  const maximos = new Map<string, number>()
  for (const resultado of resultados) {
    const fecha = resultado.fecha ?? ''
    maximos.set(fecha, Math.max(maximos.get(fecha) ?? 0, resultado.peso ?? 0))
  }
  return [...maximos]
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([fecha, peso]) => ({ fecha: fechaCorta(fecha), Peso: peso }))
}

function Detalle({
  jugadorId,
  ejercicioId,
  planId,
  pesoCorporalVigente,
}: {
  jugadorId: number
  ejercicioId: number
  planId: number
  pesoCorporalVigente?: number | null
}) {
  const historial = useQuery({
    queryKey: ['historial', jugadorId, ejercicioId],
    queryFn: () =>
      pedir(
        cliente.GET('/api/jugadores/{jugadorId}/progreso/ejercicios/{ejercicioId}', {
          params: { path: { jugadorId, ejercicioId } },
        }),
      ),
  })

  if (historial.isPending) {
    return <Loader aria-label="Cargando el historial" />
  }
  if (historial.isError) {
    return (
      <Alert color="red" role="alert">
        {historial.error instanceof ErrorApi ? historial.error.detalle : 'Ocurrió un error inesperado.'}
      </Alert>
    )
  }
  const resultados = historial.data.resultados ?? []
  const maximo = historial.data.pesoMaximo
  if (resultados.length === 0 || maximo === undefined || maximo === null) {
    return <Text c="dimmed">Sin resultados</Text>
  }
  return (
    <Stack gap="sm">
      <Text fw={600}>
        Peso máximo: {kilos(maximo)}
        {pesoCorporalVigente != null && pesoCorporalVigente > 0 && maximo > 0
          ? ` (${fuerzaRelativa(maximo, pesoCorporalVigente)})`
          : ''}
      </Text>
      <LineChart
        h={200}
        data={pesoPorFecha(resultados)}
        dataKey="fecha"
        series={[{ name: 'Peso', color: 'grape.6' }]}
        unit=" kg"
        curveType="linear"
        tickLine="y"
      />
      {/* Del más nuevo al más viejo, como los manda la API (decisión 76). */}
      <Stack gap={6} role="list" aria-label="Resultados">
        {resultados.map((resultado) => (
          <Group key={resultado.id} gap="xs" justify="space-between" wrap="nowrap" role="listitem">
            <Text style={{ whiteSpace: 'nowrap' }}>{fechaLarga(resultado.fecha)}</Text>
            <Stack gap={0} align="flex-end">
              <Text>{descripcion(resultado)}</Text>
              {nota(resultado, planId) && (
                <Text size="sm" c="dimmed">
                  {nota(resultado, planId)}
                </Text>
              )}
            </Stack>
          </Group>
        ))}
      </Stack>
    </Stack>
  )
}

/**
 * El historial de un ejercicio: el peso máximo (decisión 35), un gráfico con el peso más alto
 * de cada fecha y los resultados (decisión 100). Los ejercicios del plan elegido van primero.
 * Recibe el jugador para que la reuse el entrenador (T57).
 */
export function HistorialEjercicio({
  jugadorId,
  planId,
  pesoCorporalVigente,
}: {
  jugadorId: number
  planId: number
  pesoCorporalVigente?: number | null
}) {
  const [ejercicioId, setEjercicioId] = useState<string | null>(null)
  // El progreso no trae los ejercicios del plan: salen del plan completo (decisión 73).
  const plan = useQuery({
    queryKey: ['plan', jugadorId, planId],
    queryFn: () =>
      pedir(
        cliente.GET('/api/jugadores/{jugadorId}/planes/{planId}', { params: { path: { jugadorId, planId } } }),
      ),
  })
  const ejercicios = useQuery({
    queryKey: ['ejercicios'],
    queryFn: () => pedir(cliente.GET('/api/ejercicios')),
  })

  const catalogo = (ejercicios.data ?? []).map(opcionEjercicio)
  // El plan no trae el tipo: sale del catálogo. Sin tipo, se muestra solo el nombre.
  const delPlan = ejerciciosDelPlan(plan.data).map((opcion) => ({
    ...opcion,
    tipo: catalogo.find((ejercicio) => ejercicio.value === opcion.value)?.tipo,
  }))
  const otros = catalogo
    .filter((opcion) => !delPlan.some((delEjercicio) => delEjercicio.value === opcion.value))
    .sort(porNombre)
  const grupos = [
    { group: 'De este plan', items: delPlan },
    { group: 'Otros', items: otros },
  ].filter((grupo) => grupo.items.length > 0)

  return (
    <Paper withBorder p="sm" radius="md">
      <Stack gap="sm">
        <Title order={2} size="h4">
          Historial por ejercicio
        </Title>
        <Select
          label="Ejercicio"
          placeholder={plan.isPending || ejercicios.isPending ? 'Cargando…' : 'Buscá un ejercicio'}
          searchable
          filter={filtroEjercicios}
          limit={LIMITE_EJERCICIOS}
          renderOption={opcionConTipo}
          nothingFoundMessage="No hay ejercicios con ese nombre"
          data={grupos}
          value={ejercicioId}
          onChange={setEjercicioId}
          error={plan.isError || ejercicios.isError ? 'No se pudieron cargar los ejercicios' : undefined}
        />
        {ejercicioId !== null && (
          <Detalle
            jugadorId={jugadorId}
            ejercicioId={Number(ejercicioId)}
            planId={planId}
            pesoCorporalVigente={pesoCorporalVigente}
          />
        )}
      </Stack>
    </Paper>
  )
}
