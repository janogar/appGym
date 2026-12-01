import {
  Accordion,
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
import { useDebouncedValue } from '@mantine/hooks'
import { notifications } from '@mantine/notifications'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import {
  coincide,
  filtroEjercicios,
  LIMITE_EJERCICIOS,
  type OpcionEjercicio,
  opcionConTipo,
  opcionEjercicio,
  porNombre,
} from '../busqueda'
import { useSesion } from '../sesion/contexto'
import { numero } from './formatoPlan'
import { BotonVideo, ModalVideo, type VideoAbierto } from './ModalVideo'
import { AYUDA_TIPOS, TIPOS } from './tiposEjercicio'
import { construirUrlYoutube, extraerYoutube, parsearYoutube, urlBaseYoutube } from './youtube'

type Ejercicio = components['schemas']['EjercicioResponse']
type CrearEjercicio = components['schemas']['CrearEjercicioRequest']
type Unificacion = components['schemas']['UnificacionEjercicioResponse']
type Similar = components['schemas']['EjercicioSimilarResponse']
type Grupo = components['schemas']['GrupoDuplicadosResponse']
type EntradaVocabulario = components['schemas']['VocabularioEntrenadorResponse']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const POR_VEZ = 50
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
  video?: string
  inicio?: string
  fin?: string
  rmEstimadoDe?: string
  rmEstimadoPorcentaje?: string
}

const ENTERO_CERO_O_MAS = /^\d+$/
const DECIMAL = /^\d+([.,]\d+)?$/

/** Desde cuántas letras se buscan los parecidos mientras se escribe. */
const MINIMO_SIMILARES = 3

/**
 * Los ejercicios del catálogo activo parecidos al nombre que se escribe en el alta (T82): se
 * elige uno o se guarda igual. Solo avisan; el igual escrito de otra forma lo frena el 409.
 */
function Similares({ nombre, alUsar }: { nombre: string; alUsar: (similar: Similar) => void }) {
  const [buscado] = useDebouncedValue(nombre.trim(), 300)
  const similares = useQuery({
    queryKey: ['ejercicios', 'similares', buscado],
    queryFn: () => pedir(cliente.GET('/api/ejercicios/similares', { params: { query: { nombre: buscado } } })),
    enabled: buscado.length >= MINIMO_SIMILARES,
  })

  if (buscado.length < MINIMO_SIMILARES || !similares.isSuccess || similares.data.length === 0) {
    return null
  }
  return (
    <Stack gap={6} role="group" aria-label="¿Es alguno de estos?">
      <Text size="sm" fw={500}>
        ¿Es alguno de estos?
      </Text>
      {similares.data.map((similar) => (
        <Group key={similar.id} justify="space-between" wrap="nowrap" gap="xs">
          <Group gap="xs" wrap="nowrap" style={{ minWidth: 0 }}>
            <Text size="sm" style={{ overflowWrap: 'anywhere' }}>
              {similar.nombre}
            </Text>
            <Badge variant="light" style={{ flexShrink: 0 }}>
              {similar.tipo}
            </Badge>
            {similar.puntaje === 100 && (
              <Badge color="red" variant="light" style={{ flexShrink: 0 }}>
                Mismo nombre
              </Badge>
            )}
          </Group>
          <Button
            size="compact-sm"
            variant="default"
            style={{ flexShrink: 0 }}
            aria-label={`Usar ${similar.nombre ?? ''}`}
            onClick={() => alUsar(similar)}
          >
            Usar este
          </Button>
        </Group>
      ))}
      <Text size="xs" c="dimmed">
        Si no es ninguno, guardalo igual
      </Text>
    </Stack>
  )
}

/** "Ya existe un ejercicio con ese nombre: X", sin el punto final del detalle de la API. */
function sinPunto(texto: string): string {
  return texto.replace(/\.$/, '')
}

