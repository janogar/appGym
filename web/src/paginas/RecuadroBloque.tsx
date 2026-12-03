import { Badge, Box, Group, Stack, Text, UnstyledButton } from '@mantine/core'
import type { ReactNode } from 'react'

/**
 * Un bloque de dos o más ejercicios, en un recuadro con borde y fondo de color para que se
 * distinga de los ejercicios sueltos. Con `siempre`, también envuelve un ejercicio individual.
 */
export function RecuadroBloque({
  cantidad,
  siempre = false,
  vueltas,
  abierto,
  alAlternar,
  acciones,
  pie,
  children,
}: {
  cantidad: number
  /** Envuelve también cuando hay un único ejercicio (vista del plan). */
  siempre?: boolean
  /** Cantidad de vueltas si todos los ejercicios tienen N (2 o más) series iguales (decisión 151). */
  vueltas?: number | null
  /** Si el bloque es colapsable en el plan, si está abierto (decisión 152). */
  abierto?: boolean
  /** Si se pasa, tocar el encabezado abre y cierra el bloque. */
  alAlternar?: () => void
  /** Acciones en el encabezado del bloque (en el editor, menú ⋯ del bloque). */
  acciones?: ReactNode
  /** Algo debajo de los ejercicios del bloque (ej. "Bloque terminado" o "+ Ejercicio al bloque"). */
  pie?: ReactNode
  children: ReactNode
}) {
  if (cantidad < 2 && !siempre) {
    return children
  }
  const combinado = cantidad >= 2
  const titulo = combinado ? `Combinados · ${cantidad} ejercicios` : 'Individual'
  return (
    <Box
      role="group"
      aria-label={combinado ? 'Ejercicios combinados' : 'Ejercicio individual'}
      p="xs"
      className="vk-bloque"
    >
      <Group
        justify="space-between"
        wrap="nowrap"
        gap="xs"
        mb={6}
        onClick={alAlternar}
        style={alAlternar !== undefined ? { cursor: 'pointer' } : undefined}
      >
        <Group gap="xs" align="center" wrap="wrap">
          <Text size="xs" fw={800} tt="uppercase" className="vk-bloque-titulo">
            {combinado && alAlternar !== undefined ? (
              <UnstyledButton
                aria-expanded={abierto}
                fz="inherit"
                fw="inherit"
                lh="inherit"
                tt="inherit"
                c="inherit"
                style={{ textAlign: 'left' }}
              >
                {titulo}
              </UnstyledButton>
            ) : (
              titulo
            )}
          </Text>
          {combinado && vueltas != null && vueltas >= 2 && (
            <Badge size="xs" variant="light">
              {vueltas} vueltas
            </Badge>
          )}
        </Group>
        {acciones}
      </Group>
      <Stack gap="sm">
        {children}
        {pie}
      </Stack>
    </Box>
  )
}
