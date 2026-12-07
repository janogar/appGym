import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

import { describe, expect, it, vi } from 'vitest'

type Oyente = (evento: unknown) => void

// Evalúa public/sw.js con un `self` falso y devuelve los oyentes que registró.
function cargarSw(ventanas: unknown[] = []) {
  const oyentes: Record<string, Oyente> = {}
  const showNotification = vi.fn(() => Promise.resolve())
  const openWindow = vi.fn(() => Promise.resolve())
  const falso = {
    addEventListener: (tipo: string, fn: Oyente) => {
      oyentes[tipo] = fn
    },
    skipWaiting: vi.fn(),
    registration: { showNotification },
    clients: {
      claim: vi.fn(() => Promise.resolve()),
      matchAll: vi.fn(() => Promise.resolve(ventanas)),
      openWindow,
    },
    location: { origin: 'https://erreme.ejemplo' },
  }
  const codigo = readFileSync(resolve(__dirname, '../public/sw.js'), 'utf8')
  new Function('self', codigo)(falso)
  return { oyentes, showNotification, openWindow, falso }
}

function eventoPush(datos: unknown) {
  const esperas: Promise<unknown>[] = []
  return {
    evento: { data: { json: () => datos }, waitUntil: (p: Promise<unknown>) => esperas.push(p) },
    terminar: () => Promise.all(esperas),
  }
}

function eventoClic(url: string) {
  const esperas: Promise<unknown>[] = []
  const close = vi.fn()
  return {
    evento: { notification: { close, data: { url } }, waitUntil: (p: Promise<unknown>) => esperas.push(p) },
    close,
    terminar: () => Promise.all(esperas),
  }
}

describe('sw.js', () => {
  it('no registra handler fetch', () => {
    const { oyentes } = cargarSw()
    expect(Object.keys(oyentes).sort()).toEqual(['activate', 'install', 'notificationclick', 'push'])
  })

  it('push muestra la notificación con título, cuerpo, ícono y la url del día', async () => {
    const { oyentes, showNotification } = cargarSw()
    const { evento, terminar } = eventoPush({
      tipo: 'DIA_TERMINADO',
      jugadorId: 10,
      planId: 100,
      diaId: 1002,
      titulo: 'Erreme',
      cuerpo: 'Ana terminó el día',
    })

    oyentes.push(evento)
    await terminar()

    expect(showNotification).toHaveBeenCalledWith('Erreme', {
      body: 'Ana terminó el día',
      icon: '/icono-192.png',
      data: { url: '/jugadores/10/plan?plan=100&dia=1002' },
    })
  })

  it('push de prueba abre /avisos y un payload inválido no rompe', async () => {
    const { oyentes, showNotification } = cargarSw()
    const prueba = eventoPush({ tipo: 'PRUEBA', titulo: 'Prueba', cuerpo: 'Funciona' })
    oyentes.push(prueba.evento)
    await prueba.terminar()
    expect(showNotification).toHaveBeenLastCalledWith('Prueba', {
      body: 'Funciona',
      icon: '/icono-192.png',
      data: { url: '/avisos' },
    })

    const roto = { data: { json: () => { throw new Error('no es JSON') } }, waitUntil: vi.fn() }
    oyentes.push(roto)
    expect(showNotification).toHaveBeenLastCalledWith('Erreme', {
      body: '',
      icon: '/icono-192.png',
      data: { url: '/avisos' },
    })
  })

  it('notificationclick sin ventanas abre la url', async () => {
    const { oyentes, openWindow } = cargarSw([])
    const { evento, close, terminar } = eventoClic('/jugadores/10/rm')

    oyentes.notificationclick(evento)
    await terminar()

    expect(close).toHaveBeenCalled()
    expect(openWindow).toHaveBeenCalledWith('/jugadores/10/rm')
  })

  it('notificationclick con una ventana del mismo origen la navega y la enfoca', async () => {
    const ventana = {
      url: 'https://erreme.ejemplo/hoy',
      navigate: vi.fn(() => Promise.resolve()),
      focus: vi.fn(() => Promise.resolve()),
    }
    const { oyentes, openWindow } = cargarSw([{ url: 'https://otro.ejemplo/', focus: vi.fn() }, ventana])
    const { evento, terminar } = eventoClic('/videos')

    oyentes.notificationclick(evento)
    await terminar()

    expect(ventana.navigate).toHaveBeenCalledWith('/videos')
    expect(ventana.focus).toHaveBeenCalled()
    expect(openWindow).not.toHaveBeenCalled()
  })
})
