import { MantineProvider } from '@mantine/core'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { type ComponentProps } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { servidor } from '../test/setup'
import { SensacionDia } from './SensacionDia'

const RUTA = '/api/jugadores/7/planes/1/dias/11/sensacion'

const SENSACION = {
  id: 4,
  cansancio: 3,
  esfuerzo: 7,
  dolor: 4,
  zonas: ['RODILLA', 'TOBILLO'] as ('RODILLA' | 'TOBILLO')[],
  creadoEn: '2026-11-30T15:00:00Z',
  editadoEn: '2026-11-30T16:00:00Z',
}

function renderizar(props: Partial<ComponentProps<typeof SensacionDia>> = {}) {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <MantineProvider>
      <QueryClientProvider client={queryClient}>
        <div id="comentario-dia-11">Comentario</div>
        <SensacionDia
          jugadorId={7}
          planId={1}
          diaId={11}
          sensacion={null}
          usaRpe
          soloLectura={false}
          esFuturo={false}
          destacada={false}
          editadoEl={null}
          idComentario="comentario-dia-11"
          {...props}
        />
      </QueryClientProvider>
    </MantineProvider>,
  )
}

function tarjeta(nombre = '¿Cómo terminaste?') {
  return screen.getByRole('region', { name: nombre })
}

async function elegir(grupo: string, valor: string) {
  await userEvent.click(within(within(tarjeta()).getByRole('group', { name: grupo })).getByRole('button', { name: valor }))
}

afterEach(() => {
  vi.restoreAllMocks()
})

