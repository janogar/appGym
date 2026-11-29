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
  // "/" lleva al JUGADOR a /plan (decisión 96), al ENTRENADOR a /jugadores (103) y al
  // ADMIN a /usuarios (110).
  { etiqueta: 'Usuarios', ruta: '/usuarios', roles: ['ADMIN'] },
  { etiqueta: 'Mi plan', ruta: '/plan', roles: ['JUGADOR'] },
  { etiqueta: 'Mis RM', ruta: '/rm', roles: ['JUGADOR'] },
  { etiqueta: 'Progreso', ruta: '/progreso', roles: ['JUGADOR'] },
  { etiqueta: 'Jugadores', ruta: '/jugadores', roles: ['ENTRENADOR'] },
  { etiqueta: 'Invitaciones', ruta: '/codigos', roles: ['ENTRENADOR'] },
  { etiqueta: 'Plantillas', ruta: '/plantillas', roles: ['ENTRENADOR', 'ADMIN'] },
  { etiqueta: 'Ejercicios', ruta: '/ejercicios', roles: ['ENTRENADOR', 'ADMIN'] },
  { etiqueta: 'Auditoría', ruta: '/auditoria', roles: ['ADMIN'] },
  { etiqueta: 'Cambiar contraseña', ruta: '/cambiar-password', roles: TODOS },
]

export function menuDe(rol: Rol): EntradaMenu[] {
  return MENU.filter((entrada) => entrada.roles.includes(rol))
}
