import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { servidor } from '../test/setup'
import { cliente, pedir } from './cliente'
import { ErrorApi } from './errores'
import { alTerminarSesion, borrarToken, guardarToken, obtenerToken } from './sesion'

const NO_AUTORIZADO = {
  type: 'about:blank',
  title: 'Unauthorized',
  status: 401,
  detail: 'Token inválido o vencido',
}

/** /api/yo responde 200 solo con el token dado; si no, 401. */
function yoQueAcepta(tokenValido: string) {
  return http.get('/api/yo', ({ request }) => {
    if (request.headers.get('Authorization') !== `Bearer ${tokenValido}`) {
      return HttpResponse.json(NO_AUTORIZADO, { status: 401 })
    }
    return HttpResponse.json({ email: 'ana@ejemplo.com' })
  })
}

function refreshQueDevuelve(token: string, contador: { llamadas: number }) {
  return http.post('/api/auth/refresh', () => {
    contador.llamadas++
    return HttpResponse.json({ accessToken: token, tipo: 'Bearer', expiraEn: 900 })
  })
}

async function errorDe(promesa: Promise<unknown>): Promise<ErrorApi> {
  try {
    await promesa
  } catch (error) {
    expect(error).toBeInstanceOf(ErrorApi)
    return error as ErrorApi
  }
  throw new Error('El pedido no falló')
}

afterEach(() => {
  borrarToken()
})

describe('cliente de la API', () => {
  it('manda el access token como Bearer', async () => {
    servidor.use(yoQueAcepta('token-1'))
    guardarToken('token-1')

    const yo = await pedir(cliente.GET('/api/yo'))

    expect(yo).toEqual({ email: 'ana@ejemplo.com' })
  })

  it('ante un 401 renueva el token y repite el pedido con el nuevo', async () => {
    const refresh = { llamadas: 0 }
    servidor.use(yoQueAcepta('token-nuevo'), refreshQueDevuelve('token-nuevo', refresh))
    guardarToken('token-vencido')

    const yo = await pedir(cliente.GET('/api/yo'))

    expect(yo).toEqual({ email: 'ana@ejemplo.com' })
    expect(refresh.llamadas).toBe(1)
    expect(obtenerToken()).toBe('token-nuevo')
  })

  it('si el refresh falla, termina la sesión y lanza el 401', async () => {
    servidor.use(
      yoQueAcepta('token-nuevo'),
      http.post('/api/auth/refresh', () => HttpResponse.json(NO_AUTORIZADO, { status: 401 })),
    )
    guardarToken('token-vencido')
    const alTerminar = vi.fn()
    const quitar = alTerminarSesion(alTerminar)

    const error = await errorDe(pedir(cliente.GET('/api/yo')))
    quitar()

    expect(error.status).toBe(401)
    expect(obtenerToken()).toBeNull()
    expect(alTerminar).toHaveBeenCalledOnce()
  })

  it('dos pedidos con 401 al mismo tiempo hacen un solo refresh', async () => {
    const refresh = { llamadas: 0 }
    servidor.use(yoQueAcepta('token-nuevo'), refreshQueDevuelve('token-nuevo', refresh))
    guardarToken('token-vencido')

    const [primero, segundo] = await Promise.all([
      pedir(cliente.GET('/api/yo')),
      pedir(cliente.GET('/api/yo')),
    ])

    expect(primero).toEqual({ email: 'ana@ejemplo.com' })
    expect(segundo).toEqual({ email: 'ana@ejemplo.com' })
    expect(refresh.llamadas).toBe(1)
  })

  it('un 401 del login no dispara el refresh', async () => {
    const refresh = { llamadas: 0 }
    servidor.use(
      http.post('/api/auth/login', () =>
        HttpResponse.json(
          { title: 'Unauthorized', status: 401, detail: 'Email o contraseña incorrectos' },
          { status: 401 },
        ),
      ),
      refreshQueDevuelve('token-nuevo', refresh),
    )

    const error = await errorDe(
      pedir(cliente.POST('/api/auth/login', { body: { email: 'ana@ejemplo.com', password: 'mala' } })),
    )

    expect(error.status).toBe(401)
    expect(error.detalle).toBe('Email o contraseña incorrectos')
    expect(refresh.llamadas).toBe(0)
  })

  it('convierte un ProblemDetail en ErrorApi', async () => {
    servidor.use(
      http.get('/api/yo', () =>
        HttpResponse.json(
          { type: 'about:blank', title: 'Not Found', status: 404, detail: 'No existe el usuario' },
          { status: 404, headers: { 'Content-Type': 'application/problem+json' } },
        ),
      ),
    )

    const error = await errorDe(pedir(cliente.GET('/api/yo')))

    expect(error.status).toBe(404)
    expect(error.titulo).toBe('Not Found')
    expect(error.detalle).toBe('No existe el usuario')
  })

  it('un cuerpo que no es ProblemDetail da el detalle genérico', async () => {
    servidor.use(
      http.get(
        '/api/yo',
        () =>
          new HttpResponse('<html><body>Bad Gateway</body></html>', {
            status: 502,
            headers: { 'Content-Type': 'text/html' },
          }),
      ),
    )

    const error = await errorDe(pedir(cliente.GET('/api/yo')))

    expect(error.status).toBe(502)
    expect(error.detalle).toBe('Ocurrió un error inesperado. Probá de nuevo en un rato.')
  })

  it('un fallo de red da status 0', async () => {
    servidor.use(http.get('/api/yo', () => HttpResponse.error()))

    const error = await errorDe(pedir(cliente.GET('/api/yo')))

    expect(error.status).toBe(0)
    expect(error.detalle).toBe('No se pudo conectar con el servidor')
  })
})
