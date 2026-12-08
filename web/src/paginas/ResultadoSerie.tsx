import { Alert, Button, Collapse, Drawer, Group, Stack, Text, TextInput } from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type ChangeEvent, type FormEvent, type ReactNode, useState } from 'react'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { type ClipTecnica, SeccionClipJugador } from './ClipSerie'
import { formatoTiempo } from './formatoPlan'

type Serie = components['schemas']['PlanAsignadoResponseSerie']
type Resultado = components['schemas']['PlanAsignadoResponseResultado']
type ResultadoRequest = components['schemas']['ResultadoPlanRequest']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
const KILOS = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2 })

const DECIMAL = /^\d+([.,]\d+)?$/
const ENTERO = /^\d+$/

/** 82.5 → "82,5", para precargar los campos. */
function conComa(valor: number | undefined | null): string {
  return valor == null ? '' : String(valor).replace('.', ',')
}

function decimal(texto: string): number {
  return Number(texto.trim().replace(',', '.'))
}

/** Los datos de la serie que el cajón necesita, ya calculados por la pantalla del plan. */
export interface SerieElegida {
  serie: Serie
  /** El ejercicio de la serie: el del RM que puede subir (decisión 75). */
  ejercicioNombre: string
  numero: number
  /** "5 + 3 rep · 88 kg (80 %)". */
  planificado: ReactNode
  /** "Hecho: 80 kg × 5", o null sin resultado. */
  hecho: string | null
  /** Su fechaActual es posterior a hoy en la zona de la API (decisión 96). */
  esFuturo: boolean
  /** Dentro de los 7 días desde la carga (decisión 32); la API sigue siendo la que decide. */
  editable: boolean
  /**
   * El peso cargado en la serie anterior con la misma carga planificada, o null: el alta
   * lo propone en lugar de lo planificado, porque el jugador suele mantener el peso.
   */
  pesoAnterior?: number | null
}

interface Campos {
  peso: string
  repeticiones: string
  repeticionesParte2: string
  segundos: string
  alturaSaltoCm: string
  rpe: string
}

type Errores = Partial<Record<keyof Campos, string>>

function porTiempo(serie: Serie): boolean {
  return serie.segundos != null
}

function ayudaMinutos(texto: string): string | undefined {
  const limpio = texto.trim()
  if (!ENTERO.test(limpio)) {
    return undefined
  }
  const segundos = Number(limpio)
  return segundos >= 60 ? formatoTiempo(segundos) : undefined
}

/** Lo planificado (alta, con el peso de la serie anterior si lo hay) o lo que ya cargó (edición). */
function camposIniciales(serie: Serie, resultado: Resultado | undefined, pesoAnterior: number | null): Campos {
  if (resultado !== undefined) {
    return {
      peso: conComa(resultado.peso),
      repeticiones: porTiempo(serie) ? '' : String(resultado.repeticiones ?? ''),
      repeticionesParte2: String(resultado.repeticionesParte2 ?? ''),
      segundos: String(resultado.duracionSegundos ?? ''),
      alturaSaltoCm: conComa(resultado.alturaSaltoCm),
      rpe: resultado.rpe == null ? '' : String(resultado.rpe),
    }
  }
  return {
    peso: pesoAnterior != null ? conComa(pesoAnterior) : serie.tipoCarga === 'SIN_CARGA' ? '0' : conComa(serie.kilos),
    repeticiones: porTiempo(serie) ? '' : String(serie.repeticiones ?? ''),
    repeticionesParte2: String(serie.repeticionesParte2 ?? ''),
    segundos: porTiempo(serie) ? String(serie.segundos) : '',
    alturaSaltoCm: '',
    rpe: '',
  }
}

function validar(campos: Campos, serie: Serie, usaRpe: boolean): Errores {
  const errores: Errores = {}
  const entero = (campo: keyof Campos, obligatorio: boolean, mensaje: string) => {
    const valor = campos[campo].trim()
    if ((obligatorio || valor !== '') && !ENTERO.test(valor)) {
      errores[campo] = mensaje
    }
  }
  if (!DECIMAL.test(campos.peso.trim())) {
    errores.peso = 'Ingresá un peso mayor o igual a 0 (con coma decimal)'
  }
  if (porTiempo(serie)) {
    entero('segundos', true, 'Ingresá los segundos, un número entero mayor o igual a 0')
  } else {
    entero('repeticiones', true, 'Ingresá las repeticiones, un número entero mayor o igual a 0')
    entero('repeticionesParte2', false, 'Las repeticiones tienen que ser un número entero mayor o igual a 0')
    entero('segundos', false, 'Los segundos tienen que ser un número entero mayor o igual a 0')
  }
  const altura = campos.alturaSaltoCm.trim()
  if (altura !== '' && !DECIMAL.test(altura)) {
    errores.alturaSaltoCm = 'La altura tiene que ser un número mayor o igual a 0 (con coma decimal)'
  }
  if (usaRpe) {
    const rpe = campos.rpe.trim()
    if (rpe !== '') {
      const numero = Number(rpe)
      if (!ENTERO.test(rpe) || numero < 1 || numero > 10) {
        errores.rpe = 'El RPE tiene que ser un número entero de 1 a 10'
      }
    }
  }
  return errores
}

