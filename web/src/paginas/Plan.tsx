import {
  Alert,
  Anchor,
  Badge,
  Button,
  Card,
  Group,
  Loader,
  ScrollArea,
  SegmentedControl,
  Stack,
  Table,
  Text,
  TextInput,
  Title,
  UnstyledButton,
  useComputedColorScheme,
  VisuallyHidden,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useEffect, useLayoutEffect, useState } from 'react'
import { Link, Navigate, useLocation, useSearchParams } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { agruparEnBloques } from '../bloques'
import { IconoDescarga, IconoMover } from '../componentes/Iconos'
import { vueltasDeBloque } from '../escrituraDia'
import { fechaEnLaApi, hoyEnLaApi } from '../fechas'
import { escribirNotacion } from '../notacionSeries'
import { useSesion } from '../sesion/contexto'
import { ComentarioDia } from './ComentarioDia'
import { type ClipAbierto, type ClipTecnica, ModalClip } from './ClipSerie'
import { EstadoDia } from './EstadoDia'
import {
  fechaCorta,
  formatoCronometro,
  hecho,
  nombreDelBase,
  numero,
  parsearCronometro,
  resumenCircuito,
  tituloDia,
  volumen,
  volumenConUnidad,
} from './formatoPlan'
import {
  faltaCargar,
  type Marcado,
  pendiente,
  type SerieAMarcar,
  type SerieSalteada,
  sePuedeMarcar,
  useMarcarHecho,
} from './HechoRapido'
import { Confirmacion } from './Jugadores'
import { BotonVideo, ModalVideo, type VideoAbierto } from './ModalVideo'
import { CajonMoverDia, type DiaAMover } from './MoverDia'
import { RecuadroBloque } from './RecuadroBloque'
import { CajonResultado, type SerieElegida } from './ResultadoSerie'
import { SensacionDia } from './SensacionDia'

type PlanAsignado = components['schemas']['PlanAsignadoResponse']
type Semana = components['schemas']['PlanAsignadoResponseSemana']
type Dia = components['schemas']['PlanAsignadoResponseDia']
type Ejercicio = components['schemas']['PlanAsignadoResponseEjercicio']
type Serie = components['schemas']['PlanAsignadoResponseSerie']
type ResultadoCircuitoRequest = components['schemas']['ResultadoCircuitoRequest']
type Comentario = components['schemas']['PlanAsignadoResponseComentario']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'

/** "2026-11-30" + 7 → "2026-12-07". */
function sumarDias(fecha: string, dias: number): string {
  const [anio, mes, dia] = fecha.split('-').map(Number)
  return new Date(Date.UTC(anio, mes - 1, dia + dias)).toISOString().slice(0, 10)
}

const DIAS_DE_EDICION = 7

/**
 * Hasta 7 días después de la fecha de la carga en la zona de la API, como la
 * API (decisión 32); la API sigue siendo la que decide.
 */
function sePuedeEditar(resultado: { registradoEn?: string | null }, hoy: string): boolean {
  if (resultado.registradoEn == null) {
    return true
  }
  return hoy <= sumarDias(fechaEnLaApi(new Date(resultado.registradoEn)), DIAS_DE_EDICION)
}

/** "2026-12-02" → "2/12". */
function diaYMes(fecha: string): string {
  const [, mes, dia] = fecha.split('-').map(Number)
  return `${dia}/${mes}`
}

function porFecha(a: Dia, b: Dia): number {
  return (a.fechaActual ?? '').localeCompare(b.fechaActual ?? '') || (a.numero ?? 0) - (b.numero ?? 0)
}

/** Las semanas por número, con sus días ordenados por fechaActual. */
function semanasOrdenadas(plan: PlanAsignado): Semana[] {
  return [...(plan.semanas ?? [])]
    .sort((a, b) => (a.numero ?? 0) - (b.numero ?? 0))
    .map((semana) => ({ ...semana, dias: [...(semana.dias ?? [])].sort(porFecha) }))
}

interface DiaQueSeAbre {
  dia: Dia
  /** Hoy no hay entrenamiento y se abre el próximo. */
  esElProximo: boolean
}

/** El de hoy (el primero si hay dos); si no hay, el próximo; si el plan terminó, el último. */
function diaQueSeAbre(dias: Dia[], hoy: string): DiaQueSeAbre | null {
  const deHoy = dias.find((dia) => dia.fechaActual === hoy)
  if (deHoy !== undefined) {
    return { dia: deHoy, esElProximo: false }
  }
  const proximo = dias
    .filter((dia) => (dia.fechaActual ?? '') > hoy)
    .reduce<Dia | null>((elegido, dia) => (elegido === null || porFecha(dia, elegido) < 0 ? dia : elegido), null)
  if (proximo !== null) {
    return { dia: proximo, esElProximo: true }
  }
  const ultimo = dias.reduce<Dia | null>(
    (elegido, dia) => (elegido === null || porFecha(dia, elegido) >= 0 ? dia : elegido),
    null,
  )
  return ultimo === null ? null : { dia: ultimo, esElProximo: false }
}

function series(dia: Dia): Serie[] {
  return (dia.ejercicios ?? []).flatMap((ejercicio) => ejercicio.series ?? [])
}

function estadoDia(dia: Dia): string {
  const todas = series(dia)
  const hechas = todas.filter((serie) => serie.hecha).length
  if (hechas === 0) return 'Pendiente'
  if (hechas === todas.length) return 'Completo'
  return `${hechas}/${todas.length}`
}

/**
 * El jugador mueve un día que no movió el entrenador, que no es pasado y que no tiene
 * series hechas (decisiones 74 y 98); la API sigue siendo la que decide.
 */
function sePuedeMover(dia: Dia, hoy: string): boolean {
  return (
    !dia.movidoPorEntrenador &&
    (dia.fechaActual ?? '') >= hoy &&
    !series(dia).some((serie) => serie.hecha) &&
    !(dia.ejercicios ?? []).some((ejercicio) => ejercicio.resultadoCircuito != null)
  )
}

function Carga({ serie, ejercicio }: { serie: Serie; ejercicio: Ejercicio }) {
  if (serie.tipoCarga === 'KILOS_FIJOS' && serie.kilos != null) {
    return <Text span>{numero(serie.kilos)} kg</Text>
  }
  if (serie.tipoCarga !== 'PORCENTAJE_RM' || serie.porcentaje == null) {
    return null
  }
  const porcentaje = `${numero(serie.porcentaje)} %`
  if (serie.kilos == null) {
    return <Text span>{porcentaje}</Text>
  }
  const deOtro = serie.ejercicioBaseId != null && serie.ejercicioBaseId !== ejercicio.ejercicioId
  return (
    <>
      <Text span fw={600}>
        {numero(serie.kilos)} kg
      </Text>{' '}
      <Text span c="dimmed" size="sm">
        ({porcentaje}
        {deOtro ? ` de ${nombreDelBase(serie, ejercicio)}` : ''}
        {serie.kilosEstimados ? ', estimado' : ''})
      </Text>
    </>
  )
}

/** "1 rep", "5 + 3 reps · 88 kg (80 %)", "30 s" o "máx. reps · 88 kg (80 %)". */
/** Misma carga planificada: mismo tipo, mismos kilos y mismo %. */
function mismaCarga(a: Serie, b: Serie): boolean {
  return a.tipoCarga === b.tipoCarga && a.kilos === b.kilos && a.porcentaje === b.porcentaje
}

/**
 * El peso que cargó en la serie anterior más cercana con resultado, mientras la carga
 * planificada no cambie: si el plan sube o baja la carga, vale lo planificado.
 */
function pesoDeLaSerieAnterior(series: Serie[], serie: Serie): number | null {
  const indice = series.findIndex((otra) => otra.id === serie.id)
  for (let i = indice - 1; i >= 0; i--) {
    const anterior = series[i]
    if (!mismaCarga(anterior, serie)) {
      return null
    }
    if (anterior.resultado?.peso != null) {
      return anterior.resultado.peso
    }
  }
  return null
}

function Planificado({ serie, ejercicio }: { serie: Serie; ejercicio: Ejercicio }) {
  const conCarga = serie.tipoCarga !== 'SIN_CARGA' && (serie.kilos != null || serie.porcentaje != null)
  return (
    <>
      {volumenConUnidad(serie)}
      {conCarga && (
        <>
          {' · '}
          <Carga serie={serie} ejercicio={ejercicio} />
        </>
      )}
    </>
  )
}

/** Varias series para marcar con lo planificado, a confirmar, y las pendientes que se saltean. */
interface PedidoDeVarias extends Marcado {
  titulo: string
}

/** El "Hecho" rápido del día visible (decisión 132). */
interface MarcadoRapido {
  /** El jugador, en un plan activo y un día de hoy o pasado. */
  activo: boolean
  enviando: boolean
  marcar: (lista: SerieAMarcar[]) => void
  confirmar: (pedido: PedidoDeVarias) => void
}

function ordenadas(ejercicio: Ejercicio): Serie[] {
  return [...(ejercicio.series ?? [])].sort((a, b) => (a.orden ?? 0) - (b.orden ?? 0))
}

