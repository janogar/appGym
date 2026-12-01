import { describe, expect, it } from 'vitest'

import { distancia, resolverNombre } from './resolverNombres'

const CATALOGO = [
  { id: 1, nombre: 'Sentadilla' },
  { id: 2, nombre: 'Sentadilla frontal' },
  { id: 3, nombre: 'Remo con barra' },
  { id: 4, nombre: 'Salto al cajón (activación)' },
  { id: 5, nombre: 'Plancha frontal' },
  { id: 6, nombre: 'Plancha lateral' },
  { id: 7, nombre: 'Envión' },
]

describe('resolverNombre', () => {
  it('encuentra el igual sin tildes ni mayúsculas aunque otros lo contengan', () => {
    expect(resolverNombre('SENTADILLA', CATALOGO)).toEqual({ estado: 'encontrado', ejercicio: CATALOGO[0] })
    expect(resolverNombre('envion', CATALOGO)).toEqual({ estado: 'encontrado', ejercicio: CATALOGO[6] })
  })

  it('encuentra el único que tiene todas las palabras (decisión 116)', () => {
    expect(resolverNombre('activacion cajon', CATALOGO)).toEqual({ estado: 'encontrado', ejercicio: CATALOGO[3] })
  })

  it('con un error de tipeo ofrece parecidos y elige el único muy parecido', () => {
    const resolucion = resolverNombre('Sentadila', CATALOGO)
    expect(resolucion.estado).toBe('parecidos')
    if (resolucion.estado === 'parecidos') {
      expect(resolucion.elegido).toBe(CATALOGO[0])
      expect(resolucion.candidatos[0]).toBe(CATALOGO[0])
      expect(resolucion.candidatos).toContain(CATALOGO[1])
    }
  })

  it('con varios por palabras los ofrece sin elegir ninguno', () => {
    const resolucion = resolverNombre('Plancha', CATALOGO)
    expect(resolucion).toEqual({ estado: 'parecidos', candidatos: [CATALOGO[4], CATALOGO[5]], elegido: null })
  })

  it('tolera errores de tipeo palabra por palabra', () => {
    const resolucion = resolverNombre('Saltos al cajón', CATALOGO)
    expect(resolucion.estado === 'parecidos' && resolucion.candidatos).toEqual([CATALOGO[3]])
  })

  it('sin nada parecido no encuentra ninguno', () => {
    expect(resolverNombre('Abdominales', CATALOGO)).toEqual({ estado: 'ninguno' })
    expect(resolverNombre('  ', CATALOGO)).toEqual({ estado: 'ninguno' })
  })
})

describe('distancia', () => {
  it('cuenta las letras cambiadas, agregadas o sacadas', () => {
    expect(distancia('sentadila', 'sentadilla')).toBe(1)
    expect(distancia('remo', 'remo')).toBe(0)
    expect(distancia('abc', '')).toBe(3)
  })
})
