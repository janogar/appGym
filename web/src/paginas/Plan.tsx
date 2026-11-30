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
  Title,
  UnstyledButton,
} from '@mantine/core'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, Navigate, useSearchParams } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { agruparEnBloques } from '../bloques'
import { fechaEnLaApi, hoyEnLaApi } from '../fechas'
import { useSesion } from '../sesion/contexto'
import { ComentarioDia } from './ComentarioDia'
import { type ClipAbierto, type ClipTecnica, ModalClip } from './ClipSerie'
import { EstadoDia } from './EstadoDia'
import { BotonVideo, ModalVideo, type VideoAbierto } from './ModalVideo'
import { CajonMoverDia, type DiaAMover } from './MoverDia'
import { RecuadroBloque } from './RecuadroBloque'
import { CajonResultado, type SerieElegida } from './ResultadoSerie'

type PlanAsignado = components['schemas']['PlanAsignadoResponse']
type Semana = components['schemas']['PlanAsignadoResponseSemana']
type Dia = components['schemas']['PlanAsignadoResponseDia']
type Ejercicio = components['schemas']['PlanAsignadoResponseEjercicio']
type Serie = components['schemas']['PlanAsignadoResponseSerie']
type Resultado = components['schemas']['PlanAsignadoResponseResultado']
type Comentario = components['schemas']['PlanAsignadoResponseComentario']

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
function sePuedeEditar(resultado: Resultado, hoy: string): boolean {
  if (resultado.registradoEn == null) {
    return true
  }
  return hoy <= sumarDias(fechaEnLaApi(new Date(resultado.registradoEn)), DIAS_DE_EDICION)
}

const DIAS_DE_LA_SEMANA = ['dom', 'lun', 'mar', 'mié', 'jue', 'vie', 'sáb']

/** "2026-12-01" → "mar 1/12". */
function fechaCorta(fecha: string | undefined): string {
  if (fecha === undefined) {
    return ''
  }
  const [anio, mes, dia] = fecha.split('-').map(Number)
  const diaDeLaSemana = new Date(Date.UTC(anio, mes - 1, dia)).getUTCDay()
  return `${DIAS_DE_LA_SEMANA[diaDeLaSemana]} ${dia}/${mes}`
}

/** "2026-12-02" → "2/12". */
function diaYMes(fecha: string): string {
  const [, mes, dia] = fecha.split('-').map(Number)
  return `${dia}/${mes}`
}

const NUMERO = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2 })

/** Kilos y porcentajes con coma decimal (es-AR). */
function numero(valor: number): string {
  return NUMERO.format(valor)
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

function estaCompleto(dia: Dia): boolean {
  const todas = series(dia)
  return todas.length > 0 && todas.every((serie) => serie.hecha)
}

/**
 * El jugador mueve un día que no movió el entrenador, que no es pasado y que no tiene
 * series hechas (decisiones 74 y 98); la API sigue siendo la que decide.
 */
function sePuedeMover(dia: Dia, hoy: string): boolean {
  return !dia.movidoPorEntrenador && (dia.fechaActual ?? '') >= hoy && !series(dia).some((serie) => serie.hecha)
}

function repeticiones(repes: number | undefined, parte2: number | undefined): string {
  return parte2 === undefined || parte2 === null ? `${repes ?? ''}` : `${repes ?? ''} + ${parte2}`
}

/** "5", "5 + 3" o "30 s". */
function volumen(serie: Serie): string {
  if (serie.segundos !== undefined && serie.segundos !== null) {
    return `${serie.segundos} s`
  }
  return repeticiones(serie.repeticiones, serie.repeticionesParte2)
}

/** El nombre del ejercicio base de una serie en %; si no viene, el del propio ejercicio. */
function nombreDelBase(serie: Serie, ejercicio: Ejercicio): string {
  return serie.ejercicioBaseNombre ?? ejercicio.ejercicioNombre ?? ''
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
        {deOtro ? ` de ${nombreDelBase(serie, ejercicio)}` : ''})
      </Text>
    </>
  )
}

/** "80 kg × 5", "80 kg × 5 · RPE 8", "30 s" o "5 rep". */
function hecho(resultado: Resultado): string {
  const hizo =
    resultado.duracionSegundos != null
      ? `${resultado.duracionSegundos} s`
      : repeticiones(resultado.repeticiones, resultado.repeticionesParte2)
  const base =
    resultado.peso != null && resultado.peso > 0
      ? `Hecho: ${numero(resultado.peso)} kg × ${hizo}`
      : resultado.duracionSegundos != null
        ? `Hecho: ${hizo}`
        : `Hecho: ${hizo} rep`
  return resultado.rpe == null ? base : `${base} · RPE ${resultado.rpe}`
}

