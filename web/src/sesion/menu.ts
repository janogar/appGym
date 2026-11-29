import type { Rol } from './token'

export interface EntradaMenu {
  etiqueta: string
  ruta: string
  roles: readonly Rol[]
}

const TODOS: readonly Rol[] = ['JUGADOR', 'ENTRENADOR', 'ADMIN']

// El menú por rol (decisión 94): cada tarea suma sus entradas. "Salir" va siempre
// aparte, al final.
export const MENU: readonly EntradaMenu[] = [
  // Para el JUGADOR, "/" lleva a /plan (decisión 96): su menú empieza en "Mi plan".
  { etiqueta: 'Inicio', ruta: '/', roles: ['ENTRENADOR', 'ADMIN'] },
  { etiqueta: 'Mi plan', ruta: '/plan', roles: ['JUGADOR'] },
  { etiqueta: 'Mis RM', ruta: '/rm', roles: ['JUGADOR'] },
  { etiqueta: 'Progreso', ruta: '/progreso', roles: ['JUGADOR'] },
  { etiqueta: 'Cambiar contraseña', ruta: '/cambiar-password', roles: TODOS },
]

export function menuDe(rol: Rol): EntradaMenu[] {
  return MENU.filter((entrada) => entrada.roles.includes(rol))
}
