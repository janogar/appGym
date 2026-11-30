import { Alert, Button, Card, Group, Stack, Text, Title } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'

type EstadoDiaPlan = components['schemas']['PlanAsignadoResponseEstadoDia']
type EstadoRequest = components['schemas']['EstadoDiaRequest']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const ESCALA = [1, 2, 3, 4, 5] as const

interface Pregunta {
  campo: keyof EstadoRequest
  etiqueta: string
  extremos: string
}

const PREGUNTAS: readonly Pregunta[] = [
  { campo: 'sueno', etiqueta: 'Sueño', extremos: '1 muy malo · 5 excelente' },
  { campo: 'fatiga', etiqueta: 'Fatiga', extremos: '1 nada · 5 mucha' },
  { campo: 'dolor', etiqueta: 'Dolor', extremos: '1 nada · 5 mucho' },
]

interface Valores {
  sueno: number | null
  fatiga: number | null
  dolor: number | null
}

function Formulario({
  inicial,
  textoDelBoton,
  enviando,
  alEnviar,
  alCancelar,
}: {
  inicial: Valores
  textoDelBoton: string
  enviando: boolean
  alEnviar: (cuerpo: EstadoRequest) => void
  alCancelar?: () => void
}) {
  const [valores, setValores] = useState<Valores>(inicial)
  const [errorValidacion, setErrorValidacion] = useState<string | null>(null)

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (valores.sueno === null || valores.fatiga === null || valores.dolor === null) {
      setErrorValidacion('Elegí un valor de 1 a 5 en sueño, fatiga y dolor')
      return
    }
    setErrorValidacion(null)
    alEnviar({ sueno: valores.sueno, fatiga: valores.fatiga, dolor: valores.dolor })
  }

  return (
    <form onSubmit={enviar} noValidate>
      <Stack gap="xs">
        {PREGUNTAS.map(({ campo, etiqueta, extremos }) => (
          <Stack key={campo} gap={4}>
            <Group justify="space-between" gap="xs">
              <Text size="sm" fw={500}>
                {etiqueta}
              </Text>
              <Text size="xs" c="dimmed">
                {extremos}
              </Text>
            </Group>
            <Group gap="xs" grow role="group" aria-label={etiqueta}>
              {ESCALA.map((valor) => {
                const elegido = valores[campo] === valor
                return (
                  <Button
                    key={valor}
                    type="button"
                    size="xs"
                    variant={elegido ? 'filled' : 'default'}
                    aria-pressed={elegido}
                    onClick={() => setValores((anteriores) => ({ ...anteriores, [campo]: valor }))}
                  >
                    {valor}
                  </Button>
                )
              })}
            </Group>
          </Stack>
        ))}
        {errorValidacion !== null && (
          <Text size="sm" c="red" role="alert">
            {errorValidacion}
          </Text>
        )}
        <Group grow mt={4}>
          {alCancelar && (
            <Button variant="default" size="xs" onClick={alCancelar}>
              Cancelar
            </Button>
          )}
          <Button type="submit" size="xs" loading={enviando}>
            {textoDelBoton}
          </Button>
        </Group>
      </Stack>
    </form>
  )
}

function Resumen({ estado, editadoEl }: { estado: EstadoDiaPlan; editadoEl: string | null }) {
  return (
    <div>
      <Text size="sm">
        Sueño {estado.sueno}/5 · Fatiga {estado.fatiga}/5 · Dolor {estado.dolor}/5
      </Text>
      {editadoEl !== null && (
        <Text size="xs" c="dimmed">
          Editado el {editadoEl}
        </Text>
      )}
    </div>
  )
}

type Modo = 'ver' | 'editar' | 'confirmar-borrado'

