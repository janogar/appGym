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
  SegmentedControl,
  Stack,
  Switch,
  Text,
  TextInput,
  Title,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { useSesion } from '../sesion/contexto'

type Ejercicio = components['schemas']['EjercicioResponse']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const POR_VEZ = 50
const TIPOS = ['P', 'WU', 'PLIO']
const AYUDA_TIPOS = ['P: con peso; calcula los kilos con el RM', 'WU: entrada en calor', 'PLIO: pliometría']
const NOMBRE_REPETIDO = 'Ya existe un ejercicio con ese nombre'
const EN_USO =
  'No se puede borrar: ya está en una plantilla, un plan o un RM. Si querés que no se use más, pedíselo al administrador'

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

/** El 403 y el 404 dicen que la lista quedó vieja (otro lo borró o no es suyo). */
function esListaVieja(e: Error): boolean {
  return e instanceof ErrorApi && (e.status === 403 || e.status === 404)
}

/** Sin mayúsculas ni tildes, para buscar "press" en "Prés banca" o "sentadilla" en "SENTADILLA". */
function normalizar(texto: string): string {
  return texto.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase()
}

/** El catálogo activo (decisión 18); la misma consulta que usan el alta de RM y el progreso. */
function useEjercicios() {
  return useQuery({
    queryKey: ['ejercicios'],
    queryFn: () => pedir(cliente.GET('/api/ejercicios')),
  })
}

/** Lo que abre el cajón: un alta o la edición de un ejercicio propio. */
type Edicion = { tipo: 'alta' } | { tipo: 'editar'; ejercicio: Ejercicio }

interface Errores {
  nombre?: string
  tipo?: string
}

/** El formulario del cajón, con nombre y tipo (decisión 80). */
function Formulario({
  edicion,
  alGuardar,
  alCerrar,
}: {
  edicion: Edicion
  alGuardar: (ejercicio: Ejercicio) => void
  alCerrar: () => void
}) {
  const queryClient = useQueryClient()
  const original = edicion.tipo === 'editar' ? edicion.ejercicio : null
  const [nombre, setNombre] = useState(original?.nombre ?? '')
  const [tipo, setTipo] = useState(original?.tipo ?? '')
  const [errores, setErrores] = useState<Errores>({})
  const [error, setError] = useState<string | null>(null)

  // Un tipo que no es P, WU ni PLIO se ofrece como cuarta opción para no perderlo.
  const opciones = original?.tipo && !TIPOS.includes(original.tipo) ? [...TIPOS, original.tipo] : TIPOS

  const guardar = useMutation({
    mutationFn: (body: { nombre: string; tipo: string }) =>
      pedir(
        original === null
          ? cliente.POST('/api/ejercicios', { body })
          : cliente.PUT('/api/ejercicios/{id}', { params: { path: { id: original.id ?? 0 } }, body }),
      ),
    onMutate: () => setError(null),
    onSuccess: alGuardar,
    onError: (e) => {
      if (e instanceof ErrorApi && e.status === 409) {
        setErrores({ nombre: NOMBRE_REPETIDO })
      } else if (esListaVieja(e)) {
        notifications.show({ color: 'red', message: mensajeDeError(e) })
        void queryClient.invalidateQueries({ queryKey: ['ejercicios'] })
        alCerrar()
      } else {
        setError(mensajeDeError(e))
      }
    },
  })

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const encontrados: Errores = {}
    if (nombre.trim() === '') {
      encontrados.nombre = 'Ingresá el nombre'
    }
    if (tipo === '') {
      encontrados.tipo = 'Elegí el tipo'
    }
    setErrores(encontrados)
    if (Object.keys(encontrados).length === 0) {
      // El nombre va tal cual lo escribió, sin pasarlo a mayúsculas.
      guardar.mutate({ nombre: nombre.trim(), tipo })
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
        <Stack gap={4} role="group" aria-label="Tipo">
          <Text size="sm" fw={500}>
            Tipo{' '}
            <Text span c="red" aria-hidden>
              *
            </Text>
          </Text>
          <SegmentedControl data={opciones} value={tipo} onChange={setTipo} fullWidth />
          {errores.tipo !== undefined && (
            <Text size="xs" c="red">
              {errores.tipo}
            </Text>
          )}
          {AYUDA_TIPOS.map((ayuda) => (
            <Text key={ayuda} size="xs" c="dimmed">
              {ayuda}
            </Text>
          ))}
        </Stack>
        <Group grow>
          <Button variant="default" onClick={alCerrar}>
            Cancelar
          </Button>
          <Button type="submit" loading={guardar.isPending}>
            Guardar
          </Button>
        </Group>
      </Stack>
    </form>
  )
}