function estadoInicialVideo(url: string | null | undefined) {
  if (!url) {
    return { video: '', inicio: '', fin: '' }
  }
  const parsed = parsearYoutube(url)
  if (parsed === null) {
    return { video: url, inicio: '', fin: '' }
  }
  return {
    video: urlBaseYoutube(parsed.id),
    inicio: parsed.start !== null ? String(parsed.start) : '',
    fin: parsed.end !== null ? String(parsed.end) : '',
  }
}

/** El formulario del cajón, con nombre, tipo, video, RM base y RM estimado opcionales (decisiones 80, 129 y 137). */
function Formulario({
  edicion,
  catalogo,
  alGuardar,
  alUsar,
  alCerrar,
}: {
  edicion: Edicion
  catalogo: Ejercicio[]
  alGuardar: (ejercicio: Ejercicio) => void
  alUsar: (similar: Similar) => void
  alCerrar: () => void
}) {
  const queryClient = useQueryClient()
  const original = edicion.tipo === 'editar' ? edicion.ejercicio : null
  const videoInicial = estadoInicialVideo(original?.video)
  const [nombre, setNombre] = useState(original?.nombre ?? '')
  const [tipo, setTipo] = useState(original?.tipo ?? '')
  const [video, setVideo] = useState(videoInicial.video)
  const [inicio, setInicio] = useState(videoInicial.inicio)
  const [fin, setFin] = useState(videoInicial.fin)
  const [rmBaseId, setRmBaseId] = useState<string | null>(original?.rmBaseId != null ? String(original.rmBaseId) : null)
  const [rmEstimadoDeId, setRmEstimadoDeId] = useState<string | null>(
    original?.rmEstimadoDeId != null ? String(original.rmEstimadoDeId) : null,
  )
  const [rmEstimadoPorcentaje, setRmEstimadoPorcentaje] = useState(
    original?.rmEstimadoPorcentaje != null ? String(original.rmEstimadoPorcentaje).replace('.', ',') : '',
  )
  const [errores, setErrores] = useState<Errores>({})
  const [error, setError] = useState<string | null>(null)

  // Un tipo que no es P, WU ni PLIO se ofrece como cuarta opción para no perderlo.
  const opciones = original?.tipo && !TIPOS.includes(original.tipo) ? [...TIPOS, original.tipo] : TIPOS

  const activasSinPropio = catalogo
    .filter((ejercicio) => ejercicio.activo !== false && ejercicio.id !== original?.id)
    .map(opcionEjercicio)
    .sort(porNombre)

  function opcionesConGuardado(guardadoId?: number, guardadoNombre?: string): OpcionEjercicio[] {
    if (guardadoId != null && !activasSinPropio.some((opcion) => opcion.value === String(guardadoId))) {
      return [...activasSinPropio, { value: String(guardadoId), label: guardadoNombre ?? '' }]
    }
    return activasSinPropio
  }

  const opcionesRmBase = opcionesConGuardado(original?.rmBaseId, original?.rmBaseNombre)
  const opcionesRmEstimado = opcionesConGuardado(original?.rmEstimadoDeId, original?.rmEstimadoDeNombre)

  const guardar = useMutation({
    mutationFn: (body: CrearEjercicio) =>
      pedir(
        original === null
          ? cliente.POST('/api/ejercicios', { body })
          : cliente.PUT('/api/ejercicios/{id}', { params: { path: { id: original.id ?? 0 } }, body }),
      ),
    onMutate: () => setError(null),
    onSuccess: alGuardar,
    onError: (e) => {
      if (e instanceof ErrorApi && e.status === 409) {
        setErrores({ nombre: sinPunto(e.detalle) })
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

    let videoFinal: string | undefined
    const videoLimpio = video.trim()
    if (videoLimpio !== '') {
      const parsed = extraerYoutube(videoLimpio)
      if (parsed === null) {
        encontrados.video = 'Ingresá un link válido de YouTube'
      }
      const inicioLimpio = inicio.trim()
      let inicioValor: number | null = parsed?.start ?? null
      if (inicioLimpio !== '') {
        if (!ENTERO_CERO_O_MAS.test(inicioLimpio)) {
          encontrados.inicio = 'Ingresá un número entero (0 o más)'
        } else {
          inicioValor = Number(inicioLimpio)
        }
      }
      const finLimpio = fin.trim()
      let finValor: number | null = parsed?.end ?? null
      if (finLimpio !== '') {
        if (!ENTERO_CERO_O_MAS.test(finLimpio) || Number(finLimpio) <= 0) {
          encontrados.fin = 'Ingresá un número entero mayor que 0'
        } else {
          finValor = Number(finLimpio)
        }
      }
      if (
        encontrados.video === undefined &&
        encontrados.inicio === undefined &&
        encontrados.fin === undefined &&
        parsed !== null
      ) {
        if (inicioValor !== null && finValor !== null && finValor <= inicioValor) {
          encontrados.fin = 'El fin tiene que ser mayor que el inicio'
        } else {
          videoFinal = construirUrlYoutube(parsed.id, inicioValor, finValor)
        }
      }
    }

    let porcentajeEstimadoFinal: number | undefined
    const porcentajeLimpio = rmEstimadoPorcentaje.trim()
    if (rmEstimadoDeId !== null && porcentajeLimpio === '') {
      encontrados.rmEstimadoPorcentaje = 'Ingresá un porcentaje mayor que 0 y hasta 200'
    } else if (porcentajeLimpio !== '') {
      if (rmEstimadoDeId === null) {
        encontrados.rmEstimadoDe = 'Elegí un ejercicio'
      }
      const valor = Number(porcentajeLimpio.replace(',', '.'))
      if (!DECIMAL.test(porcentajeLimpio) || valor <= 0 || valor > 200) {
        encontrados.rmEstimadoPorcentaje = 'Ingresá un porcentaje mayor que 0 y hasta 200'
      } else {
        porcentajeEstimadoFinal = valor
      }
    }

    setErrores(encontrados)
    if (Object.keys(encontrados).length === 0) {
      // El nombre va tal cual lo escribió, sin pasarlo a mayúsculas.
      const cuerpo: CrearEjercicio = { nombre: nombre.trim(), tipo }
      if (videoFinal !== undefined) {
        cuerpo.video = videoFinal
      }
      if (rmBaseId !== null) {
        cuerpo.rmBaseId = Number(rmBaseId)
      }
      if (rmEstimadoDeId !== null && porcentajeEstimadoFinal !== undefined) {
        cuerpo.rmEstimadoDeId = Number(rmEstimadoDeId)
        cuerpo.rmEstimadoPorcentaje = porcentajeEstimadoFinal
      }
      guardar.mutate(cuerpo)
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
        {original === null && <Similares nombre={nombre} alUsar={alUsar} />}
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
        <Select
          label="Su % sale del RM de (opcional)"
          placeholder="El mismo ejercicio"
          searchable
          clearable
          clearButtonProps={{ 'aria-label': 'Limpiar RM base' }}
          filter={filtroEjercicios}
          limit={LIMITE_EJERCICIOS}
          renderOption={opcionConTipo}
          nothingFoundMessage="No hay ejercicios con ese nombre"
          data={opcionesRmBase}
          value={rmBaseId}
          onChange={setRmBaseId}
        />
        <Stack gap={4} role="group" aria-label="RM estimado (opcional)">
          <Text size="sm" fw={500}>
            RM estimado (opcional)
          </Text>
          <Group grow align="flex-start">
            <Select
              label="Estimar desde el RM de"
              placeholder="Ninguno"
              searchable
              clearable
              clearButtonProps={{ 'aria-label': 'Limpiar ejercicio estimado' }}
              filter={filtroEjercicios}
              limit={LIMITE_EJERCICIOS}
              renderOption={opcionConTipo}
              nothingFoundMessage="No hay ejercicios con ese nombre"
              data={opcionesRmEstimado}
              value={rmEstimadoDeId}
              error={errores.rmEstimadoDe}
              onChange={setRmEstimadoDeId}
            />
            <TextInput
              label="Porcentaje (%)"
              placeholder="Ej: 80"
              inputMode="decimal"
              value={rmEstimadoPorcentaje}
              error={errores.rmEstimadoPorcentaje}
              onChange={(evento) => setRmEstimadoPorcentaje(evento.currentTarget.value)}
            />
          </Group>
        </Stack>
        <TextInput
          label="Link de YouTube (opcional)"
          placeholder="https://www.youtube.com/watch?v=…"
          value={video}
          error={errores.video}
          onChange={(evento) => setVideo(evento.currentTarget.value)}
        />
        <Group grow align="flex-start">
          <TextInput
            label="Inicio (seg)"
            inputMode="numeric"
            value={inicio}
            error={errores.inicio}
            onChange={(evento) => setInicio(evento.currentTarget.value)}
          />
          <TextInput
            label="Fin (seg)"
            inputMode="numeric"
            value={fin}
            error={errores.fin}
            onChange={(evento) => setFin(evento.currentTarget.value)}
          />
        </Group>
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
      void queryClient.invalidateQueries({ queryKey: ['vocabulario'] })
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
  alVerVideo,
}: {
  ejercicio: Ejercicio
  conMenu: boolean
  esAdmin: boolean
  alElegir: (accion: AccionFila) => void
  alVerVideo: (video: VideoAbierto) => void
}) {
  const nombre = ejercicio.nombre ?? ''
  const desactivado = ejercicio.activo === false
  const detallesRm = [
    ejercicio.rmBaseId != null ? `% del RM de ${ejercicio.rmBaseNombre ?? ''}` : null,
    ejercicio.rmEstimadoDeId != null && ejercicio.rmEstimadoPorcentaje != null
      ? `RM ≈ ${numero(ejercicio.rmEstimadoPorcentaje)} % de ${ejercicio.rmEstimadoDeNombre ?? ''}`
      : null,
  ].filter((parte) => parte !== null)
  return (
    <Card withBorder padding="xs" role="listitem" aria-label={nombre} style={desactivado ? { opacity: 0.6 } : undefined}>
      <Group justify="space-between" wrap="nowrap" gap="xs">
        <Group gap="xs" wrap="nowrap" style={{ minWidth: 0 }}>
          <Text style={{ overflowWrap: 'anywhere' }}>{nombre}</Text>
          <BotonVideo nombre={nombre} video={ejercicio.video} alAbrir={alVerVideo} />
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
      {detallesRm.length > 0 && (
        <Text size="xs" c="dimmed" mt={4}>
          {detallesRm.join(' · ')}
        </Text>
      )}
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
  destinoInicial,
  alCerrar,
}: {
  duplicado: Ejercicio
  catalogo: Ejercicio[]
  destinoInicial?: number
  alCerrar: () => void
}) {
  const queryClient = useQueryClient()
  const [destino, setDestino] = useState<string | null>(
    destinoInicial === undefined ? null : String(destinoInicial),
  )
  const [error, setError] = useState<string | null>(null)
  const [hecha, setHecha] = useState<Unificacion | null>(null)
  const nombre = duplicado.nombre ?? ''
  const opciones = catalogo
    .filter((ejercicio) => ejercicio.activo !== false && ejercicio.id !== duplicado.id)
    .map(opcionEjercicio)
    .sort(porNombre)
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
        filter={filtroEjercicios}
        limit={LIMITE_EJERCICIOS}
        renderOption={opcionConTipo}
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

/** Lo que abre el cajón de unificar: el duplicado y, desde "Posibles duplicados", el que queda. */
interface Unificando {
  duplicado: Ejercicio
  destino?: number
}

/**
 * "Posibles duplicados" del ADMIN (T82): grupos del catálogo activo que pueden ser el mismo
 * ejercicio. Nada se une solo: cada uno se unifica con el cajón de unificar (decisión 81), con
 * otro del grupo ya elegido como el que queda. Sin grupos, no se muestra.
 */
function PosiblesDuplicados({ alUnificar }: { alUnificar: (unificando: Unificando) => void }) {
  const duplicados = useQuery({
    queryKey: ['ejercicios', 'duplicados'],
    queryFn: () => pedir(cliente.GET('/api/ejercicios/duplicados')),
  })

  if (!duplicados.isSuccess || duplicados.data.length === 0) {
    return null
  }
  const grupos: Grupo[] = duplicados.data
  return (
    <Accordion variant="contained">
      <Accordion.Item value="duplicados">
        <Accordion.Control>Posibles duplicados ({grupos.length})</Accordion.Control>
        <Accordion.Panel>
          <Stack gap="xs">
            <Text size="sm" c="dimmed">
              Pueden ser el mismo ejercicio escrito de otra forma. Unificá los que lo sean; los demás dejalos
            </Text>
            {grupos.map((grupo) => {
              const ejercicios = grupo.ejercicios ?? []
              return (
                <Card
                  key={ejercicios.map((ejercicio) => ejercicio.id).join('-')}
                  withBorder
                  padding="xs"
                  role="group"
                  aria-label={ejercicios.map((ejercicio) => ejercicio.nombre).join(' / ')}
                >
                  <Stack gap={6}>
                    {ejercicios.map((ejercicio) => {
                      const otro = ejercicios.find((candidato) => candidato.id !== ejercicio.id)
                      return (
                        <Group key={ejercicio.id} justify="space-between" wrap="nowrap" gap="xs">
                          <Group gap="xs" wrap="nowrap" style={{ minWidth: 0 }}>
                            <Text size="sm" style={{ overflowWrap: 'anywhere' }}>
                              {ejercicio.nombre}
                            </Text>
                            <Badge variant="light" style={{ flexShrink: 0 }}>
                              {ejercicio.tipo}
                            </Badge>
                          </Group>
                          <Button
                            size="compact-sm"
                            variant="default"
                            style={{ flexShrink: 0 }}
                            aria-label={`Unificar ${ejercicio.nombre ?? ''}`}
                            onClick={() => alUnificar({ duplicado: ejercicio, destino: otro?.id })}
                          >
                            Unificar…
                          </Button>
                        </Group>
                      )
                    })}
                  </Stack>
                </Card>
              )
            })}
          </Stack>
        </Accordion.Panel>
      </Accordion.Item>
    </Accordion>
  )
}

/**
 * "Mi vocabulario" del entrenador (decisión 140): parejas (texto normalizado, ejercicio)
 * aprendidas al elegir ejercicios desde texto libre o el buscador, con borrado. Sin entradas,
 * no se muestra.
 */
function MiVocabulario() {
  const queryClient = useQueryClient()
  const vocabulario = useQuery({
    queryKey: ['vocabulario'],
    queryFn: () => pedir(cliente.GET('/api/entrenador/vocabulario')),
  })

  const borrar = useMutation({
    mutationFn: (entrada: EntradaVocabulario) =>
      pedir(cliente.DELETE('/api/entrenador/vocabulario/{id}', { params: { path: { id: entrada.id } } })),
    onSuccess: (_respuesta, entrada) =>
      notifications.show({ color: 'green', message: `Borraste ${entrada.texto} → ${entrada.ejercicioNombre}` }),
    onError: (e) => notifications.show({ color: 'red', message: mensajeDeError(e) }),
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ['vocabulario'] }),
  })

  if (!vocabulario.isSuccess || vocabulario.data.length === 0) {
    return null
  }
  const entradas = vocabulario.data
  return (
    <Accordion variant="contained" transitionDuration={0}>
      <Accordion.Item value="vocabulario">
        <Accordion.Control>Mi vocabulario ({entradas.length})</Accordion.Control>
        <Accordion.Panel>
          <Stack gap="xs">
            <Text size="sm" c="dimmed">
              Palabras que la app aprendió de tus confirmaciones al armar planes
            </Text>
            <Stack gap={6} role="list" aria-label="Mi vocabulario">
              {entradas.map((entrada) => (
                <Card
                  key={entrada.id}
                  withBorder
                  padding="xs"
                  role="listitem"
                  aria-label={`${entrada.texto} → ${entrada.ejercicioNombre}`}
                >
                  <Group justify="space-between" wrap="nowrap" gap="xs">
                    <Group gap="xs" wrap="wrap" style={{ minWidth: 0 }}>
                      <Text size="sm" style={{ overflowWrap: 'anywhere' }}>
                        {entrada.texto} → {entrada.ejercicioNombre} · {cantidad(entrada.confirmaciones, 'vez', 'veces')}
                      </Text>
                      {!entrada.ejercicioActivo && (
                        <Badge color="gray" variant="light" style={{ flexShrink: 0 }}>
                          Desactivado
                        </Badge>
                      )}
                    </Group>
                    <Button
                      size="compact-sm"
                      variant="subtle"
                      color="red"
                      style={{ flexShrink: 0 }}
                      loading={borrar.isPending && borrar.variables?.id === entrada.id}
                      aria-label={`Borrar ${entrada.texto} → ${entrada.ejercicioNombre}`}
                      onClick={() => borrar.mutate(entrada)}
                    >
                      Borrar
                    </Button>
                  </Group>
                </Card>
              ))}
            </Stack>
          </Stack>
        </Accordion.Panel>
      </Accordion.Item>
    </Accordion>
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
  const [unificando, setUnificando] = useState<Unificando | null>(null)
  const [videoAbierto, setVideoAbierto] = useState<VideoAbierto | null>(null)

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
      setUnificando({ duplicado: ejercicio })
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

  // Eligió uno que ya existe en lugar de crearlo: el buscador queda con su nombre.
  function alUsar(similar: Similar) {
    filtrar(() => {
      setBusqueda(similar.nombre ?? '')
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
    const filtrados = ejercicios.data
      .filter((ejercicio) => tipo === 'Todos' || ejercicio.tipo === tipo)
      .filter((ejercicio) => esAdmin || !soloMios || ejercicio.creadoPorId === miId)
      .filter(
        (ejercicio) =>
          !esAdmin ||
          estado === 'Todos' ||
          (estado === 'Activos') === (ejercicio.activo !== false),
      )
      .filter((ejercicio) => coincide(ejercicio.nombre ?? '', busqueda))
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
              alVerVideo={setVideoAbierto}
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
      {esAdmin ? <PosiblesDuplicados alUnificar={setUnificando} /> : <MiVocabulario />}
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
            catalogo={ejercicios.data ?? []}
            alGuardar={alGuardar}
            alUsar={alUsar}
            alCerrar={() => setEdicion(null)}
          />
        )}
      </Drawer>
      <ConfirmarBorrado ejercicio={borrando} esAdmin={esAdmin} alCerrar={() => setBorrando(null)} />
      <ConfirmarDesactivar ejercicio={desactivando} alCerrar={() => setDesactivando(null)} />
      <ModalVideo video={videoAbierto} alCerrar={() => setVideoAbierto(null)} />
      <Drawer
        opened={unificando !== null}
        onClose={() => setUnificando(null)}
        position="bottom"
        styles={CAJON}
        title={`Unificar ${unificando?.duplicado.nombre ?? ''} en…`}
      >
        {unificando !== null && (
          <FormularioUnificar
            key={unificando.duplicado.id}
            duplicado={unificando.duplicado}
            destinoInicial={unificando.destino}
            catalogo={ejercicios.data ?? []}
            alCerrar={() => setUnificando(null)}
          />
        )}
      </Drawer>
    </Stack>
  )
}
