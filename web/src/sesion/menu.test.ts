import { describe, expect, it } from 'vitest'

import { MENU, menuDe, menuVisible, rutaActiva } from './menu'

describe('entrada marcada del menú', () => {
  it('en el plan, el progreso y el editor del plan de un jugador marca "Jugadores"', () => {
    const entradas = menuDe('ENTRENADOR')
    expect(rutaActiva(entradas, '/jugadores/9/plan')).toBe('/jugadores')
    expect(rutaActiva(entradas, '/jugadores/9/progreso')).toBe('/jugadores')
    expect(rutaActiva(entradas, '/jugadores/9/planes/3/editar')).toBe('/jugadores')
  })

  it('cada página de una entrada sigue marcando la suya', () => {
    for (const entrada of MENU) {
      expect(rutaActiva(MENU, entrada.ruta)).toBe(entrada.ruta)
    }
    expect(rutaActiva(menuDe('ENTRENADOR'), '/plantillas/4')).toBe('/plantillas')
  })

  it('un prefijo que no es de la entrada no la marca', () => {
    expect(rutaActiva(MENU, '/jugadoresX')).toBeUndefined()
    // "/plan" es prefijo de "/plantillas", pero no es su entrada.
    expect(rutaActiva(menuDe('JUGADOR'), '/plantillas')).toBeUndefined()
    expect(rutaActiva(MENU, '/plantillas')).toBe('/plantillas')
    expect(rutaActiva(MENU, '/sin-permiso')).toBeUndefined()
    expect(rutaActiva(MENU, '/')).toBeUndefined()
  })

  it('si dos entradas coinciden, marca solo la más larga', () => {
    const entradas = [
      { etiqueta: 'A', ruta: '/a', roles: ['ADMIN'] as const },
      { etiqueta: 'AB', ruta: '/a/b', roles: ['ADMIN'] as const },
    ]
    expect(rutaActiva(entradas, '/a/b/c')).toBe('/a/b')
    expect(rutaActiva(entradas, '/a/c')).toBe('/a')
  })
})

describe('entrada "Mis videos"', () => {
  it('solo el jugador la tiene en el menú', () => {
    expect(menuDe('JUGADOR').map((e) => e.ruta)).toContain('/videos')
    expect(menuDe('ENTRENADOR').map((e) => e.ruta)).not.toContain('/videos')
  })

  it('menuVisible la quita sin la función ni clips y la deja en otro caso', () => {
    const entradas = menuDe('JUGADOR')
    expect(menuVisible(entradas, { verVideos: false }).map((e) => e.ruta)).not.toContain('/videos')
    expect(menuVisible(entradas, { verVideos: true })).toEqual(entradas)
    expect(menuVisible(entradas, { verVideos: false })).toHaveLength(entradas.length - 1)
  })
})
