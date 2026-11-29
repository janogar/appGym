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
  Select,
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
type Unificacion = components['schemas']['UnificacionEjercicioResponse']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const POR_VEZ = 50
const TIPOS = ['P', 'WU', 'PLIO']
const AYUDA_TIPOS = ['P: con peso; calcula los kilos con el RM', 'WU: entrada en calor', 'PLIO: pliometría']
const NOMBRE_REPETIDO = 'Ya existe un ejercicio con ese nombre'
const EN_USO =
  'No se puede borrar: ya está en una plantilla, un plan o un RM. Si querés que no se use más, pedíselo al administrador'
const EN_USO_ADMIN =
  'No se puede borrar: ya está en una plantilla, un plan o un RM. Podés desactivarlo o unificarlo con otro'
const ESTADOS = ['Activos', 'Desactivados', 'Todos']
const CAJON = { content: { flex: '0 0 auto', width: '100%', height: 'auto', maxHeight: '90dvh' } } as const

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

/**
 * El catálogo activo (decisión 18), la misma consulta que usan el alta de RM y el progreso;
 * el ADMIN lo pide también con los desactivados (decisión 111).
 */
function useEjercicios(esAdmin: boolean) {
  return useQuery({
    queryKey: esAdmin ? ['ejercicios', 'todos'] : ['ejercicios'],
    queryFn: () =>
      pedir(
        esAdmin
          ? cliente.GET('/api/ejercicios', { params: { query: { incluirInactivos: true } } })
          : cliente.GET('/api/ejercicios'),
      ),
  })
}

function cantidad(numero: number, singular: string, plural: string): string {
  return `${numero} ${numero === 1 ? singular : plural}`
}

/** "3 ejercicios y 12 series", sin las partes en 0. */
function ejerciciosYSeries(ejercicios: number, series: number): string {
  return [
    ejercicios > 0 ? cantidad(ejercicios, 'ejercicio', 'ejercicios') : null,
    series > 0 ? cantidad(series, 'serie', 'series') : null,
  ]
    .filter((parte) => parte !== null)
    .join(' y ')
}

