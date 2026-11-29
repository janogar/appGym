/// <reference types="node" />
import { readFileSync } from 'node:fs'
import { join } from 'node:path'

import { MantineProvider, NumberInput, PasswordInput, Select, Textarea, TextInput } from '@mantine/core'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it } from 'vitest'

import { tema } from './tema'

// Campos con 16 px en pantallas chicas para que Safari no haga zoom al tocarlos (decisión 116, T76).
// jsdom no aplica media queries, así que el test lee la regla del CSS y comprueba que alcanza a los campos.
// Vitest deja vacíos los .css importados: se lee el archivo (Vitest corre en web/).
const css = readFileSync(join(process.cwd(), 'src', 'tema.css'), 'utf8')

function reglas(): CSSRuleList {
  const estilo = document.createElement('style')
  estilo.dataset.tema = ''
  estilo.textContent = css
  document.head.appendChild(estilo)
  return estilo.sheet!.cssRules
}

afterEach(() => {
  document.head.querySelectorAll('style[data-tema]').forEach((estilo) => estilo.remove())
})

describe('tema.css', () => {
  it('da 16 px a los campos solo debajo del breakpoint sm', () => {
    const todas = Array.from(reglas())

    // Una sola regla, dentro de la media query: en la computadora no cambia nada.
    expect(todas).toHaveLength(1)
    const media = todas[0] as CSSMediaRule
    expect(media.media.mediaText).toBe('(max-width: 47.99em)')

    const internas = Array.from(media.cssRules) as CSSStyleRule[]
    expect(internas).toHaveLength(1)
    expect(internas[0].selectorText).toBe('.mantine-Input-input')
    expect(internas[0].style.fontSize).toBe('16px')
  })

  it('la regla alcanza a todos los tipos de campo', () => {
    const selector = ((reglas()[0] as CSSMediaRule).cssRules[0] as CSSStyleRule).selectorText
    const { container } = render(
      <MantineProvider>
        <TextInput label="Texto" />
        <PasswordInput label="Contraseña" />
        <NumberInput label="Número" />
        <Select label="Opción" data={['A', 'B']} />
        <Textarea label="Notas" />
      </MantineProvider>,
    )

    // El campo tiene la clase, o la tiene el recuadro que lo envuelve: el <input> del PasswordInput
    // está dentro de un div .mantine-Input-input y hereda su tamaño (font-size: inherit en Mantine).
    const campos = container.querySelectorAll('input:not([type="hidden"]), textarea')
    expect(campos).toHaveLength(5)
    for (const campo of campos) {
      expect(campo.closest(selector)).not.toBeNull()
    }
  })
})

describe('tema.ts', () => {
  // La lista arranca en el borde izquierdo del campo para no correrse a la derecha en Android (T81).
  // jsdom no mide el layout: el test cubre la configuración, no la posición en pantalla.
  it('los Select abren la lista en bottom-start', async () => {
    render(
      <MantineProvider theme={tema}>
        <Select label="Ejercicio" data={['Activación escapular', 'Sentadilla']} searchable />
      </MantineProvider>,
    )

    await userEvent.click(screen.getByLabelText('Ejercicio', { selector: 'input' }))

    const opcion = await screen.findByRole('option', { name: 'Activación escapular', hidden: true })
    expect(opcion.closest('[data-position]')).toHaveAttribute('data-position', 'bottom-start')
  })
})
