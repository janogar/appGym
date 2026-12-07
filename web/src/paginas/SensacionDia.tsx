import { Alert, Anchor, Button, Card, Chip, Group, SimpleGrid, Stack, Text, Title } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'

type SensacionDiaPlan = components['schemas']['PlanAsignadoResponseSensacionDia']
type SensacionRequest = components['schemas']['SensacionDiaRequest']
export type Zona = NonNullable<SensacionRequest['zonas']>[number]

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const ESCALA_5 = [1, 2, 3, 4, 5] as const
const ESCALA_10 = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10] as const

/** Las zonas, en el orden fijo en que se muestran y se mandan. */
export const ZONAS: readonly { valor: Zona; etiqueta: string }[] = [
  { valor: 'CUELLO', etiqueta: 'Cuello' },
  { valor: 'HOMBRO', etiqueta: 'Hombro' },
  { valor: 'CODO', etiqueta: 'Codo' },
  { valor: 'MUNECA', etiqueta: 'Muñeca' },
  { valor: 'ESPALDA_ALTA', etiqueta: 'Espalda alta' },
  { valor: 'ESPALDA_BAJA', etiqueta: 'Espalda baja' },
  { valor: 'CADERA', etiqueta: 'Cadera' },
  { valor: 'RODILLA', etiqueta: 'Rodilla' },
  { valor: 'TOBILLO', etiqueta: 'Tobillo' },
  { valor: 'OTRA', etiqueta: 'Otra' },
]

interface Pregunta {
  campo: 'cansancio' | 'esfuerzo' | 'dolor'
  etiqueta: string
  extremos: string
  escala: readonly number[]
}

const PREGUNTAS: readonly Pregunta[] = [
  { campo: 'cansancio', etiqueta: 'Cansancio', extremos: '1 nada · 5 mucho', escala: ESCALA_5 },
  { campo: 'esfuerzo', etiqueta: 'Esfuerzo', extremos: '1 muy fácil · 10 máximo', escala: ESCALA_10 },
  { campo: 'dolor', etiqueta: 'Dolor', extremos: '1 nada · 5 mucho', escala: ESCALA_5 },
]