/** Una serie por tiempo manda repeticiones: 0, así no sube el RM (decisión 68). */
function cuerpo(campos: Campos, serie: Serie, usaRpe: boolean): ResultadoRequest {
  const opcional = (texto: string, convertir: (t: string) => number) =>
    texto.trim() === '' ? undefined : convertir(texto)
  return {
    peso: decimal(campos.peso),
    repeticiones: porTiempo(serie) ? 0 : Number(campos.repeticiones),
    repeticionesParte2: porTiempo(serie) ? undefined : opcional(campos.repeticionesParte2, Number),
    duracionSegundos: opcional(campos.segundos, Number),
    alturaSaltoCm: opcional(campos.alturaSaltoCm, decimal),
    rpe: usaRpe ? opcional(campos.rpe, Number) : undefined,
  }
}

function Formulario({
  serie,
  resultado,
  pesoAnterior = null,
  usaRpe,
  enviando,
  alEnviar,
  alCancelar,
}: {
  serie: Serie
  resultado: Resultado | undefined
  pesoAnterior?: number | null
  usaRpe: boolean
  enviando: boolean
  alEnviar: (cuerpo: ResultadoRequest) => void
  alCancelar?: () => void
}) {
  const [campos, setCampos] = useState(() => camposIniciales(serie, resultado, pesoAnterior))
  const [errores, setErrores] = useState<Errores>({})
  // "Más datos" arranca abierto si ya tiene alguno cargado.
  const [masDatos, setMasDatos] = useState(
    resultado?.alturaSaltoCm != null || (!porTiempo(serie) && resultado?.duracionSegundos != null),
  )

  function campo(nombre: keyof Campos) {
    return {
      value: campos[nombre],
      error: errores[nombre],
      onChange: (evento: ChangeEvent<HTMLInputElement>) => {
        const valor = evento.currentTarget.value
        setCampos((anteriores) => ({ ...anteriores, [nombre]: valor }))
      },
    }
  }

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const encontrados = validar(campos, serie, usaRpe)
    setErrores(encontrados)
    if (Object.keys(encontrados).length === 0) {
      alEnviar(cuerpo(campos, serie, usaRpe))
    }
  }

  return (
    <form onSubmit={enviar} noValidate>
      <Stack gap="sm">
        <TextInput label="Peso (kg)" inputMode="decimal" required {...campo('peso')} />
        {porTiempo(serie) ? (
          <TextInput
            label="Segundos"
            inputMode="numeric"
            required
            description={ayudaMinutos(campos.segundos)}
            {...campo('segundos')}
          />
        ) : (
          <>
            <TextInput label="Repeticiones" inputMode="numeric" required {...campo('repeticiones')} />
            {serie.repeticionesParte2 != null && (
              <TextInput label="Repeticiones de la parte 2" inputMode="numeric" {...campo('repeticionesParte2')} />
            )}
          </>
        )}
        {usaRpe && <TextInput label="RPE (1 a 10, opcional)" inputMode="numeric" {...campo('rpe')} />}
        <Button variant="subtle" size="compact-sm" onClick={() => setMasDatos((abierto) => !abierto)} w="fit-content">
          {masDatos ? 'Menos datos' : 'Más datos'}
        </Button>
        <Collapse expanded={masDatos}>
          <Stack gap="sm">
            {!porTiempo(serie) && (
              <TextInput
                label="Duración (segundos)"
                inputMode="numeric"
                description={ayudaMinutos(campos.segundos)}
                {...campo('segundos')}
              />
            )}
            <TextInput label="Altura de salto (cm)" inputMode="decimal" {...campo('alturaSaltoCm')} />
          </Stack>
        </Collapse>
        <Group grow>
          {alCancelar && (
            <Button variant="default" onClick={alCancelar}>
              Cancelar
            </Button>
          )}
          <Button type="submit" loading={enviando}>
            {resultado === undefined ? 'Guardar' : 'Guardar cambios'}
          </Button>
        </Group>
      </Stack>
    </form>
  )
}

type Modo = 'ver' | 'editar' | 'confirmar-borrado'

