import createClient from 'openapi-fetch'

import { errorDeRed, errorDeRespuesta } from './errores'
import type { paths } from './esquema'
import { guardarToken, obtenerToken, terminarSesion } from './sesion'

// Reglas del cliente (decisión 93):
// - agrega el access token como Bearer;
// - ante un 401 fuera de /api/auth/*, hace un solo refresh compartido por todos
//   los pedidos en curso y repite cada pedido una vez;
// - toda respuesta que no es 2xx se lanza como ErrorApi.

const RUTAS_DE_AUTH = '/api/auth/'

let refreshEnCurso: Promise<void> | null = null

async function enviar(pedido: Request): Promise<Response> {
  try {
    return await fetch(pedido)
  } catch {
    throw errorDeRed()
  }
}

function conToken(pedido: Request): Request {
  const token = obtenerToken()
  if (token === null) {
    return pedido
  }
  const conAuthorization = new Request(pedido)
  conAuthorization.headers.set('Authorization', `Bearer ${token}`)
  return conAuthorization
}

async function hacerRefresh(): Promise<void> {
  const respuesta = await enviar(
    new Request(new URL('/api/auth/refresh', window.location.origin), { method: 'POST' }),
  )
  if (respuesta.status === 401) {
    terminarSesion()
  }
  if (!respuesta.ok) {
    throw await errorDeRespuesta(respuesta)
  }
  const { accessToken } = (await respuesta.json()) as { accessToken: string }
  guardarToken(accessToken)
}

// Dos refresh con la misma cookie harían que la API revoque todas las sesiones
// del usuario (decisión 61): los 401 simultáneos esperan la misma promesa.
// La usa también la recuperación de la sesión al cargar la página (T45), porque
// StrictMode monta dos veces.
export function renovar(): Promise<void> {
  refreshEnCurso ??= hacerRefresh().finally(() => {
    refreshEnCurso = null
  })
  return refreshEnCurso
}

async function fetchConSesion(pedido: Request): Promise<Response> {
  const esDeAuth = new URL(pedido.url).pathname.startsWith(RUTAS_DE_AUTH)
  const copia = esDeAuth ? null : pedido.clone()

  let respuesta = await enviar(conToken(pedido))
  if (respuesta.status === 401 && copia !== null) {
    await renovar()
    respuesta = await enviar(conToken(copia))
  }
  if (!respuesta.ok) {
    throw await errorDeRespuesta(respuesta)
  }
  return respuesta
}

export const cliente = createClient<paths>({
  baseUrl: window.location.origin,
  fetch: fetchConSesion,
})

/**
 * Devuelve los datos de un pedido del cliente, para las queryFn de TanStack Query.
 * Si la respuesta no es 2xx, el pedido ya rechaza con el ErrorApi.
 */
export async function pedir<T>(pedido: Promise<{ data?: T }>): Promise<T> {
  const { data } = await pedido
  return data as T
}
