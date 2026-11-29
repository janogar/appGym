import {
  ActionIcon,
  Alert,
  Badge,
  Button,
  Card,
  Code,
  Drawer,
  Group,
  Loader,
  Menu,
  Modal,
  PasswordInput,
  Select,
  Stack,
  Tabs,
  Text,
  TextInput,
  Title,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, type ReactNode, useState } from 'react'
import { Link, useSearchParams } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { useSesion } from '../sesion/contexto'

type Usuario = components['schemas']['UsuarioAdminResponse']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const LARGO_MINIMO = 10
const LARGO_GENERADO = 12
// Sin los que se confunden al dictarla o copiarla a mano: 0, O, o, 1, I y l.
const CARACTERES = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789'
// La misma que usa la API para el email (UsuarioService).
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
// La hora del bloqueo automático, en la zona de la API (la de fechas.ts).
const HORA = new Intl.DateTimeFormat('es-AR', {
  timeZone: 'America/Argentina/Buenos_Aires',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
})

const VISTAS = ['entrenadores', 'jugadores', 'administradores'] as const
type Vista = (typeof VISTAS)[number]
const ROL_DE_LA_VISTA = { entrenadores: 'ENTRENADOR', jugadores: 'JUGADOR', administradores: 'ADMIN' } as const

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

/** Un 403 o un 404 dicen que la lista quedó vieja: van en una notificación y se vuelve a pedir. */
function listaVieja(e: Error): boolean {
  return e instanceof ErrorApi && (e.status === 403 || e.status === 404)
}

function normalizar(texto: string): string {
  return texto.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase()
}

function nombreDe(usuario: Usuario): string {
  return [usuario.nombre, usuario.apellido].filter(Boolean).join(' ')
}

/** Una contraseña temporal de 12 caracteres sin los ambiguos. */
function generarPassword(): string {
  const azar = crypto.getRandomValues(new Uint32Array(LARGO_GENERADO))
  return Array.from(azar, (n) => CARACTERES[n % CARACTERES.length]).join('')
}

async function copiar(password: string) {
  try {
    await navigator.clipboard.writeText(password)
    notifications.show({ color: 'green', message: 'Contraseña copiada' })
  } catch {
    notifications.show({ color: 'red', message: 'No se pudo copiar la contraseña' })
  }
}

/** Todas las cuentas, también las desactivadas, por nombre (decisión 109). */
function useUsuarios() {
  return useQuery({
    queryKey: ['usuarios'],
    queryFn: () => pedir(cliente.GET('/api/usuarios')),
  })
}

/** El cajón que se cerró por un 403 o un 404: avisa y vuelve a pedir la lista. */
function useListaVieja() {
  const queryClient = useQueryClient()
  return (e: Error) => {
    notifications.show({ color: 'red', message: mensajeDeError(e) })
    void queryClient.invalidateQueries({ queryKey: ['usuarios'] })
  }
}

/** La contraseña temporal (10 o más) con "Generar", que la deja a la vista. */
function CampoPassword({
  valor,
  error,
  alCambiar,
}: {
  valor: string
  error?: string
  alCambiar: (valor: string) => void
}) {
  const [visible, setVisible] = useState(false)
  return (
    <Group align="flex-start" wrap="nowrap" gap="xs">
      <PasswordInput
        label="Contraseña temporal"
        required
        value={valor}
        error={error}
        description={`Al menos ${LARGO_MINIMO} caracteres`}
        inputWrapperOrder={['label', 'input', 'description', 'error']}
        visible={visible}
        onVisibilityChange={setVisible}
        onChange={(evento) => alCambiar(evento.currentTarget.value)}
        style={{ flex: 1 }}
      />
      <Button
        variant="default"
        mt={25}
        onClick={() => {
          alCambiar(generarPassword())
          setVisible(true)
        }}
      >
        Generar
      </Button>
    </Group>
  )
}