/** "5 + 3 rep · 88 kg (80 %)" o "30 s". */
function Planificado({ serie, ejercicio }: { serie: Serie; ejercicio: Ejercicio }) {
  const conCarga = serie.tipoCarga !== 'SIN_CARGA' && (serie.kilos != null || serie.porcentaje != null)
  return (
    <>
      {volumen(serie)}
      {serie.segundos == null && ' rep'}
      {conCarga && (
        <>
          {' · '}
          <Carga serie={serie} ejercicio={ejercicio} />
        </>
      )}
    </>
  )
}

function TarjetaEjercicio({
  ejercicio,
  soloLectura,
  clipsPorSerie,
  alElegirSerie,
  alVerVideo,
  alVerClip,
}: {
  ejercicio: Ejercicio
  soloLectura: boolean
  clipsPorSerie: Map<number, ClipTecnica>
  alElegirSerie: (serie: Serie, numero: number) => void
  alVerVideo: (video: VideoAbierto) => void
  alVerClip: (clip: ClipTecnica, serieNumero: number, ejercicioNombre: string) => void
}) {
  const lasSeries = [...(ejercicio.series ?? [])].sort((a, b) => (a.orden ?? 0) - (b.orden ?? 0))
  // Un aviso por ejercicio base sin RM (en % sin kilos), con el link al alta de su RM (decisión 99).
  const sinRm = [
    ...new Map(
      lasSeries
        .filter((serie) => serie.tipoCarga === 'PORCENTAJE_RM' && serie.kilos == null)
        .map((serie) => [serie.ejercicioBaseId ?? ejercicio.ejercicioId, nombreDelBase(serie, ejercicio)] as const),
    ),
  ]
  const nombre = ejercicio.ejercicioNombre ?? ''
  return (
    <Card withBorder padding="sm">
      <Group gap="xs" wrap="nowrap">
        <Title order={3} size="h4">
          {nombre}
        </Title>
        <BotonVideo nombre={nombre} video={ejercicio.ejercicioVideo} alAbrir={alVerVideo} />
      </Group>
      {ejercicio.observacion && (
        <Text size="sm" c="dimmed">
          {ejercicio.observacion}
        </Text>
      )}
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
      <Table mt="xs" verticalSpacing={4}>
        <Table.Thead>
          <Table.Tr>
            <Table.Th>Serie</Table.Th>
            <Table.Th>Reps</Table.Th>
            <Table.Th>Carga</Table.Th>
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {lasSeries.map((serie, indice) => {
            const clip = serie.id !== undefined ? clipsPorSerie.get(serie.id) : undefined
            return (
              // Tocar la fila abre el cajón del resultado; el botón es el acceso por teclado
              // y su click también llega a la fila. En lectura no hay cajón.
              <Table.Tr
                key={serie.id}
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
                    <Text span c="teal" ml={4} aria-label="hecha">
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
              </Table.Tr>
            )
          })}
        </Table.Tbody>
      </Table>
    </Card>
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

function ContenidoDelDia({
  dia,
  hoy,
  jugadorId,
  planId,
  usaRpe,
  soloLectura,
  clipsPorSerie,
  alElegirSerie,
  alMover,
  alVerVideo,
  alVerClip,
}: {
  dia: Dia
  hoy: string
  jugadorId: number
  planId: number
  usaRpe: boolean
  soloLectura: boolean
  clipsPorSerie: Map<number, ClipTecnica>
  alElegirSerie: (ejercicio: Ejercicio, serie: Serie, numero: number) => void
  alMover: () => void
  alVerVideo: (video: VideoAbierto) => void
  alVerClip: (clip: ClipTecnica, serieNumero: number, ejercicioNombre: string) => void
}) {
  const ejercicios = [...(dia.ejercicios ?? [])].sort((a, b) => (a.orden ?? 0) - (b.orden ?? 0))
  const bloques = agruparEnBloques(ejercicios)
  const movido = dia.fechaOriginal !== undefined && dia.fechaOriginal !== dia.fechaActual
  const esFuturo = (dia.fechaActual ?? '') > hoy
  const editadoEl = fechaEdicion(dia.comentario?.editadoEn)
  const estadoEditadoEl = fechaEdicion(dia.estado?.editadoEn)
  return (
    <Stack gap="sm">
      <div>
        <Group justify="space-between" wrap="nowrap" align="flex-start">
          <Title order={2} size="h3">
            {fechaCorta(dia.fechaActual)} · {dia.nombre}
          </Title>
          {!soloLectura && sePuedeMover(dia, hoy) && (
            <Button variant="light" size="xs" onClick={alMover} style={{ flexShrink: 0 }}>
              Mover día
            </Button>
          )}
        </Group>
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
      </div>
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
        bloques.map((bloque) => (
          <RecuadroBloque key={bloque[0].id} cantidad={bloque.length}>
            {bloque.map((ejercicio) => (
              <TarjetaEjercicio
                key={ejercicio.id}
                ejercicio={ejercicio}
                soloLectura={soloLectura}
                clipsPorSerie={clipsPorSerie}
                alElegirSerie={(serie, numero) => alElegirSerie(ejercicio, serie, numero)}
                alVerVideo={alVerVideo}
                alVerClip={alVerClip}
              />
            ))}
          </RecuadroBloque>
        ))
      )}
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
    </Stack>
  )
}

