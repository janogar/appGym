import { describe, expect, it } from 'vitest'

import { distancia, normalizarVocabulario, resolverNombre } from './resolverNombres'

const CATALOGO = [
  { id: 1, nombre: 'Sentadilla' },
  { id: 2, nombre: 'Sentadilla frontal' },
  { id: 3, nombre: 'Remo con barra' },
  { id: 4, nombre: 'Salto al cajón (activación)' },
  { id: 5, nombre: 'Plancha frontal' },
  { id: 6, nombre: 'Plancha lateral' },
  { id: 7, nombre: 'Envión' },
  { id: 8, nombre: 'Arranque' },
  { id: 9, nombre: 'Arranque de potencia' },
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

describe('vocabulario aprendido en resolverNombre (decisión 140)', () => {
  it('normaliza sin tildes, en minúscula y sin espacios de más', () => {
    expect(normalizarVocabulario('  SentadílA   fróntal  ')).toBe('sentadila frontal')
  })

  it('con 1 confirmación sugiere ? con el ejercicio aprendido arriba y elegido', () => {
    const vocabulario = [{ texto: 'sentadila', ejercicioId: 1, confirmaciones: 1, actualizadoEn: '2026-12-01T10:00:00Z' }]
    expect(resolverNombre('Sentadila', CATALOGO, vocabulario)).toEqual({
      estado: 'parecidos',
      candidatos: [CATALOGO[0], CATALOGO[1]],
      elegido: CATALOGO[0],
    })

    // También con abreviaturas sin parecido en el nombre ("sq" para Sentadilla) o que aparecen dentro de otros ("arr").
    const vocabSq = [{ texto: 'sq', ejercicioId: 1, confirmaciones: 1, actualizadoEn: '2026-12-01T10:00:00Z' }]
    expect(resolverNombre('sq', CATALOGO, vocabSq)).toEqual({
      estado: 'parecidos',
      candidatos: [CATALOGO[0]],
      elegido: CATALOGO[0],
    })

    const vocabArr = [{ texto: 'arr', ejercicioId: 8, confirmaciones: 1, actualizadoEn: '2026-12-01T10:00:00Z' }]
    expect(resolverNombre('arr', CATALOGO, vocabArr)).toEqual({
      estado: 'parecidos',
      candidatos: [CATALOGO[7], CATALOGO[2], CATALOGO[8]],
      elegido: CATALOGO[7],
    })
  })

  it('con 2 o más confirmaciones resuelve ✓ aprendido', () => {
    const vocabulario = [{ texto: 'sentadila', ejercicioId: 1, confirmaciones: 2, actualizadoEn: '2026-12-01T10:00:00Z' }]
    expect(resolverNombre('Sentadíla', CATALOGO, vocabulario)).toEqual({
      estado: 'encontrado',
      ejercicio: CATALOGO[0],
      aprendido: true,
    })
  })

  it('una corrección reciente o un empate deja de usarse solo y ofrece los dos arriba', () => {
    // Corrección reciente: aunque Arranque tenga 5 viejas, Arranque de potencia (1 reciente) frena el uso automático.
    const corregido = [
      { texto: 'arr', ejercicioId: 8, confirmaciones: 5, actualizadoEn: '2026-12-01T10:00:00Z' },
      { texto: 'arr', ejercicioId: 9, confirmaciones: 1, actualizadoEn: '2026-12-01T11:00:00Z' },
    ]
    expect(resolverNombre('arr', CATALOGO, corregido)).toEqual({
      estado: 'parecidos',
      candidatos: [CATALOGO[7], CATALOGO[8], CATALOGO[2]],
      elegido: null,
    })

    // Sin ganador claro (3 vs 2).
    const dudoso = [
      { texto: 'arr', ejercicioId: 9, confirmaciones: 3, actualizadoEn: '2026-12-01T12:00:00Z' },
      { texto: 'arr', ejercicioId: 8, confirmaciones: 2, actualizadoEn: '2026-12-01T11:00:00Z' },
    ]
    expect(resolverNombre('arr', CATALOGO, dudoso)).toEqual({
      estado: 'parecidos',
      candidatos: [CATALOGO[8], CATALOGO[7], CATALOGO[2]],
      elegido: null,
    })

    // Ganador claro más reciente (6 vs 1) vuelve a usarse solo.
    const claro = [
      { texto: 'arr', ejercicioId: 9, confirmaciones: 6, actualizadoEn: '2026-12-01T13:00:00Z' },
      { texto: 'arr', ejercicioId: 8, confirmaciones: 1, actualizadoEn: '2026-12-01T10:00:00Z' },
    ]
    expect(resolverNombre('arr', CATALOGO, claro)).toEqual({
      estado: 'encontrado',
      ejercicio: CATALOGO[8],
      aprendido: true,
    })
  })

  it('un ejercicio desactivado (fuera del catálogo activo) no se usa solo', () => {
    const vocabulario = [{ texto: 'prensa', ejercicioId: 999, confirmaciones: 5, actualizadoEn: '2026-12-01T10:00:00Z' }]
    expect(resolverNombre('prensa', CATALOGO, vocabulario)).toEqual({ estado: 'ninguno' })
  })

  it('mantiene ✓ por palabras si la única entrada del vocabulario apunta al mismo ejercicio', () => {
    const vocabulario = [
      { texto: 'activacion cajon', ejercicioId: 4, confirmaciones: 1, actualizadoEn: '2026-12-01T10:00:00Z' },
    ]
    expect(resolverNombre('activacion cajon', CATALOGO, vocabulario)).toEqual({
      estado: 'encontrado',
      ejercicio: CATALOGO[3],
    })
  })
})

describe('distancia', () => {
  it('cuenta las letras cambiadas, agregadas o sacadas', () => {
    expect(distancia('sentadila', 'sentadilla')).toBe(1)
    expect(distancia('remo', 'remo')).toBe(0)
    expect(distancia('abc', '')).toBe(3)
  })
})
