import { Alert, Button, Drawer, Group, Select, Stack, Text, TextInput } from '@mantine/core'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import { filtroEjercicios, LIMITE_EJERCICIOS, opcionConTipo, opcionEjercicio, porNombre } from '../busqueda'
import { fechaLarga, kilos } from './formatoRM'

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const DECIMAL = /^\d+([.,]\d+)?$/

/** "2026-11-12" → "12/11". */
function diaYMes(fecha: string | undefined): string {
  return fechaLarga(fecha).split('/').slice(0, 2).join('/')
}

/** 82.5 → "82,5", para precargar el peso. */
function conComa(valor: number | undefined): string {
  return valor === undefined ? '' : String(valor).replace('.', ',')
}

/** Un registro de RM del historial, con el nombre de su ejercicio. */
export interface RegistroElegido {
  id: number
  ejercicioNombre: string
  peso: number
  fecha: string
}

/** Lo que muestra el cajón: el alta (con el ejercicio ya elegido o no), la edición o el borrado. */
export type AccionRM =
  | { tipo: 'alta'; ejercicioId: string | null }
  | { tipo: 'editar'; registro: RegistroElegido }
  | { tipo: 'borrar'; registro: RegistroElegido }

interface Errores {
  ejercicio?: string
  peso?: string
  fecha?: string
}

/** Peso mayor que 0 con coma decimal y fecha no futura (decisiones 28, 54 y 79). */
function validar(ejercicioId: string | null | undefined, peso: string, fecha: string, hoy: string): Errores {
  const errores: Errores = {}
  if (ejercicioId === null) {
    errores.ejercicio = 'Elegí un ejercicio'
  }
  const texto = peso.trim()
  if (!DECIMAL.test(texto) || Number(texto.replace(',', '.')) <= 0) {
    errores.peso = 'Ingresá un peso mayor que 0 (con coma decimal)'
  }
  if (fecha === '') {
    errores.fecha = 'Elegí una fecha'
  } else if (fecha > hoy) {
    errores.fecha = 'La fecha no puede ser futura'
  }
  return errores
}

/** El ejercicio con un Select con búsqueda entre los activos del catálogo sin rmBase (decisión 80 y 155). */
function SelectorEjercicio({
  valor,
  incluirId,
  error,
  alCambiar,
}: {
  valor: string | null
  incluirId: string | null
  error: string | undefined
  alCambiar: (valor: string | null) => void
}) {
  const ejercicios = useQuery({
    queryKey: ['ejercicios'],
    queryFn: () => pedir(cliente.GET('/api/ejercicios')),
  })
  return (
    <Select
      label="Ejercicio"
      placeholder={ejercicios.isPending ? 'Cargando…' : 'Buscá un ejercicio'}
      searchable
      required
      nothingFoundMessage="No hay ejercicios con ese nombre"
      filter={filtroEjercicios}
      limit={LIMITE_EJERCICIOS}
      renderOption={opcionConTipo}
      data={(ejercicios.data ?? [])
        .filter((e) => e.rmBaseId == null || (incluirId !== null && String(e.id) === incluirId))
        .map(opcionEjercicio)
        .sort(porNombre)}
      value={valor}
      onChange={alCambiar}
      error={error ?? (ejercicios.isError ? 'No se pudo cargar el catálogo de ejercicios' : undefined)}
    />
  )
}

function Formulario({
  accion,
  hoy,
  enviando,
  alEnviar,
  alCancelar,
}: {
  accion: Extract<AccionRM, { tipo: 'alta' | 'editar' }>
  hoy: string
  enviando: boolean
  alEnviar: (datos: { ejercicioId: number; peso: number; fecha: string }) => void
  alCancelar: () => void
}) {
  const editando = accion.tipo === 'editar' ? accion.registro : null
  const [ejercicioId, setEjercicioId] = useState<string | null>(accion.tipo === 'alta' ? accion.ejercicioId : null)
  const [peso, setPeso] = useState(conComa(editando?.peso))
  const [fecha, setFecha] = useState(editando?.fecha ?? hoy)
  const [errores, setErrores] = useState<Errores>({})

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    // En la edición el ejercicio no cambia (decisión 79).
    const encontrados = validar(editando === null ? ejercicioId : undefined, peso, fecha, hoy)
    setErrores(encontrados)
    if (Object.keys(encontrados).length === 0) {
      alEnviar({ ejercicioId: Number(ejercicioId), peso: Number(peso.trim().replace(',', '.')), fecha })
    }
  }

  return (
    <form onSubmit={enviar} noValidate>
      <Stack gap="sm">
        {editando === null ? (
          <SelectorEjercicio
            valor={ejercicioId}
            incluirId={accion.tipo === 'alta' ? accion.ejercicioId : null}
            error={errores.ejercicio}
            alCambiar={setEjercicioId}
          />
        ) : (
          <Text fw={600}>{editando.ejercicioNombre}</Text>
        )}
        <TextInput
          label="Peso (kg)"
          inputMode="decimal"
          required
          value={peso}
          error={errores.peso}
          onChange={(evento) => setPeso(evento.currentTarget.value)}
        />
        {/* El selector de fecha nativo del navegador (decisión 98), nunca futura. */}
        <TextInput
          type="date"
          label="Fecha"
          required
          max={hoy}
          value={fecha}
          error={errores.fecha}
          onChange={(evento) => setFecha(evento.currentTarget.value)}
        />
        <Group grow>
          <Button variant="default" onClick={alCancelar}>
            Cancelar
          </Button>
          <Button type="submit" loading={enviando}>
            {editando === null ? 'Guardar' : 'Guardar cambios'}
          </Button>
        </Group>
      </Stack>
    </form>
  )
}