function BotonDia({ dia, hoy, elegido, alElegir }: { dia: Dia; hoy: string; elegido: boolean; alElegir: () => void }) {
  const estado = estaCompleto(dia) ? 'Completo' : 'Pendiente'
  return (
    <Button
      variant={elegido ? 'filled' : 'default'}
      fullWidth
      justify="space-between"
      aria-pressed={elegido}
      onClick={alElegir}
      rightSection={
        <Group gap={4} wrap="nowrap">
          {dia.fechaActual === hoy && (
            <Badge color="blue" variant={elegido ? 'white' : 'light'}>
              Hoy
            </Badge>
          )}
          <Badge color={estado === 'Completo' ? 'teal' : 'gray'} variant={elegido ? 'white' : 'light'}>
            {estado}
          </Badge>
        </Group>
      }
    >
      {fechaCorta(dia.fechaActual)} · {dia.nombre}
    </Button>
  )
}

/** Los parámetros con el día elegido en ?dia=, sin perder los demás (el ?plan= del entrenador). */
function conDia(actuales: URLSearchParams, dia: Dia): URLSearchParams {
  const nuevos = new URLSearchParams(actuales)
  nuevos.set('dia', String(dia.id))
  return nuevos
}

interface SerieDelCajon {
  ejercicioId: number
  serieId: number
  numero: number
}

/**
 * Un plan por semanas, con el día de hoy abierto (decisión 96). Con `soloLectura` es la vista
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
  const [parametros, setParametros] = useSearchParams()
  // Solo los ids: la serie se busca en el plan de cada render, así el cajón ve el plan recién pedido.
  const [delCajon, setDelCajon] = useState<SerieDelCajon | null>(null)
  // La semana elegida a mano, solo si no tiene días (con días, la da el día elegido).
  const [semanaSinDias, setSemanaSinDias] = useState<number | null>(null)
  // El cajón de mover el día visible.
  const [moviendo, setMoviendo] = useState(false)
  const [videoAbierto, setVideoAbierto] = useState<VideoAbierto | null>(null)
  const [clipAbierto, setClipAbierto] = useState<ClipAbierto | null>(null)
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

  const idPedido = Number(parametros.get('dia'))
  const pedido = dias.find((dia) => dia.id === idPedido)
  const alAbrir = pedido === undefined ? diaQueSeAbre(dias, hoy) : { dia: pedido, esElProximo: false }
  const diaElegido = alAbrir?.dia
  const semanaDelDia = semanas.find((semana) => semana.dias?.some((dia) => dia.id === diaElegido?.id))
  const semanaElegida =
    semanas.find((semana) => semana.numero === semanaSinDias) ?? semanaDelDia ?? semanas[0]

  function elegirDia(dia: Dia) {
    setSemanaSinDias(null)
    setDelCajon(null)
    setMoviendo(false)
    setParametros((actuales) => conDia(actuales, dia))
  }

  function elegirSemana(numero: string) {
    const semana = semanas.find((s) => String(s.numero) === numero)
    const primero = semana?.dias?.[0]
    if (primero === undefined) {
      setSemanaSinDias(Number(numero))
    } else {
      elegirDia(primero)
    }
  }

  const diaVisible = semanaElegida?.dias?.some((dia) => dia.id === diaElegido?.id) ? diaElegido : undefined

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
        }

  const original = diaVisible?.fechaOriginal
  const aMover: DiaAMover | null =
    !moviendo || diaVisible === undefined
      ? null
      : {
          id: diaVisible.id ?? 0,
          titulo: `${fechaCorta(diaVisible.fechaActual)} · ${diaVisible.nombre}`,
          original:
            original !== undefined && original !== diaVisible.fechaActual && original >= hoy
              ? { fecha: original, etiqueta: fechaCorta(original) }
              : null,
        }

  // Después de mover se queda en el mismo día, que se reordena en su semana por la fecha nueva.
  // Si el día se abrió solo (sin ?dia=), se fija: si no, se abriría otro.
  function alMover() {
    setMoviendo(false)
    if (diaVisible !== undefined) {
      setParametros((actuales) => conDia(actuales, diaVisible), { replace: true })
    }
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
      {alAbrir?.esElProximo && diaVisible !== undefined && (
        <Alert color="blue">
          Hoy no {soloLectura ? 'tiene' : 'tenés'} entrenamiento. El próximo es el {fechaCorta(diaVisible.fechaActual)}
        </Alert>
      )}
      {diaVisible !== undefined && (
        <ContenidoDelDia
          dia={diaVisible}
          hoy={hoy}
          jugadorId={jugadorId}
          planId={plan.id ?? 0}
          usaRpe={usaRpe}
          soloLectura={soloLectura}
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

/** El plan activo del jugador por semanas, con el día de hoy abierto (decisión 96). */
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
