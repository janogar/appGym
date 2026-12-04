import { Alert, Anchor, Loader, Stack, Text } from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useIsMutating, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate, useParams } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'
import { Editor, NombrePlantilla, type Operaciones, type SemanaEditable } from './EditorPlantilla'

type PlanAsignado = components['schemas']['PlanAsignadoResponse']

const ERROR_INESPERADO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'

function mensajeDeError(e: Error): string {
  return e instanceof ErrorApi ? e.detalle : ERROR_INESPERADO
}

/** El plan de la API en la forma común del editor, con las fechas, los resultados y los comentarios. */
function aSemanas(plan: PlanAsignado): SemanaEditable[] {
  return (plan.semanas ?? []).map((semana) => ({
    id: semana.id ?? 0,
    numero: semana.numero ?? 0,
    dias: (semana.dias ?? []).map((dia) => ({
      id: dia.id ?? 0,
      numero: dia.numero ?? 0,
      nombre: dia.nombre,
      fechaActual: dia.fechaActual ?? '',
      fechaOriginal: dia.fechaOriginal,
      movidoPorEntrenador: dia.movidoPorEntrenador ?? false,
      tieneComentario: dia.comentario != null,
      ejercicios: [...(dia.ejercicios ?? [])]
        .sort((a, b) => (a.orden ?? 0) - (b.orden ?? 0))
        .map((ejercicio) => ({
          id: ejercicio.id ?? 0,
          ejercicioId: ejercicio.ejercicioId ?? 0,
          ejercicioNombre: ejercicio.ejercicioNombre ?? '',
          ejercicioVideo: ejercicio.ejercicioVideo,
          observacion: ejercicio.observacion,
          combinadoConAnterior: ejercicio.combinadoConAnterior ?? false,
          circuito: ejercicio.circuito ?? false,
          vueltas: ejercicio.vueltas ?? null,
          series: [...(ejercicio.series ?? [])]
            .sort((a, b) => (a.orden ?? 0) - (b.orden ?? 0))
            .map((serie) => ({
              id: serie.id ?? 0,
              tipoCarga: serie.tipoCarga ?? 'SIN_CARGA',
              repeticiones: serie.repeticiones,
              repeticionesParte2: serie.repeticionesParte2,
              segundos: serie.segundos,
              alMaximo: serie.alMaximo ?? false,
              porcentaje: serie.porcentaje,
              kilos: serie.kilos,
              ejercicioBaseId: serie.ejercicioBaseId,
              ejercicioBaseNombre: serie.ejercicioBaseNombre,
              hecha: serie.hecha ?? false,
            })),
        })),
    })),
  }))
}

/**
 * /jugadores/:id/planes/:planId/editar: el plan activo de un jugador activo en el editor de
 * plantillas, con las operaciones del plan asignado (decisiones 73 a 75, 105 y 108).
 */