function Contenido({
  elegida,
  jugadorId,
  planId,
  usaRpe,
  usaClips,
  planActivo,
  clip,
  alVerClip,
  alCerrar,
}: {
  elegida: SerieElegida
  jugadorId: number
  planId: number
  usaRpe: boolean
  usaClips: boolean
  planActivo: boolean
  clip: ClipTecnica | undefined
  alVerClip: (clip: ClipTecnica) => void
  alCerrar: () => void
}) {
  const { serie, esFuturo, editable } = elegida
  const resultado = serie.resultado ?? undefined
  const [modo, setModo] = useState<Modo>('ver')
  const [error, setError] = useState<string | null>(null)
  const queryClient = useQueryClient()
  const ruta = '/api/jugadores/{jugadorId}/planes/{planId}/series/{serieId}/resultado' as const
  const params = { path: { jugadorId, planId, serieId: serie.id ?? 0 } }

  // Kilos recalculados y ✓ al día después de cada cambio.
  function volverAPedirElPlan() {
    return queryClient.invalidateQueries({ queryKey: ['plan', jugadorId] })
  }

  function alFallar(e: Error) {
    setError(e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO)
    // Un 409 (ya registrada, plan inactivo) dice que el plan que se ve quedó viejo.
    if (e instanceof ErrorApi && e.status === 409) {
      void volverAPedirElPlan()
    }
  }

  const guardar = useMutation({
    mutationFn: (body: ResultadoRequest) =>
      pedir(resultado === undefined ? cliente.POST(ruta, { params, body }) : cliente.PUT(ruta, { params, body })),
    onMutate: () => setError(null),
    onSuccess: (respuesta) => {
      if (respuesta.rmActualizado) {
        notifications.show({
          color: 'green',
          message: `¡Nuevo RM en ${elegida.ejercicioNombre}: ${KILOS.format(respuesta.peso ?? 0)} kg!`,
        })
      }
      void volverAPedirElPlan()
      alCerrar()
    },
    onError: alFallar,
  })

  const borrar = useMutation({
    mutationFn: () => cliente.DELETE(ruta, { params }),
    onMutate: () => setError(null),
    onSuccess: () => {
      void volverAPedirElPlan()
      alCerrar()
    },
    onError: alFallar,
  })

  function cuerpoSegunModo() {
    if (esFuturo) {
      return <Text>Vas a poder cargar resultados ese día</Text>
    }
    if (resultado === undefined) {
      return (
        <Formulario
          serie={serie}
          resultado={undefined}
          pesoAnterior={elegida.pesoAnterior ?? null}
          usaRpe={usaRpe}
          enviando={guardar.isPending}
          alEnviar={guardar.mutate}
        />
      )
    }
    if (modo === 'editar') {
      return (
        <Formulario
          serie={serie}
          resultado={resultado}
          usaRpe={usaRpe}
          enviando={guardar.isPending}
          alEnviar={guardar.mutate}
          alCancelar={() => setModo('ver')}
        />
      )
    }
    return (
      <Stack gap="sm">
        {elegida.hecho !== null && <Text fw={600}>{elegida.hecho}</Text>}
        {!editable ? (
          <Text c="dimmed">Ya no se puede editar: pasaron 7 días</Text>
        ) : modo === 'confirmar-borrado' ? (
          <>
            <Text>¿Borrar el resultado?</Text>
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
    <Stack gap="sm">
      <Text size="sm" c="dimmed">
        Planificado: {elegida.planificado}
      </Text>
      {error !== null && (
        <Alert color="red" role="alert">
          {error}
        </Alert>
      )}
      {cuerpoSegunModo()}
      {!esFuturo && (
        <SeccionClipJugador
          jugadorId={jugadorId}
          planId={planId}
          serieId={serie.id ?? 0}
          clip={clip}
          usaClips={usaClips}
          planActivo={planActivo}
          alVerClip={alVerClip}
        />
      )}
    </Stack>
  )
}

/** El cajón para registrar, editar y borrar el resultado de una serie (decisión 97). */
export function CajonResultado({
  elegida,
  jugadorId,
  planId,
  usaRpe = false,
  usaClips = false,
  planActivo = true,
  clip,
  alVerClip = () => {},
  alCerrar,
}: {
  elegida: SerieElegida | null
  jugadorId: number
  planId: number
  usaRpe?: boolean
  usaClips?: boolean
  planActivo?: boolean
  clip?: ClipTecnica
  alVerClip?: (clip: ClipTecnica) => void
  alCerrar: () => void
}) {
  return (
    <Drawer
      opened={elegida !== null}
      onClose={alCerrar}
      position="bottom"
      // Del alto del contenido, hasta el 90 % de la pantalla ("auto" en size es un token que no existe).
      styles={{ content: { flex: '0 0 auto', width: '100%', height: 'auto', maxHeight: '90dvh' } }}
      title={elegida === null ? '' : `${elegida.ejercicioNombre} · Serie ${elegida.numero}`}
    >
      {elegida !== null && (
        // Cada serie arranca con su propio estado (modo, error y campos).
        <Contenido
          key={elegida.serie.id}
          elegida={elegida}
          jugadorId={jugadorId}
          planId={planId}
          usaRpe={usaRpe}
          usaClips={usaClips}
          planActivo={planActivo}
          clip={clip}
          alVerClip={alVerClip}
          alCerrar={alCerrar}
        />
      )}
    </Drawer>
  )
}
