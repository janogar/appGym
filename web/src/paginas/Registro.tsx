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
import { Navigate, Link as LinkRouter, useNavigate, useSearchParams } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import { LogoErreme } from '../componentes/LogoErreme'
import { useSesion } from '../sesion/contexto'
import type { AvisoLogin } from './Login'

const LARGO_MINIMO = 10
const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'

/** El alfabeto del código es todo mayúsculas y sin espacios (decisión 62). */
function limpiarCodigo(codigo: string): string {
  return codigo.replace(/\s+/g, '').toUpperCase()
}

export function Registro() {
  const { sesion, entrar } = useSesion()
  const navigate = useNavigate()
  const [parametros] = useSearchParams()
  const [nombre, setNombre] = useState('')
  const [apellido, setApellido] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [repetida, setRepetida] = useState('')
  const [codigo, setCodigo] = useState(() => limpiarCodigo(parametros.get('codigo') ?? ''))
  const [error, setError] = useState<string | null>(null)
  const [emailRepetido, setEmailRepetido] = useState(false)
  const [enviando, setEnviando] = useState(false)

  // Con sesión (ya la tenía o recién entró después del registro), va al inicio.
  if (sesion.estado === 'con-sesion') {
    return <Navigate to="/" replace />
  }

  /** El error del formulario, o null si se puede mandar a la API. */
  function validar(): string | null {
    if ([nombre, apellido, email, password, repetida, codigo].some((campo) => campo.trim() === '')) {
      return 'Completá todos los campos'
    }
    if (password.length < LARGO_MINIMO) {
      return `La contraseña tiene que tener al menos ${LARGO_MINIMO} caracteres`
    }
    if (password !== repetida) {
      return 'Las contraseñas no coinciden'
    }
    return null
  }

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    setEmailRepetido(false)
    const errorLocal = validar()
    setError(errorLocal)
    if (errorLocal !== null) {
      return
    }
    setEnviando(true)
    try {
      await pedir(cliente.POST('/api/registro', { body: { nombre, apellido, email, password, codigo } }))
    } catch (e) {
      if (e instanceof ErrorApi && e.status === 409) {
        setEmailRepetido(true)
      } else {
        setError(e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO)
      }
      setEnviando(false)
      return
    }
    // El registro no abre sesión: entra con el mismo email y la misma contraseña.
    try {
      const respuesta = await pedir(cliente.POST('/api/auth/login', { body: { email, password } }))
      entrar(respuesta.accessToken ?? '')
    } catch {
      const state: AvisoLogin = { cuentaCreada: true }
      navigate('/login', { replace: true, state })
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
            Registrarse
          </Title>
          <form onSubmit={enviar} noValidate>
            <Stack>
              {error !== null && (
                <Alert color="red" role="alert">
                  {error}
                </Alert>
              )}
              <TextInput
                label="Nombre"
                autoComplete="given-name"
                required
                value={nombre}
                onChange={(e) => setNombre(e.currentTarget.value)}
              />
              <TextInput
                label="Apellido"
                autoComplete="family-name"
                required
                value={apellido}
                onChange={(e) => setApellido(e.currentTarget.value)}
              />
              <TextInput
                label="Email"
                type="email"
                autoComplete="username"
                required
                value={email}
                onChange={(e) => {
                  setEmail(e.currentTarget.value)
                  setEmailRepetido(false)
                }}
                error={
                  emailRepetido && (
                    <>
                      Ya hay una cuenta con ese email.{' '}
                      <Anchor component={LinkRouter} to="/login" size="xs">
                        Entrar
                      </Anchor>
                    </>
                  )
                }
              />
              <PasswordInput
                label="Contraseña"
                description={`Al menos ${LARGO_MINIMO} caracteres`}
                autoComplete="new-password"
                required
                value={password}
                onChange={(e) => setPassword(e.currentTarget.value)}
              />
              <PasswordInput
                label="Repetí la contraseña"
                autoComplete="new-password"
                required
                value={repetida}
                onChange={(e) => setRepetida(e.currentTarget.value)}
              />
              <TextInput
                label="Código de invitación"
                autoComplete="off"
                autoCapitalize="characters"
                spellCheck={false}
                required
                value={codigo}
                onChange={(e) => setCodigo(limpiarCodigo(e.currentTarget.value))}
              />
              <Button type="submit" fullWidth size="md" loading={enviando}>
                Registrarse
              </Button>
            </Stack>
          </form>
        </Card>
      </Container>
    </Box>
  )
}