/** Estado previo del jugador ("¿Cómo llegás hoy?") arriba de los ejercicios del día (decisión 128). */
export function EstadoDia({
  jugadorId,
  planId,
  diaId,
  estado,
  usaRpe,
  soloLectura,
  esFuturo,
  editadoEl,
}: {
  jugadorId: number
  planId: number
  diaId: number
  estado: EstadoDiaPlan | null
  usaRpe: boolean
  soloLectura: boolean
  esFuturo: boolean
  editadoEl: string | null
}) {
  const [modo, setModo] = useState<Modo>('ver')
  const [error, setError] = useState<string | null>(null)
  const queryClient = useQueryClient()
  const ruta = '/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/estado' as const
  const params = { path: { jugadorId, planId, diaId } }

  function volverAPedirElPlan() {
    return queryClient.invalidateQueries({ queryKey: ['plan', jugadorId] })
  }

  async function alTerminarBien() {
    await volverAPedirElPlan()
    setModo('ver')
  }

  function alFallar(e: Error) {
    setError(e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO)
    void volverAPedirElPlan()
  }

  const guardar = useMutation({
    mutationFn: (body: EstadoRequest) =>
      pedir(
        estado === null
          ? cliente.POST(ruta, { params, body })
          : cliente.PUT(ruta, { params, body }),
      ),
    onMutate: () => setError(null),
    onSuccess: alTerminarBien,
    onError: alFallar,
  })

  const borrar = useMutation({
    mutationFn: () => cliente.DELETE(ruta, { params }),
    onMutate: () => setError(null),
    onSuccess: alTerminarBien,
    onError: alFallar,
  })

  if (soloLectura) {
    if (estado === null && !usaRpe) {
      return null
    }
    return (
      <Card withBorder padding="sm" component="section" aria-label="Cómo llegó">
        <Stack gap="xs">
          <Title order={3} size="h4">
            Cómo llegó
          </Title>
          {estado === null ? (
            <Text size="sm" c="dimmed">
              Sin cargar
            </Text>
          ) : (
            <Resumen estado={estado} editadoEl={editadoEl} />
          )}
        </Stack>
      </Card>
    )
  }

  if (!usaRpe && estado === null) {
    return null
  }

  function cuerpoJugador() {
    if (!usaRpe && estado !== null) {
      return (
        <Stack gap="xs">
          <Text size="sm" c="dimmed">
            Función desactivada · solo lectura
          </Text>
          <Resumen estado={estado} editadoEl={editadoEl} />
        </Stack>
      )
    }
    if (estado === null) {
      if (esFuturo) {
        return (
          <Text size="sm" c="dimmed">
            Vas a poder cargar cómo llegás ese día
          </Text>
        )
      }
      return (
        <Formulario
          inicial={{ sueno: null, fatiga: null, dolor: null }}
          textoDelBoton="Guardar"
          enviando={guardar.isPending}
          alEnviar={guardar.mutate}
        />
      )
    }
    if (modo === 'editar') {
      return (
        <Formulario
          inicial={{ sueno: estado.sueno ?? null, fatiga: estado.fatiga ?? null, dolor: estado.dolor ?? null }}
          textoDelBoton="Guardar cambios"
          enviando={guardar.isPending}
          alEnviar={guardar.mutate}
          alCancelar={() => setModo('ver')}
        />
      )
    }
    return (
      <Stack gap="xs">
        <Resumen estado={estado} editadoEl={editadoEl} />
        {modo === 'confirmar-borrado' ? (
          <>
            <Text size="sm">¿Borrar cómo llegás?</Text>
            <Group grow>
              <Button variant="default" size="xs" onClick={() => setModo('ver')}>
                Cancelar
              </Button>
              <Button color="red" size="xs" loading={borrar.isPending} onClick={() => borrar.mutate()}>
                Sí, borrar
              </Button>
            </Group>
          </>
        ) : (
          <Group gap="xs">
            <Button variant="default" size="xs" onClick={() => setModo('editar')}>
              Editar
            </Button>
            <Button variant="default" size="xs" onClick={() => setModo('confirmar-borrado')}>
              Borrar
            </Button>
          </Group>
        )}
      </Stack>
    )
  }

  return (
    <Card withBorder padding="sm" component="section" aria-label="¿Cómo llegás hoy?">
      <Stack gap="xs">
        <Title order={3} size="h4">
          ¿Cómo llegás hoy?
        </Title>
        {error !== null && (
          <Alert color="red" role="alert">
            {error}
          </Alert>
        )}
        {cuerpoJugador()}
      </Stack>
    </Card>
  )
}