/** Las series marcables (las al máximo, con 0 reps) y las pendientes en % sin RM que quedan sin marcar, en orden. */
function paraMarcar(ejercicios: Ejercicio[]): Marcado {
  const lista: SerieAMarcar[] = []
  const salteadas: SerieSalteada[] = []
  for (const ejercicio of ejercicios) {
    const ejercicioNombre = ejercicio.ejercicioNombre ?? ''
    ordenadas(ejercicio).forEach((serie, indice) => {
      if (sePuedeMarcar(serie)) {
        lista.push({ serie, ejercicioNombre })
      } else if (pendiente(serie)) {
        salteadas.push({ ejercicioNombre, numero: indice + 1, motivo: '% sin RM' })
      }
    })
  }
  return { lista, salteadas }
}

function seriesParaEscribir(ejercicio: Ejercicio) {
  return ordenadas(ejercicio).map((serie) => ({ ...serie, tipoCarga: serie.tipoCarga ?? 'SIN_CARGA' }))
}

function tieneBotonHecho(serie: Serie): boolean {
  return sePuedeMarcar(serie) || (pendiente(serie) && Boolean(serie.alMaximo))
}

function avisosRmDe(ejercicios: Ejercicio[]) {
  const sinRm = new Map<number | undefined, string>()
  const estimados = new Map<number | undefined, string>()
  for (const ejercicio of ejercicios) {
    for (const serie of ordenadas(ejercicio)) {
      if (serie.tipoCarga !== 'PORCENTAJE_RM') continue
      const baseId = serie.ejercicioBaseId ?? ejercicio.ejercicioId
      const base = nombreDelBase(serie, ejercicio)
      if (serie.kilos == null && !sinRm.has(baseId)) {
        sinRm.set(baseId, base)
      } else if (serie.kilos != null && serie.kilosEstimados && !estimados.has(baseId)) {
        estimados.set(baseId, base)
      }
    }
  }
  return { sinRm: [...sinRm], estimados: [...estimados] }
}

function AvisosRm({
  sinRm,
  estimados,
  soloLectura,
}: {
  sinRm: [number | undefined, string][]
  estimados: [number | undefined, string][]
  soloLectura: boolean
}) {
  return (
    <>
      {sinRm.map(([baseId, base]) => (
        <Alert key={baseId} color="yellow" mt="xs" p="xs">
          {soloLectura ? (
            <Text size="sm">Falta su RM de {base} para ver los kilos</Text>
          ) : (
            <Anchor component={Link} to={`/rm?cargar=${baseId}`} size="sm">
              Cargá tu RM de {base} para ver los kilos
            </Anchor>
          )}
        </Alert>
      ))}
      {estimados.map(([baseId, base]) => (
        <Alert key={`est-${baseId}`} color="cyan" mt="xs" p="xs">
          {soloLectura ? (
            <Text size="sm">Kilos estimados: falta su RM de {base}</Text>
          ) : (
            <Anchor component={Link} to={`/rm?cargar=${baseId}`} size="sm">
              Kilos estimados: cargá tu RM de {base}
            </Anchor>
          )}
        </Alert>
      ))}
    </>
  )
}

function BadgeEstado({ series }: { series: Serie[] }) {
  if (series.length === 0) {
    return null
  }
  const hechas = series.filter((serie) => serie.hecha).length
  const completo = hechas === series.length
  return (
    <Badge
      color={completo ? 'teal' : hechas === 0 ? 'gray' : 'lime'}
      variant="light"
      style={{ flexShrink: 0 }}
    >
      {completo ? '✓' : `${hechas}/${series.length}`}
    </Badge>
  )
}

function EncabezadoTabla({ conBotones }: { conBotones: boolean }) {
  return (
    <Table.Thead>
      <Table.Tr>
        <Table.Th>Serie</Table.Th>
        <Table.Th>Reps</Table.Th>
        <Table.Th>Carga</Table.Th>
        {conBotones && (
          <Table.Th>
            <VisuallyHidden>Marcar hecha</VisuallyHidden>
          </Table.Th>
        )}
      </Table.Tr>
    </Table.Thead>
  )
}

function FilaSerie({
  ejercicio,
  serie,
  indice,
  soloLectura,
  marcado,
  conBotones,
  clip,
  alElegirSerie,
  alVerClip,
}: {
  ejercicio: Ejercicio
  serie: Serie
  indice: number
  soloLectura: boolean
  marcado: MarcadoRapido
  conBotones: boolean
  clip: ClipTecnica | undefined
  alElegirSerie: (serie: Serie, numero: number) => void
  alVerClip: (clip: ClipTecnica, serieNumero: number, ejercicioNombre: string) => void
}) {
  const nombre = ejercicio.ejercicioNombre ?? ''
  return (
    // Tocar la fila abre el cajón del resultado; el botón es el acceso por teclado
    // y su click también llega a la fila. En lectura no hay cajón.
    <Table.Tr
      className={serie.hecha ? 'vk-serie-hecha' : undefined}
      onClick={soloLectura ? undefined : () => alElegirSerie(serie, indice + 1)}
      style={soloLectura ? undefined : { cursor: 'pointer' }}
    >
      <Table.Td>
        {soloLectura ? (
          indice + 1
        ) : (
          <UnstyledButton aria-label={`Serie ${indice + 1} de ${ejercicio.ejercicioNombre}`}>
            {indice + 1}
          </UnstyledButton>
        )}
        {serie.hecha && (
          <Text span className="vk-check-pill" ml={6} aria-label="hecha">
            ✓
          </Text>
        )}
        {clip !== undefined && (
          <Button
            variant="light"
            size="compact-xs"
            ml={6}
            onClick={(evento) => {
              evento.stopPropagation()
              alVerClip(clip, indice + 1, nombre)
            }}
          >
            Clip{clip.comentario != null ? ' · 💬' : ''}
          </Button>
        )}
      </Table.Td>
      <Table.Td>{volumen(serie)}</Table.Td>
      <Table.Td>
        <Carga serie={serie} ejercicio={ejercicio} />
        {serie.resultado && (
          <Text size="sm" c="dimmed">
            {hecho(serie.resultado)}
          </Text>
        )}
      </Table.Td>
      {conBotones && (
        <Table.Td ta="right">
          {tieneBotonHecho(serie) && (
            <Button
              variant="light"
              color="teal"
              size="compact-sm"
              disabled={marcado.enviando}
              aria-label={`Marcar hecha la serie ${indice + 1} de ${nombre}`}
              onClick={(evento) => {
                evento.stopPropagation()
                if (serie.alMaximo) {
                  alElegirSerie(serie, indice + 1)
                } else {
                  marcado.marcar([{ serie, ejercicioNombre: nombre }])
                }
              }}
            >
              Hecho
            </Button>
          )}
        </Table.Td>
      )}
    </Table.Tr>
  )
}

function TarjetaEjercicio({
  ejercicio,
  abierto,
  soloLectura,
  marcado,
  clipsPorSerie,
  alAlternar,
  alElegirSerie,
  alVerVideo,
  alVerClip,
}: {
  ejercicio: Ejercicio
  abierto: boolean
  soloLectura: boolean
  marcado: MarcadoRapido
  clipsPorSerie: Map<number, ClipTecnica>
  alAlternar: () => void
  alElegirSerie: (serie: Serie, numero: number) => void
  alVerVideo: (video: VideoAbierto) => void
  alVerClip: (clip: ClipTecnica, serieNumero: number, ejercicioNombre: string) => void
}) {
  const lasSeries = ordenadas(ejercicio)
  const resumen = escribirNotacion(seriesParaEscribir(ejercicio))
  const marcables = marcado.activo ? paraMarcar([ejercicio]) : { lista: [], salteadas: [] }
  const conBotones = marcado.activo && lasSeries.some(tieneBotonHecho)
  const { sinRm, estimados } = avisosRmDe([ejercicio])
  const nombre = ejercicio.ejercicioNombre ?? ''
  return (
    <RecuadroBloque cantidad={1} siempre alAlternar={alAlternar}>
      <Card withBorder padding="sm" className="vk-ejercicio-card">
        <div onClick={alAlternar} style={{ cursor: 'pointer' }}>
          <Group justify="space-between" wrap="nowrap" gap="xs">
            <Group gap="xs" wrap="wrap" style={{ minWidth: 0 }}>
              <Title order={3} size="h4">
                <UnstyledButton
                  aria-expanded={abierto}
                  fz="inherit"
                  fw="inherit"
                  lh="inherit"
                  style={{ textAlign: 'left' }}
                >
                  {nombre}
                </UnstyledButton>
              </Title>
              <BotonVideo nombre={nombre} video={ejercicio.ejercicioVideo} alAbrir={alVerVideo} />
              {resumen !== '' && (
                <Text span size="sm" c="dimmed">
                  {resumen}
                </Text>
              )}
            </Group>
            <BadgeEstado series={lasSeries} />
          </Group>
          {ejercicio.observacion && (
            <Text size="sm" c="dimmed">
              {ejercicio.observacion}
            </Text>
          )}
        </div>
        <AvisosRm sinRm={sinRm} estimados={estimados} soloLectura={soloLectura} />
        {abierto && (
          <>
            <Table mt="xs" verticalSpacing={6}>
              <EncabezadoTabla conBotones={conBotones} />
              <Table.Tbody>
                {lasSeries.map((serie, indice) => (
                  <FilaSerie
                    key={serie.id}
                    ejercicio={ejercicio}
                    serie={serie}
                    indice={indice}
                    soloLectura={soloLectura}
                    marcado={marcado}
                    conBotones={conBotones}
                    clip={serie.id !== undefined ? clipsPorSerie.get(serie.id) : undefined}
                    alElegirSerie={alElegirSerie}
                    alVerClip={alVerClip}
                  />
                ))}
              </Table.Tbody>
            </Table>
            {marcables.lista.length >= 2 && (
              <Button
                variant="light"
                color="teal"
                fullWidth
                size="sm"
                mt="sm"
                disabled={marcado.enviando}
                onClick={() => marcado.confirmar({ titulo: `${nombre} hecho`, ...marcables })}
              >
                Ejercicio hecho
              </Button>
            )}
          </>
        )}
      </Card>
    </RecuadroBloque>
  )
}