interface Valores {
  cansancio: number | null
  esfuerzo: number | null
  dolor: number | null
  zonas: Zona[]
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
  alEnviar: (cuerpo: SensacionRequest) => void
  alCancelar?: () => void
}) {
  const [valores, setValores] = useState<Valores>(inicial)
  const [errorValidacion, setErrorValidacion] = useState<string | null>(null)

  function elegir(campo: Pregunta['campo'], valor: number) {
    setValores((anteriores) => ({
      ...anteriores,
      [campo]: valor,
      zonas: campo === 'dolor' && valor === 1 ? [] : anteriores.zonas,
    }))
  }

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (valores.cansancio === null || valores.esfuerzo === null || valores.dolor === null) {
      setErrorValidacion('Elegí cansancio, esfuerzo y dolor')
      return
    }
    setErrorValidacion(null)
    const zonas = valores.dolor === 1 ? [] : ZONAS.map((z) => z.valor).filter((z) => valores.zonas.includes(z))
    alEnviar({ cansancio: valores.cansancio, esfuerzo: valores.esfuerzo, dolor: valores.dolor, zonas })
  }

  return (
    <form onSubmit={enviar} noValidate>
      <Stack gap="xs">
        {PREGUNTAS.map(({ campo, etiqueta, extremos, escala }) => (
          <Stack key={campo} gap={4}>
            <Group justify="space-between" gap="xs">
              <Text size="sm" fw={500}>
                {etiqueta}
              </Text>
              <Text size="xs" c="dimmed">
                {extremos}
              </Text>
            </Group>
            <SimpleGrid cols={5} spacing="xs" role="group" aria-label={etiqueta}>
              {escala.map((valor) => {
                const elegido = valores[campo] === valor
                return (
                  <Button
                    key={valor}
                    type="button"
                    size="xs"
                    variant={elegido ? 'filled' : 'default'}
                    aria-pressed={elegido}
                    onClick={() => elegir(campo, valor)}
                  >
                    {valor}
                  </Button>
                )
              })}
            </SimpleGrid>
          </Stack>
        ))}
        {valores.dolor !== null && valores.dolor > 1 && (
          <Stack gap={4}>
            <Text size="sm" fw={500}>
              ¿Dónde te dolió?
            </Text>
            <div role="group" aria-label="Zonas">
              <Chip.Group
                multiple
                value={valores.zonas}
                onChange={(zonas) => setValores((anteriores) => ({ ...anteriores, zonas: zonas as Zona[] }))}
              >
                <Group gap="xs">
                  {ZONAS.map(({ valor, etiqueta }) => (
                    <Chip key={valor} value={valor} size="xs">
                      {etiqueta}
                    </Chip>
                  ))}
                </Group>
              </Chip.Group>
            </div>
          </Stack>
        )}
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

function Resumen({ sensacion, editadoEl }: { sensacion: SensacionDiaPlan; editadoEl: string | null }) {
  const zonas = ZONAS.filter((z) => sensacion.zonas?.includes(z.valor)).map((z) => z.etiqueta.toLowerCase())
  return (
    <div>
      <Text size="sm">
        Cansancio {sensacion.cansancio}/5 · Esfuerzo {sensacion.esfuerzo}/10 · Dolor {sensacion.dolor}/5
        {zonas.length > 0 && ` · ${zonas.join(', ')}`}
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

/**
 * Cómo terminó el día ("¿Cómo terminaste?") abajo de los ejercicios: cansancio, esfuerzo, dolor y
 * zonas con dolor. Sin nota propia, el texto va al comentario del día; la lectura se conserva con
 * la función apagada (decisión 160).
 */
export function SensacionDia({
  jugadorId,
  planId,
  diaId,
  sensacion,
  usaRpe,
  soloLectura,
  esFuturo,
  destacada,
  editadoEl,
  idComentario,
}: {
  jugadorId: number
  planId: number
  diaId: number
  sensacion: SensacionDiaPlan | null
  usaRpe: boolean
  soloLectura: boolean
  esFuturo: boolean
  destacada: boolean
  editadoEl: string | null
  idComentario: string
}) {
  const [modo, setModo] = useState<Modo>('ver')
  const [error, setError] = useState<string | null>(null)
  const queryClient = useQueryClient()
  const ruta = '/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/sensacion' as const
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
    mutationFn: (body: SensacionRequest) =>
      pedir(
        sensacion === null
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

  if (esFuturo) {
    return null
  }

  if (soloLectura) {
    if (sensacion === null && !usaRpe) {
      return null
    }
    return (
      <Card withBorder padding="sm" component="section" aria-label="Cómo terminó">
        <Stack gap="xs">
          <Title order={3} size="h4">
            Cómo terminó
          </Title>
          {sensacion === null ? (
            <Text size="sm" c="dimmed">
              Sin cargar
            </Text>
          ) : (
            <Resumen sensacion={sensacion} editadoEl={editadoEl} />
          )}
        </Stack>
      </Card>
    )
  }

  if (!usaRpe && sensacion === null) {
    return null
  }

  function escribirleAlEntrenador() {
    document.getElementById(idComentario)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }

  function cuerpoJugador() {
    if (!usaRpe && sensacion !== null) {
      return (
        <Stack gap="xs">
          <Text size="sm" c="dimmed">
            Función desactivada · solo lectura
          </Text>
          <Resumen sensacion={sensacion} editadoEl={editadoEl} />
        </Stack>
      )
    }
    if (sensacion === null) {
      return (
        <Formulario
          inicial={{ cansancio: null, esfuerzo: null, dolor: null, zonas: [] }}
          textoDelBoton="Guardar"
          enviando={guardar.isPending}
          alEnviar={guardar.mutate}
        />
      )
    }
    if (modo === 'editar') {
      return (
        <Formulario
          inicial={{
            cansancio: sensacion.cansancio ?? null,
            esfuerzo: sensacion.esfuerzo ?? null,
            dolor: sensacion.dolor ?? null,
            zonas: sensacion.zonas ?? [],
          }}
          textoDelBoton="Guardar cambios"
          enviando={guardar.isPending}
          alEnviar={guardar.mutate}
          alCancelar={() => setModo('ver')}
        />
      )
    }
    return (
      <Stack gap="xs">
        <Resumen sensacion={sensacion} editadoEl={editadoEl} />
        {modo === 'confirmar-borrado' ? (
          <>
            <Text size="sm">¿Borrar cómo terminaste?</Text>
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
              Cambiar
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
    <Card
      withBorder
      padding="sm"
      component="section"
      aria-label="¿Cómo terminaste?"
      id={`sensacion-dia-${diaId}`}
      style={destacada ? { borderColor: 'var(--mantine-color-teal-6)', borderWidth: 2 } : undefined}
    >
      <Stack gap="xs">
        <Title order={3} size="h4">
          {destacada ? '¡Día completo! ¿Cómo terminaste?' : '¿Cómo terminaste?'}
        </Title>
        {error !== null && (
          <Alert color="red" role="alert">
            {error}
          </Alert>
        )}
        {cuerpoJugador()}
        {usaRpe && (
          <Anchor component="button" type="button" size="sm" onClick={escribirleAlEntrenador}>
            Escribirle al entrenador
          </Anchor>
        )}
      </Stack>
    </Card>
  )
}
