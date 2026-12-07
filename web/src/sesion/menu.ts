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
  // "/" lleva al JUGADOR a /plan (decisión 96), al ENTRENADOR a /hoy (125) y al
  // ADMIN a /usuarios (110).
  { etiqueta: 'Usuarios', ruta: '/usuarios', roles: ['ADMIN'] },
  { etiqueta: 'Mi plan', ruta: '/plan', roles: ['JUGADOR'] },
  { etiqueta: 'Mis RM', ruta: '/rm', roles: ['JUGADOR'] },
  { etiqueta: 'Progreso', ruta: '/progreso', roles: ['JUGADOR'] },
  { etiqueta: 'Mis videos', ruta: '/videos', roles: ['JUGADOR'] },
  { etiqueta: 'Hoy', ruta: '/hoy', roles: ['ENTRENADOR'] },
  { etiqueta: 'Jugadores', ruta: '/jugadores', roles: ['ENTRENADOR'] },
  { etiqueta: 'Invitaciones', ruta: '/codigos', roles: ['ENTRENADOR'] },
  { etiqueta: 'Plantillas', ruta: '/plantillas', roles: ['ENTRENADOR', 'ADMIN'] },
  { etiqueta: 'Ejercicios', ruta: '/ejercicios', roles: ['ENTRENADOR', 'ADMIN'] },
  { etiqueta: 'Auditoría', ruta: '/auditoria', roles: ['ADMIN'] },
  { etiqueta: 'Avisos', ruta: '/avisos', roles: ['JUGADOR', 'ENTRENADOR'] },
  { etiqueta: 'Cambiar contraseña', ruta: '/cambiar-password', roles: TODOS },
]

export function menuDe(rol: Rol): EntradaMenu[] {
  return MENU.filter((entrada) => entrada.roles.includes(rol))
}

/** "Mis videos" solo se ofrece con la función de clips o con algún clip guardado. */
export function menuVisible(entradas: readonly EntradaMenu[], { verVideos }: { verVideos: boolean }): EntradaMenu[] {
  return entradas.filter((entrada) => verVideos || entrada.ruta !== '/videos')
}

/**
 * La ruta de la entrada que el menú marca en `pathname`: la que coincide o cuelga de él
 * (`/jugadores/9/plan` marca "Jugadores", `/jugadoresX` no). Si hubiera varias, la más larga,
 * así nunca quedan dos marcadas.
 */
export function rutaActiva(entradas: readonly EntradaMenu[], pathname: string): string | undefined {
  return entradas
    .map((entrada) => entrada.ruta)
    .filter((ruta) => pathname === ruta || pathname.startsWith(`${ruta}/`))
    .reduce<string | undefined>((elegida, ruta) => (elegida && elegida.length >= ruta.length ? elegida : ruta), undefined)
}