/** Después del 201 o el 204: la contraseña a la vista, para copiarla y pasarla. */
function PasswordCreada({ nombre, password, alCerrar }: { nombre: string; password: string; alCerrar: () => void }) {
  return (
    <Stack gap="sm">
      <Text>Contraseña temporal de {nombre}:</Text>
      <Code block fz="lg" aria-label="Contraseña temporal">
        {password}
      </Code>
      <Text size="sm" c="dimmed">
        Va a tener que cambiarla al entrar
      </Text>
      <Group grow>
        <Button variant="default" onClick={() => void copiar(password)}>
          Copiar
        </Button>
        <Button onClick={alCerrar}>Listo</Button>
      </Group>
    </Stack>
  )
}

function AlertaDeError({ error }: { error: string | null }) {
  return error === null ? null : (
    <Alert color="red" role="alert">
      {error}
    </Alert>
  )
}

interface ErroresAlta {
  nombre?: string
  apellido?: string
  email?: string
  password?: string
}

/** El alta de un entrenador (decisión 63), que queda con cambio obligatorio de contraseña. */
function FormularioAlta({ alCerrar }: { alCerrar: () => void }) {
  const queryClient = useQueryClient()
  const [nombre, setNombre] = useState('')
  const [apellido, setApellido] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [errores, setErrores] = useState<ErroresAlta>({})
  const [error, setError] = useState<string | null>(null)
  const [creado, setCreado] = useState<string | null>(null)

  const alta = useMutation({
    mutationFn: (body: { nombre: string; apellido: string; email: string; password: string }) =>
      pedir(cliente.POST('/api/entrenadores', { body })),
    onMutate: () => setError(null),
    onSuccess: (entrenador) => {
      setCreado([entrenador.nombre, entrenador.apellido].filter(Boolean).join(' '))
      void queryClient.invalidateQueries({ queryKey: ['usuarios'] })
    },
    onError: (e) => {
      if (e instanceof ErrorApi && e.status === 409) {
        setErrores({ email: 'Ya existe un usuario con ese email.' })
      } else {
        setError(mensajeDeError(e))
      }
    },
  })

  if (creado !== null) {
    return <PasswordCreada nombre={creado} password={password} alCerrar={alCerrar} />
  }

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const encontrados: ErroresAlta = {}
    if (nombre.trim() === '') {
      encontrados.nombre = 'Ingresá el nombre'
    }
    if (apellido.trim() === '') {
      encontrados.apellido = 'Ingresá el apellido'
    }
    if (!EMAIL.test(email.trim())) {
      encontrados.email = 'Ingresá un email válido'
    }
    if (password.length < LARGO_MINIMO) {
      encontrados.password = `La contraseña tiene que tener al menos ${LARGO_MINIMO} caracteres`
    }
    setErrores(encontrados)
    if (Object.keys(encontrados).length === 0) {
      alta.mutate({ nombre: nombre.trim(), apellido: apellido.trim(), email: email.trim(), password })
    }
  }

  return (
    <form onSubmit={enviar} noValidate>
      <Stack gap="sm">
        <AlertaDeError error={error} />
        <TextInput
          label="Nombre"
          required
          value={nombre}
          error={errores.nombre}
          onChange={(evento) => setNombre(evento.currentTarget.value)}
        />
        <TextInput
          label="Apellido"
          required
          value={apellido}
          error={errores.apellido}
          onChange={(evento) => setApellido(evento.currentTarget.value)}
        />
        <TextInput
          label="Email"
          type="email"
          required
          value={email}
          error={errores.email}
          onChange={(evento) => setEmail(evento.currentTarget.value)}
        />
        <CampoPassword valor={password} error={errores.password} alCambiar={setPassword} />
        <Group grow>
          <Button variant="default" onClick={alCerrar}>
            Cancelar
          </Button>
          <Button type="submit" loading={alta.isPending}>
            Dar de alta
          </Button>
        </Group>
      </Stack>
    </form>
  )
}

