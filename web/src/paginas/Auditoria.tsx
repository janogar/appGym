import { Alert, Badge, Button, Card, Group, Loader, SegmentedControl, Stack, Text, TextInput, Title } from '@mantine/core'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { useSearchParams } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { fechaEnLaApi, hoyEnLaApi } from '../fechas'
import { fechaLarga, kilos } from './formatoRM'

type Evento = components['schemas']['EventoAuditoriaResponse']
type Tipo = NonNullable<Evento['tipo']>

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const POR_VEZ = 50
const CUENTA_BORRADA = 'Cuenta borrada'
const SISTEMA = 'Sistema'

const TIPOS: Record<Tipo, string> = {
  LOGIN_FALLIDO: 'Login fallido',
  BLOQUEO_AUTOMATICO: 'Bloqueo automático',
  BLOQUEO_MANUAL: 'Bloqueo',
  DESBLOQUEO: 'Desbloqueo',
  RESET_PASSWORD: 'Reset de contraseña',
  ALTA_RM: 'RM cargado',
  EDICION_RM: 'RM editado',
  BORRADO_RM: 'RM borrado',
  BORRADO_EJERCICIO: 'Ejercicio borrado',
  DESACTIVACION_EJERCICIO: 'Ejercicio desactivado',
  REACTIVACION_EJERCICIO: 'Ejercicio reactivado',
  UNIFICACION_EJERCICIO: 'Ejercicios unificados',
  DESACTIVACION_JUGADOR: 'Jugador desactivado',
  REACTIVACION_JUGADOR: 'Jugador reactivado',
  DESACTIVACION_ENTRENADOR: 'Entrenador dado de baja',
  REACTIVACION_ENTRENADOR: 'Entrenador reactivado',
  REASIGNACION_JUGADOR: 'Jugador reasignado',
  BORRADO_CUENTA: 'Cuenta borrada',
}

type Grupo = 'accesos' | 'rm' | 'ejercicios' | 'cuentas'

const GRUPOS: { valor: Grupo; etiqueta: string; color: string; tipos: Tipo[] }[] = [
  {
    valor: 'accesos',
    etiqueta: 'Accesos',
    color: 'orange',
    tipos: ['LOGIN_FALLIDO', 'BLOQUEO_AUTOMATICO', 'BLOQUEO_MANUAL', 'DESBLOQUEO', 'RESET_PASSWORD'],
  },
  { valor: 'rm', etiqueta: 'RM', color: 'blue', tipos: ['ALTA_RM', 'EDICION_RM', 'BORRADO_RM'] },
  {
    valor: 'ejercicios',
    etiqueta: 'Ejercicios',
    color: 'grape',
    tipos: ['BORRADO_EJERCICIO', 'DESACTIVACION_EJERCICIO', 'REACTIVACION_EJERCICIO', 'UNIFICACION_EJERCICIO'],
  },
  {
    valor: 'cuentas',
    etiqueta: 'Cuentas',
    color: 'teal',
    tipos: [
      'DESACTIVACION_JUGADOR',
      'REACTIVACION_JUGADOR',
      'DESACTIVACION_ENTRENADOR',
      'REACTIVACION_ENTRENADOR',
      'REASIGNACION_JUGADOR',
      'BORRADO_CUENTA',
    ],
  },
]

// Los eventos que hace el sistema, con actor null (decisión 66). En los demás, un actor null
// es una cuenta borrada (decisión 84).
const DEL_SISTEMA: Tipo[] = ['LOGIN_FALLIDO', 'BLOQUEO_AUTOMATICO', 'BORRADO_CUENTA']

const DIAS = ['dom', 'lun', 'mar', 'mié', 'jue', 'vie', 'sáb']

const HORA = new Intl.DateTimeFormat('es-AR', {
  timeZone: 'America/Argentina/Buenos_Aires',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
})

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

/** Sin mayúsculas ni tildes, para buscar "perez" en "Pérez". */
function normalizar(texto: string): string {
  return texto.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase()
}

function grupoDe(tipo: Evento['tipo']) {
  return GRUPOS.find((grupo) => tipo !== undefined && grupo.tipos.includes(tipo))
}

/** "2026-11-29" de hoy → "2026-11-28". */
function diaAnterior(fecha: string): string {
  const [anio, mes, dia] = fecha.split('-').map(Number)
  return new Date(Date.UTC(anio, mes - 1, dia - 1)).toISOString().slice(0, 10)
}

/** El encabezado de un día: "Hoy", "Ayer", "lun 23/11" o "lun 23/11/2025" si es de otro año. */
function encabezadoDe(fecha: string, hoy: string): string {
  if (fecha === hoy) {
    return 'Hoy'
  }
  if (fecha === diaAnterior(hoy)) {
    return 'Ayer'
  }
  const [anio, mes, dia] = fecha.split('-').map(Number)
  const semana = DIAS[new Date(Date.UTC(anio, mes - 1, dia)).getUTCDay()]
  const anioActual = Number(hoy.slice(0, 4))
  return `${semana} ${dia}/${mes}${anio === anioActual ? '' : `/${anio}`}`
}

