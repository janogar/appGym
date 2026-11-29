import { describe, expect, it } from 'vitest'

import { ErrorApi, errorDeRed, reintentar } from './errores'

function errorCon(status: number): ErrorApi {
  return new ErrorApi(status, 'Error', 'Detalle')
}

describe('reintentar', () => {
  it.each([400, 403, 404])('no reintenta un %i', (status) => {
    expect(reintentar(0, errorCon(status))).toBe(false)
  })

  it.each([0, 500, 503])('reintenta un %i hasta 3 veces', (status) => {
    expect(reintentar(0, errorCon(status))).toBe(true)
    expect(reintentar(1, errorCon(status))).toBe(true)
    expect(reintentar(2, errorCon(status))).toBe(true)
    expect(reintentar(3, errorCon(status))).toBe(false)
  })

  it('reintenta un error de red', () => {
    expect(reintentar(0, errorDeRed())).toBe(true)
  })

  it('reintenta un error que no es de la API', () => {
    expect(reintentar(0, new Error('otra cosa'))).toBe(true)
    expect(reintentar(3, new Error('otra cosa'))).toBe(false)
  })
})
