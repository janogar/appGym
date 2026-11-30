import {
  ActionIcon,
  Alert,
  Badge,
  Button,
  Card,
  Drawer,
  Group,
  Loader,
  Menu,
  Modal,
  PasswordInput,
  Stack,
  Text,
  TextInput,
  Title,
  UnstyledButton,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, type ReactNode, useState } from 'react'
import { Link } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { ModalFuncionesJugador } from './ModalFuncionesJugador'

type Jugador = components['schemas']['UsuarioResponse']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const LARGO_MINIMO = 10
// La misma que usa la API para el email (UsuarioService).
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

/** "Ana Pérez", o solo el nombre si no tiene apellido (el alta directa no lo pide). */
function nombreDe(jugador: Jugador): string {
  return [jugador.nombre, jugador.apellido].filter(Boolean).join(' ')
}

/** Los jugadores del entrenador, activos y desactivados (decisión 82). */
function useJugadores() {
  return useQuery({
    queryKey: ['jugadores'],
    queryFn: () => pedir(cliente.GET('/api/jugadores')),
  })
}

/** Un modal de confirmación con "Cancelar" y el botón de la acción. */
export function Confirmacion({
  abierto,
  titulo,
  boton,
  rojo = false,
  enviando,
  alConfirmar,
  alCerrar,
  children,
}: {
  abierto: boolean
  titulo: string
  boton: string
  rojo?: boolean
  enviando: boolean
  alConfirmar: () => void
  alCerrar: () => void
  children: ReactNode
}) {
  return (
    <Modal opened={abierto} onClose={alCerrar} title={titulo} centered>
      <Stack gap="md">
        {children}
        <Group grow>
          <Button variant="default" onClick={alCerrar}>
            Cancelar
          </Button>
          <Button color={rojo ? 'red' : undefined} loading={enviando} onClick={alConfirmar}>
            {boton}
          </Button>
        </Group>
      </Stack>
    </Modal>
  )
}

interface Errores {
  nombre?: string
  email?: string
  password?: string
}

/** La validación de la API (decisión 62): nombre, email válido y contraseña de 10 o más. */
function validar(nombre: string, email: string, password: string): Errores {
  const errores: Errores = {}
  if (nombre.trim() === '') {
    errores.nombre = 'Ingresá el nombre'
  }
  if (!EMAIL.test(email.trim())) {
    errores.email = 'Ingresá un email válido'
  }
  if (password.length < LARGO_MINIMO) {
    errores.password = `La contraseña tiene que tener al menos ${LARGO_MINIMO} caracteres`
  }
  return errores
}

/** El formulario del alta directa; el jugador queda con cambio obligatorio de contraseña. */
function FormularioAlta({ alCerrar }: { alCerrar: () => void }) {
  const queryClient = useQueryClient()
  const [nombre, setNombre] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [errores, setErrores] = useState<Errores>({})
  const [error, setError] = useState<string | null>(null)

  const alta = useMutation({
    mutationFn: (body: { nombre: string; email: string; password: string }) =>
      pedir(cliente.POST('/api/jugadores', { body })),
    onMutate: () => setError(null),
    onSuccess: (jugador) => {
      notifications.show({ color: 'green', message: `Agregaste a ${nombreDe(jugador)}` })
      void queryClient.invalidateQueries({ queryKey: ['jugadores'] })
      alCerrar()
    },
    onError: (e) => {
      if (e instanceof ErrorApi && e.status === 409) {
        setErrores({ email: 'Ya existe un usuario con ese email.' })
      } else {
        setError(mensajeDeError(e))
      }
    },
  })

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const encontrados = validar(nombre, email, password)
    setErrores(encontrados)
    if (Object.keys(encontrados).length === 0) {
      alta.mutate({ nombre: nombre.trim(), email: email.trim(), password })
    }
  }

  return (
    <form onSubmit={enviar} noValidate>
      <Stack gap="sm">
        {error !== null && (
          <Alert color="red" role="alert">
            {error}
          </Alert>
        )}
        <TextInput
          label="Nombre"
          required
          value={nombre}
          error={errores.nombre}
          onChange={(evento) => setNombre(evento.currentTarget.value)}
        />
        <TextInput
          label="Email"
          type="email"
          required
          value={email}
          error={errores.email}
          onChange={(evento) => setEmail(evento.currentTarget.value)}
        />
        {/* Con el botón de ver, para poder dictarla. */}
        <PasswordInput
          label="Contraseña"
          required
          value={password}
          error={errores.password}
          description="Va a tener que cambiarla al entrar"
          inputWrapperOrder={['label', 'input', 'description', 'error']}
          onChange={(evento) => setPassword(evento.currentTarget.value)}
        />
        <Group grow>
          <Button variant="default" onClick={alCerrar}>
            Cancelar
          </Button>
          <Button type="submit" loading={alta.isPending}>
            Agregar
          </Button>
        </Group>
      </Stack>
    </form>
  )
}