/** El reset de la contraseña de cualquier cuenta (decisión 64). */
function FormularioReset({ usuario, alCerrar }: { usuario: Usuario; alCerrar: () => void }) {
  const queryClient = useQueryClient()
  const alListaVieja = useListaVieja()
  const [password, setPassword] = useState('')
  const [errorCampo, setErrorCampo] = useState<string | undefined>()
  const [error, setError] = useState<string | null>(null)
  const [hecho, setHecho] = useState(false)

  const reset = useMutation({
    mutationFn: (nueva: string) =>
      pedir(
        cliente.POST('/api/usuarios/{id}/reset-password', {
          params: { path: { id: usuario.id ?? 0 } },
          body: { password: nueva },
        }),
      ),
    onMutate: () => setError(null),
    onSuccess: () => {
      setHecho(true)
      void queryClient.invalidateQueries({ queryKey: ['usuarios'] })
    },
    onError: (e) => {
      if (listaVieja(e)) {
        alListaVieja(e)
        alCerrar()
      } else {
        setError(mensajeDeError(e))
      }
    },
  })

  if (hecho) {
    return <PasswordCreada nombre={nombreDe(usuario)} password={password} alCerrar={alCerrar} />
  }

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (password.length < LARGO_MINIMO) {
      setErrorCampo(`La contraseña tiene que tener al menos ${LARGO_MINIMO} caracteres`)
      return
    }
    setErrorCampo(undefined)
    reset.mutate(password)
  }

  return (
    <form onSubmit={enviar} noValidate>
      <Stack gap="sm">
        <Text>
          {nombreDe(usuario)} va a entrar con esta contraseña y se cierran sus sesiones abiertas.
        </Text>
        <AlertaDeError error={error} />
        <CampoPassword valor={password} error={errorCampo} alCambiar={setPassword} />
        <Group grow>
          <Button variant="default" onClick={alCerrar}>
            Cancelar
          </Button>
          <Button type="submit" loading={reset.isPending}>
            Resetear
          </Button>
        </Group>
      </Stack>
    </form>
  )
}

/** Pasa un jugador a otro entrenador activo (decisión 83). */
function FormularioReasignar({
  jugador,
  entrenadores,
  alCerrar,
}: {
  jugador: Usuario
  entrenadores: Usuario[]
  alCerrar: () => void
}) {
  const queryClient = useQueryClient()
  const alListaVieja = useListaVieja()
  const [destino, setDestino] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const opciones = entrenadores
    .filter((entrenador) => entrenador.activo !== false && entrenador.id !== jugador.entrenadorId)
    .map((entrenador) => ({ value: String(entrenador.id), label: nombreDe(entrenador) }))

  const reasignar = useMutation({
    mutationFn: (entrenadorId: number) =>
      pedir(
        cliente.POST('/api/jugadores/{id}/reasignar', {
          params: { path: { id: jugador.id ?? 0 } },
          body: { entrenadorId },
        }),
      ),
    onMutate: () => setError(null),
    onSuccess: (_respuesta, entrenadorId) => {
      const nuevo = entrenadores.find((entrenador) => entrenador.id === entrenadorId)
      notifications.show({
        color: 'green',
        message: `${nombreDe(jugador)} pasó a ${nuevo === undefined ? 'otro entrenador' : nombreDe(nuevo)}`,
      })
      void queryClient.invalidateQueries({ queryKey: ['usuarios'] })
      alCerrar()
    },
    onError: (e) => {
      if (listaVieja(e)) {
        alListaVieja(e)
        alCerrar()
      } else {
        setError(mensajeDeError(e))
      }
    },
  })

  return (
    <Stack gap="sm">
      <Text>Su historial (planes, resultados, RM y comentarios) pasa con él al nuevo entrenador.</Text>
      <AlertaDeError error={error} />
      {opciones.length === 0 ? (
        <Text c="dimmed">No hay otro entrenador activo.</Text>
      ) : (
        <Select
          label="Nuevo entrenador"
          placeholder="Elegí un entrenador"
          data={opciones}
          value={destino}
          onChange={setDestino}
          searchable
        />
      )}
      <Group grow>
        <Button variant="default" onClick={alCerrar}>
          Cancelar
        </Button>
        <Button
          disabled={destino === null}
          loading={reasignar.isPending}
          onClick={() => destino !== null && reasignar.mutate(Number(destino))}
        >
          Reasignar
        </Button>
      </Group>
    </Stack>
  )
}

type TipoAccion = 'baja' | 'reactivarEntrenador' | 'desactivar' | 'reactivarJugador' | 'bloquear' | 'desbloquear'

