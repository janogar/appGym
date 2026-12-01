import { Box, Group, Stack, Text } from '@mantine/core'
import type { ReactNode } from 'react'

/**
 * Un bloque de dos o más ejercicios, en un recuadro con borde y fondo de color para que se
 * distinga de los ejercicios sueltos. Un ejercicio solo va tal cual.
 */
export function RecuadroBloque({
  cantidad,
  acciones,
  pie,
  children,
}: {
  cantidad: number
  /** Acciones en el encabezado del bloque (en el editor, menú ⋯ del bloque). */
  acciones?: ReactNode
  /** Algo debajo de los ejercicios del bloque (ej. "Bloque terminado" o "+ Ejercicio al bloque"). */
  pie?: ReactNode
  children: ReactNode
}) {
  if (cantidad < 2) {
    return children
  }
  return (
    <Box
      role="group"
      aria-label="Ejercicios combinados"
      p="xs"
      style={{
        border: '2px solid var(--mantine-color-blue-filled)',
        borderRadius: 'var(--mantine-radius-md)',
        background: 'var(--mantine-color-blue-light)',
      }}
    >
      <Group justify="space-between" wrap="nowrap" gap="xs" mb={6}>
        <Text size="xs" fw={700} c="blue" tt="uppercase">
          Combinados · {cantidad} ejercicios
        </Text>
        {acciones}
      </Group>
      <Stack gap="sm">
        {children}
        {pie}
      </Stack>
    </Box>
  )
}