describe('SensacionDia', () => {
  it('carga con zonas y manda el cuerpo en el orden de la lista fija', async () => {
    const cuerpos: unknown[] = []
    servidor.use(
      http.post(RUTA, async ({ request }) => {
        cuerpos.push(await request.json())
        return HttpResponse.json({ id: 4 }, { status: 201 })
      }),
    )
    renderizar()

    await elegir('Cansancio', '3')
    await elegir('Esfuerzo', '10')
    await elegir('Dolor', '4')
    await userEvent.click(within(within(tarjeta()).getByRole('group', { name: 'Zonas' })).getByLabelText('Tobillo'))
    await userEvent.click(within(within(tarjeta()).getByRole('group', { name: 'Zonas' })).getByLabelText('Rodilla'))
    await userEvent.click(within(tarjeta()).getByRole('button', { name: 'Guardar' }))

    await waitFor(() => expect(cuerpos).toHaveLength(1))
    expect(cuerpos[0]).toEqual({ cansancio: 3, esfuerzo: 10, dolor: 4, zonas: ['RODILLA', 'TOBILLO'] })
  })

  it('valida que estén los tres valores', async () => {
    renderizar()

    await elegir('Cansancio', '3')
    await userEvent.click(within(tarjeta()).getByRole('button', { name: 'Guardar' }))

    expect(within(tarjeta()).getByText('Elegí cansancio, esfuerzo y dolor')).toBeInTheDocument()
  })

  it('oculta las zonas con dolor 1 y las limpia al volver a 1', async () => {
    const cuerpos: unknown[] = []
    servidor.use(
      http.post(RUTA, async ({ request }) => {
        cuerpos.push(await request.json())
        return HttpResponse.json({ id: 4 }, { status: 201 })
      }),
    )
    renderizar()

    expect(within(tarjeta()).queryByRole('group', { name: 'Zonas' })).not.toBeInTheDocument()
    await elegir('Dolor', '3')
    await userEvent.click(within(tarjeta()).getByLabelText('Cadera'))
    await elegir('Dolor', '1')
    expect(within(tarjeta()).queryByRole('group', { name: 'Zonas' })).not.toBeInTheDocument()
    await elegir('Cansancio', '2')
    await elegir('Esfuerzo', '5')
    await userEvent.click(within(tarjeta()).getByRole('button', { name: 'Guardar' }))

    await waitFor(() => expect(cuerpos).toHaveLength(1))
    expect(cuerpos[0]).toEqual({ cansancio: 2, esfuerzo: 5, dolor: 1, zonas: [] })
  })

  it('con datos muestra el resumen y "Cambiar" hace el PUT precargado', async () => {
    const cuerpos: unknown[] = []
    servidor.use(
      http.put(RUTA, async ({ request }) => {
        cuerpos.push(await request.json())
        return HttpResponse.json({ id: 4 })
      }),
    )
    renderizar({ sensacion: SENSACION, editadoEl: '30/11' })

    expect(within(tarjeta()).getByText('Cansancio 3/5 · Esfuerzo 7/10 · Dolor 4/5 · rodilla, tobillo')).toBeInTheDocument()
    expect(within(tarjeta()).getByText('Editado el 30/11')).toBeInTheDocument()
    await userEvent.click(within(tarjeta()).getByRole('button', { name: 'Cambiar' }))
    expect(within(within(tarjeta()).getByRole('group', { name: 'Esfuerzo' })).getByRole('button', { name: '7' })).toHaveAttribute(
      'aria-pressed',
      'true',
    )
    await elegir('Esfuerzo', '9')
    await userEvent.click(within(tarjeta()).getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() => expect(cuerpos).toHaveLength(1))
    expect(cuerpos[0]).toEqual({ cansancio: 3, esfuerzo: 9, dolor: 4, zonas: ['RODILLA', 'TOBILLO'] })
  })

  it('borra con confirmación', async () => {
    let borrado = 0
    servidor.use(
      http.delete(RUTA, () => {
        borrado++
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderizar({ sensacion: SENSACION })

    await userEvent.click(within(tarjeta()).getByRole('button', { name: 'Borrar' }))
    expect(within(tarjeta()).getByText('¿Borrar cómo terminaste?')).toBeInTheDocument()
    expect(borrado).toBe(0)
    await userEvent.click(within(tarjeta()).getByRole('button', { name: 'Sí, borrar' }))

    await waitFor(() => expect(borrado).toBe(1))
  })

  it('destacada cambia el título; sin destacar queda el título normal', () => {
    const { unmount } = renderizar({ destacada: true })
    expect(within(tarjeta()).getByRole('heading', { name: '¡Día completo! ¿Cómo terminaste?' })).toBeInTheDocument()
    unmount()
    renderizar({ destacada: false })
    expect(within(tarjeta()).getByRole('heading', { name: '¿Cómo terminaste?' })).toBeInTheDocument()
  })

  it('en un día futuro no muestra nada, tampoco en lectura', () => {
    const { unmount } = renderizar({ esFuturo: true, sensacion: SENSACION })
    expect(screen.queryByRole('region')).not.toBeInTheDocument()
    unmount()
    renderizar({ esFuturo: true, soloLectura: true, sensacion: SENSACION })
    expect(screen.queryByRole('region')).not.toBeInTheDocument()
  })

  it('con la función apagada y sin datos no aparece', () => {
    renderizar({ usaRpe: false })
    expect(screen.queryByRole('region')).not.toBeInTheDocument()
  })

  it('con la función apagada y con datos queda en solo lectura', () => {
    renderizar({ usaRpe: false, sensacion: SENSACION })

    expect(within(tarjeta()).getByText('Función desactivada · solo lectura')).toBeInTheDocument()
    expect(within(tarjeta()).getByText('Cansancio 3/5 · Esfuerzo 7/10 · Dolor 4/5 · rodilla, tobillo')).toBeInTheDocument()
    expect(within(tarjeta()).queryByRole('button', { name: 'Cambiar' })).not.toBeInTheDocument()
    expect(within(tarjeta()).queryByRole('button', { name: 'Borrar' })).not.toBeInTheDocument()
    expect(within(tarjeta()).queryByRole('button', { name: 'Escribirle al entrenador' })).not.toBeInTheDocument()
  })

  it('en lectura muestra "Cómo terminó" con las zonas y sin botones', () => {
    renderizar({ soloLectura: true, sensacion: SENSACION, editadoEl: '30/11' })

    const seccion = tarjeta('Cómo terminó')
    expect(within(seccion).getByText('Cansancio 3/5 · Esfuerzo 7/10 · Dolor 4/5 · rodilla, tobillo')).toBeInTheDocument()
    expect(within(seccion).getByText('Editado el 30/11')).toBeInTheDocument()
    expect(within(seccion).queryByRole('button')).not.toBeInTheDocument()
  })

  it('"Escribirle al entrenador" baja hasta el comentario del día', async () => {
    const espia = vi.spyOn(Element.prototype, 'scrollIntoView')
    renderizar()

    await userEvent.click(within(tarjeta()).getByRole('button', { name: 'Escribirle al entrenador' }))

    expect(espia).toHaveBeenCalledTimes(1)
    expect(espia.mock.contexts[0]).toBe(document.getElementById('comentario-dia-11'))
  })
})