interface Accion {
  tipo: TipoAccion
  usuario: Usuario
}

type Cajon = { tipo: 'alta' } | { tipo: 'reset'; usuario: Usuario } | { tipo: 'reasignar'; usuario: Usuario }

function llamada({ tipo, usuario }: Accion) {
  const params = { params: { path: { id: usuario.id ?? 0 } } }
  switch (tipo) {
    case 'baja':
      return cliente.POST('/api/entrenadores/{id}/desactivar', params)
    case 'reactivarEntrenador':
      return cliente.POST('/api/entrenadores/{id}/reactivar', params)
    case 'desactivar':
      return cliente.POST('/api/jugadores/{id}/desactivar', params)
    case 'reactivarJugador':
      return cliente.POST('/api/jugadores/{id}/reactivar', params)
    case 'bloquear':
      return cliente.POST('/api/usuarios/{id}/bloquear', params)
    case 'desbloquear':
      return cliente.POST('/api/usuarios/{id}/desbloquear', params)
  }
}

const HECHO: Record<TipoAccion, string> = {
  baja: 'Diste de baja a',
  reactivarEntrenador: 'Reactivaste a',
  desactivar: 'Desactivaste a',
  reactivarJugador: 'Reactivaste a',
  bloquear: 'Bloqueaste a',
  desbloquear: 'Desbloqueaste a',
}

/** Lo que se confirma en el modal: título, botón y texto. */
function confirmacionDe(accion: Accion, activosDe: (id?: number) => number) {
  const nombre = nombreDe(accion.usuario)
  switch (accion.tipo) {
    case 'baja': {
      const activos = activosDe(accion.usuario.id)
      return {
        titulo: 'Dar de baja',
        boton: 'Dar de baja',
        rojo: true,
        bloqueada: activos > 0,
        texto:
          activos > 0
            ? `Tiene ${activos} ${activos === 1 ? 'jugador activo' : 'jugadores activos'}: reasignalos o desactivalos antes.`
            : `¿Dar de baja a ${nombre}? Se cierran sus sesiones, se revocan sus códigos pendientes y sus plantillas quedan inactivas.`,
      }
    }
    case 'reactivarEntrenador':
      return { titulo: 'Reactivar entrenador', boton: 'Reactivar', texto: `¿Reactivar a ${nombre}?` }
    case 'desactivar':
      return {
        titulo: 'Desactivar jugador',
        boton: 'Desactivar',
        rojo: true,
        texto: `¿Desactivar a ${nombre}? No va a poder entrar; su entrenador va a seguir viendo sus datos.`,
      }
    case 'reactivarJugador':
      return { titulo: 'Reactivar jugador', boton: 'Reactivar', texto: `¿Reactivar a ${nombre}?` }
    default:
      return {
        titulo: 'Bloquear',
        boton: 'Bloquear',
        rojo: true,
        texto: `¿Bloquear a ${nombre}? Se cierran sus sesiones y no va a poder entrar hasta que desbloquees su cuenta.`,
      }
  }
}

function Badges({ usuario, entrenadorDadoDeBaja }: { usuario: Usuario; entrenadorDadoDeBaja: boolean }) {
  const automatico = usuario.bloqueado === true && !usuario.bloqueoManual && usuario.bloqueadoHasta != null
  return (
    <Group gap={6}>
      {usuario.activo === false && (
        <Badge color="gray" variant="light">
          Desactivado
        </Badge>
      )}
      {usuario.bloqueado === true && (
        <Badge color="red" variant="light">
          {automatico ? `Bloqueado hasta ${HORA.format(new Date(usuario.bloqueadoHasta ?? ''))}` : 'Bloqueado'}
        </Badge>
      )}
      {usuario.debeCambiarPassword === true && (
        <Badge color="yellow" variant="light">
          Debe cambiar la contraseña
        </Badge>
      )}
      {entrenadorDadoDeBaja && (
        <Badge color="orange" variant="light">
          Entrenador dado de baja
        </Badge>
      )}
    </Group>
  )
}