function Contenido({
  accion,
  hoy,
  jugadorId,
  alCerrar,
}: {
  accion: AccionRM
  hoy: string
  jugadorId: number
  alCerrar: () => void
}) {
  const [error, setError] = useState<string | null>(null)
  const queryClient = useQueryClient()

  // Los kilos del plan salen del RM vigente (decisión 29): cada cambio vuelve a pedir los dos.
  function alTerminar() {
    void queryClient.invalidateQueries({ queryKey: ['rm', jugadorId] })
    void queryClient.invalidateQueries({ queryKey: ['plan', jugadorId] })
    alCerrar()
  }

  function alFallar(e: Error) {
    setError(e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO)
  }

  const guardar = useMutation({
    mutationFn: ({ ejercicioId, peso, fecha }: { ejercicioId: number; peso: number; fecha: string }) =>
      accion.tipo === 'editar'
        ? pedir(
            cliente.PUT('/api/jugadores/{jugadorId}/rm/{rmId}', {
              params: { path: { jugadorId, rmId: accion.registro.id } },
              body: { peso, fecha },
            }),
          )
        : pedir(
            cliente.POST('/api/jugadores/{jugadorId}/rm', {
              params: { path: { jugadorId } },
              body: { ejercicioId, peso, fecha },
            }),
          ),
    onMutate: () => setError(null),
    onSuccess: alTerminar,
    onError: alFallar,
  })

  const borrar = useMutation({
    mutationFn: (rmId: number) =>
      pedir(cliente.DELETE('/api/jugadores/{jugadorId}/rm/{rmId}', { params: { path: { jugadorId, rmId } } })),
    onMutate: () => setError(null),
    onSuccess: alTerminar,
    onError: alFallar,
  })

  return (
    <Stack gap="sm">
      {error !== null && (
        <Alert color="red" role="alert">
          {error}
        </Alert>
      )}
      {accion.tipo === 'borrar' ? (
        <>
          <Text>
            ¿Borrar el RM de {kilos(accion.registro.peso)} del {diaYMes(accion.registro.fecha)}?
          </Text>
          <Text size="sm" c="dimmed">
            {accion.registro.ejercicioNombre}
          </Text>
          <Group grow>
            <Button variant="default" onClick={alCerrar}>
              Cancelar
            </Button>
            <Button color="red" loading={borrar.isPending} onClick={() => borrar.mutate(accion.registro.id)}>
              Sí, borrar
            </Button>
          </Group>
        </>
      ) : (
        <Formulario
          accion={accion}
          hoy={hoy}
          enviando={guardar.isPending}
          alEnviar={guardar.mutate}
          alCancelar={alCerrar}
        />
      )}
    </Stack>
  )
}

const TITULOS = { alta: 'Cargar RM', editar: 'Editar RM', borrar: 'Borrar RM' } as const

/** El cajón para cargar, editar y borrar un RM (decisiones 54, 79 y 99). */
export function CajonRM({
  accion,
  hoy,
  jugadorId,
  alCerrar,
}: {
  accion: AccionRM | null
  hoy: string
  jugadorId: number
  alCerrar: () => void
}) {
  return (
    <Drawer
      opened={accion !== null}
      onClose={alCerrar}
      position="bottom"
      // Del alto del contenido, hasta el 90 % de la pantalla (como el cajón del resultado).
      styles={{ content: { flex: '0 0 auto', width: '100%', height: 'auto', maxHeight: '90dvh' } }}
      title={accion === null ? '' : TITULOS[accion.tipo]}
    >
      {accion !== null && (
        // Cada acción arranca con su propio estado (campos y error).
        <Contenido
          key={accion.tipo === 'alta' ? `alta-${accion.ejercicioId}` : `${accion.tipo}-${accion.registro.id}`}
          accion={accion}
          hoy={hoy}
          jugadorId={jugadorId}
          alCerrar={alCerrar}
        />
      )}
    </Drawer>
  )
}