interface Confirmar {
  tipo: 'desactivar' | 'reactivar'
  jugador: Jugador
}

/** La tarjeta de un jugador, que lleva a su plan, con su menú "⋯". */
function Tarjeta({
  jugador,
  alElegir,
  alAbrirFunciones,
}: {
  jugador: Jugador
  alElegir: (confirmar: Confirmar) => void
  alAbrirFunciones: (jugador: Jugador) => void
}) {
  const nombre = nombreDe(jugador)
  const activo = jugador.activo !== false
  return (
    <Card withBorder padding="sm" role="listitem" aria-label={nombre} style={activo ? undefined : { opacity: 0.6 }}>
      <Group justify="space-between" wrap="nowrap">
        {/* Tocar la tarjeta lleva a su plan, en lectura (T57). */}
        <UnstyledButton
          component={Link}
          to={`/jugadores/${jugador.id}/plan`}
          aria-label={`Ver a ${nombre}`}
          style={{ minWidth: 0, flex: 1 }}
        >
          <Stack gap={2}>
            <Group gap={6}>
              <Text fw={600}>{nombre}</Text>
              {!activo && (
                <Badge color="gray" variant="light">
                  Desactivado
                </Badge>
              )}
            </Group>
            <Text size="sm" c="dimmed" style={{ overflowWrap: 'anywhere' }}>
              {jugador.email}
            </Text>
          </Stack>
        </UnstyledButton>
        <Menu position="bottom-end" withinPortal>
          <Menu.Target>
            <ActionIcon variant="subtle" color="gray" size="lg" aria-label={`Acciones de ${nombre}`}>
              <span aria-hidden>⋯</span>
            </ActionIcon>
          </Menu.Target>
          <Menu.Dropdown>
            {activo ? (
              <>
                <Menu.Item onClick={() => alAbrirFunciones(jugador)}>Funciones</Menu.Item>
                <Menu.Item color="red" onClick={() => alElegir({ tipo: 'desactivar', jugador })}>
                  Desactivar
                </Menu.Item>
              </>
            ) : (
              <Menu.Item onClick={() => alElegir({ tipo: 'reactivar', jugador })}>Reactivar</Menu.Item>
            )}
          </Menu.Dropdown>
        </Menu>
      </Group>
    </Card>
  )
}

