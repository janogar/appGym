import { Alert, Anchor, Button, Checkbox, Drawer, Group, Loader, Stack, Text, TextInput } from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { hoyEnLaApi } from '../fechas'

type Jugador = components['schemas']['UsuarioResponse']
type Plantilla = components['schemas']['PlantillaResponse']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
// Con más jugadores activos que esto, arriba de la lista va un buscador.
const SIN_BUSCADOR = 10
const DIAS_DE_LA_SEMANA = ['domingo', 'lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado']

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

function nombreDe(jugador: Jugador): string {
  return [jugador.nombre, jugador.apellido].filter(Boolean).join(' ')
}

/** Sin mayúsculas ni tildes, para el buscador. */
function normalizar(texto: string): string {
  return texto.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase()
}

function jugadores(cantidad: number): string {
  return cantidad === 1 ? '1 jugador' : `${cantidad} jugadores`
}

function semanas(cantidad: number): string {
  return cantidad === 1 ? '1 semana' : `${cantidad} semanas`
}

// Las fechas "2026-12-07" se manejan como días en UTC: así sumar días no depende de la zona del celular.
function aDia(fecha: string): Date {
  return new Date(`${fecha}T00:00:00Z`)
}

function sumarDias(fecha: string, dias: number): string {
  const dia = aDia(fecha)
  dia.setUTCDate(dia.getUTCDate() + dias)
  return dia.toISOString().slice(0, 10)
}

/** El próximo lunes según "hoy" en la zona de la API; si hoy es lunes, hoy. */
function proximoLunes(hoy: string): string {
  return sumarDias(hoy, (8 - aDia(hoy).getUTCDay()) % 7)
}

/** "2026-12-07" → "lunes 7/12". */
function diaConNombre(fecha: string): string {
  const dia = aDia(fecha)
  return `${DIAS_DE_LA_SEMANA[dia.getUTCDay()]} ${dia.getUTCDate()}/${dia.getUTCMonth() + 1}`
}

/** "Del lunes 7/12 al domingo 3/1 (4 semanas)": del inicio a inicio + semanas × 7 − 1. */
function rango(inicio: string, cantidad: number): string {
  const fin = sumarDias(inicio, cantidad * 7 - 1)
  return `Del ${diaConNombre(inicio)} al ${diaConNombre(fin)} (${semanas(cantidad)})`
}