/** La confirmación del borrado; el 409 de uno usado se muestra acá mismo. */
function ConfirmarBorrado({ ejercicio, alCerrar }: { ejercicio: Ejercicio | null; alCerrar: () => void }) {
  const queryClient = useQueryClient()
  const [enUso, setEnUso] = useState(false)

  const borrar = useMutation({
    mutationFn: (id: number) => pedir(cliente.DELETE('/api/ejercicios/{id}', { params: { path: { id } } })),
    onSuccess: () => {
      notifications.show({ color: 'green', message: `Borraste ${ejercicio?.nombre ?? ''}` })
      void queryClient.invalidateQueries({ queryKey: ['ejercicios'] })
      cerrar()
    },
    onError: (e) => {
      if (e instanceof ErrorApi && e.status === 409) {
        setEnUso(true)
        return
      }
      notifications.show({ color: 'red', message: mensajeDeError(e) })
      void queryClient.invalidateQueries({ queryKey: ['ejercicios'] })
      cerrar()
    },
  })

  function cerrar() {
    setEnUso(false)
    alCerrar()
  }

  return (
    <Modal opened={ejercicio !== null} onClose={cerrar} title="Borrar ejercicio" centered>
      <Stack gap="md">
        <Text>¿Borrar {ejercicio?.nombre}?</Text>
        {enUso ? (
          <>
            <Alert color="red" role="alert">
              {EN_USO}
            </Alert>
            <Button variant="default" onClick={cerrar}>
              Cerrar
            </Button>
          </>
        ) : (
          <Group grow>
            <Button variant="default" onClick={cerrar}>
              Cancelar
            </Button>
            <Button color="red" loading={borrar.isPending} onClick={() => borrar.mutate(ejercicio?.id ?? 0)}>
              Borrar
            </Button>
          </Group>
        )}
      </Stack>
    </Modal>
  )
}

/** Una fila del catálogo: nombre, tipo y, si es propio, el menú "⋯". */
function Fila({
  ejercicio,
  propio,
  alEditar,
  alBorrar,
}: {
  ejercicio: Ejercicio
  propio: boolean
  alEditar: () => void
  alBorrar: () => void
}) {
  const nombre = ejercicio.nombre ?? ''
  return (
    <Card withBorder padding="xs" role="listitem" aria-label={nombre}>
      <Group justify="space-between" wrap="nowrap" gap="xs">
        <Group gap="xs" wrap="nowrap" style={{ minWidth: 0 }}>
          <Text style={{ overflowWrap: 'anywhere' }}>{nombre}</Text>
          <Badge variant="light" style={{ flexShrink: 0 }}>
            {ejercicio.tipo}
          </Badge>
        </Group>
        {propio && (
          <Menu position="bottom-end" withinPortal>
            <Menu.Target>
              <ActionIcon variant="subtle" color="gray" size="lg" aria-label={`Acciones de ${nombre}`}>
                <span aria-hidden>⋯</span>
              </ActionIcon>
            </Menu.Target>
            <Menu.Dropdown>
              <Menu.Item onClick={alEditar}>Editar</Menu.Item>
              <Menu.Item color="red" onClick={alBorrar}>
                Borrar
              </Menu.Item>
            </Menu.Dropdown>
          </Menu>
        )}
      </Group>
    </Card>
  )
}

