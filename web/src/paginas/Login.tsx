import {
  Alert,
  Anchor,
  Box,
  Button,
  Card,
  Container,
  Group,
  PasswordInput,
  Stack,
  Text,
  TextInput,
  Title,
} from '@mantine/core'
import { type FormEvent, useState } from 'react'
import { Navigate, Link as LinkRouter, useLocation } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import { LogoErreme } from '../componentes/LogoErreme'
import { useSesion } from '../sesion/contexto'
import type { DesdeRuta } from '../sesion/RequiereSesion'

/** Lo que el login recibe en el state: la ruta pedida o el aviso del registro (T46). */
export interface AvisoLogin extends DesdeRuta {
  cuentaCreada?: boolean
}

export function Login() {
  const { sesion, entrar } = useSesion()
  const location = useLocation()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)
  const estado = location.state as AvisoLogin | null

  // Con sesión (recién entró o ya la tenía), vuelve a la ruta pedida o al inicio.
  if (sesion.estado === 'con-sesion') {
    const desde = estado?.desde ?? '/'
    return <Navigate to={desde} replace />
  }

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    setError(null)
    setEnviando(true)
    try {
      const respuesta = await pedir(cliente.POST('/api/auth/login', { body: { email, password } }))
      entrar(respuesta.accessToken ?? '')
    } catch (e) {
      // Un bloqueado recibe el mismo 401 (decisión 65).
      if (e instanceof ErrorApi && e.status === 401) {
        setError('Email o contraseña incorrectos')
      } else {
        setError(e instanceof ErrorApi ? e.detalle : 'Ocurrió un error inesperado. Probá de nuevo en un rato.')
      }
      setEnviando(false)
    }
  }

  return (
    <Box className="vk-auth-page">
      <Container size={440} w="100%" py="xl">
        <Card withBorder p="xl" radius="lg">
          <Group gap="xs" mb="xs">
            <LogoErreme size={34} />
            <Text fw={800} tt="uppercase" lts="0.06em" className="vk-brand-text">
              Erreme
            </Text>
          </Group>
          <Title order={1} mb="lg">
            Entrar
          </Title>
          {sesion.estado === 'sin-sesion' && sesion.terminada && (
            <Alert color="yellow" mb="md">
              Tu sesión terminó, volvé a entrar
            </Alert>
          )}
          {estado?.cuentaCreada === true && (
            <Alert color="green" mb="md">
              Tu cuenta se creó, ya podés entrar
            </Alert>
          )}
          <form onSubmit={enviar}>
            <Stack>
              <TextInput
                label="Email"
                type="email"
                autoComplete="username"
                required
                value={email}
                onChange={(e) => setEmail(e.currentTarget.value)}
              />
              <PasswordInput
                label="Contraseña"
                autoComplete="current-password"
                required
                value={password}
                onChange={(e) => setPassword(e.currentTarget.value)}
              />
              {error !== null && (
                <Alert color="red" role="alert">
                  {error}
                </Alert>
              )}
              <Button type="submit" fullWidth size="md" loading={enviando}>
                Entrar
              </Button>
              <Text size="sm" ta="center">
                ¿Tenés un código de invitación?{' '}
                <Anchor component={LinkRouter} to="/registro">
                  Registrate
                </Anchor>
              </Text>
            </Stack>
          </form>
        </Card>
      </Container>
    </Box>
  )
}