export function EditorPlanAsignado() {
  const parametros = useParams()
  const jugadorId = Number(parametros.id)
  const planId = Number(parametros.planId)
  const queryClient = useQueryClient()
  const navegar = useNavigate()
  const vista = `/jugadores/${jugadorId}/plan?plan=${planId}`

  // Las mismas claves que la vista del plan (T57), para compartir la caché.
  const clave = ['plan', jugadorId, planId]
  const leerPlan = () =>
    pedir(cliente.GET('/api/jugadores/{jugadorId}/planes/{planId}', { params: { path: { jugadorId, planId } } }))
  const claveJugador = ['jugador', jugadorId]
  const leerJugador = () => pedir(cliente.GET('/api/jugadores/{id}', { params: { path: { id: jugadorId } } }))

  const plan = useQuery({ queryKey: clave, queryFn: leerPlan })
  const jugador = useQuery({ queryKey: claveJugador, queryFn: leerJugador })
  const guardando = useIsMutating({ mutationKey: clave }) > 0

  /**
   * Un 409 puede ser del plan (inactivo) o del jugador (desactivado), que ya no se editan,
   * o de un ejercicio desactivado (decisión 80). Se vuelven a pedir los dos para saberlo.
   */
  async function alFallar(e: Error) {
    if (e instanceof ErrorApi && e.status === 409) {
      const [planNuevo, jugadorNuevo] = await Promise.all([
        queryClient.fetchQuery({ queryKey: clave, queryFn: leerPlan }).catch(() => null),
        queryClient.fetchQuery({ queryKey: claveJugador, queryFn: leerJugador }).catch(() => null),
      ])
      if (planNuevo?.activo === false || jugadorNuevo?.activo === false) {
        notifications.show({ color: 'red', message: `Este plan ya no se puede editar: ${e.detalle}` })
        void queryClient.invalidateQueries({ queryKey: ['planes', jugadorId] })
        void navegar(vista)
        return
      }
      notifications.show({ color: 'red', message: e.detalle })
      return
    }
    notifications.show({ color: 'red', message: mensajeDeError(e) })
    void queryClient.invalidateQueries({ queryKey: clave })
  }

  // Cada cambio va enseguida a su endpoint y la respuesta, el plan completo, reemplaza la
  // caché (decisiones 73 y 105). También cambian el plan activo, la lista y el progreso.
  const cambio = useMutation({
    mutationKey: clave,
    mutationFn: (pedido: () => Promise<PlanAsignado>) => pedido(),
    onSuccess: (respuesta) => {
      queryClient.setQueryData(clave, respuesta)
      void queryClient.invalidateQueries({ queryKey: ['plan', jugadorId], exact: true })
      void queryClient.invalidateQueries({ queryKey: ['planes', jugadorId] })
      void queryClient.invalidateQueries({ queryKey: ['progreso', jugadorId, planId] })
    },
  })

  async function guardar(pedido: () => Promise<PlanAsignado>): Promise<boolean> {
    try {
      await cambio.mutateAsync(pedido)
      return true
    } catch (e) {
      await alFallar(e as Error)
      return false
    }
  }

  const path = { jugadorId, planId }
  const operaciones: Operaciones = {
    agregarSemana: (body) =>
      guardar(() => pedir(cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/semanas', { params: { path }, body }))),
    moverSemana: (semanaId, posicion) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/semanas/{semanaId}/mover', {
            params: { path: { ...path, semanaId } },
            body: { posicion },
          }),
        ),
      ),
    quitarSemana: (semanaId) =>
      guardar(() =>
        pedir(
          cliente.DELETE('/api/jugadores/{jugadorId}/planes/{planId}/semanas/{semanaId}', {
            params: { path: { ...path, semanaId } },
          }),
        ),
      ),
    agregarDia: (semanaId, body) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/semanas/{semanaId}/dias', {
            params: { path: { ...path, semanaId } },
            body,
          }),
        ),
      ),
    renombrarDia: (diaId, nombre) =>
      guardar(() =>
        pedir(
          cliente.PATCH('/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}', {
            params: { path: { ...path, diaId } },
            body: { nombre },
          }),
        ),
      ),
    // El número de un día del plan no cambia: solo su fecha (decisión 74).
    moverDia: (diaId, destino) =>
      'porFecha' in destino
        ? guardar(() =>
            pedir(
              cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/mover', {
                params: { path: { ...path, diaId } },
                body: { fecha: destino.porFecha },
              }),
            ),
          )
        : Promise.resolve(false),
    quitarDia: (diaId) =>
      guardar(() =>
        pedir(
          cliente.DELETE('/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}', {
            params: { path: { ...path, diaId } },
          }),
        ),
      ),
    agregarEjercicio: (diaId, body) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/ejercicios', {
            params: { path: { ...path, diaId } },
            body,
          }),
        ),
      ),
    agregarEjercicioAlBloque: (ejercicioId, body) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/bloque', {
            params: { path: { ...path, ejercicioId } },
            body,
          }),
        ),
      ),
    cambiarObservacion: (ejercicioId, observacion) =>
      guardar(() =>
        pedir(
          cliente.PATCH('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}', {
            params: { path: { ...path, ejercicioId } },
            body: { observacion },
          }),
        ),
      ),
    moverEjercicio: (ejercicioId, posicion) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/mover', {
            params: { path: { ...path, ejercicioId } },
            body: { posicion },
          }),
        ),
      ),
    quitarEjercicio: (ejercicioId) =>
      guardar(() =>
        pedir(
          cliente.DELETE('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}', {
            params: { path: { ...path, ejercicioId } },
          }),
        ),
      ),
    reemplazarEjercicio: (ejercicioId, nuevoId) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/reemplazar', {
            params: { path: { ...path, ejercicioId } },
            body: { ejercicioId: nuevoId },
          }),
        ),
      ),
    moverBloque: (ejercicioId, posicion) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/bloque/mover', {
            params: { path: { ...path, ejercicioId } },
            body: { posicion },
          }),
        ),
      ),
    deshacerBloque: (ejercicioId) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/bloque/deshacer', {
            params: { path: { ...path, ejercicioId } },
          }),
        ),
      ),
    sacarDelBloque: (ejercicioId) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/bloque/sacar', {
            params: { path: { ...path, ejercicioId } },
          }),
        ),
      ),
    cambiarVueltasCircuito: (ejercicioId, vueltas) =>
      guardar(() =>
        pedir(
          cliente.PATCH('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/circuito/vueltas', {
            params: { path: { ...path, ejercicioId } },
            body: vueltas === null ? {} : { vueltas },
          }),
        ),
      ),
    deshacerCircuito: (ejercicioId) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/circuito/deshacer', {
            params: { path: { ...path, ejercicioId } },
          }),
        ),
      ),
    unirConElDeArriba: (ejercicioId) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/unir', {
            params: { path: { ...path, ejercicioId } },
          }),
        ),
      ),
    agregarSerie: (ejercicioId, body) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/series', {
            params: { path: { ...path, ejercicioId } },
            body,
          }),
        ),
      ),
    agregarSeries: (ejercicioId, series) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/series/varias', {
            params: { path: { ...path, ejercicioId } },
            body: { series },
          }),
        ),
      ),
    reemplazarDia: (diaId, ejercicios) =>
      guardar(() =>
        pedir(
          cliente.PUT('/api/jugadores/{jugadorId}/planes/{planId}/dias/{diaId}/ejercicios', {
            params: { path: { ...path, diaId } },
            body: { ejercicios },
          }),
        ),
      ),
    reemplazarSeries: (ejercicioId, series, observacion) =>
      guardar(() =>
        pedir(
          cliente.PUT('/api/jugadores/{jugadorId}/planes/{planId}/ejercicios/{ejercicioId}/series', {
            params: { path: { ...path, ejercicioId } },
            body: observacion === undefined ? { series } : { series, observacion },
          }),
        ),
      ),
    reemplazarSerie: (serieId, body) =>
      guardar(() =>
        pedir(
          cliente.PUT('/api/jugadores/{jugadorId}/planes/{planId}/series/{serieId}', {
            params: { path: { ...path, serieId } },
            body,
          }),
        ),
      ),
    moverSerie: (serieId, posicion) =>
      guardar(() =>
        pedir(
          cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/series/{serieId}/mover', {
            params: { path: { ...path, serieId } },
            body: { posicion },
          }),
        ),
      ),
    quitarSerie: (serieId) =>
      guardar(() =>
        pedir(
          cliente.DELETE('/api/jugadores/{jugadorId}/planes/{planId}/series/{serieId}', {
            params: { path: { ...path, serieId } },
          }),
        ),
      ),
  }

  const volver = (
    <Anchor component={Link} to={vista} size="sm">
      ← Ver plan
    </Anchor>
  )

  if (plan.isPending || jugador.isPending) {
    return (
      <Stack align="flex-start">
        {volver}
        <Loader aria-label="Cargando" />
      </Stack>
    )
  }
  if (plan.isError || jugador.isError) {
    const error = plan.error ?? jugador.error
    return (
      <Stack align="flex-start">
        {volver}
        <Alert color="red" role="alert">
          {error === null ? ERROR_INESPERADO : mensajeDeError(error)}
        </Alert>
      </Stack>
    )
  }

  const nombreJugador = [jugador.data.nombre, jugador.data.apellido].filter(Boolean).join(' ')
  // Un plan inactivo o un jugador desactivado se ven, pero no se editan (decisiones 14 y 73).
  if (plan.data.activo === false || jugador.data.activo === false) {
    return (
      <Stack align="flex-start">
        {volver}
        <Alert color="cyan">
          {plan.data.activo === false
            ? 'Este plan no está activo; solo se puede ver'
            : 'El jugador está desactivado; su plan solo se puede ver'}
        </Alert>
      </Stack>
    )
  }

  return (
    <Stack>
      <Stack gap={4}>
        {volver}
        <NombrePlantilla
          nombre={plan.data.nombre ?? ''}
          de="el plan"
          alGuardar={(nuevo) =>
            void guardar(() =>
              pedir(
                cliente.PATCH('/api/jugadores/{jugadorId}/planes/{planId}', { params: { path }, body: { nombre: nuevo } }),
              ),
            )
          }
        />
        <Text c="dimmed">{nombreJugador}</Text>
        <Text size="xs" c="dimmed" aria-live="polite">
          {guardando ? 'Guardando…' : 'Guardado'}
        </Text>
      </Stack>
      <Editor semanas={aSemanas(plan.data)} operaciones={operaciones} sinSemanas="El plan no tiene semanas" />
    </Stack>
  )
}