/** El catálogo de ejercicios del entrenador: buscar, crear y editar y borrar los suyos (decisión 104). */
export function Ejercicios() {
  const queryClient = useQueryClient()
  const { sesion } = useSesion()
  const miId = sesion.estado === 'con-sesion' ? sesion.usuario.id : 0
  const ejercicios = useEjercicios()
  const [busqueda, setBusqueda] = useState('')
  const [tipo, setTipo] = useState('Todos')
  const [soloMios, setSoloMios] = useState(false)
  const [mostrados, setMostrados] = useState(POR_VEZ)
  const [edicion, setEdicion] = useState<Edicion | null>(null)
  const [borrando, setBorrando] = useState<Ejercicio | null>(null)

  // Cada cambio de filtro vuelve a mostrar los primeros 50.
  function filtrar(cambio: () => void) {
    cambio()
    setMostrados(POR_VEZ)
  }

  function alGuardar(ejercicio: Ejercicio) {
    const verbo = edicion?.tipo === 'editar' ? 'Guardaste' : 'Creaste'
    notifications.show({ color: 'green', message: `${verbo} ${ejercicio.nombre ?? ''}` })
    void queryClient.invalidateQueries({ queryKey: ['ejercicios'] })
    // El buscador queda con el nombre nuevo, para verlo en la lista.
    filtrar(() => {
      setBusqueda(ejercicio.nombre ?? '')
      setTipo('Todos')
    })
    setEdicion(null)
  }

  function lista() {
    if (ejercicios.isPending) {
      return <Loader aria-label="Cargando" />
    }
    if (ejercicios.isError) {
      return (
        <Alert color="red" role="alert">
          {mensajeDeError(ejercicios.error)}
        </Alert>
      )
    }
    const buscado = normalizar(busqueda.trim())
    const filtrados = ejercicios.data
      .filter((ejercicio) => tipo === 'Todos' || ejercicio.tipo === tipo)
      .filter((ejercicio) => !soloMios || ejercicio.creadoPorId === miId)
      .filter((ejercicio) => normalizar(ejercicio.nombre ?? '').includes(buscado))
      .sort((a, b) => (a.nombre ?? '').localeCompare(b.nombre ?? '', 'es', { sensitivity: 'base' }))
    if (filtrados.length === 0) {
      return <Text c="dimmed">No hay ejercicios con esos filtros</Text>
    }
    return (
      <Stack gap="xs">
        <Stack gap={6} role="list" aria-label="Ejercicios">
          {filtrados.slice(0, mostrados).map((ejercicio) => (
            <Fila
              key={ejercicio.id}
              ejercicio={ejercicio}
              propio={ejercicio.creadoPorId === miId}
              alEditar={() => setEdicion({ tipo: 'editar', ejercicio })}
              alBorrar={() => setBorrando(ejercicio)}
            />
          ))}
        </Stack>
        {filtrados.length > mostrados && (
          <>
            <Text size="sm" c="dimmed">
              Mostrando {mostrados} de {filtrados.length}. Buscá para encontrar más
            </Text>
            <Group>
              <Button variant="default" onClick={() => setMostrados(mostrados + POR_VEZ)}>
                Ver más
              </Button>
            </Group>
          </>
        )}
      </Stack>
    )
  }

  return (
    <Stack>
      <Title order={1} size="h2">
        Ejercicios
      </Title>
      <Group>
        <Button onClick={() => setEdicion({ tipo: 'alta' })}>Nuevo ejercicio</Button>
      </Group>
      <TextInput
        label="Buscar"
        placeholder="Nombre del ejercicio"
        value={busqueda}
        onChange={(evento) => {
          const valor = evento.currentTarget.value
          filtrar(() => setBusqueda(valor))
        }}
      />
      <SegmentedControl
        aria-label="Tipo"
        data={['Todos', ...TIPOS]}
        value={tipo}
        onChange={(valor) => filtrar(() => setTipo(valor))}
        fullWidth
      />
      <Switch
        label="Solo los míos"
        checked={soloMios}
        onChange={(evento) => {
          const valor = evento.currentTarget.checked
          filtrar(() => setSoloMios(valor))
        }}
      />
      {lista()}
      <Drawer
        opened={edicion !== null}
        onClose={() => setEdicion(null)}
        position="bottom"
        // Del alto del contenido, hasta el 90 % de la pantalla (como los otros cajones).
        styles={{ content: { flex: '0 0 auto', width: '100%', height: 'auto', maxHeight: '90dvh' } }}
        title={edicion?.tipo === 'editar' ? 'Editar ejercicio' : 'Nuevo ejercicio'}
      >
        {/* Cada apertura arranca con el formulario vacío o con el ejercicio elegido. */}
        {edicion !== null && (
          <Formulario
            key={edicion.tipo === 'editar' ? edicion.ejercicio.id : 'alta'}
            edicion={edicion}
            alGuardar={alGuardar}
            alCerrar={() => setEdicion(null)}
          />
        )}
      </Drawer>
      <ConfirmarBorrado ejercicio={borrando} alCerrar={() => setBorrando(null)} />
    </Stack>
  )
}
