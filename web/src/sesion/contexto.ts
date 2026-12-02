import { createContext, useContext } from 'react'

import type { UsuarioDelToken } from './token'

export type EstadoSesion =
  | { estado: 'cargando' }
  // terminada: la sesión se cortó (falló un refresh) y el login muestra el aviso.
  // salio: el usuario tocó "Salir"; el login no vuelve a la página que tenía abierta (T108).
  | { estado: 'sin-sesion'; terminada: boolean; salio?: boolean }
  | { estado: 'con-sesion'; usuario: UsuarioDelToken }

export interface Sesion {
  sesion: EstadoSesion
  /** Guarda el access token de un login o de un cambio de contraseña. */
  entrar: (accessToken: string) => void
  /** Logout en la API, borra el token y la caché de pedidos, aunque la API falle. */
  salir: () => Promise<void>
}

export const ContextoSesion = createContext<Sesion | null>(null)

export function useSesion(): Sesion {
  const sesion = useContext(ContextoSesion)
  if (sesion === null) {
    throw new Error('useSesion necesita un ProveedorSesion')
  }
  return sesion
}
