import type { RouteObject } from 'react-router'

import { Inicio } from './paginas/Inicio'
import { Prueba } from './paginas/Prueba'

// Páginas de prueba de T42: sirven para probar el fallback de la SPA
// (recargar /prueba tiene que devolver index.html).
export const rutas: RouteObject[] = [
  { path: '/', element: <Inicio /> },
  { path: '/prueba', element: <Prueba /> },
]
