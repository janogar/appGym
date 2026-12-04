import { Badge, Box, Group, Stack, Text, UnstyledButton } from '@mantine/core'
import type { ReactNode } from 'react'

/**
 * Un bloque de dos o más ejercicios, en un recuadro con borde y fondo de color para que se
 * distinga de los ejercicios sueltos. Con `siempre`, también envuelve un ejercicio individual.
 */
export function RecuadroBloque({
  cantidad,
  siempre = false,
  circuito = false,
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
  /** Es un circuito (decisión 153): se envuelve incluso con un ejercicio y muestra sus vueltas. */
  circuito?: boolean
  /** Vueltas del circuito (null = libres) o de un bloque con N (2+) series iguales (decisión 151). */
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
  if (cantidad < 2 && !siempre && !circuito) {
    return children
  }
  const combinado = cantidad >= 2
  const titulo = circuito
    ? `Circuito · ${cantidad} ${cantidad === 1 ? 'ejercicio' : 'ejercicios'}`
    : combinado
      ? `Combinados · ${cantidad} ejercicios`
      : 'Individual'
  const etiqueta = circuito ? 'Circuito' : combinado ? 'Ejercicios combinados' : 'Ejercicio individual'
  const textoVueltas = circuito
    ? vueltas != null
      ? vueltas === 1
        ? '1 vuelta'
        : `${vueltas} vueltas`
      : 'Vueltas libres'
    : combinado && vueltas != null && vueltas >= 2
      ? `${vueltas} vueltas`
      : null
  return (
    <Box role="group" aria-label={etiqueta} p="xs" className="vk-bloque">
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
            {(circuito || combinado) && alAlternar !== undefined ? (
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
          {textoVueltas !== null && (
            <Badge size="xs" variant="light">
              {textoVueltas}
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
