import { Alert, Badge, Card, Group, Loader, Menu, Select, Stack, Switch, Text, Title } from '@mantine/core'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { useSesion } from '../sesion/contexto'
import { MenuAcciones } from './EditorPlantilla'
import { nombreDeUsuario, useEntrenadores } from './entrenadores'
import { diaYMes, semanas } from './formatoPlantillas'
import { PasarPlantilla } from './PasarPlantilla'
import { Plantillas } from './Plantillas'

type Resumen = components['schemas']['PlantillaResumenResponse']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

/** La tarjeta lleva a la lectura; el menú "⋯" (solo en una inactiva) queda fuera del link. */
function Tarjeta({
  plantilla,
  entrenador,
  alPasar,
}: {
  plantilla: Resumen
  entrenador: string
  alPasar: () => void
}) {
  const nombre = plantilla.nombre ?? ''
  const inactiva = plantilla.activa === false
  return (
    <Card withBorder padding="sm" role="listitem" aria-label={nombre}>
      <Group justify="space-between" wrap="nowrap" gap="xs" align="flex-start">
        <Link
          to={`/plantillas/${plantilla.id}`}
          style={{ flex: 1, minWidth: 0, color: 'inherit', textDecoration: 'none' }}
        >
          <Group gap="xs">
            <Text fw={500} style={{ overflowWrap: 'anywhere' }}>
              {nombre}
            </Text>
            {inactiva && (
              <Badge color="gray" variant="light">
                Inactiva
              </Badge>
            )}
          </Group>
          <Text size="sm">de {entrenador}</Text>
          <Text size="sm" c="dimmed">
            {semanas(plantilla.cantidadSemanas ?? 0)} · Creada el {diaYMes(plantilla.creadaEn)}
          </Text>
        </Link>
        {inactiva && (
          <MenuAcciones etiqueta={`Acciones de ${nombre}`}>
            <Menu.Item onClick={alPasar}>Pasar a otro entrenador</Menu.Item>
          </MenuAcciones>
        )}
      </Group>
    </Card>
  )
}

/**
 * Las plantillas de todos los entrenadores para el ADMIN (decisión 111): filtradas por
 * entrenador (en ?entrenador=) y por inactivas, con las inactivas primero.
 */
export function PlantillasAdmin() {
  const plantillas = useQuery({
    queryKey: ['plantillas'],
    queryFn: () => pedir(cliente.GET('/api/plantillas')),
  })
  const entrenadores = useEntrenadores()
  const [parametros, setParametros] = useSearchParams()
  const [soloInactivas, setSoloInactivas] = useState(false)
  const [pasando, setPasando] = useState<Resumen | null>(null)

  const filtroEntrenador = parametros.get('entrenador')
  const nombres = new Map((entrenadores.data ?? []).map((entrenador) => [entrenador.id, nombreDeUsuario(entrenador)]))

  function cambiarEntrenador(valor: string | null) {
    setParametros(
      (actuales) => {
        const nuevos = new URLSearchParams(actuales)
        if (valor === null) {
          nuevos.delete('entrenador')
        } else {
          nuevos.set('entrenador', valor)
        }
        return nuevos
      },
      { replace: true },
    )
  }

  function lista() {
    if (plantillas.isPending) {
      return <Loader aria-label="Cargando" />
    }
    if (plantillas.isError) {
      return (
        <Alert color="red" role="alert">
          {mensajeDeError(plantillas.error)}
        </Alert>
      )
    }
    if (plantillas.data.length === 0) {
      return <Text c="dimmed">Todavía no hay plantillas</Text>
    }
    // Las inactivas primero; dentro de cada grupo, el orden de la API (de la más nueva a la más vieja).
    const visibles = plantillas.data
      .filter((plantilla) => filtroEntrenador === null || String(plantilla.entrenadorId) === filtroEntrenador)
      .filter((plantilla) => !soloInactivas || plantilla.activa === false)
      .sort((a, b) => Number(a.activa !== false) - Number(b.activa !== false))
    if (visibles.length === 0) {
      return <Text c="dimmed">No hay plantillas con esos filtros</Text>
    }
    return (
      <Stack gap="xs" role="list" aria-label="Plantillas">
        {visibles.map((plantilla) => (
          <Tarjeta
            key={plantilla.id}
            plantilla={plantilla}
            entrenador={nombres.get(plantilla.entrenadorId) ?? '…'}
            alPasar={() => setPasando(plantilla)}
          />
        ))}
      </Stack>
    )
  }

  return (
    <Stack>
      <Title order={1} size="h2">
        Plantillas
      </Title>
      <Select
        label="Entrenador"
        placeholder="Todos"
        clearable
        clearButtonProps={{ 'aria-label': 'Quitar el filtro' }}
        searchable
        data={(entrenadores.data ?? []).map((entrenador) => ({
          value: String(entrenador.id),
          label: `${nombreDeUsuario(entrenador)}${entrenador.activo === false ? ' (dado de baja)' : ''}`,
        }))}
        value={filtroEntrenador}
        onChange={cambiarEntrenador}
      />
      <Switch
        label="Solo inactivas"
        checked={soloInactivas}
        onChange={(evento) => setSoloInactivas(evento.currentTarget.checked)}
      />
      {lista()}
      <PasarPlantilla plantilla={pasando} alCerrar={() => setPasando(null)} />
    </Stack>
  )
}

/** /plantillas: la lista del entrenador o la del ADMIN. */
export function PlantillasSegunRol() {
  const { sesion } = useSesion()
  if (sesion.estado !== 'con-sesion') {
    return null
  }
  return sesion.usuario.rol === 'ADMIN' ? <PlantillasAdmin /> : <Plantillas />
}
