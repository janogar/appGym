import { Alert, Button, Card, Drawer, Group, Loader, Menu, Stack, Text, TextInput, Title } from '@mantine/core'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { Link, useNavigate } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { fechaEnLaApi } from '../fechas'
import { AsignarPlantilla } from './AsignarPlantilla'
import { MenuAcciones } from './EditorPlantilla'

type Resumen = components['schemas']['PlantillaResumenResponse']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

/** "2026-11-29T15:00:00Z" → "29/11", el día en la zona de la API. */
function diaYMes(instante: string | undefined): string {
  if (instante === undefined) {
    return ''
  }
  const [, mes, dia] = fechaEnLaApi(new Date(instante)).split('-').map(Number)
  return `${dia}/${mes}`
}

function semanas(cantidad: number): string {
  return cantidad === 1 ? '1 semana' : `${cantidad} semanas`
}

/** El cajón del alta: solo el nombre; la plantilla nace con una semana vacía. */
function NuevaPlantilla({ alCerrar }: { alCerrar: () => void }) {
  const queryClient = useQueryClient()
  const navegar = useNavigate()
  const [nombre, setNombre] = useState('')
  const [errorNombre, setErrorNombre] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  const crear = useMutation({
    mutationFn: (texto: string) =>
      pedir(cliente.POST('/api/plantillas', { body: { nombre: texto, semanas: [{ dias: [] }] } })),
    onMutate: () => setError(null),
    onSuccess: (plantilla) => {
      // La respuesta es la plantilla completa: el editor la muestra sin volver a pedirla.
      queryClient.setQueryData(['plantilla', plantilla.id], plantilla)
      void queryClient.invalidateQueries({ queryKey: ['plantillas'] })
      void navegar(`/plantillas/${plantilla.id}`)
    },
    onError: (e) => setError(mensajeDeError(e)),
  })

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (nombre.trim() === '') {
      setErrorNombre('Ingresá el nombre')
      return
    }
    setErrorNombre(null)
    crear.mutate(nombre.trim())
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
          error={errorNombre}
          onChange={(evento) => setNombre(evento.currentTarget.value)}
        />
        <Group grow>
          <Button variant="default" onClick={alCerrar}>
            Cancelar
          </Button>
          <Button type="submit" loading={crear.isPending}>
            Crear
          </Button>
        </Group>
      </Stack>
    </form>
  )
}

/** La tarjeta lleva al editor; el menú "⋯" queda fuera del link. */
function Tarjeta({ plantilla, alAsignar }: { plantilla: Resumen; alAsignar: () => void }) {
  const nombre = plantilla.nombre ?? ''
  return (
    <Card withBorder padding="sm" role="listitem" aria-label={nombre}>
      <Group justify="space-between" wrap="nowrap" gap="xs" align="flex-start">
        <Link
          to={`/plantillas/${plantilla.id}`}
          style={{ flex: 1, minWidth: 0, color: 'inherit', textDecoration: 'none' }}
        >
          <Text fw={500} style={{ overflowWrap: 'anywhere' }}>
            {nombre}
          </Text>
          <Text size="sm" c="dimmed">
            {semanas(plantilla.cantidadSemanas ?? 0)} · Creada el {diaYMes(plantilla.creadaEn)}
          </Text>
        </Link>
        <MenuAcciones etiqueta={`Acciones de ${nombre}`}>
          <Menu.Item onClick={alAsignar}>Asignar</Menu.Item>
        </MenuAcciones>
      </Group>
    </Card>
  )
}

/** Las plantillas del entrenador, en el orden de la API, y el alta (decisión 105). */
export function Plantillas() {
  const plantillas = useQuery({
    queryKey: ['plantillas'],
    queryFn: () => pedir(cliente.GET('/api/plantillas')),
  })
  const [creando, setCreando] = useState(false)
  const [asignando, setAsignando] = useState<number | null>(null)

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
      return <Text c="dimmed">Todavía no tenés plantillas</Text>
    }
    return (
      <Stack gap="xs" role="list" aria-label="Plantillas">
        {plantillas.data.map((plantilla) => (
          <Tarjeta key={plantilla.id} plantilla={plantilla} alAsignar={() => setAsignando(plantilla.id ?? null)} />
        ))}
      </Stack>
    )
  }

  return (
    <Stack>
      <Title order={1} size="h2">
        Plantillas
      </Title>
      <Group>
        <Button onClick={() => setCreando(true)}>Nueva plantilla</Button>
      </Group>
      {lista()}
      <Drawer
        opened={creando}
        onClose={() => setCreando(false)}
        position="bottom"
        // Del alto del contenido, hasta el 90 % de la pantalla (como los otros cajones).
        styles={{ content: { flex: '0 0 auto', width: '100%', height: 'auto', maxHeight: '90dvh' } }}
        title="Nueva plantilla"
      >
        {creando && <NuevaPlantilla alCerrar={() => setCreando(false)} />}
      </Drawer>
      <AsignarPlantilla plantillaId={asignando} alCerrar={() => setAsignando(null)} />
    </Stack>
  )
}
