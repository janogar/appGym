import { Button, Card, Container, Stack, Text, Title } from '@mantine/core'
import { Link } from 'react-router'

export function NoEncontrada() {
  return (
    <Container size="sm" py="xl">
      <Card withBorder p="lg">
        <Stack align="flex-start">
          <Title order={1}>Página no encontrada</Title>
          <Text>La dirección no existe.</Text>
          <Button component={Link} to="/">
            Ir al inicio
          </Button>
        </Stack>
      </Card>
    </Container>
  )
}
