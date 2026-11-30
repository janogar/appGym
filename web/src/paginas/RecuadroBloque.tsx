import { Box, Stack, Text } from '@mantine/core'
import type { ReactNode } from 'react'

/**
 * Un bloque de dos o más ejercicios, en un recuadro con borde y fondo de color para que se
 * distinga de los ejercicios sueltos. Un ejercicio solo va tal cual.
 */
export function RecuadroBloque({
  cantidad,
  pie,
  children,
}: {
  cantidad: number
  /** Algo debajo de los ejercicios del bloque (en el plan del jugador, "Bloque terminado"). */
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
      <Text size="xs" fw={700} c="blue" tt="uppercase" mb={6}>
        Combinados · {cantidad} ejercicios
      </Text>
      <Stack gap="sm">
        {children}
        {pie}
      </Stack>
    </Box>
  )
}
