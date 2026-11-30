import { useQuery } from '@tanstack/react-query'

import { cliente, pedir } from '../api/cliente'

/** El historial de peso corporal del jugador (el primero es el vigente). */
export function usePesoCorporal(jugadorId: number) {
  return useQuery({
    queryKey: ['peso-corporal', jugadorId],
    queryFn: () =>
      pedir(cliente.GET('/api/jugadores/{jugadorId}/peso-corporal', { params: { path: { jugadorId } } })),
    enabled: jugadorId > 0,
  })
}
