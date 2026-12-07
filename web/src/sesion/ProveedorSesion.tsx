import { Center, Loader } from '@mantine/core'
import { useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { Outlet, useNavigate } from 'react-router'

import { cliente, renovar } from '../api/cliente'
import { alTerminarSesion, borrarToken, guardarToken, obtenerToken } from '../api/sesion'
import { ContextoSesion, type EstadoSesion, type Sesion } from './contexto'
import { suscripcionActual } from './push'
import { leerToken } from './token'

/** El estado que corresponde al token en memoria. */
function estadoDelToken(): EstadoSesion {
  const token = obtenerToken()
  const usuario = token === null ? null : leerToken(token)
  if (usuario === null) {
    borrarToken()
    return { estado: 'sin-sesion', terminada: false }
  }
  return { estado: 'con-sesion', usuario }
}

/**
 * Raíz de las rutas: guarda el estado de la sesión y, si no hay token en memoria
 * (se recargó la página), la recupera con un refresh antes de mostrar nada.
 */
export function ProveedorSesion() {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const [sesion, setSesion] = useState<EstadoSesion>(() =>
    obtenerToken() === null ? { estado: 'cargando' } : estadoDelToken(),
  )

  useEffect(() => {
    if (obtenerToken() !== null) {
      return
    }
    // StrictMode monta dos veces: las dos llamadas esperan la misma promesa
    // de renovar(), así que sale un solo refresh (decisión 61).
    let vigente = true
    renovar().then(
      () => {
        if (vigente) setSesion(estadoDelToken())
      },
      () => {
        if (vigente) setSesion({ estado: 'sin-sesion', terminada: false })
      },
    )
    return () => {
      vigente = false
    }
  }, [])

  // Un refresh que falla en medio de la sesión la termina: el login muestra el aviso.
  useEffect(
    () =>
      alTerminarSesion(() => {
        setSesion((anterior) =>
          anterior.estado === 'con-sesion' ? { estado: 'sin-sesion', terminada: true } : anterior,
        )
      }),
    [],
  )

  const entrar = useCallback((accessToken: string) => {
    guardarToken(accessToken)
    setSesion(estadoDelToken())
  }, [])

  const salir = useCallback(async () => {
    // La suscripción push de este celular se da de baja con el logout (decisión 159).
    const suscripcion = await suscripcionActual()
    try {
      if (suscripcion) {
        await cliente.POST('/api/auth/logout', { body: { endpointPush: suscripcion.endpoint } })
      } else {
        await cliente.POST('/api/auth/logout')
      }
    } catch {
      // Si el logout falla, la web sale igual.
    }
    try {
      await suscripcion?.unsubscribe()
    } catch {
      // Tampoco impide salir.
    }
    borrarToken()
    queryClient.clear()
    // Sin `desde`: el que entre después va a su inicio, no a la página del anterior (T108).
    setSesion({ estado: 'sin-sesion', terminada: false, salio: true })
    navigate('/login', { replace: true })
  }, [queryClient, navigate])

  const valor = useMemo<Sesion>(() => ({ sesion, entrar, salir }), [sesion, entrar, salir])

  return (
    <ContextoSesion value={valor}>
      {sesion.estado === 'cargando' ? (
        <Center h="100vh">
          <Loader aria-label="Cargando" />
        </Center>
      ) : (
        <Outlet />
      )}
    </ContextoSesion>
  )
}