function TarjetaBloque({
  bloque,
  abierto,
  soloLectura,
  marcado,
  clipsPorSerie,
  alAlternar,
  alElegirSerie,
  alVerVideo,
  alVerClip,
}: {
  bloque: Ejercicio[]
  abierto: boolean
  soloLectura: boolean
  marcado: MarcadoRapido
  clipsPorSerie: Map<number, ClipTecnica>
  alAlternar: () => void
  alElegirSerie: (ejercicio: Ejercicio, serie: Serie, numero: number) => void
  alVerVideo: (video: VideoAbierto) => void
  alVerClip: (clip: ClipTecnica, serieNumero: number, ejercicioNombre: string) => void
}) {
  const vueltas = vueltasDeBloque(
    bloque.map((ejercicio) => ({
      ejercicioNombre: ejercicio.ejercicioNombre ?? '',
      observacion: ejercicio.observacion,
      combinadoConAnterior: ejercicio.combinadoConAnterior,
      series: seriesParaEscribir(ejercicio),
    })),
  )
  const { sinRm, estimados } = avisosRmDe(bloque)
  const conBotones = marcado.activo && bloque.some((ejercicio) => (ejercicio.series ?? []).some(tieneBotonHecho))

  return (
    <RecuadroBloque
      cantidad={bloque.length}
      vueltas={vueltas}
      abierto={abierto}
      alAlternar={alAlternar}
      pie={abierto ? <BloqueTerminado bloque={bloque} marcado={marcado} /> : undefined}
    >
      <Card withBorder padding="sm" className="vk-ejercicio-card">
        {!abierto && (
          <Stack gap="xs" onClick={alAlternar} style={{ cursor: 'pointer' }}>
            {bloque.map((ejercicio) => {
              const lasSeries = ordenadas(ejercicio)
              const resumen = escribirNotacion(seriesParaEscribir(ejercicio))
              const nombre = ejercicio.ejercicioNombre ?? ''
              return (
                <div key={ejercicio.id}>
                  <Group justify="space-between" wrap="nowrap" gap="xs">
                    <Group gap="xs" wrap="wrap" style={{ minWidth: 0 }}>
                      <Title order={3} size="h4">
                        {nombre}
                      </Title>
                      <BotonVideo nombre={nombre} video={ejercicio.ejercicioVideo} alAbrir={alVerVideo} />
                      {resumen !== '' && (
                        <Text span size="sm" c="dimmed">
                          {resumen}
                        </Text>
                      )}
                    </Group>
                    <BadgeEstado series={lasSeries} />
                  </Group>
                  {ejercicio.observacion && (
                    <Text size="sm" c="dimmed">
                      {ejercicio.observacion}
                    </Text>
                  )}
                </div>
              )
            })}
          </Stack>
        )}
        <AvisosRm sinRm={sinRm} estimados={estimados} soloLectura={soloLectura} />
        {abierto && (
          <Table mt={sinRm.length > 0 || estimados.length > 0 ? 'xs' : 0} verticalSpacing={6}>
            <EncabezadoTabla conBotones={conBotones} />
            <Table.Tbody>
              {bloque.flatMap((ejercicio) => {
                const lasSeries = ordenadas(ejercicio)
                const nombre = ejercicio.ejercicioNombre ?? ''
                return [
                  <Table.Tr key={`ej-${ejercicio.id}`}>
                    <Table.Td colSpan={conBotones ? 4 : 3}>
                      <Group justify="space-between" wrap="nowrap" gap="xs">
                        <Group gap="xs" wrap="nowrap" style={{ minWidth: 0 }}>
                          <Title order={3} size="h4">
                            {nombre}
                          </Title>
                          <BotonVideo nombre={nombre} video={ejercicio.ejercicioVideo} alAbrir={alVerVideo} />
                        </Group>
                        <BadgeEstado series={lasSeries} />
                      </Group>
                      {ejercicio.observacion && (
                        <Text size="sm" c="dimmed">
                          {ejercicio.observacion}
                        </Text>
                      )}
                    </Table.Td>
                  </Table.Tr>,
                  ...lasSeries.map((serie, indice) => (
                    <FilaSerie
                      key={serie.id}
                      ejercicio={ejercicio}
                      serie={serie}
                      indice={indice}
                      soloLectura={soloLectura}
                      marcado={marcado}
                      conBotones={conBotones}
                      clip={serie.id !== undefined ? clipsPorSerie.get(serie.id) : undefined}
                      alElegirSerie={(s, numero) => alElegirSerie(ejercicio, s, numero)}
                      alVerClip={alVerClip}
                    />
                  )),
                ]
              })}
            </Table.Tbody>
          </Table>
        )}
      </Card>
    </RecuadroBloque>
  )
}

/** "Bloque terminado": todas las series pendientes de un bloque de combinados, con lo planificado. */
function BloqueTerminado({ bloque, marcado }: { bloque: Ejercicio[]; marcado: MarcadoRapido }) {
  if (!marcado.activo || bloque.length < 2) {
    return null
  }
  const marcables = paraMarcar(bloque)
  if (marcables.lista.length === 0) {
    return null
  }
  return (
    <Button
      color="teal"
      fullWidth
      size="sm"
      disabled={marcado.enviando}
      onClick={() => marcado.confirmar({ titulo: 'Bloque terminado', ...marcables })}
    >
      Bloque terminado
    </Button>
  )
}

interface EstadoCronometro {
  inicioMs: number
  vueltasMs: number[]
  finMs: number | null
}

function leerCronometro(clave: string): EstadoCronometro | null {
  try {
    const bruto = localStorage.getItem(clave)
    if (bruto === null) {
      return null
    }
    const leido = JSON.parse(bruto) as unknown
    if (typeof leido !== 'object' || leido === null) {
      return null
    }
    const { inicioMs, vueltasMs, finMs } = leido as Record<string, unknown>
    if (
      typeof inicioMs !== 'number' ||
      !Number.isFinite(inicioMs) ||
      !Array.isArray(vueltasMs) ||
      !vueltasMs.every((v) => typeof v === 'number' && Number.isFinite(v)) ||
      (finMs !== null && (typeof finMs !== 'number' || !Number.isFinite(finMs)))
    ) {
      return null
    }
    return { inicioMs, vueltasMs, finMs }
  } catch {
    return null
  }
}

function guardarCronometro(clave: string, estado: EstadoCronometro) {
  try {
    localStorage.setItem(clave, JSON.stringify(estado))
  } catch {
    // Sin localStorage no se guarda.
  }
}

function borrarCronometro(clave: string) {
  try {
    localStorage.removeItem(clave)
  } catch {
    // Sin localStorage no hay nada que borrar.
  }
}

function tiemposDeVueltas(inicioMs: number, vueltasMs: number[]): number[] {
  const tiempos: number[] = []
  let previo = 0
  for (const ms of vueltasMs) {
    const acumulado = Math.max(previo, Math.floor((ms - inicioMs) / 1000))
    tiempos.push(acumulado - previo)
    previo = acumulado
  }
  return tiempos
}

function cuerpoDesdeCronometro(estado: EstadoCronometro): ResultadoCircuitoRequest {
  const fin = estado.finMs ?? Date.now()
  return {
    vueltasCompletadas: estado.vueltasMs.length,
    duracionSegundos: Math.max(0, Math.floor((fin - estado.inicioMs) / 1000)),
    tiemposVueltas: tiemposDeVueltas(estado.inicioMs, estado.vueltasMs),
  }
}

/** Mantiene la pantalla encendida mientras el cronómetro corre si el navegador lo soporta (decisión 154). */
function useWakeLock(activo: boolean) {
  useEffect(() => {
    if (!activo || typeof navigator === 'undefined' || navigator.wakeLock == null) {
      return
    }
    let cancelado = false
    let candado: WakeLockSentinel | null = null

    function pedirCandado() {
      if (cancelado || navigator.wakeLock == null) {
        return
      }
      navigator.wakeLock
        .request('screen')
        .then((obtenido) => {
          if (cancelado) {
            void Promise.resolve(obtenido.release()).catch(() => {})
            return
          }
          candado = obtenido
          obtenido.addEventListener?.('release', () => {
            candado = null
          })
        })
        .catch(() => {})
    }

    function alCambiarVisibilidad() {
      if (document.visibilityState === 'visible' && candado === null) {
        pedirCandado()
      }
    }

    pedirCandado()
    document.addEventListener('visibilitychange', alCambiarVisibilidad)

    return () => {
      cancelado = true
      document.removeEventListener('visibilitychange', alCambiarVisibilidad)
      if (candado !== null) {
        const aLiberar = candado
        candado = null
        void Promise.resolve(aLiberar.release()).catch(() => {})
      }
    }
  }, [activo])
}

