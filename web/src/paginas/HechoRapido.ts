// "Hecho" rápido (T91, decisión 132): marca series del plan con lo planificado, sin abrir el
// cajón del resultado. Usa el mismo POST del cajón, una vez por serie y en orden.
import { notifications } from '@mantine/notifications'
import { useMutation, useQueryClient } from '@tanstack/react-query'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import type { components } from '../api/esquema'

type Serie = components['schemas']['PlanAsignadoResponseSerie']
type ResultadoRequest = components['schemas']['ResultadoPlanRequest']

const KILOS = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2 })

/**
 * El resultado igual a lo planificado, o null si la carga no se conoce (en % sin RM). Una
 * serie por tiempo manda repeticiones: 0, así no sube el RM (decisión 68), como el cajón. Una
 * serie al máximo no tiene repeticiones planificadas: va con 0 y la carga planificada, y el
 * jugador corrige las que quiera desde el cajón (decisión 156).
 */
export function cuerpoPlanificado(serie: Serie): ResultadoRequest | null {
  let peso: number
  if (serie.tipoCarga === 'SIN_CARGA') {
    peso = 0
  } else if (serie.kilos != null) {
    peso = serie.kilos
  } else {
    return null
  }
  if (serie.segundos != null) {
    return { peso, repeticiones: 0, duracionSegundos: serie.segundos }
  }
  if (serie.alMaximo) {
    return { peso, repeticiones: 0 }
  }
  return {
    peso,
    repeticiones: serie.repeticiones ?? 0,
    repeticionesParte2: serie.repeticionesParte2 ?? undefined,
  }
}

/** Sin resultado: la serie todavía no está hecha. */
export function pendiente(serie: Serie): boolean {
  return !serie.hecha && serie.resultado == null
}

/** Pendiente y con la carga conocida. Quién y cuándo (día no futuro, plan activo) lo decide el llamador. */
export function sePuedeMarcar(serie: Serie): boolean {
  return pendiente(serie) && cuerpoPlanificado(serie) !== null
}

export interface SerieAMarcar {
  serie: Serie
  /** Para el aviso de RM nuevo. */
  ejercicioNombre: string
}

/** Una pendiente que "Ejercicio hecho" o "Bloque terminado" no marca: en % sin RM (decisiones 144 y 156). */
export interface SerieSalteada {
  ejercicioNombre: string
  /** El número de la serie en su ejercicio, como en la tabla. */
  numero: number
  motivo: '% sin RM'
}

/** "Falta cargar: Hip thrust serie 1 (% sin RM), Sentadilla serie 2 (% sin RM)" (decisión 144). */
export function faltaCargar(salteadas: SerieSalteada[]): string {
  const series = salteadas.map(({ ejercicioNombre, numero, motivo }) => `${ejercicioNombre} serie ${numero} (${motivo})`)
  return `Falta cargar: ${series.join(', ')}`
}

/** Las series a marcar y las pendientes que se saltean, para el aviso final. */
export interface Marcado {
  lista: SerieAMarcar[]
  salteadas: SerieSalteada[]
}

function seMarcaron(cantidad: number): string {
  return cantidad === 1 ? 'Se marcó 1 serie' : `Se marcaron ${cantidad} series`
}

interface Resumen {
  marcadas: number
  error: unknown
}

/** La mutación que marca una lista de series, de a una, y avisa cómo terminó y qué series se saltearon. */
export function useMarcarHecho(jugadorId: number, planId: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ lista }: Marcado): Promise<Resumen> => {
      let marcadas = 0
      for (const { serie, ejercicioNombre } of lista) {
        const body = cuerpoPlanificado(serie)
        if (body === null) {
          continue
        }
        try {
          const respuesta = await pedir(
            cliente.POST('/api/jugadores/{jugadorId}/planes/{planId}/series/{serieId}/resultado', {
              params: { path: { jugadorId, planId, serieId: serie.id ?? 0 } },
              body,
            }),
          )
          marcadas++
          if (respuesta.rmActualizado) {
            notifications.show({
              color: 'green',
              message: `¡Nuevo RM en ${ejercicioNombre}: ${KILOS.format(respuesta.peso ?? 0)} kg!`,
            })
          }
        } catch (error) {
          return { marcadas, error }
        }
      }
      return { marcadas, error: null }
    },
    onSuccess: ({ marcadas, error }, { lista, salteadas }) => {
      // Kilos recalculados y ✓ al día, también si cortó a mitad.
      void queryClient.invalidateQueries({ queryKey: ['plan', jugadorId] })
      // El detalle de la API puede terminar en punto: no se duplica.
      const conFalta = (mensaje: string) =>
        salteadas.length > 0 ? `${mensaje.replace(/\.$/, '')}. ${faltaCargar(salteadas)}` : mensaje
      if (error !== null) {
        const detalle = error instanceof ErrorApi ? error.detalle : 'Ocurrió un error inesperado.'
        notifications.show({
          color: 'red',
          message: conFalta(marcadas > 0 ? `${seMarcaron(marcadas)} y después falló: ${detalle}` : detalle),
        })
      } else if (lista.length > 1 || salteadas.length > 0) {
        notifications.show({ color: 'teal', message: conFalta(seMarcaron(marcadas)) })
      }
    },
  })
}