function Tarjeta({
  usuario,
  esUnoMismo,
  entrenador,
  activos,
  alElegir,
  alAbrir,
}: {
  usuario: Usuario
  esUnoMismo: boolean
  /** El entrenador de un jugador. */
  entrenador?: Usuario
  /** Los jugadores activos de un entrenador. */
  activos: number
  alElegir: (accion: Accion) => void
  alAbrir: (cajon: Cajon) => void
}) {
  const nombre = nombreDe(usuario)
  const activo = usuario.activo !== false
  return (
    <Card withBorder padding="sm" role="listitem" aria-label={nombre} style={activo ? undefined : { opacity: 0.6 }}>
      <Group justify="space-between" wrap="nowrap" align="flex-start">
        <Stack gap={4} style={{ minWidth: 0, flex: 1 }}>
          <Text fw={600}>{nombre}</Text>
          <Text size="sm" c="dimmed" style={{ overflowWrap: 'anywhere' }}>
            {usuario.email}
          </Text>
          {usuario.rol === 'ENTRENADOR' && (
            <Group gap="xs">
              <Text size="sm">
                {activos} {activos === 1 ? 'jugador activo' : 'jugadores activos'}
              </Text>
              <Button
                component={Link}
                to={`/usuarios?vista=jugadores&entrenador=${usuario.id}`}
                variant="subtle"
                size="compact-sm"
              >
                Ver jugadores
              </Button>
            </Group>
          )}
          {usuario.rol === 'JUGADOR' && (
            <Text size="sm">Entrenador: {entrenador === undefined ? 'sin entrenador' : nombreDe(entrenador)}</Text>
          )}
          <Badges usuario={usuario} entrenadorDadoDeBaja={entrenador !== undefined && entrenador.activo === false} />
        </Stack>
        <Menu position="bottom-end" withinPortal>
          <Menu.Target>
            <ActionIcon variant="subtle" color="gray" size="lg" aria-label={`Acciones de ${nombre}`}>
              <span aria-hidden>⋯</span>
            </ActionIcon>
          </Menu.Target>
          <Menu.Dropdown>
            {usuario.rol === 'ENTRENADOR' &&
              (activo ? (
                <Menu.Item color="red" onClick={() => alElegir({ tipo: 'baja', usuario })}>
                  Dar de baja
                </Menu.Item>
              ) : (
                <Menu.Item onClick={() => alElegir({ tipo: 'reactivarEntrenador', usuario })}>Reactivar</Menu.Item>
              ))}
            {usuario.rol === 'ENTRENADOR' && (
              <Menu.Item component={Link} to={`/plantillas?entrenador=${usuario.id}`}>
                Ver plantillas
              </Menu.Item>
            )}
            {usuario.rol === 'JUGADOR' && (
              <>
                {activo ? (
                  <Menu.Item color="red" onClick={() => alElegir({ tipo: 'desactivar', usuario })}>
                    Desactivar
                  </Menu.Item>
                ) : (
                  <Menu.Item onClick={() => alElegir({ tipo: 'reactivarJugador', usuario })}>Reactivar</Menu.Item>
                )}
                <Menu.Item onClick={() => alAbrir({ tipo: 'reasignar', usuario })}>Reasignar</Menu.Item>
              </>
            )}
            <Menu.Item onClick={() => alAbrir({ tipo: 'reset', usuario })}>Resetear contraseña</Menu.Item>
            {usuario.bloqueado === true ? (
              <Menu.Item onClick={() => alElegir({ tipo: 'desbloquear', usuario })}>Desbloquear</Menu.Item>
            ) : (
              // El ADMIN no se bloquea a sí mismo (decisión 65).
              !esUnoMismo && (
                <Menu.Item color="red" onClick={() => alElegir({ tipo: 'bloquear', usuario })}>
                  Bloquear
                </Menu.Item>
              )
            )}
          </Menu.Dropdown>
        </Menu>
      </Group>
    </Card>
  )
}

function ListaDeTarjetas({ etiqueta, children }: { etiqueta: string; children: ReactNode }) {
  return (
    <Stack gap="xs" role="list" aria-label={etiqueta}>
      {children}
    </Stack>
  )
}