type ModoCircuito = 'ver' | 'editar' | 'confirmar-borrado'

function TarjetaCircuito({
  bloque,
  jugadorId,
  planId,
  hoy,
  esFuturo,
  planActivo,
  soloLectura,
  alVerVideo,
}: {
  bloque: Ejercicio[]
  jugadorId: number
  planId: number
  hoy: string
  esFuturo: boolean
  planActivo: boolean
  soloLectura: boolean
  alVerVideo: (video: VideoAbierto) => void
}) {
  const primero = bloque[0]
  const ejercicioId = primero.id ?? 0
  const vueltasObjetivo = primero.vueltas ?? null
  const resultado = primero.resultadoCircuito ?? null
  const clave = `circuito:${jugadorId}:${planId}:${ejercicioId}`
  const puedeActuar = !soloLectura && planActivo && !esFuturo
  const editable = resultado !== null && !soloLectura && planActivo && sePuedeEditar(resultado, hoy)

  const [cronometro, setCronometro] = useState<EstadoCronometro | null>(() =>
    resultado === null && !soloLectura ? leerCronometro(clave) : null,
  )
  const [ahoraMs, setAhoraMs] = useState(() => Date.now())
  const [modo, setModo] = useState<ModoCircuito>('ver')
  const [error, setError] = useState<string | null>(null)
  const [vueltasTexto, setVueltasTexto] = useState('')
  const [duracionTexto, setDuracionTexto] = useState('')
  const [erroresEdicion, setErroresEdicion] = useState<{ vueltas?: string; duracion?: string }>({})

  const queryClient = useQueryClient()
  const ruta = '/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/circuito' as const
  const params = { path: { jugadorId, planId, ejercicioId } }

  function volverAPedirElPlan() {
    return queryClient.invalidateQueries({ queryKey: ['plan', jugadorId] })
  }

  function alFallar(e: Error) {
    setError(e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO)
    if (e instanceof ErrorApi && e.status === 409) {
      void volverAPedirElPlan()
    }
  }

  const registrar = useMutation({
    mutationFn: (body: ResultadoCircuitoRequest) => pedir(cliente.POST(ruta, { params, body })),
    onMutate: () => setError(null),
    onSuccess: async () => {
      borrarCronometro(clave)
      setCronometro(null)
      await volverAPedirElPlan()
    },
    onError: alFallar,
  })

  const editar = useMutation({
    mutationFn: (body: ResultadoCircuitoRequest) => pedir(cliente.PUT(ruta, { params, body })),
    onMutate: () => setError(null),
    onSuccess: async () => {
      await volverAPedirElPlan()
      setModo('ver')
    },
    onError: alFallar,
  })

  const borrar = useMutation({
    mutationFn: () => cliente.DELETE(ruta, { params }),
    onMutate: () => setError(null),
    onSuccess: async () => {
      await volverAPedirElPlan()
      setModo('ver')
    },
    onError: alFallar,
  })

  const corriendo = resultado === null && cronometro !== null && cronometro.finMs === null
  useWakeLock(corriendo)

  useEffect(() => {
    if (!corriendo) {
      return
    }
    setAhoraMs(Date.now())
    const id = window.setInterval(() => setAhoraMs(Date.now()), 1000)
    return () => window.clearInterval(id)
  }, [corriendo])

  useEffect(() => {
    if (!soloLectura && resultado !== null) {
      borrarCronometro(clave)
      setCronometro(null)
    }
  }, [soloLectura, resultado, clave])

  function empezar() {
    const ahora = Date.now()
    const estado: EstadoCronometro = { inicioMs: ahora, vueltasMs: [], finMs: null }
    setAhoraMs(ahora)
    setError(null)
    guardarCronometro(clave, estado)
    setCronometro(estado)
  }

  function sumarVuelta() {
    if (cronometro === null || cronometro.finMs !== null) {
      return
    }
    const ahora = Date.now()
    const nuevasVueltas = [...cronometro.vueltasMs, ahora]
    setError(null)
    setAhoraMs(ahora)
    if (vueltasObjetivo !== null && nuevasVueltas.length >= vueltasObjetivo) {
      const detenido: EstadoCronometro = { ...cronometro, vueltasMs: nuevasVueltas, finMs: ahora }
      guardarCronometro(clave, detenido)
      setCronometro(detenido)
      registrar.mutate(cuerpoDesdeCronometro(detenido))
      return
    }
    const actualizado: EstadoCronometro = { ...cronometro, vueltasMs: nuevasVueltas }
    guardarCronometro(clave, actualizado)
    setCronometro(actualizado)
  }

  function deshacerVuelta() {
    if (cronometro === null || cronometro.finMs !== null || cronometro.vueltasMs.length === 0) {
      return
    }
    const actualizado: EstadoCronometro = { ...cronometro, vueltasMs: cronometro.vueltasMs.slice(0, -1) }
    guardarCronometro(clave, actualizado)
    setCronometro(actualizado)
  }

  function terminar() {
    if (cronometro === null || cronometro.finMs !== null || cronometro.vueltasMs.length === 0) {
      return
    }
    const ahora = Date.now()
    const detenido: EstadoCronometro = { ...cronometro, finMs: ahora }
    setAhoraMs(ahora)
    setError(null)
    guardarCronometro(clave, detenido)
    setCronometro(detenido)
    registrar.mutate(cuerpoDesdeCronometro(detenido))
  }

  function cancelarCronometro() {
    borrarCronometro(clave)
    setCronometro(null)
    setError(null)
  }

  function reintentarGuardar() {
    if (cronometro === null || cronometro.finMs === null || cronometro.vueltasMs.length === 0) {
      return
    }
    registrar.mutate(cuerpoDesdeCronometro(cronometro))
  }

  function abrirEdicion() {
    if (resultado === null) {
      return
    }
    setVueltasTexto(String(resultado.vueltasCompletadas ?? ''))
    setDuracionTexto(formatoCronometro(resultado.duracionSegundos ?? 0))
    setErroresEdicion({})
    setError(null)
    setModo('editar')
  }

  function guardarEdicion(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (resultado === null) {
      return
    }
    const nuevosErrores: { vueltas?: string; duracion?: string } = {}
    const vueltasLimpias = vueltasTexto.trim()
    const vueltasNumero = /^\d+$/.test(vueltasLimpias) ? Number(vueltasLimpias) : NaN
    if (!Number.isInteger(vueltasNumero) || vueltasNumero < 1) {
      nuevosErrores.vueltas = 'Ingresá una cantidad de vueltas mayor o igual a 1'
    }
    const duracionSegundos = parsearCronometro(duracionTexto)
    if (duracionSegundos === null) {
      nuevosErrores.duracion = 'Ingresá la duración en formato mm:ss'
    }
    setErroresEdicion(nuevosErrores)
    if (Object.keys(nuevosErrores).length > 0 || duracionSegundos === null) {
      return
    }
    const tiempos =
      vueltasNumero === resultado.vueltasCompletadas && duracionSegundos === resultado.duracionSegundos
        ? (resultado.tiemposVueltas ?? [])
        : []
    editar.mutate({
      vueltasCompletadas: vueltasNumero,
      duracionSegundos,
      tiemposVueltas: tiempos,
    })
  }

  const { sinRm, estimados } = avisosRmDe(bloque)
  const finReferencia = cronometro?.finMs ?? ahoraMs
  const segundosTranscurridos =
    cronometro !== null ? Math.max(0, Math.floor((finReferencia - cronometro.inicioMs) / 1000)) : 0
  const vueltasHechas = cronometro?.vueltasMs.length ?? 0
  const tiemposParciales = cronometro !== null ? tiemposDeVueltas(cronometro.inicioMs, cronometro.vueltasMs) : []
  const textoContador =
    vueltasObjetivo !== null
      ? vueltasHechas === 0
        ? `0 de ${vueltasObjetivo} ${vueltasObjetivo === 1 ? 'vuelta' : 'vueltas'}`
        : `Vuelta ${vueltasHechas} de ${vueltasObjetivo}`
      : vueltasHechas === 0
        ? '0 vueltas'
        : `Vuelta ${vueltasHechas}`

  return (
    <RecuadroBloque
      cantidad={bloque.length}
      circuito
      vueltas={vueltasObjetivo}
      acciones={
        resultado !== null ? (
          <Badge color="teal" variant="light" style={{ flexShrink: 0 }}>
            ✓
          </Badge>
        ) : undefined
      }
    >
      <Card withBorder padding="sm" className="vk-ejercicio-card">
        <Stack gap="sm">
          {bloque.map((ejercicio) => {
            const lasSeries = ordenadas(ejercicio)
            const nombre = ejercicio.ejercicioNombre ?? ''
            return (
              <div key={ejercicio.id}>
                <Group justify="space-between" wrap="wrap" gap="xs">
                  <Group gap="xs" wrap="wrap" style={{ minWidth: 0 }}>
                    <Title order={3} size="h4">
                      {nombre}
                    </Title>
                    <BotonVideo nombre={nombre} video={ejercicio.ejercicioVideo} alAbrir={alVerVideo} />
                  </Group>
                  {lasSeries.length > 0 && (
                    <Text size="sm" c="dimmed">
                      {lasSeries.map((serie, idx) => (
                        <span key={serie.id ?? idx}>
                          {idx > 0 && ' · '}
                          <Planificado serie={serie} ejercicio={ejercicio} />
                        </span>
                      ))}
                    </Text>
                  )}
                </Group>
                {ejercicio.observacion && (
                  <Text size="sm" c="dimmed">
                    {ejercicio.observacion}
                  </Text>
                )}
              </div>
            )
          })}
          <AvisosRm sinRm={sinRm} estimados={estimados} soloLectura={soloLectura} />
          {error !== null && (
            <Alert color="red" role="alert">
              {error}
            </Alert>
          )}
          {resultado !== null ? (
            editable && modo === 'editar' ? (
              <form onSubmit={guardarEdicion} noValidate>
                <Stack gap="sm">
                  <TextInput
                    label="Vueltas"
                    inputMode="numeric"
                    value={vueltasTexto}
                    error={erroresEdicion.vueltas}
                    onChange={(evento) => setVueltasTexto(evento.currentTarget.value)}
                  />
                  <TextInput
                    label="Duración (mm:ss)"
                    value={duracionTexto}
                    error={erroresEdicion.duracion}
                    onChange={(evento) => setDuracionTexto(evento.currentTarget.value)}
                  />
                  <Group grow>
                    <Button variant="default" onClick={() => setModo('ver')} disabled={editar.isPending}>
                      Cancelar
                    </Button>
                    <Button type="submit" loading={editar.isPending}>
                      Guardar cambios
                    </Button>
                  </Group>
                </Stack>
              </form>
            ) : (
              <Stack gap="xs">
                <Text fw={600}>
                  {resumenCircuito(resultado.vueltasCompletadas ?? 0, resultado.duracionSegundos ?? 0)}
                </Text>
                {(resultado.tiemposVueltas ?? []).length > 0 && (
                  <Group gap="xs" wrap="wrap">
                    {(resultado.tiemposVueltas ?? []).map((seg, i) => (
                      <Text key={i} size="sm" c="dimmed">
                        Vuelta {i + 1}: {formatoCronometro(seg)}
                      </Text>
                    ))}
                  </Group>
                )}
                {!soloLectura && planActivo && (
                  !editable ? (
                    <Text size="sm" c="dimmed">
                      Ya no se puede editar: pasaron 7 días
                    </Text>
                  ) : modo === 'confirmar-borrado' ? (
                    <>
                      <Text size="sm">¿Borrar el resultado del circuito?</Text>
                      <Group grow>
                        <Button variant="default" onClick={() => setModo('ver')} disabled={borrar.isPending}>
                          Cancelar
                        </Button>
                        <Button color="red" loading={borrar.isPending} onClick={() => borrar.mutate()}>
                          Sí, borrar
                        </Button>
                      </Group>
                    </>
                  ) : (
                    <Group grow>
                      <Button variant="default" onClick={() => setModo('confirmar-borrado')}>
                        Borrar
                      </Button>
                      <Button onClick={abrirEdicion}>Editar</Button>
                    </Group>
                  )
                )}
              </Stack>
            )
          ) : cronometro !== null ? (
            <Stack gap="xs">
              <Group justify="space-between" align="baseline" wrap="wrap">
                <Text
                  role="timer"
                  aria-label="Cronómetro"
                  size="xl"
                  fw={700}
                  style={{ fontVariantNumeric: 'tabular-nums' }}
                >
                  {formatoCronometro(segundosTranscurridos)}
                </Text>
                <Text fw={600}>{textoContador}</Text>
              </Group>
              {tiemposParciales.length > 0 && (
                <Group gap="xs" wrap="wrap">
                  {tiemposParciales.map((seg, i) => (
                    <Text key={i} size="sm" c="dimmed">
                      Vuelta {i + 1}: {formatoCronometro(seg)}
                    </Text>
                  ))}
                </Group>
              )}
              {cronometro.finMs === null ? (
                <>
                  <Button fullWidth onClick={sumarVuelta} disabled={registrar.isPending}>
                    + Vuelta
                  </Button>
                  <Group grow>
                    <Button
                      variant="default"
                      onClick={deshacerVuelta}
                      disabled={vueltasHechas === 0 || registrar.isPending}
                    >
                      Deshacer vuelta
                    </Button>
                    {vueltasObjetivo === null && (
                      <Button color="teal" onClick={terminar} disabled={vueltasHechas === 0 || registrar.isPending}>
                        Terminar
                      </Button>
                    )}
                  </Group>
                  <Button variant="subtle" size="xs" onClick={cancelarCronometro} disabled={registrar.isPending}>
                    Cancelar
                  </Button>
                </>
              ) : (
                <Group grow>
                  <Button variant="default" onClick={cancelarCronometro} disabled={registrar.isPending}>
                    Descartar
                  </Button>
                  <Button loading={registrar.isPending} onClick={reintentarGuardar}>
                    Guardar
                  </Button>
                </Group>
              )}
            </Stack>
          ) : (
            puedeActuar && (
              <Button fullWidth onClick={empezar}>
                Empezar
              </Button>
            )
          )}
        </Stack>
      </Card>
    </RecuadroBloque>
  )
}

