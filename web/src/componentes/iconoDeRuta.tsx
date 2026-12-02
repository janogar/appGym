import type { ReactNode } from 'react'

import {
  IconoAuditoria,
  IconoEjercicios,
  IconoHoy,
  IconoInvitaciones,
  IconoJugadores,
  IconoLlave,
  IconoPlan,
  IconoPlantillas,
  IconoProgreso,
  IconoTrofeo,
  IconoUsuarios,
} from './Iconos'

/** Devuelve el ícono correspondiente a cada ruta del menú principal. */
export function iconoDeRuta(ruta: string): ReactNode {
  switch (ruta) {
    case '/plan':
      return <IconoPlan />
    case '/rm':
      return <IconoTrofeo />
    case '/progreso':
      return <IconoProgreso />
    case '/hoy':
      return <IconoHoy />
    case '/jugadores':
      return <IconoJugadores />
    case '/codigos':
      return <IconoInvitaciones />
    case '/plantillas':
      return <IconoPlantillas />
    case '/ejercicios':
      return <IconoEjercicios />
    case '/usuarios':
      return <IconoUsuarios />
    case '/auditoria':
      return <IconoAuditoria />
    case '/cambiar-password':
      return <IconoLlave />
    default:
      return null
  }
}
