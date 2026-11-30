import { MantineProvider } from '@mantine/core'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { describe, expect, it } from 'vitest'

import { BotonVideo, ModalVideo, type VideoAbierto } from './ModalVideo'
import { construirUrlYoutube, embedYoutube, parsearYoutube } from './youtube'

function DemoVideo({ nombre, url }: { nombre: string; url: string | null }) {
  const [abierto, setAbierto] = useState<VideoAbierto | null>(null)
  return (
    <MantineProvider>
      <BotonVideo nombre={nombre} video={url} alAbrir={setAbierto} />
      <ModalVideo video={abierto} alCerrar={() => setAbierto(null)} />
    </MantineProvider>
  )
}

describe('parsearYoutube y embedYoutube', () => {
  it('acepta watch, youtu.be, shorts y embed preservando start/t y end', () => {
    expect(parsearYoutube('https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=1m30s&end=120')).toEqual({
      id: 'dQw4w9WgXcQ',
      start: 90,
      end: 120,
    })
    expect(embedYoutube('https://youtu.be/dQw4w9WgXcQ?si=abc&t=15&end=45')).toBe(
      'https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?start=15&end=45',
    )
    expect(embedYoutube('http://m.youtube.com/shorts/AbCdEf_12-3/')).toBe(
      'https://www.youtube-nocookie.com/embed/AbCdEf_12-3',
    )
    expect(embedYoutube('https://www.youtube.com/embed/AbCdEf_12-3?start=10')).toBe(
      'https://www.youtube-nocookie.com/embed/AbCdEf_12-3?start=10',
    )
    expect(construirUrlYoutube('dQw4w9WgXcQ', 10, 40)).toBe('https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=10&end=40')
  })

  it('rechaza otros dominios, formatos inválidos y end <= start', () => {
    expect(parsearYoutube('https://vimeo.com/12345')).toBeNull()
    expect(parsearYoutube('https://youtube.com.evil.com/watch?v=dQw4w9WgXcQ')).toBeNull()
    expect(parsearYoutube('https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=30&end=30')).toBeNull()
    expect(parsearYoutube('https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=40&end=20')).toBeNull()
    expect(embedYoutube('https://www.youtube.com/watch?v=corto')).toBeNull()
  })
})

describe('BotonVideo y ModalVideo', () => {
  it('no monta iframe antes de abrir, lo carga al tocar ▶ y lo desmonta al cerrar', async () => {
    render(<DemoVideo nombre="Sentadilla" url="https://www.youtube.com/watch?v=dQw4w9WgXcQ&start=12&end=50" />)

    expect(document.querySelector('iframe')).not.toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Ver video de Sentadilla' }))

    const modal = await screen.findByRole('dialog', { name: 'Sentadilla' })
    const iframe = within(modal).getByTitle('Video de Sentadilla')
    expect(iframe).toHaveAttribute('src', 'https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?start=12&end=50')

    await userEvent.keyboard('{Escape}')
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Sentadilla' })).not.toBeInTheDocument())
    expect(document.querySelector('iframe')).not.toBeInTheDocument()
  })

  it('no muestra botón sin video o con link inválido', () => {
    const { rerender } = render(<DemoVideo nombre="Sentadilla" url={null} />)
    expect(screen.queryByRole('button', { name: 'Ver video de Sentadilla' })).not.toBeInTheDocument()

    rerender(<DemoVideo nombre="Sentadilla" url="https://vimeo.com/12345" />)
    expect(screen.queryByRole('button', { name: 'Ver video de Sentadilla' })).not.toBeInTheDocument()
  })
})