const NUMERO = String.raw`(\d+(?:\.\d+)?)`
const FECHA = String.raw`(\d{4}-\d{2}-\d{2})`
const RM_ALTA = new RegExp(String.raw`^Ejercicio (\d+), ${NUMERO} kg \((.+)\)$`)
const RM_EDICION = new RegExp(String.raw`^Ejercicio (\d+), ${NUMERO} kg del ${FECHA} → ${NUMERO} kg del ${FECHA}$`)
const RM_BORRADO = new RegExp(String.raw`^Ejercicio (\d+), ${NUMERO} kg del ${FECHA}$`)

/**
 * El detalle de un RM con el nombre del ejercicio, los kilos y las fechas legibles
 * ("Sentadilla, 100 kg del 20/11/2026"). Si no lo reconoce o no tiene el nombre, va tal cual.
 */
function detalleDeRM(detalle: string, ejercicios: Map<number, string> | null): string {
  const nombre = (id: string) => ejercicios?.get(Number(id))
  const alta = RM_ALTA.exec(detalle)
  if (alta !== null && nombre(alta[1]) !== undefined) {
    return `${nombre(alta[1])}, ${kilos(Number(alta[2]))} (${alta[3]})`
  }
  const edicion = RM_EDICION.exec(detalle)
  if (edicion !== null && nombre(edicion[1]) !== undefined) {
    const [, id, pesoAntes, fechaAntes, pesoDespues, fechaDespues] = edicion
    return `${nombre(id)}, ${kilos(Number(pesoAntes))} del ${fechaLarga(fechaAntes)} → ${kilos(Number(pesoDespues))} del ${fechaLarga(fechaDespues)}`
  }
  const borrado = RM_BORRADO.exec(detalle)
  if (borrado !== null && nombre(borrado[1]) !== undefined) {
    return `${nombre(borrado[1])}, ${kilos(Number(borrado[2]))} del ${fechaLarga(borrado[3])}`
  }
  return detalle
}

interface Renglon {
  evento: Evento
  dia: string
  quien: string
  detalle: string | undefined
}

function Fila({ renglon }: { renglon: Renglon }) {
  const { evento, quien, detalle } = renglon
  const grupo = grupoDe(evento.tipo)
  return (
    <Card withBorder padding="xs" role="listitem">
      <Group justify="space-between" wrap="nowrap" align="flex-start" gap="xs">
        <Stack gap={2} style={{ minWidth: 0 }}>
          <Group gap="xs">
            <Badge color={grupo?.color ?? 'gray'} variant="light">
              {evento.tipo === undefined ? 'Evento' : TIPOS[evento.tipo]}
            </Badge>
          </Group>
          <Text size="sm" fw={500}>
            {quien}
          </Text>
          {detalle != null && detalle !== '' && (
            <Text size="xs" c="dimmed">
              {detalle}
            </Text>
          )}
        </Stack>
        <Text size="sm" c="dimmed">
          {evento.fecha === undefined ? '' : HORA.format(new Date(evento.fecha))}
        </Text>
      </Group>
    </Card>
  )
}

