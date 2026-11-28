import { Anchor, Container, Text, Title } from '@mantine/core'
import { Link } from 'react-router'

export function Inicio() {
  return (
    <Container size="sm" py="xl">
      <Title order={1}>App de Entrenamiento</Title>
      <Text mt="md">La web está en construcción.</Text>
      <Anchor component={Link} to="/prueba" mt="md" display="inline-block">
        Ir a la página de prueba
      </Anchor>
    </Container>
  )
}
