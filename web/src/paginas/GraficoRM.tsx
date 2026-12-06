import { LineChart } from '@mantine/charts'
import { SegmentedControl, Stack, Text } from '@mantine/core'

import type { components } from '../api/esquema'
import { fechaLarga, kilos, puntosEvolucion, type RangoRM, recortarAlRango } from './formatoRM'

type Registro = components['schemas']['RMEjercicioResponseItem']

/**
 * Gráfico escalonado del RM vigente en el tiempo, con selector de rango (decisión 157). Con un solo RM
 * muestra el punto y pide cargar otro; sin RM no dibuja nada.
 */
export function GraficoRM({
  ejercicioNombre,
  historial,
  rango,
  alCambiarRango,
}: {
  ejercicioNombre: string
  historial: Registro[] | undefined
  rango: RangoRM
  alCambiarRango: (rango: RangoRM) => void
}) {
  const puntos = puntosEvolucion(historial)
  if (puntos.length === 0) {
    return null
  }
  const unico = puntos.length === 1
  const visibles = unico ? puntos : recortarAlRango(puntos, rango)

  return (
    <Stack gap="xs">
      {!unico && (
        <SegmentedControl
          data={[
            { label: '3 meses', value: '3m' },
            { label: '1 año', value: '1a' },
            { label: 'Todo', value: 'todo' },
          ]}
          value={rango}
          onChange={(v) => alCambiarRango(v as RangoRM)}
          aria-label="Rango"
          size="xs"
        />
      )}
      <div role="img" aria-label={`Evolución del RM de ${ejercicioNombre}`}>
        <LineChart
          h={200}
          data={visibles.map((p) => ({ fecha: fechaLarga(p.fecha), RM: p.peso }))}
          dataKey="fecha"
          series={[{ name: 'RM', color: 'teal.6' }]}
          curveType="stepAfter"
          valueFormatter={(valor) => kilos(valor)}
          tickLine="y"
        />
      </div>
      {unico && (
        <Text size="sm" c="dimmed">
          Cargá otro RM para ver la evolución
        </Text>
      )}
    </Stack>
  )
}