/** Los jugadores del entrenador, con el alta directa, desactivar y reactivar (decisión 103). */
export function Jugadores() {
  const queryClient = useQueryClient()
  const jugadores = useJugadores()
  const [agregando, setAgregando] = useState(false)
  const [confirmar, setConfirmar] = useState<Confirmar | null>(null)
  const [funcionesDe, setFuncionesDe] = useState<Jugador | null>(null)

  const cambiarEstado = useMutation({
    mutationFn: ({ tipo, jugador }: Confirmar) =>
      pedir(
        tipo === 'desactivar'
          ? cliente.POST('/api/jugadores/{id}/desactivar', { params: { path: { id: jugador.id ?? 0 } } })
          : cliente.POST('/api/jugadores/{id}/reactivar', { params: { path: { id: jugador.id ?? 0 } } }),
      ),
    onSuccess: (_respuesta, { tipo, jugador }) => {
      const verbo = tipo === 'desactivar' ? 'Desactivaste' : 'Reactivaste'
      notifications.show({ color: 'green', message: `${verbo} a ${nombreDe(jugador)}` })
    },
    // El 403 y el 404 dicen que la lista quedó vieja: se vuelve a pedir igual.
    onError: (e) => notifications.show({ color: 'red', message: mensajeDeError(e) }),
    onSettled: () => {
      void queryClient.invalidateQueries({ queryKey: ['jugadores'] })
      setConfirmar(null)
    },
  })

  const botonAgregar = <Button onClick={() => setAgregando(true)}>Agregar jugador</Button>

  function lista() {
    if (jugadores.isPending) {
      return <Loader aria-label="Cargando" />
    }
    if (jugadores.isError) {
      return (
        <Alert color="red" role="alert">
          {mensajeDeError(jugadores.error)}
        </Alert>
      )
    }
    if (jugadores.data.length === 0) {
      return (
        <Stack align="flex-start">
          <Text>Todavía no tenés jugadores</Text>
          <Group>
            {botonAgregar}
            <Button variant="default" component={Link} to="/codigos">
              Invitar
            </Button>
          </Group>
        </Stack>
      )
    }
    const activos = jugadores.data.filter((jugador) => jugador.activo !== false)
    const desactivados = jugadores.data.filter((jugador) => jugador.activo === false)
    return (
      <Stack>
        <Group>{botonAgregar}</Group>
        {activos.length > 0 && (
          <Stack gap="xs" role="list" aria-label="Activos">
            {activos.map((jugador) => (
              <Tarjeta
                key={jugador.id}
                jugador={jugador}
                alElegir={setConfirmar}
                alAbrirFunciones={setFuncionesDe}
              />
            ))}
          </Stack>
        )}
        {desactivados.length > 0 && (
          <>
            <Title order={2} size="h4">
              Desactivados
            </Title>
            <Stack gap="xs" role="list" aria-label="Desactivados">
              {desactivados.map((jugador) => (
                <Tarjeta
                  key={jugador.id}
                  jugador={jugador}
                  alElegir={setConfirmar}
                  alAbrirFunciones={setFuncionesDe}
                />
              ))}
            </Stack>
          </>
        )}
      </Stack>
    )
  }

  const nombre = confirmar === null ? '' : nombreDe(confirmar.jugador)
  return (
    <Stack>
      <Title order={1} size="h2">
        Jugadores
      </Title>
      {lista()}
      <Drawer
        opened={agregando}
        onClose={() => setAgregando(false)}
        position="bottom"
        // Del alto del contenido, hasta el 90 % de la pantalla (como los otros cajones).
        styles={{ content: { flex: '0 0 auto', width: '100%', height: 'auto', maxHeight: '90dvh' } }}
        title="Agregar jugador"
      >
        {/* Cada apertura arranca con el formulario vacío. */}
        {agregando && <FormularioAlta alCerrar={() => setAgregando(false)} />}
      </Drawer>
      <Confirmacion
        abierto={confirmar !== null}
        titulo={confirmar?.tipo === 'reactivar' ? 'Reactivar jugador' : 'Desactivar jugador'}
        boton={confirmar?.tipo === 'reactivar' ? 'Reactivar' : 'Desactivar'}
        rojo={confirmar?.tipo === 'desactivar'}
        enviando={cambiarEstado.isPending}
        alConfirmar={() => confirmar !== null && cambiarEstado.mutate(confirmar)}
        alCerrar={() => setConfirmar(null)}
      >
        {confirmar?.tipo === 'reactivar' ? (
          <Text>¿Reactivar a {nombre}?</Text>
        ) : (
          <Text>
            ¿Desactivar a {nombre}? No va a poder entrar. Vas a seguir viendo sus datos, y su cuenta se borra al año
            si no la reactivás.
          </Text>
        )}
      </Confirmacion>
      <ModalFuncionesJugador jugador={funcionesDe} alCerrar={() => setFuncionesDe(null)} />
    </Stack>
  )
}