/** El comentario del jugador, sin editar: lo que ve el entrenador. */
function ComentarioDelJugador({ comentario, editadoEl }: { comentario: Comentario | null; editadoEl: string | null }) {
  return (
    <Stack gap="xs" component="section" aria-label="Comentario del jugador">
      <Title order={3} size="h4">
        Comentario del jugador
      </Title>
      {comentario === null ? (
        <Text c="dimmed">Sin comentario</Text>
      ) : (
        <div>
          <Text style={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{comentario.texto}</Text>
          {editadoEl !== null && (
            <Text size="xs" c="dimmed">
              Editado el {editadoEl}
            </Text>
          )}
        </div>
      )}
    </Stack>
  )
}

function fechaEdicion(instante: string | null | undefined): string | null {
  return instante == null ? null : diaYMes(fechaEnLaApi(new Date(instante)))
}

/** Baja el PDF del día (decisión 132), claro u oscuro según el tema de la app; jsPDF se carga recién acá. */
function BotonPdf({ planNombre, dia }: { planNombre: string; dia: Dia }) {
  const [armando, setArmando] = useState(false)
  const tema = useComputedColorScheme('light')
  async function descargar() {
    setArmando(true)
    try {
      const { descargarPdfDia } = await import('../pdfDia')
      await descargarPdfDia(planNombre, dia, tema === 'dark' ? 'oscuro' : 'claro')
    } catch {
      notifications.show({ color: 'red', message: 'No se pudo armar el PDF. Probá de nuevo.' })
    } finally {
      setArmando(false)
    }
  }
  return (
    <Button
      variant="default"
      size="xs"
      loading={armando}
      leftSection={<IconoDescarga />}
      onClick={() => void descargar()}
      style={{ flexShrink: 0 }}
    >
      Descargar PDF
    </Button>
  )
}

/** Marca o deshace el día terminado, solo el propio jugador y en días de hoy o pasados (decisión 159). */
function BotonDiaTerminado({
  jugadorId,
  planId,
  diaId,
  terminado,
}: {
  jugadorId: number
  planId: number
  diaId: number
  terminado: boolean
}) {
  const queryClient = useQueryClient()
  const [error, setError] = useState<string | null>(null)
  const ruta = '/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/terminado' as const
  const params = { path: { jugadorId, planId, diaId } }

  const cambiar = useMutation({
    mutationFn: () => pedir(terminado ? cliente.DELETE(ruta, { params }) : cliente.POST(ruta, { params })),
    onMutate: () => setError(null),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['plan', jugadorId] })
      if (!terminado) {
        document.getElementById(`sensacion-dia-${diaId}`)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
      }
    },
    onError: (e) => {
      setError(e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO)
      if (e instanceof ErrorApi && e.status === 409) {
        void queryClient.invalidateQueries({ queryKey: ['plan', jugadorId] })
      }
    },
  })

  return (
    <Stack gap="xs">
      {terminado ? (
        <Group gap="xs">
          <Badge color="teal" variant="light">
            Terminado
          </Badge>
          <Button size="xs" variant="subtle" loading={cambiar.isPending} onClick={() => cambiar.mutate()}>
            Deshacer
          </Button>
        </Group>
      ) : (
        <Button size="xs" variant="light" color="teal" loading={cambiar.isPending} onClick={() => cambiar.mutate()}>
          Día terminado
        </Button>
      )}
      {error !== null && (
        <Alert color="red" role="alert">
          {error}
        </Alert>
      )}
    </Stack>
  )
}

