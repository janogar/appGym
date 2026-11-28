import { Alert, Button, Container, PasswordInput, Stack, TextInput, Title } from '@mantine/core'
import { type FormEvent, useState } from 'react'
import { Navigate, useLocation } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import { useSesion } from '../sesion/contexto'
import type { DesdeRuta } from '../sesion/RequiereSesion'

export function Login() {
  const { sesion, entrar } = useSesion()
  const location = useLocation()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  // Con sesión (recién entró o ya la tenía), vuelve a la ruta pedida o al inicio.
  if (sesion.estado === 'con-sesion') {
    const desde = (location.state as DesdeRuta | null)?.desde ?? '/'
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
    <Container size={420} py="xl">
      <Title order={1} mb="lg">
        Entrar
      </Title>
      {sesion.estado === 'sin-sesion' && sesion.terminada && (
        <Alert color="yellow" mb="md">
          Tu sesión terminó, volvé a entrar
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
          <Button type="submit" loading={enviando}>
            Entrar
          </Button>
        </Stack>
      </form>
    </Container>
  )
}
