import { Anchor, Container, Text, Title } from '@mantine/core'
import { Link } from 'react-router'

export function Prueba() {
  return (
    <Container size="sm" py="xl">
      <Title order={1}>Página de prueba</Title>
      <Text mt="md">Si recargás esta página, el servidor tiene que devolver la web y no un error.</Text>
      <Anchor component={Link} to="/" mt="md" display="inline-block">
        Volver al inicio
      </Anchor>
    </Container>
  )
}