function ContenidoDelDia({
  planNombre,
  dia,
  hoy,
  jugadorId,
  planId,
  planActivo,
  claveAbiertos,
  usaRpe,
  soloLectura,
  marcado,
  clipsPorSerie,
  alElegirSerie,
  alMover,
  alVerVideo,
  alVerClip,
}: {
  planNombre: string
  dia: Dia
  hoy: string
  jugadorId: number
  planId: number
  planActivo: boolean
  claveAbiertos: string | undefined
  usaRpe: boolean
  soloLectura: boolean
  marcado: MarcadoRapido
  clipsPorSerie: Map<number, ClipTecnica>
  alElegirSerie: (ejercicio: Ejercicio, serie: Serie, numero: number) => void
  alMover: () => void
  alVerVideo: (video: VideoAbierto) => void
  alVerClip: (clip: ClipTecnica, serieNumero: number, ejercicioNombre: string) => void
}) {
  const [abiertos, setAbiertos] = useState<Set<number>>(() =>
    claveAbiertos !== undefined ? leerAbiertos(claveAbiertos) : new Set(),
  )
  const ejercicios = [...(dia.ejercicios ?? [])].sort((a, b) => (a.orden ?? 0) - (b.orden ?? 0))
  const bloques = agruparEnBloques(ejercicios)

  function alternar(id: number | undefined) {
    if (id === undefined) return
    setAbiertos((actuales) => {
      const siguientes = new Set(actuales)
      if (siguientes.has(id)) {
        siguientes.delete(id)
      } else {
        siguientes.add(id)
      }
      if (claveAbiertos !== undefined) {
        guardarAbiertos(claveAbiertos, siguientes)
      }
      return siguientes
    })
  }
  const movido = dia.fechaOriginal !== undefined && dia.fechaOriginal !== dia.fechaActual
  const esFuturo = (dia.fechaActual ?? '') > hoy
  const editadoEl = fechaEdicion(dia.comentario?.editadoEn)
  const estadoEditadoEl = fechaEdicion(dia.estado?.editadoEn)
  const sensacionEditadoEl = fechaEdicion(dia.sensacion?.editadoEn)
  const todasLasSeries = series(dia)
  const seriesHechas = todasLasSeries.filter((serie) => serie.hecha).length
  const porcentajeDia = todasLasSeries.length > 0 ? Math.round((seriesHechas / todasLasSeries.length) * 100) : 0
  return (
    <Stack gap="sm">
      <Card withBorder padding="sm" className="vk-dia-header">
        <Stack gap="xs">
          <Group justify="space-between" wrap="wrap" align="flex-start" gap="xs">
            <Title order={2} size="h3">
              {tituloDia(dia)}
            </Title>
            <Group gap="xs" wrap="nowrap" style={{ flexShrink: 0 }}>
              {!soloLectura && sePuedeMover(dia, hoy) && (
                <Button variant="light" color="cyan" size="xs" leftSection={<IconoMover />} onClick={alMover}>
                  Mover día
                </Button>
              )}
              <BotonPdf planNombre={planNombre} dia={dia} />
            </Group>
          </Group>
          {todasLasSeries.length > 0 && (
            <div aria-hidden="true" className="vk-progress-track">
              <div
                className="vk-progress-fill"
                data-estado={porcentajeDia === 100 ? 'completo' : undefined}
                style={{ width: `${porcentajeDia}%` }}
              />
            </div>
          )}
          {!soloLectura && !esFuturo && (
            <BotonDiaTerminado
              key={`terminado-${dia.id}`}
              jugadorId={jugadorId}
              planId={planId}
              diaId={dia.id ?? 0}
              terminado={dia.terminadoEn != null}
            />
          )}
          {movido && (
            <Text size="sm" c="dimmed">
              Movido del {fechaCorta(dia.fechaOriginal)}
            </Text>
          )}
          {dia.movidoPorEntrenador && (
            <Text size="sm" c="dimmed">
              {soloLectura ? 'Movido por el entrenador' : 'Movido por tu entrenador'}
            </Text>
          )}
        </Stack>
      </Card>
      <EstadoDia
        key={`estado-${dia.id}`}
        jugadorId={jugadorId}
        planId={planId}
        diaId={dia.id ?? 0}
        estado={dia.estado ?? null}
        usaRpe={usaRpe}
        soloLectura={soloLectura}
        esFuturo={esFuturo}
        editadoEl={estadoEditadoEl}
      />
      {ejercicios.length === 0 ? (
        <Text>Este día no tiene ejercicios.</Text>
      ) : (
        bloques.map((bloque) =>
          bloque[0].circuito ? (
            <TarjetaCircuito
              key={bloque[0].id}
              bloque={bloque}
              jugadorId={jugadorId}
              planId={planId}
              hoy={hoy}
              esFuturo={esFuturo}
              planActivo={planActivo}
              soloLectura={soloLectura}
              alVerVideo={alVerVideo}
            />
          ) : bloque.length === 1 ? (
            <TarjetaEjercicio
              key={bloque[0].id}
              ejercicio={bloque[0]}
              abierto={bloque[0].id !== undefined && abiertos.has(bloque[0].id)}
              soloLectura={soloLectura}
              marcado={marcado}
              clipsPorSerie={clipsPorSerie}
              alAlternar={() => alternar(bloque[0].id)}
              alElegirSerie={(serie, numero) => alElegirSerie(bloque[0], serie, numero)}
              alVerVideo={alVerVideo}
              alVerClip={alVerClip}
            />
          ) : (
            <TarjetaBloque
              key={bloque[0].id}
              bloque={bloque}
              abierto={bloque[0].id !== undefined && abiertos.has(bloque[0].id)}
              soloLectura={soloLectura}
              marcado={marcado}
              clipsPorSerie={clipsPorSerie}
              alAlternar={() => alternar(bloque[0].id)}
              alElegirSerie={alElegirSerie}
              alVerVideo={alVerVideo}
              alVerClip={alVerClip}
            />
          ),
        )
      )}
      <SensacionDia
        key={`sensacion-${dia.id}`}
        jugadorId={jugadorId}
        planId={planId}
        diaId={dia.id ?? 0}
        sensacion={dia.sensacion ?? null}
        usaRpe={usaRpe}
        soloLectura={soloLectura}
        esFuturo={esFuturo}
        destacada={estadoDia(dia) === 'Completo' || dia.terminadoEn != null}
        editadoEl={sensacionEditadoEl}
        idComentario={`comentario-dia-${dia.id}`}
      />
      <div id={`comentario-dia-${dia.id}`}>
        {soloLectura ? (
          <ComentarioDelJugador comentario={dia.comentario ?? null} editadoEl={editadoEl} />
        ) : (
          <ComentarioDia
            // Cada día arranca con su propio estado (modo y error).
            key={dia.id}
            jugadorId={jugadorId}
            planId={planId}
            diaId={dia.id ?? 0}
            comentario={dia.comentario ?? null}
            esFuturo={esFuturo}
            editadoEl={editadoEl}
          />
        )}
      </div>
    </Stack>
  )
}

function BotonDia({ dia, hoy, elegido, alElegir }: { dia: Dia; hoy: string; elegido: boolean; alElegir: () => void }) {
  const estado = estadoDia(dia)
  const colorEstado = estado === 'Completo' ? 'teal' : estado === 'Pendiente' ? 'gray' : 'lime'
  return (
    <Button
      variant={elegido ? 'filled' : 'default'}
      className="vk-dia-btn"
      fullWidth
      h="auto"
      py="xs"
      justify="space-between"
      aria-pressed={elegido}
      onClick={alElegir}
      rightSection={
        <Group gap={6} wrap="nowrap">
          {dia.fechaActual === hoy && (
            <Badge color="cyan" variant={elegido ? 'white' : 'light'}>
              Hoy
            </Badge>
          )}
          <Badge color={colorEstado} variant={elegido ? 'white' : 'light'}>
            {estado}
          </Badge>
        </Group>
      }
    >
      {tituloDia(dia)}
    </Button>
  )
}

/**
 * Los parámetros con el día elegido en ?dia=, sin perder los demás (el ?plan= del entrenador). Sin ?semana=:
 * la semana la da el día.
 */
function conDia(actuales: URLSearchParams, dia: Dia): URLSearchParams {
  const nuevos = new URLSearchParams(actuales)
  nuevos.delete('semana')
  nuevos.set('dia', String(dia.id))
  return nuevos
}

/** Los parámetros con la semana elegida en ?semana= y sin ?dia=, conservando los demás (decisión 142). */
function conSemana(actuales: URLSearchParams, numero: number | undefined): URLSearchParams {
  const nuevos = new URLSearchParams(actuales)
  nuevos.delete('dia')
  if (numero !== undefined) {
    nuevos.set('semana', String(numero))
  }
  return nuevos
}

interface PlanGuardado {
  semana?: number
  diaId?: number
}

/** Lee la última semana y día guardados en `sessionStorage` para esta pestaña (decisión 149). */
function leerPlanGuardado(clave: string): PlanGuardado | null {
  try {
    const bruto = sessionStorage.getItem(clave)
    if (bruto === null) {
      return null
    }
    const leido = JSON.parse(bruto) as unknown
    if (typeof leido !== 'object' || leido === null) {
      return null
    }
    const { semana, diaId } = leido as Record<string, unknown>
    return {
      semana: typeof semana === 'number' && Number.isFinite(semana) ? semana : undefined,
      diaId: typeof diaId === 'number' && Number.isFinite(diaId) ? diaId : undefined,
    }
  } catch {
    return null
  }
}

