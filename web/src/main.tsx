import '@mantine/core/styles.css'
import '@mantine/charts/styles.css'
import '@mantine/notifications/styles.css'
// Después de los estilos de Mantine: campos con 16 px en el celular (decisión 116).
import './tema.css'
import './volt.css'

import { MantineProvider } from '@mantine/core'
import { Notifications } from '@mantine/notifications'
import { QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'

import { crearQueryClient } from './api/consultas'
import { recargarAnteChunkViejo } from './recargaDeChunk'
import { rutas } from './rutas'
import { registrarServiceWorker } from './sesion/push'
import { tema } from './tema'

const router = createBrowserRouter(rutas)
recargarAnteChunkViejo(router)
registrarServiceWorker()
const queryClient = crearQueryClient()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    {/* El tema sigue al del sistema (decisión 86); la lista de los Select, alineada con el campo (T81). */}
    <MantineProvider theme={tema} defaultColorScheme="auto">
      {/* El aviso de RM subido (decisión 97). */}
      <Notifications />
      <QueryClientProvider client={queryClient}>
        <RouterProvider router={router} />
      </QueryClientProvider>
    </MantineProvider>
  </StrictMode>,
)
