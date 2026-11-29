/// <reference types="node" />
import { readFileSync } from 'node:fs'
import { join } from 'node:path'

import { describe, expect, it } from 'vitest'

// El manifest de la PWA (decisiones 102 y 113): lo copia Vite de public/ a dist sin tocarlo.
// Vitest corre en web/ (npm test y ./mvnw verify).
const publico = join(process.cwd(), 'public')

type Icono = { src: string; sizes: string; type: string; purpose: string }

const manifest = JSON.parse(readFileSync(join(publico, 'manifest.webmanifest'), 'utf8')) as {
  name: string
  short_name: string
  display: string
  start_url: string
  icons: Icono[]
}

// Ancho y alto de un PNG: están en el bloque IHDR, en los bytes 16 a 23.
function tamanioPng(archivo: string): string {
  const datos = readFileSync(archivo)
  expect(datos.subarray(1, 4).toString('ascii')).toBe('PNG')
  return `${datos.readUInt32BE(16)}x${datos.readUInt32BE(20)}`
}

describe('manifest.webmanifest', () => {
  it('se llama Erreme y se abre como app', () => {
    expect(manifest.name).toBe('Erreme')
    expect(manifest.short_name).toBe('Erreme')
    expect(manifest.display).toBe('standalone')
    expect(manifest.start_url).toBe('/')
  })

  it('tiene los íconos de 192 y 512 y el maskable', () => {
    expect(manifest.icons.map((icono) => `${icono.sizes} ${icono.purpose}`)).toEqual([
      '192x192 any',
      '512x512 any',
      '512x512 maskable',
    ])
  })

  it('cada ícono existe y tiene el tamaño que declara', () => {
    for (const icono of manifest.icons) {
      expect(icono.type).toBe('image/png')
      expect(tamanioPng(join(publico, icono.src))).toBe(icono.sizes)
    }
  })

  it('el ícono de Apple tiene 180 px', () => {
    expect(tamanioPng(join(publico, 'apple-touch-icon.png'))).toBe('180x180')
  })
})