/** Guarda en `sessionStorage` la última semana y día vistos en `/plan` (decisión 149). */
function guardarPlanEnPestana(clave: string, valor: PlanGuardado) {
  try {
    sessionStorage.setItem(clave, JSON.stringify(valor))
  } catch {
    // Sin sessionStorage no se guarda.
  }
}

/** Lee los ids de ejercicios y bloques abiertos de un día en `sessionStorage` (decisión 152). */
function leerAbiertos(clave: string): Set<number> {
  try {
    const bruto = sessionStorage.getItem(clave)
    if (bruto === null) {
      return new Set()
    }
    const leido = JSON.parse(bruto) as unknown
    if (!Array.isArray(leido)) {
      return new Set()
    }
    return new Set(leido.filter((id): id is number => typeof id === 'number' && Number.isFinite(id)))
  } catch {
    return new Set()
  }
}

/** Guarda o limpia en `sessionStorage` los ejercicios y bloques abiertos de un día (decisión 152). */
function guardarAbiertos(clave: string, abiertos: Set<number>) {
  try {
    if (abiertos.size === 0) {
      sessionStorage.removeItem(clave)
    } else {
      sessionStorage.setItem(clave, JSON.stringify([...abiertos]))
    }
  } catch {
    // Sin sessionStorage no se guarda.
  }
}

/** Borra de `sessionStorage` los ejercicios y bloques abiertos de un día al cerrarlo (decisión 152). */
function olvidarAbiertos(clave: string) {
  try {
    sessionStorage.removeItem(clave)
  } catch {
    // Sin sessionStorage no hay nada que borrar.
  }
}

/**
 * Guarda la posición de la pantalla en sessionStorage por ruta y la recupera al montarse, cuando el plan ya
 * cargó: al recargar o volver a la app se ve el mismo lugar (decisión 142). Es de layout para que el listener
 * se saque antes de que otra página mueva la pantalla y pise lo guardado.
 */
function usePosicionGuardada() {
  const { pathname } = useLocation()
  useLayoutEffect(() => {
    const clave = `posicion:${pathname}`
    try {
      const guardada = Number(sessionStorage.getItem(clave))
      if (guardada > 0) {
        window.scrollTo(0, guardada)
      }
    } catch {
      // Sin sessionStorage no hay posición guardada: arranca arriba.
    }
    function guardar() {
      try {
        sessionStorage.setItem(clave, String(window.scrollY))
      } catch {
        // Sin sessionStorage no se guarda.
      }
    }
    window.addEventListener('scroll', guardar, { passive: true })
    return () => window.removeEventListener('scroll', guardar)
  }, [pathname])
}

interface SerieDelCajon {
  ejercicioId: number
  serieId: number
  numero: number
}

/**
 * Un plan por semanas, sin día abierto hasta que se elige uno (decisión 132). Con `soloLectura` es la vista
 * del entrenador (T57): sin el cajón del resultado, sin mover días ni comentar, y sin el
 * título, que lo da su selector de planes.
 */
