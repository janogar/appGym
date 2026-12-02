import { Navigate, Outlet, useLocation } from 'react-router'

import { useSesion } from './contexto'
import type { Rol } from './token'

export const RUTA_CAMBIAR_PASSWORD = '/cambiar-password'

/** Lo que el login recibe en el state de la navegación. */
export interface DesdeRuta {
  desde?: string
}

/**
 * Guardia de las rutas con sesión (decisión 94):
 * - sin sesión, va al login recordando la ruta pedida, salvo tras "Salir" (T108);
 * - con debeCambiarPassword, toda ruta lleva a /cambiar-password;
 * - con un rol que no está en `roles`, va a /sin-permiso.
 */
export function RequiereSesion({ roles }: { roles?: readonly Rol[] }) {
  const { sesion } = useSesion()
  const location = useLocation()

  if (sesion.estado !== 'con-sesion') {
    const state: DesdeRuta | undefined =
      sesion.estado === 'sin-sesion' && sesion.salio === true
        ? undefined
        : { desde: location.pathname + location.search }
    return <Navigate to="/login" replace state={state} />
  }
  if (sesion.usuario.debeCambiarPassword && location.pathname !== RUTA_CAMBIAR_PASSWORD) {
    return <Navigate to={RUTA_CAMBIAR_PASSWORD} replace />
  }
  if (roles !== undefined && !roles.includes(sesion.usuario.rol)) {
    return <Navigate to="/sin-permiso" replace />
  }
  return <Outlet />
}
