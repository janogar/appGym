import { BarChart } from '@mantine/charts'
import { Alert, Card, Loader, Paper, Stack, Table, Text, Title } from '@mantine/core'
import { useQuery } from '@tanstack/react-query'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { fechaCorta, porcentaje } from './formatoProgreso'
import { kilos } from './formatoRM'

type Semana = components['schemas']['ProgresoPlanResponseSemana']

/** El cumplimiento total en grande, o el aviso si todavía no hay series para contar. */
function Cumplimiento({ progreso }: { progreso: components['schemas']['ProgresoPlanResponse'] }) {
  if (progreso.porcentaje === undefined || progreso.porcentaje === null) {
    return <Text c="dimmed">Todavía no hay series para contar</Text>
  }
  return (
    <Card withBorder padding="md">
      <Stack gap={2} aria-label="Cumplimiento total" role="group">
        <Text fz={48} fw={800} lh={1.05} className="vk-num">
          {porcentaje(progreso.porcentaje)}
        </Text>
        <Text c="dimmed" className="vk-num">
          {progreso.seriesHechas} de {progreso.seriesPlanificadas} series hasta hoy
        </Text>
      </Stack>
    </Card>
  )
}

/** El gráfico de barras y, debajo, la tabla con los mismos números (decisión 100). */
function PorSemana({
  titulo,
  semanas,
  serie,
  valor,
  formato,
  columnas,
  fila,
}: {
  titulo: string
  semanas: Semana[]
  serie: { nombre: string; color: string; unidad: string; anchoEje?: number }
  valor: (semana: Semana) => number | null
  formato: (valor: number) => string
  columnas: string[]
  fila: (semana: Semana) => string[]
}) {
  const datos = semanas.map((semana) => ({ semana: fechaCorta(semana.inicio), [serie.nombre]: valor(semana) }))
  return (
    <Paper withBorder p="sm" radius="md">
      <Stack gap="sm">
        <Title order={2} size="h4">
          {titulo}
        </Title>
        <BarChart
          h={200}
          data={datos}
          dataKey="semana"
          series={[{ name: serie.nombre, color: serie.color }]}
          unit={serie.unidad}
          valueFormatter={formato}
          yAxisProps={serie.anchoEje === undefined ? undefined : { width: serie.anchoEje }}
          tickLine="y"
        />
        <Table striped aria-label={titulo}>
          <Table.Thead>
            <Table.Tr>
              {columnas.map((columna) => (
                <Table.Th key={columna}>{columna}</Table.Th>
              ))}
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {semanas.map((semana) => (
              <Table.Tr key={semana.inicio}>
                {fila(semana).map((celda, i) => (
                  <Table.Td key={i}>{celda}</Table.Td>
                ))}
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      </Stack>
    </Paper>
  )
}

/**
 * El progreso de un plan: cumplimiento total y, por semana ISO, el cumplimiento y el volumen
 * (decisiones 76 y 100). Recibe el jugador para que la reuse el entrenador (T57).
 */
export function ProgresoPlan({ jugadorId, planId }: { jugadorId: number; planId: number }) {
  const progreso = useQuery({
    queryKey: ['progreso', jugadorId, planId],
    queryFn: () =>
      pedir(
        cliente.GET('/api/jugadores/{jugadorId}/planes/{planId}/progreso', {
          params: { path: { jugadorId, planId } },
        }),
      ),
  })

  if (progreso.isPending) {
    return <Loader aria-label="Cargando el progreso" />
  }
  if (progreso.isError) {
    return (
      <Alert color="red" role="alert">
        {progreso.error instanceof ErrorApi ? progreso.error.detalle : 'Ocurrió un error inesperado.'}
      </Alert>
    )
  }
  const semanas = progreso.data.semanas ?? []
  const semana = (s: Semana) => fechaCorta(s.inicio)
  return (
    <Stack>
      <Cumplimiento progreso={progreso.data} />
      {semanas.length > 0 && (
        <>
          <PorSemana
            titulo="Cumplimiento por semana"
            semanas={semanas}
            serie={{ nombre: 'Cumplimiento', color: 'teal.5', unidad: ' %' }}
            valor={(s) => (s.porcentaje === undefined || s.porcentaje === null ? null : Math.round(s.porcentaje))}
            formato={(valor) => String(valor)}
            columnas={['Semana', 'Series', 'Cumplimiento']}
            fila={(s) => [semana(s), `${s.seriesHechas} de ${s.seriesPlanificadas}`, porcentaje(s.porcentaje)]}
          />
          <PorSemana
            titulo="Volumen por semana"
            semanas={semanas}
            // "1.800 kg" no entra en el ancho por defecto del eje en un celular.
            serie={{ nombre: 'Volumen', color: 'cyan.5', unidad: ' kg', anchoEje: 72 }}
            valor={(s) => s.volumen ?? 0}
            formato={(valor) => new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2 }).format(valor)}
            columnas={['Semana', 'Volumen']}
            fila={(s) => [semana(s), kilos(s.volumen)]}
          />
        </>
      )}
    </Stack>
  )
}
