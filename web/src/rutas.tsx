import type { RouteObject } from 'react-router'

import { CambiarPassword } from './paginas/CambiarPassword'
import { Inicio } from './paginas/Inicio'
import { Login } from './paginas/Login'
import { NoEncontrada } from './paginas/NoEncontrada'
import { Registro } from './paginas/Registro'
import { SinPermiso } from './paginas/SinPermiso'
import { Marco } from './sesion/Marco'
import { ProveedorSesion } from './sesion/ProveedorSesion'
import { RequiereSesion } from './sesion/RequiereSesion'

// Las rutas de cada rol van dentro del Marco con su propia guardia, por ejemplo
// { element: <RequiereSesion roles={['ADMIN']} />, children: [...] }.
export const rutas: RouteObject[] = [
  {
    element: <ProveedorSesion />,
    children: [
      { path: '/login', element: <Login /> },
      { path: '/registro', element: <Registro /> },
      {
        element: <RequiereSesion />,
        children: [
          {
            element: <Marco />,
            children: [
              { path: '/', element: <Inicio /> },
              { path: '/cambiar-password', element: <CambiarPassword /> },
              { path: '/sin-permiso', element: <SinPermiso /> },
            ],
          },
        ],
      },
      { path: '*', element: <NoEncontrada /> },
    ],
  },
]
