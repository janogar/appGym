import { QueryClient } from '@tanstack/react-query'

import { reintentar } from './errores'

/** El QueryClient de la web: las consultas no reintentan los 4xx (T70). Las mutaciones, sin reintentos. */
export function crearQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: { retry: reintentar },
    },
  })
}