/** Las cuentas para el ADMIN, con pestañas por rol y las acciones de cada una (decisión 110). */
export function Usuarios() {
  const queryClient = useQueryClient()
  const { sesion } = useSesion()
  const usuarios = useUsuarios()
  const [parametros, setParametros] = useSearchParams()
  const [busqueda, setBusqueda] = useState('')
  const [confirmar, setConfirmar] = useState<Accion | null>(null)
  const [errorModal, setErrorModal] = useState<string | null>(null)
  const [cajon, setCajon] = useState<Cajon | null>(null)

  const pedida = parametros.get('vista')
  const vista: Vista = VISTAS.includes(pedida as Vista) ? (pedida as Vista) : 'entrenadores'
  const filtroEntrenador = parametros.get('entrenador')
  const miId = sesion.estado === 'con-sesion' ? sesion.usuario.id : undefined

  function cerrarModal() {
    setConfirmar(null)
    setErrorModal(null)
  }

  const ejecutar = useMutation({
    mutationFn: (accion: Accion) => pedir(llamada(accion)),
    onMutate: () => setErrorModal(null),
    onSuccess: (_respuesta, accion) => {
      notifications.show({ color: 'green', message: `${HECHO[accion.tipo]} ${nombreDe(accion.usuario)}` })
      cerrarModal()
    },
    onError: (e, accion) => {
      // El 400 y el 409 van en el modal; el 403, el 404 y lo que no tiene modal, en una notificación.
      if (listaVieja(e) || accion.tipo === 'desbloquear') {
        notifications.show({ color: 'red', message: mensajeDeError(e) })
        cerrarModal()
      } else {
        setErrorModal(mensajeDeError(e))
      }
    },
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ['usuarios'] }),
  })

  function elegir(accion: Accion) {
    if (accion.tipo === 'desbloquear') {
      ejecutar.mutate(accion)
    } else {
      setErrorModal(null)
      setConfirmar(accion)
    }
  }

  function cambiarParametros(cambios: Record<string, string | null>) {
    setParametros(
      (actuales) => {
        const nuevos = new URLSearchParams(actuales)
        for (const [clave, valor] of Object.entries(cambios)) {
          if (valor === null) {
            nuevos.delete(clave)
          } else {
            nuevos.set(clave, valor)
          }
        }
        return nuevos
      },
      { replace: true },
    )
  }

  const todos = usuarios.data ?? []
  const entrenadores = todos.filter((usuario) => usuario.rol === 'ENTRENADOR')
  const porId = new Map(todos.map((usuario) => [usuario.id, usuario]))
  const activosDe = (id?: number) =>
    todos.filter((usuario) => usuario.rol === 'JUGADOR' && usuario.entrenadorId === id && usuario.activo !== false)
      .length

  function lista() {
    if (usuarios.isPending) {
      return <Loader aria-label="Cargando" />
    }
    if (usuarios.isError) {
      return (
        <Alert color="red" role="alert">
          {mensajeDeError(usuarios.error)}
        </Alert>
      )
    }
    const buscado = normalizar(busqueda.trim())
    const visibles = todos
      .filter((usuario) => usuario.rol === ROL_DE_LA_VISTA[vista])
      .filter(
        (usuario) =>
          vista !== 'jugadores' || filtroEntrenador === null || String(usuario.entrenadorId) === filtroEntrenador,
      )
      .filter(
        (usuario) =>
          normalizar(nombreDe(usuario)).includes(buscado) || normalizar(usuario.email ?? '').includes(buscado),
      )
    const activos = visibles.filter((usuario) => usuario.activo !== false)
    const desactivados = visibles.filter((usuario) => usuario.activo === false)
    const tarjeta = (usuario: Usuario) => (
      <Tarjeta
        key={usuario.id}
        usuario={usuario}
        esUnoMismo={usuario.id === miId}
        entrenador={usuario.rol === 'JUGADOR' ? porId.get(usuario.entrenadorId) : undefined}
        activos={usuario.rol === 'ENTRENADOR' ? activosDe(usuario.id) : 0}
        alElegir={elegir}
        alAbrir={setCajon}
      />
    )
    if (visibles.length === 0) {
      return <Text c="dimmed">No hay cuentas para mostrar</Text>
    }
    return (
      <Stack>
        {activos.length > 0 && <ListaDeTarjetas etiqueta="Activos">{activos.map(tarjeta)}</ListaDeTarjetas>}
        {desactivados.length > 0 && (
          <>
            <Title order={2} size="h4">
              Desactivados
            </Title>
            <ListaDeTarjetas etiqueta="Desactivados">{desactivados.map(tarjeta)}</ListaDeTarjetas>
          </>
        )}
      </Stack>
    )
  }

  const modal = confirmar === null ? null : confirmacionDe(confirmar, activosDe)
  const tituloCajon =
    cajon === null
      ? ''
      : cajon.tipo === 'alta'
        ? 'Nuevo entrenador'
        : cajon.tipo === 'reset'
          ? `Resetear la contraseña de ${nombreDe(cajon.usuario)}`
          : `Reasignar a ${nombreDe(cajon.usuario)}`

  return (
    <Stack>
      <Title order={1} size="h2">
        Usuarios
      </Title>
      <Tabs
        value={vista}
        onChange={(valor) => valor !== null && cambiarParametros({ vista: valor, entrenador: null })}
        // Con menos relleno, las tres pestañas entran en un renglón en 375 px.
        styles={{ tab: { paddingInline: 'var(--mantine-spacing-xs)' } }}
      >
        <Tabs.List grow>
          <Tabs.Tab value="entrenadores">Entrenadores</Tabs.Tab>
          <Tabs.Tab value="jugadores">Jugadores</Tabs.Tab>
          <Tabs.Tab value="administradores">Administradores</Tabs.Tab>
        </Tabs.List>
      </Tabs>
      {vista === 'entrenadores' && (
        <Group>
          <Button onClick={() => setCajon({ tipo: 'alta' })}>Nuevo entrenador</Button>
        </Group>
      )}
      <TextInput
        label="Buscar"
        placeholder="Nombre o email"
        value={busqueda}
        onChange={(evento) => setBusqueda(evento.currentTarget.value)}
      />
      {vista === 'jugadores' && (
        <Select
          label="Entrenador"
          placeholder="Todos"
          clearable
          clearButtonProps={{ 'aria-label': 'Quitar el filtro' }}
          searchable
          data={entrenadores.map((entrenador) => ({
            value: String(entrenador.id),
            label: `${nombreDe(entrenador)}${entrenador.activo === false ? ' (dado de baja)' : ''}`,
          }))}
          value={filtroEntrenador}
          onChange={(valor) => cambiarParametros({ entrenador: valor })}
        />
      )}
      {lista()}
      <Drawer
        opened={cajon !== null}
        onClose={() => setCajon(null)}
        position="bottom"
        // Del alto del contenido, hasta el 90 % de la pantalla (como los otros cajones).
        styles={{ content: { flex: '0 0 auto', width: '100%', height: 'auto', maxHeight: '90dvh' } }}
        title={tituloCajon}
      >
        {/* Cada apertura arranca con el formulario vacío. */}
        {cajon?.tipo === 'alta' && <FormularioAlta alCerrar={() => setCajon(null)} />}
        {cajon?.tipo === 'reset' && <FormularioReset usuario={cajon.usuario} alCerrar={() => setCajon(null)} />}
        {cajon?.tipo === 'reasignar' && (
          <FormularioReasignar jugador={cajon.usuario} entrenadores={entrenadores} alCerrar={() => setCajon(null)} />
        )}
      </Drawer>
      <Modal opened={modal !== null} onClose={cerrarModal} title={modal?.titulo} centered>
        <Stack gap="md">
          <AlertaDeError error={errorModal} />
          <Text>{modal?.texto}</Text>
          <Group grow>
            <Button variant="default" onClick={cerrarModal}>
              Cancelar
            </Button>
            <Button
              color={modal?.rojo === true ? 'red' : undefined}
              disabled={modal?.bloqueada === true}
              loading={ejecutar.isPending}
              onClick={() => confirmar !== null && ejecutar.mutate(confirmar)}
            >
              {modal?.boton}
            </Button>
          </Group>
        </Stack>
      </Modal>
    </Stack>
  )
}
