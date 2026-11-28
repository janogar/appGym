export type Rol = 'JUGADOR' | 'ENTRENADOR' | 'ADMIN'

const ROLES: readonly Rol[] = ['JUGADOR', 'ENTRENADOR', 'ADMIN']

/** Lo que la web sabe del usuario por el access token. */
export interface UsuarioDelToken {
  id: number
  rol: Rol
  debeCambiarPassword: boolean
}

/**
 * Lee el payload del access token sin verificar la firma (decisión 94): sirve
 * solo para decidir qué se muestra; la API sigue siendo la que autoriza.
 * Devuelve null si el token no tiene la forma esperada.
 */
export function leerToken(token: string): UsuarioDelToken | null {
  try {
    const base64Url = token.split('.')[1]
    const base64 = base64Url.replace(/-/g, '+').replace(/_/g, '/')
    const relleno = base64.padEnd(Math.ceil(base64.length / 4) * 4, '=')
    const datos = JSON.parse(atob(relleno)) as {
      sub?: unknown
      rol?: unknown
      debeCambiarPassword?: unknown
    }
    const id = Number(datos.sub)
    if (!Number.isInteger(id) || !ROLES.includes(datos.rol as Rol)) {
      return null
    }
    return { id, rol: datos.rol as Rol, debeCambiarPassword: datos.debeCambiarPassword === true }
  } catch {
    return null
  }
}

export const NOMBRE_DEL_ROL: Record<Rol, string> = {
  JUGADOR: 'Jugador',
  ENTRENADOR: 'Entrenador',
  ADMIN: 'Administrador',
}
