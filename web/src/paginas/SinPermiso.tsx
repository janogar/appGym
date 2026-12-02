import { Button, Card, Stack, Title } from '@mantine/core'
import { Link } from 'react-router'

export function SinPermiso() {
  return (
    <Card withBorder p="lg" maw={480}>
      <Stack align="flex-start">
        <Title order={1}>No tenés permiso para ver esto</Title>
        <Button component={Link} to="/">
          Ir al inicio
        </Button>
      </Stack>
    </Card>
  )
}