/** Las filas que cambió una unificación, solo las distintas de 0. */
function resumenDe(unificacion: Unificacion): string[] {
  const enPlantillas = ejerciciosYSeries(unificacion.ejerciciosPlantilla ?? 0, unificacion.seriesPlantilla ?? 0)
  const enPlanes = ejerciciosYSeries(unificacion.ejerciciosPlan ?? 0, unificacion.seriesPlan ?? 0)
  const resultados = unificacion.resultados ?? 0
  const rm = unificacion.rm ?? 0
  return [
    enPlantillas === '' ? null : `En plantillas: ${enPlantillas}`,
    enPlanes === '' ? null : `En planes: ${enPlanes}`,
    resultados > 0 ? cantidad(resultados, 'resultado', 'resultados') : null,
    rm > 0 ? `${rm} RM` : null,
  ].filter((fila) => fila !== null)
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
function ConfirmarBorrado({
  ejercicio,
  esAdmin,
  alCerrar,
}: {
  ejercicio: Ejercicio | null
  esAdmin: boolean
  alCerrar: () => void
}) {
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
              {esAdmin ? EN_USO_ADMIN : EN_USO}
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

/** Lo que se elige en el menú "⋯" de una fila. */
type AccionFila = 'editar' | 'borrar' | 'desactivar' | 'reactivar' | 'unificar'

/**
 * Una fila del catálogo: nombre, tipo y el menú "⋯" si es propio. El ADMIN lo tiene en
 * todos, con desactivar o reactivar y unificar; los desactivados van atenuados.
 */
function Fila({
  ejercicio,
  conMenu,
  esAdmin,
  alElegir,
}: {
  ejercicio: Ejercicio
  conMenu: boolean
  esAdmin: boolean
  alElegir: (accion: AccionFila) => void
}) {
  const nombre = ejercicio.nombre ?? ''
  const desactivado = ejercicio.activo === false
  return (
    <Card withBorder padding="xs" role="listitem" aria-label={nombre} style={desactivado ? { opacity: 0.6 } : undefined}>
      <Group justify="space-between" wrap="nowrap" gap="xs">
        <Group gap="xs" wrap="nowrap" style={{ minWidth: 0 }}>
          <Text style={{ overflowWrap: 'anywhere' }}>{nombre}</Text>
          <Badge variant="light" style={{ flexShrink: 0 }}>
            {ejercicio.tipo}
          </Badge>
          {desactivado && (
            <Badge color="gray" variant="light" style={{ flexShrink: 0 }}>
              Desactivado
            </Badge>
          )}
        </Group>
        {conMenu && (
          <Menu position="bottom-end" withinPortal>
            <Menu.Target>
              <ActionIcon variant="subtle" color="gray" size="lg" aria-label={`Acciones de ${nombre}`}>
                <span aria-hidden>⋯</span>
              </ActionIcon>
            </Menu.Target>
            <Menu.Dropdown>
              <Menu.Item onClick={() => alElegir('editar')}>Editar</Menu.Item>
              {esAdmin && (
                <>
                  {desactivado ? (
                    <Menu.Item onClick={() => alElegir('reactivar')}>Reactivar</Menu.Item>
                  ) : (
                    <Menu.Item onClick={() => alElegir('desactivar')}>Desactivar</Menu.Item>
                  )}
                  <Menu.Item onClick={() => alElegir('unificar')}>Unificar con otro…</Menu.Item>
                </>
              )}
              <Menu.Item color="red" onClick={() => alElegir('borrar')}>
                Borrar
              </Menu.Item>
            </Menu.Dropdown>
          </Menu>
        )}
      </Group>
    </Card>
  )
}

/** La confirmación de desactivar, solo del ADMIN (decisión 80). */
function ConfirmarDesactivar({ ejercicio, alCerrar }: { ejercicio: Ejercicio | null; alCerrar: () => void }) {
  const queryClient = useQueryClient()

  const desactivar = useMutation({
    mutationFn: (id: number) =>
      pedir(cliente.POST('/api/ejercicios/{id}/desactivar', { params: { path: { id } } })),
    onSuccess: () => notifications.show({ color: 'green', message: `Desactivaste ${ejercicio?.nombre ?? ''}` }),
    onError: (e) => notifications.show({ color: 'red', message: mensajeDeError(e) }),
    onSettled: () => {
      void queryClient.invalidateQueries({ queryKey: ['ejercicios'] })
      alCerrar()
    },
  })

  return (
    <Modal opened={ejercicio !== null} onClose={alCerrar} title="Desactivar ejercicio" centered>
      <Stack gap="md">
        <Text>¿Desactivar {ejercicio?.nombre}?</Text>
        <Text size="sm" c="dimmed">
          No se va a poder agregar a plantillas ni planes; lo que ya lo usa no cambia y su RM se sigue cargando
        </Text>
        <Group grow>
          <Button variant="default" onClick={alCerrar}>
            Cancelar
          </Button>
          <Button loading={desactivar.isPending} onClick={() => desactivar.mutate(ejercicio?.id ?? 0)}>
            Desactivar
          </Button>
        </Group>
      </Stack>
    </Modal>
  )
}

/**
 * El contenido del cajón de unificar (decisiones 19 y 81): el ejercicio que queda, entre los
 * activos, y después el resumen de las filas que cambiaron, sin cerrar el cajón.
 */
function FormularioUnificar({
  duplicado,
  catalogo,
  alCerrar,
}: {
  duplicado: Ejercicio
  catalogo: Ejercicio[]
  alCerrar: () => void
}) {
  const queryClient = useQueryClient()
  const [destino, setDestino] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [hecha, setHecha] = useState<Unificacion | null>(null)
  const nombre = duplicado.nombre ?? ''
  const opciones = catalogo
    .filter((ejercicio) => ejercicio.activo !== false && ejercicio.id !== duplicado.id)
    .map((ejercicio) => ({ value: String(ejercicio.id), label: ejercicio.nombre ?? '' }))
    .sort((a, b) => a.label.localeCompare(b.label, 'es', { sensitivity: 'base' }))
  const elegido = opciones.find((opcion) => opcion.value === destino)

  const unificar = useMutation({
    mutationFn: (ejercicioId: number) =>
      pedir(
        cliente.POST('/api/ejercicios/{id}/unificar', {
          params: { path: { id: duplicado.id ?? 0 } },
          body: { ejercicioId },
        }),
      ),
    onMutate: () => setError(null),
    onSuccess: (respuesta) => {
      setHecha(respuesta)
      void queryClient.invalidateQueries({ queryKey: ['ejercicios'] })
    },
    onError: (e) => setError(mensajeDeError(e)),
  })

  if (hecha !== null) {
    const filas = resumenDe(hecha)
    return (
      <Stack gap="sm">
        <Alert color="green" role="status">
          {nombre} quedó unificado en {hecha.ejercicio?.nombre ?? elegido?.label}
        </Alert>
        <Text>{filas.length === 0 ? 'No había nada que pasar' : filas.join(' · ')}</Text>
        <Button variant="default" onClick={alCerrar}>
          Cerrar
        </Button>
      </Stack>
    )
  }

  return (
    <Stack gap="sm">
      {error !== null && (
        <Alert color="red" role="alert">
          {error}
        </Alert>
      )}
      <Select
        label="Ejercicio que queda"
        placeholder="Elegí un ejercicio"
        data={opciones}
        value={destino}
        onChange={setDestino}
        searchable
        nothingFoundMessage="No hay ejercicios con ese nombre"
      />
      <Text size="sm">
        El RM, los resultados y las series de {nombre} pasan al elegido, y {nombre} queda desactivado. No se puede
        deshacer.
      </Text>
      {/* Con los dos nombres el botón no entra al lado de "Cancelar" en 375 px: va arriba, en varias líneas. */}
      <Button
        color="red"
        h="auto"
        py={8}
        styles={{ label: { whiteSpace: 'normal', textAlign: 'center' } }}
        disabled={elegido === undefined}
        loading={unificar.isPending}
        onClick={() => elegido !== undefined && unificar.mutate(Number(elegido.value))}
      >
        {elegido === undefined ? 'Unificar' : `Unificar ${nombre} en ${elegido.label}`}
      </Button>
      <Button variant="default" onClick={alCerrar}>
        Cancelar
      </Button>
    </Stack>
  )
}

/**
 * El catálogo de ejercicios: el entrenador busca, crea y edita y borra los suyos (decisión
 * 104); el ADMIN ve también los desactivados y edita, desactiva, reactiva, unifica y borra
 * cualquiera (decisión 111).
 */
export function Ejercicios() {
  const queryClient = useQueryClient()
  const { sesion } = useSesion()
  const miId = sesion.estado === 'con-sesion' ? sesion.usuario.id : 0
  const esAdmin = sesion.estado === 'con-sesion' && sesion.usuario.rol === 'ADMIN'
  const ejercicios = useEjercicios(esAdmin)
  const [busqueda, setBusqueda] = useState('')
  const [tipo, setTipo] = useState('Todos')
  const [soloMios, setSoloMios] = useState(false)
  const [estado, setEstado] = useState('Activos')
  const [mostrados, setMostrados] = useState(POR_VEZ)
  const [edicion, setEdicion] = useState<Edicion | null>(null)
  const [borrando, setBorrando] = useState<Ejercicio | null>(null)
  const [desactivando, setDesactivando] = useState<Ejercicio | null>(null)
  const [unificando, setUnificando] = useState<Ejercicio | null>(null)

  const reactivar = useMutation({
    mutationFn: (ejercicio: Ejercicio) =>
      pedir(cliente.POST('/api/ejercicios/{id}/reactivar', { params: { path: { id: ejercicio.id ?? 0 } } })),
    onSuccess: (_respuesta, ejercicio) =>
      notifications.show({ color: 'green', message: `Reactivaste ${ejercicio.nombre ?? ''}` }),
    onError: (e) => notifications.show({ color: 'red', message: mensajeDeError(e) }),
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ['ejercicios'] }),
  })

  function elegir(ejercicio: Ejercicio, accion: AccionFila) {
    if (accion === 'editar') {
      setEdicion({ tipo: 'editar', ejercicio })
    } else if (accion === 'borrar') {
      setBorrando(ejercicio)
    } else if (accion === 'desactivar') {
      setDesactivando(ejercicio)
    } else if (accion === 'reactivar') {
      reactivar.mutate(ejercicio)
    } else {
      setUnificando(ejercicio)
    }
  }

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
      .filter((ejercicio) => esAdmin || !soloMios || ejercicio.creadoPorId === miId)
      .filter(
        (ejercicio) =>
          !esAdmin ||
          estado === 'Todos' ||
          (estado === 'Activos') === (ejercicio.activo !== false),
      )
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
              conMenu={esAdmin || ejercicio.creadoPorId === miId}
              esAdmin={esAdmin}
              alElegir={(accion) => elegir(ejercicio, accion)}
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
      {esAdmin ? (
        <SegmentedControl
          aria-label="Estado"
          data={ESTADOS}
          value={estado}
          onChange={(valor) => filtrar(() => setEstado(valor))}
          fullWidth
        />
      ) : (
        <Switch
          label="Solo los míos"
          checked={soloMios}
          onChange={(evento) => {
            const valor = evento.currentTarget.checked
            filtrar(() => setSoloMios(valor))
          }}
        />
      )}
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
      <ConfirmarBorrado ejercicio={borrando} esAdmin={esAdmin} alCerrar={() => setBorrando(null)} />
      <ConfirmarDesactivar ejercicio={desactivando} alCerrar={() => setDesactivando(null)} />
      <Drawer
        opened={unificando !== null}
        onClose={() => setUnificando(null)}
        position="bottom"
        styles={CAJON}
        title={`Unificar ${unificando?.nombre ?? ''} en…`}
      >
        {unificando !== null && (
          <FormularioUnificar
            key={unificando.id}
            duplicado={unificando}
            catalogo={ejercicios.data ?? []}
            alCerrar={() => setUnificando(null)}
          />
        )}
      </Drawer>
    </Stack>
  )
}