/** El contenido del cajón, con la plantilla y los jugadores ya pedidos. */
function Formulario({
  plantilla,
  activos,
  alCerrar,
}: {
  plantilla: Plantilla
  activos: Jugador[]
  alCerrar: () => void
}) {
  const queryClient = useQueryClient()
  const hoy = hoyEnLaApi()
  const [elegidos, setElegidos] = useState<Set<number>>(new Set())
  const [busqueda, setBusqueda] = useState('')
  const [fecha, setFecha] = useState(() => proximoLunes(hoy))
  const [error, setError] = useState<string | null>(null)

  const nombre = plantilla.nombre ?? ''
  const cantidadSemanas = plantilla.semanas?.length ?? 0
  const vacia = (plantilla.semanas ?? []).every((semana) => (semana.dias ?? []).length === 0)

  const asignar = useMutation({
    mutationFn: (body: { jugadorIds: number[]; fechaInicio: string }) =>
      pedir(cliente.POST('/api/plantillas/{id}/asignaciones', { params: { path: { id: plantilla.id ?? 0 } }, body })),
    onMutate: () => setError(null),
    onSuccess: (_planes, body) => {
      notifications.show({ color: 'green', message: `Asignaste ${nombre} a ${jugadores(body.jugadorIds.length)}` })
      for (const id of body.jugadorIds) {
        void queryClient.invalidateQueries({ queryKey: ['plan', id] })
        void queryClient.invalidateQueries({ queryKey: ['planes', id] })
      }
      alCerrar()
    },
    // Es todo o nada (decisión 72): con cualquier error no se asignó a ninguno.
    onError: (e) => setError(mensajeDeError(e)),
  })

  if (activos.length === 0) {
    return (
      <Stack gap="sm">
        <Text>No tenés jugadores activos</Text>
        <Anchor component={Link} to="/jugadores">
          Ir a jugadores
        </Anchor>
      </Stack>
    )
  }

  const texto = normalizar(busqueda.trim())
  const visibles = activos.filter((jugador) => normalizar(nombreDe(jugador)).includes(texto))
  const todos = elegidos.size === activos.length

  function cambiar(id: number, marcado: boolean) {
    const nuevos = new Set(elegidos)
    if (marcado) {
      nuevos.add(id)
    } else {
      nuevos.delete(id)
    }
    setElegidos(nuevos)
  }

  return (
    <Stack gap="sm">
      {error !== null && (
        <Alert color="red" role="alert">
          {error}
        </Alert>
      )}
      <Checkbox
        label="Todos"
        checked={todos}
        indeterminate={elegidos.size > 0 && !todos}
        onChange={(evento) =>
          setElegidos(evento.currentTarget.checked ? new Set(activos.map((jugador) => jugador.id ?? 0)) : new Set())
        }
      />
      {activos.length > SIN_BUSCADOR && (
        <TextInput
          aria-label="Buscar jugador"
          placeholder="Buscar"
          value={busqueda}
          onChange={(evento) => setBusqueda(evento.currentTarget.value)}
        />
      )}
      <Stack gap="xs" role="group" aria-label="Jugadores">
        {visibles.map((jugador) => (
          <Checkbox
            key={jugador.id}
            label={nombreDe(jugador)}
            checked={elegidos.has(jugador.id ?? 0)}
            onChange={(evento) => cambiar(jugador.id ?? 0, evento.currentTarget.checked)}
          />
        ))}
        {visibles.length === 0 && <Text c="dimmed">Ningún jugador coincide con la búsqueda</Text>}
      </Stack>
      <TextInput
        type="date"
        label="Fecha de inicio"
        value={fecha}
        onChange={(evento) => setFecha(evento.currentTarget.value)}
      />
      {fecha !== '' && fecha < hoy && (
        <Alert color="yellow">La fecha es pasada: los días anteriores a hoy van a quedar como vencidos</Alert>
      )}
      {fecha !== '' && cantidadSemanas > 0 && (
        <Text size="sm" c="dimmed">
          {rango(fecha, cantidadSemanas)}
        </Text>
      )}
      <Text size="sm">Si alguno ya tiene un plan activo, se reemplaza por este; el anterior se conserva en su historial</Text>
      {vacia && (
        <Text size="sm" c="red">
          La plantilla está vacía
        </Text>
      )}
      {/* "Asignar a N jugadores" no entra en la mitad de un celular: se lleva el ancho que sobra. */}
      <Group wrap="nowrap">
        <Button variant="default" onClick={alCerrar}>
          Cancelar
        </Button>
        <Button
          style={{ flex: 1 }}
          disabled={vacia || elegidos.size === 0 || fecha === ''}
          loading={asignar.isPending}
          onClick={() =>
            asignar.mutate({
              // En el orden de la lista, que es el de la API.
              jugadorIds: activos.map((jugador) => jugador.id ?? 0).filter((id) => elegidos.has(id)),
              fechaInicio: fecha,
            })
          }
        >
          Asignar a {jugadores(elegidos.size)}
        </Button>
      </Group>
    </Stack>
  )
}

/** Pide la plantilla (para sus semanas y días) y los jugadores del entrenador. */
function Contenido({ plantillaId, alCerrar }: { plantillaId: number; alCerrar: () => void }) {
  const plantilla = useQuery({
    queryKey: ['plantilla', plantillaId],
    queryFn: () => pedir(cliente.GET('/api/plantillas/{id}', { params: { path: { id: plantillaId } } })),
  })
  const lista = useQuery({
    queryKey: ['jugadores'],
    queryFn: () => pedir(cliente.GET('/api/jugadores')),
  })

  if (plantilla.isError || lista.isError) {
    return (
      <Alert color="red" role="alert">
        {mensajeDeError((plantilla.error ?? lista.error) as Error)}
      </Alert>
    )
  }
  if (plantilla.isPending || lista.isPending) {
    return <Loader aria-label="Cargando" />
  }
  return (
    <Formulario
      plantilla={plantilla.data}
      activos={lista.data.filter((jugador) => jugador.activo)}
      alCerrar={alCerrar}
    />
  )
}

/** El cajón de asignar una plantilla a jugadores activos, con fecha de inicio (decisión 106). */
export function AsignarPlantilla({ plantillaId, alCerrar }: { plantillaId: number | null; alCerrar: () => void }) {
  return (
    <Drawer
      opened={plantillaId !== null}
      onClose={alCerrar}
      position="bottom"
      // Del alto del contenido, hasta el 90 % de la pantalla (como los otros cajones).
      styles={{ content: { flex: '0 0 auto', width: '100%', height: 'auto', maxHeight: '90dvh' } }}
      title="Asignar plantilla"
    >
      {plantillaId !== null && <Contenido plantillaId={plantillaId} alCerrar={alCerrar} />}
    </Drawer>
  )
}