/** La auditoría del ADMIN, agrupada por día y con filtros en el cliente (decisión 112). */
export function Auditoria() {
  const [parametros, setParametros] = useSearchParams()
  const [busqueda, setBusqueda] = useState('')
  const [mostrados, setMostrados] = useState(POR_VEZ)

  const auditoria = useQuery({
    queryKey: ['auditoria'],
    queryFn: () => pedir(cliente.GET('/api/auditoria')),
  })
  // Las mismas consultas que /usuarios y el catálogo del ADMIN.
  const usuarios = useQuery({
    queryKey: ['usuarios'],
    queryFn: () => pedir(cliente.GET('/api/usuarios')),
  })
  const ejercicios = useQuery({
    queryKey: ['ejercicios', 'todos'],
    queryFn: () => pedir(cliente.GET('/api/ejercicios', { params: { query: { incluirInactivos: true } } })),
  })

  const pedido = parametros.get('grupo')
  const grupo = GRUPOS.find((opcion) => opcion.valor === pedido)

  // Cada cambio de filtro vuelve a mostrar los primeros 50.
  function elegirGrupo(valor: string) {
    setParametros(
      (actuales) => {
        const nuevos = new URLSearchParams(actuales)
        if (valor === 'todos') {
          nuevos.delete('grupo')
        } else {
          nuevos.set('grupo', valor)
        }
        return nuevos
      },
      { replace: true },
    )
    setMostrados(POR_VEZ)
  }

  function lista() {
    if (auditoria.isPending || usuarios.isPending || ejercicios.isPending) {
      return <Loader aria-label="Cargando" />
    }
    if (auditoria.isError) {
      return (
        <Alert color="red" role="alert">
          <Stack gap="xs" align="flex-start">
            <Text size="sm">{mensajeDeError(auditoria.error)}</Text>
            <Button size="xs" variant="default" onClick={() => void auditoria.refetch()}>
              Reintentar
            </Button>
          </Stack>
        </Alert>
      )
    }
    if (auditoria.data.length === 0) {
      return <Text c="dimmed">Todavía no hay eventos</Text>
    }

    // Si fallan los nombres, la lista se muestra igual con los ids.
    const nombres = usuarios.isError
      ? null
      : new Map(
          usuarios.data.map((usuario) => [usuario.id, [usuario.nombre, usuario.apellido].filter(Boolean).join(' ')]),
        )
    const nombresDeEjercicios = ejercicios.isError
      ? null
      : new Map(ejercicios.data.map((ejercicio) => [ejercicio.id ?? 0, ejercicio.nombre ?? '']))

    const nombreDe = (id: number | undefined) => {
      if (id === undefined) {
        return CUENTA_BORRADA
      }
      if (nombres === null) {
        return `Usuario ${id}`
      }
      return nombres.get(id) ?? CUENTA_BORRADA
    }

    const renglones: Renglon[] = auditoria.data.map((evento) => {
      const tipo = evento.tipo
      // La API manda null en los ids que no hay.
      const actorId = evento.actorId ?? undefined
      const afectadoId = evento.afectadoId ?? undefined
      const actor =
        actorId === undefined && tipo !== undefined && DEL_SISTEMA.includes(tipo) ? SISTEMA : nombreDe(actorId)
      // En los ejercicios el afectado es el mismo actor: va solo el actor.
      const mismo = grupoDe(tipo)?.valor === 'ejercicios' || (actorId !== undefined && actorId === afectadoId)
      const quien = mismo ? actor : `${actor} → ${nombreDe(afectadoId)}`
      const esRM = tipo === 'ALTA_RM' || tipo === 'EDICION_RM' || tipo === 'BORRADO_RM'
      return {
        evento,
        dia: evento.fecha === undefined ? '' : fechaEnLaApi(new Date(evento.fecha)),
        quien,
        detalle: esRM && evento.detalle != null ? detalleDeRM(evento.detalle, nombresDeEjercicios) : evento.detalle,
      }
    })

    const buscado = normalizar(busqueda.trim())
    const filtrados = renglones
      .filter((renglon) => grupo === undefined || grupoDe(renglon.evento.tipo) === grupo)
      .filter((renglon) => normalizar(renglon.quien).includes(buscado))
    if (filtrados.length === 0) {
      return <Text c="dimmed">No hay eventos con ese filtro</Text>
    }

    // Del más nuevo al más viejo, como los devuelve la API, agrupados por día.
    const hoy = hoyEnLaApi()
    const dias: { dia: string; renglones: Renglon[] }[] = []
    for (const renglon of filtrados.slice(0, mostrados)) {
      const ultimo = dias.at(-1)
      if (ultimo?.dia === renglon.dia) {
        ultimo.renglones.push(renglon)
      } else {
        dias.push({ dia: renglon.dia, renglones: [renglon] })
      }
    }

    return (
      <Stack gap="md">
        {dias.map(({ dia, renglones: delDia }) => {
          const encabezado = encabezadoDe(dia, hoy)
          return (
            <Stack key={dia} gap={6}>
              <Title order={2} size="h5">
                {encabezado}
              </Title>
              <Stack gap={6} role="list" aria-label={encabezado}>
                {delDia.map((renglon) => (
                  <Fila key={renglon.evento.id} renglon={renglon} />
                ))}
              </Stack>
            </Stack>
          )
        })}
        {filtrados.length > mostrados && (
          <>
            <Text size="sm" c="dimmed">
              Mostrando {mostrados} de {filtrados.length}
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
        Auditoría
      </Title>
      <SegmentedControl
        aria-label="Grupo"
        data={[
          { value: 'todos', label: 'Todos' },
          ...GRUPOS.map(({ valor, etiqueta }) => ({ value: valor, label: etiqueta })),
        ]}
        value={grupo?.valor ?? 'todos'}
        onChange={elegirGrupo}
        fullWidth
      />
      <TextInput
        label="Buscar"
        placeholder="Nombre de la persona"
        value={busqueda}
        onChange={(evento) => {
          setBusqueda(evento.currentTarget.value)
          setMostrados(POR_VEZ)
        }}
      />
      {lista()}
    </Stack>
  )
}
