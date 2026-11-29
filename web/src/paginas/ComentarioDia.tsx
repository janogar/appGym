import { Alert, Button, Group, Stack, Text, Textarea, Title } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'

type Comentario = components['schemas']['PlanAsignadoResponseComentario']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const MAXIMO = 1000

function Editor({
  inicial,
  textoDelBoton,
  enviando,
  alEnviar,
  alCancelar,
}: {
  inicial: string
  textoDelBoton: string
  enviando: boolean
  alEnviar: (texto: string) => void
  alCancelar?: () => void
}) {
  const [texto, setTexto] = useState(inicial)
  const [error, setError] = useState<string | null>(null)

  // De 1 a 1000 caracteres y no en blanco, como la API (decisión 77).
  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (texto.trim() === '') {
      setError('Escribí un comentario')
    } else if (texto.length > MAXIMO) {
      setError(`El comentario puede tener hasta ${MAXIMO} caracteres`)
    } else {
      setError(null)
      alEnviar(texto)
    }
  }

  return (
    <form onSubmit={enviar} noValidate>
      <Stack gap="sm">
        <Textarea
          aria-label="Comentario"
          rows={4}
          value={texto}
          error={error}
          description={`${texto.length}/${MAXIMO}`}
          inputWrapperOrder={['label', 'input', 'description', 'error']}
          onChange={(evento) => setTexto(evento.currentTarget.value)}
        />
        <Group grow>
          {alCancelar && (
            <Button variant="default" onClick={alCancelar}>
              Cancelar
            </Button>
          )}
          <Button type="submit" loading={enviando}>
            {textoDelBoton}
          </Button>
        </Group>
      </Stack>
    </form>
  )
}

type Modo = 'ver' | 'editar' | 'confirmar-borrado'

/** El comentario del día para el entrenador: alta, edición y borrado (decisiones 77 y 98). */
export function ComentarioDia({
  jugadorId,
  planId,
  diaId,
  comentario,
  esFuturo,
  editadoEl,
}: {
  jugadorId: number
  planId: number
  diaId: number
  comentario: Comentario | null
  /** Su fechaActual es posterior a hoy en la zona de la API: todavía no se comenta. */
  esFuturo: boolean
  /** "2/12", el día de la última edición, o null si no se editó. */
  editadoEl: string | null
}) {
  const [modo, setModo] = useState<Modo>('ver')
  const [error, setError] = useState<string | null>(null)
  const queryClient = useQueryClient()
  const ruta = '/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/comentario' as const
  const params = { path: { jugadorId, planId, diaId } }

  function volverAPedirElPlan() {
    return queryClient.invalidateQueries({ queryKey: ['plan', jugadorId] })
  }

  // Después de cada acción se vuelve a pedir el plan; si salió bien, se espera al plan nuevo
  // para no mostrar el comentario de antes.
  async function alTerminarBien() {
    await volverAPedirElPlan()
    setModo('ver')
  }

  function alFallar(e: Error) {
    setError(e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO)
    void volverAPedirElPlan()
  }

  const guardar = useMutation({
    mutationFn: (texto: string) =>
      pedir(
        comentario === null
          ? cliente.POST(ruta, { params, body: { texto } })
          : cliente.PUT(ruta, { params, body: { texto } }),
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

  function cuerpo() {
    if (comentario === null) {
      if (esFuturo) {
        return <Text c="dimmed">Vas a poder comentar este día cuando llegue</Text>
      }
      return <Editor inicial="" textoDelBoton="Guardar" enviando={guardar.isPending} alEnviar={guardar.mutate} />
    }
    if (modo === 'editar') {
      return (
        <Editor
          inicial={comentario.texto ?? ''}
          textoDelBoton="Guardar cambios"
          enviando={guardar.isPending}
          alEnviar={guardar.mutate}
          alCancelar={() => setModo('ver')}
        />
      )
    }
    return (
      <Stack gap="sm">
        <div>
          <Text style={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{comentario.texto}</Text>
          {editadoEl !== null && (
            <Text size="xs" c="dimmed">
              Editado el {editadoEl}
            </Text>
          )}
        </div>
        {modo === 'confirmar-borrado' ? (
          <>
            <Text>¿Borrar el comentario?</Text>
            <Group grow>
              <Button variant="default" onClick={() => setModo('ver')}>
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
            <Button onClick={() => setModo('editar')}>Editar</Button>
          </Group>
        )}
      </Stack>
    )
  }

  return (
    <Stack gap="xs" component="section" aria-label="Comentario para tu entrenador">
      <Title order={3} size="h4">
        Comentario para tu entrenador
      </Title>
      {error !== null && (
        <Alert color="red" role="alert">
          {error}
        </Alert>
      )}
      {cuerpo()}
    </Stack>
  )
}