export function VistaPlan({
  plan,
  jugadorId,
  usaRpe = false,
  usaClips = false,
  soloLectura = false,
}: {
  plan: PlanAsignado
  jugadorId: number
  usaRpe?: boolean
  usaClips?: boolean
  soloLectura?: boolean
}) {
  const { sesion } = useSesion()
  const { pathname } = useLocation()
  const [parametros, setParametros] = useSearchParams()
  // Solo los ids: la serie se busca en el plan de cada render, así el cajón ve el plan recién pedido.
  const [delCajon, setDelCajon] = useState<SerieDelCajon | null>(null)
  // El cajón de mover el día visible.
  const [moviendo, setMoviendo] = useState(false)
  const [videoAbierto, setVideoAbierto] = useState<VideoAbierto | null>(null)
  const [clipAbierto, setClipAbierto] = useState<ClipAbierto | null>(null)
  // El pedido queda guardado al cerrar, así la confirmación no muestra "undefined" mientras se va.
  const [aConfirmar, setAConfirmar] = useState<PedidoDeVarias | null>(null)
  const [confirmando, setConfirmando] = useState(false)
  usePosicionGuardada()
  const marcarHecho = useMarcarHecho(jugadorId, plan.id ?? 0)
  const clipsQuery = useQuery({
    queryKey: ['clips', jugadorId, plan.id ?? 0],
    queryFn: () =>
      pedir(
        cliente.GET('/api/jugadores/{jugadorId}/planes/{planId}/clips', {
          params: { path: { jugadorId, planId: plan.id ?? 0 } },
        }),
      ),
    enabled: (plan.id ?? 0) > 0,
  })
  const clipsPorSerie = new Map((clipsQuery.data ?? []).map((clip) => [clip.serieId, clip] as const))
  const hoy = hoyEnLaApi()
  const semanas = semanasOrdenadas(plan)
  const dias = semanas.flatMap((semana) => semana.dias ?? [])

  const clavePlan = `plan:${jugadorId}:${plan.id ?? 0}`
  const sinParametros = !parametros.has('semana') && !parametros.has('dia')
  const guardado = !soloLectura && sinParametros ? leerPlanGuardado(clavePlan) : null

  const idPedido = parametros.has('dia') ? Number(parametros.get('dia')) : guardado?.diaId
  const diaElegido = idPedido !== undefined ? dias.find((dia) => dia.id === idPedido) : undefined
  // Sin ?dia= no se abre ningún día: el jugador elige (decisión 132). Se muestra la semana
  // del día de hoy, del próximo o del último (decisión 96).
  const deReferencia = diaElegido === undefined ? diaQueSeAbre(dias, hoy) : null
  const diaDeLaSemana = diaElegido ?? deReferencia?.dia
  const semanaDelDia = semanas.find((semana) => semana.dias?.some((dia) => dia.id === diaDeLaSemana?.id))
  // La semana elegida sin día abierto está en ?semana= (decisión 142); con un día abierto, la da el día.
  const numeroSemanaPedido = parametros.has('semana')
    ? Number(parametros.get('semana'))
    : diaElegido === undefined
      ? guardado?.semana
      : undefined
  const semanaDeLaUrl =
    numeroSemanaPedido !== undefined
      ? semanas.find((semana) => semana.numero === numeroSemanaPedido)
      : undefined
  const semanaElegida = semanaDeLaUrl ?? semanaDelDia ?? semanas[0]

  const diaVisible = semanaElegida?.dias?.some((dia) => dia.id === diaElegido?.id) ? diaElegido : undefined

  // Guarda semana y día de /plan en sessionStorage de la pestaña y los recupera al entrar sin parámetros (decisión 149).
  useEffect(() => {
    if (soloLectura) {
      return
    }
    if (sinParametros) {
      if (diaElegido !== undefined) {
        setParametros((actuales) => conDia(actuales, diaElegido), { replace: true })
      } else if (semanaDeLaUrl !== undefined) {
        setParametros((actuales) => conSemana(actuales, semanaDeLaUrl.numero), { replace: true })
      }
      return
    }
    if (parametros.has('dia') && diaElegido?.id !== undefined) {
      guardarPlanEnPestana(clavePlan, { diaId: diaElegido.id })
    } else if (parametros.has('semana') && semanaDeLaUrl?.numero !== undefined) {
      guardarPlanEnPestana(clavePlan, { semana: semanaDeLaUrl.numero })
    }
  }, [soloLectura, sinParametros, parametros, diaElegido, semanaDeLaUrl, clavePlan, setParametros])

  const claveAbiertos = (diaId: number | undefined) =>
    diaId === undefined ? undefined : `abiertos:${pathname}:${jugadorId}:${plan.id ?? 0}:${diaId}`
  const claveDiaAbiertos = claveAbiertos(diaVisible?.id)

  // Tocar el día abierto lo cierra y deja a la vista su semana, como al cambiar de semana (decisión 141).
  function elegirDia(dia: Dia) {
    setDelCajon(null)
    setMoviendo(false)
    if (dia.id === diaVisible?.id) {
      const clave = claveAbiertos(dia.id)
      if (clave !== undefined) {
        olvidarAbiertos(clave)
      }
      if (semanaElegida?.numero === undefined) {
        try {
          sessionStorage.removeItem(clavePlan)
        } catch {
          // Sin sessionStorage no hay nada que borrar.
        }
      }
      setParametros((actuales) => conSemana(actuales, semanaElegida?.numero))
      return
    }
    setParametros((actuales) => conDia(actuales, dia))
  }

  // Cambiar de semana no abre ningún día: se ven sus días para elegir.
  function elegirSemana(numero: string) {
    setDelCajon(null)
    setMoviendo(false)
    setParametros((actuales) => conSemana(actuales, Number(numero)))
  }

  const ejercicioDelCajon = diaVisible?.ejercicios?.find((ejercicio) => ejercicio.id === delCajon?.ejercicioId)
  const serieDelCajon = ejercicioDelCajon?.series?.find((serie) => serie.id === delCajon?.serieId)
  const elegida: SerieElegida | null =
    delCajon === null || diaVisible === undefined || ejercicioDelCajon === undefined || serieDelCajon === undefined
      ? null
      : {
          serie: serieDelCajon,
          ejercicioNombre: ejercicioDelCajon.ejercicioNombre ?? '',
          numero: delCajon.numero,
          planificado: <Planificado serie={serieDelCajon} ejercicio={ejercicioDelCajon} />,
          hecho: serieDelCajon.resultado ? hecho(serieDelCajon.resultado) : null,
          esFuturo: (diaVisible.fechaActual ?? '') > hoy,
          editable: serieDelCajon.resultado ? sePuedeEditar(serieDelCajon.resultado, hoy) : true,
          pesoAnterior: pesoDeLaSerieAnterior(ejercicioDelCajon.series ?? [], serieDelCajon),
        }

  const original = diaVisible?.fechaOriginal
  const aMover: DiaAMover | null =
    !moviendo || diaVisible === undefined
      ? null
      : {
          id: diaVisible.id ?? 0,
          titulo: tituloDia(diaVisible),
          original:
            original !== undefined && original !== diaVisible.fechaActual && original >= hoy
              ? { fecha: original, etiqueta: fechaCorta(original) }
              : null,
        }

  const marcado: MarcadoRapido = {
    activo:
      !soloLectura &&
      (plan.activo ?? true) &&
      diaVisible !== undefined &&
      (diaVisible.fechaActual ?? '') <= hoy,
    enviando: marcarHecho.isPending,
    marcar: (lista) => marcarHecho.mutate({ lista, salteadas: [] }),
    confirmar: (pedido) => {
      setAConfirmar(pedido)
      setConfirmando(true)
    },
  }

  // Después de mover se queda en el mismo día (está en ?dia=), que se reordena en su semana por la fecha nueva.
  function alMover() {
    setMoviendo(false)
  }

  return (
    <Stack>
      {!soloLectura && (
        <Title order={1} size="h2">
          {plan.nombre}
        </Title>
      )}
      {semanas.length > 1 && (
        <ScrollArea type="auto" offsetScrollbars scrollbarSize={6}>
          <SegmentedControl
            aria-label="Semana"
            value={String(semanaElegida?.numero)}
            onChange={elegirSemana}
            data={semanas.map((semana) => ({ value: String(semana.numero), label: `Sem ${semana.numero}` }))}
          />
        </ScrollArea>
      )}
      <Stack gap="xs" role="group" aria-label="Días de la semana">
        {(semanaElegida?.dias ?? []).map((dia) => (
          <BotonDia
            key={dia.id}
            dia={dia}
            hoy={hoy}
            elegido={dia.id === diaVisible?.id}
            alElegir={() => elegirDia(dia)}
          />
        ))}
        {semanaElegida !== undefined && (semanaElegida.dias ?? []).length === 0 && (
          <Text c="dimmed">Esta semana no tiene días.</Text>
        )}
      </Stack>
      {deReferencia?.esElProximo && semanaDeLaUrl === undefined && (
        <Alert color="cyan">
          Hoy no {soloLectura ? 'tiene' : 'tenés'} entrenamiento. El próximo es el{' '}
          {fechaCorta(deReferencia.dia.fechaActual)}
        </Alert>
      )}
      {diaVisible === undefined && (semanaElegida?.dias ?? []).length > 0 && (
        <Text c="dimmed">Elegí un día para ver sus ejercicios.</Text>
      )}
      {diaVisible !== undefined && (
        <ContenidoDelDia
          key={claveDiaAbiertos}
          planNombre={plan.nombre ?? ''}
          dia={diaVisible}
          hoy={hoy}
          jugadorId={jugadorId}
          planId={plan.id ?? 0}
          planActivo={plan.activo ?? true}
          claveAbiertos={claveDiaAbiertos}
          usaRpe={usaRpe}
          soloLectura={soloLectura}
          marcado={marcado}
          clipsPorSerie={clipsPorSerie}
          alElegirSerie={(ejercicio, serie, numero) =>
            setDelCajon({ ejercicioId: ejercicio.id ?? 0, serieId: serie.id ?? 0, numero })
          }
          alMover={() => setMoviendo(true)}
          alVerVideo={setVideoAbierto}
          alVerClip={(clip, serieNumero, ejercicioNombre) =>
            setClipAbierto({ clip, titulo: `${ejercicioNombre} · Serie ${serieNumero}` })
          }
        />
      )}
      <Confirmacion
        abierto={confirmando}
        titulo={aConfirmar?.titulo ?? ''}
        boton={aConfirmar?.lista.length === 1 ? 'Marcar hecha' : 'Marcar hechas'}
        enviando={marcarHecho.isPending}
        alConfirmar={() => {
          if (aConfirmar !== null) {
            marcarHecho.mutate(aConfirmar, { onSettled: () => setConfirmando(false) })
          }
        }}
        alCerrar={() => setConfirmando(false)}
      >
        <Text>
          {aConfirmar?.lista.length === 1
            ? '¿Marcar hecha 1 serie con lo planificado?'
            : `¿Marcar hechas ${aConfirmar?.lista.length ?? 0} series con lo planificado?`}{' '}
          Si algo cambió, cargalo desde la serie.
        </Text>
        {aConfirmar !== null && aConfirmar.lista.some(({ serie }) => serie.alMaximo) && (
          <Text size="sm" c="dimmed">
            Las series al máximo quedan con 0 reps: cargá las que hiciste desde cada serie.
          </Text>
        )}
        {aConfirmar !== null && aConfirmar.salteadas.length > 0 && (
          <Text size="sm" c="dimmed">
            {faltaCargar(aConfirmar.salteadas)}
          </Text>
        )}
      </Confirmacion>
      <ModalVideo video={videoAbierto} alCerrar={() => setVideoAbierto(null)} />
      <ModalClip
        abierto={clipAbierto}
        jugadorId={jugadorId}
        planId={plan.id ?? 0}
        puedeComentar={soloLectura && sesion.estado === 'con-sesion' && sesion.usuario.rol === 'ENTRENADOR'}
        puedeBorrar={!soloLectura}
        alCerrar={() => setClipAbierto(null)}
      />
      {!soloLectura && (
        <>
          <CajonResultado
            elegida={elegida}
            jugadorId={jugadorId}
            planId={plan.id ?? 0}
            usaRpe={usaRpe}
            usaClips={usaClips}
            planActivo={plan.activo ?? true}
            clip={elegida?.serie.id !== undefined ? clipsPorSerie.get(elegida.serie.id) : undefined}
            alVerClip={(clip) => {
              if (elegida !== null) {
                setClipAbierto({ clip, titulo: `${elegida.ejercicioNombre} · Serie ${elegida.numero}` })
              }
            }}
            alCerrar={() => setDelCajon(null)}
          />
          <CajonMoverDia
            dia={aMover}
            hoy={hoy}
            jugadorId={jugadorId}
            planId={plan.id ?? 0}
            alCerrar={() => setMoviendo(false)}
            alMover={alMover}
          />
        </>
      )}
    </Stack>
  )
}

/** El plan activo del jugador por semanas; se abre el día que elige (decisiones 96 y 132). */
export function Plan() {
  const { sesion } = useSesion()
  const jugadorId = sesion.estado === 'con-sesion' ? sesion.usuario.id : 0
  const plan = useQuery({
    queryKey: ['plan', jugadorId],
    queryFn: () =>
      pedir(cliente.GET('/api/jugadores/{jugadorId}/plan', { params: { path: { jugadorId } } })),
    enabled: sesion.estado === 'con-sesion',
  })
  const jugador = useQuery({
    queryKey: ['jugador', jugadorId],
    queryFn: () => pedir(cliente.GET('/api/jugadores/{id}', { params: { path: { id: jugadorId } } })),
    enabled: sesion.estado === 'con-sesion' && plan.isSuccess,
  })

  if (plan.isPending) {
    return <Loader aria-label="Cargando" />
  }
  if (plan.isError) {
    if (plan.error instanceof ErrorApi && plan.error.status === 404) {
      return (
        <Text>Todavía no tenés un plan asignado. Cuando tu entrenador te asigne uno, lo vas a ver acá.</Text>
      )
    }
    return (
      <Alert color="red" role="alert">
        {plan.error instanceof ErrorApi ? plan.error.detalle : 'Ocurrió un error inesperado.'}
      </Alert>
    )
  }
  return (
    <VistaPlan
      plan={plan.data}
      jugadorId={jugadorId}
      usaRpe={jugador.data?.funciones?.rpe === true}
      usaClips={jugador.data?.funciones?.clips === true}
    />
  )
}

/** "/" lleva al JUGADOR a su plan (decisión 96), al ENTRENADOR a Hoy (125) y al ADMIN a los usuarios (110). */
export function InicioSegunRol() {
  const { sesion } = useSesion()
  if (sesion.estado !== 'con-sesion') {
    return null
  }
  const destino = { JUGADOR: '/plan', ENTRENADOR: '/hoy', ADMIN: '/usuarios' }[sesion.usuario.rol]
  return <Navigate to={destino} replace />
}
