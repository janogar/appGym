import type { RouteObject } from 'react-router'

import { Login } from './paginas/Login'
import { NoEncontrada } from './paginas/NoEncontrada'
import { Marco } from './sesion/Marco'
import { ProveedorSesion } from './sesion/ProveedorSesion'
import { RequiereSesion } from './sesion/RequiereSesion'

// Cada página baja en su propio chunk (decisión 119); el login, el marco y la 404 vienen con la app.
// Las rutas de cada rol van dentro del Marco con su propia guardia, por ejemplo
// { element: <RequiereSesion roles={['ADMIN']} />, children: [...] }.
export const rutas: RouteObject[] = [
  {
    element: <ProveedorSesion />,
    children: [
      { path: '/login', element: <Login /> },
      {
        path: '/registro',
        lazy: () => import('./paginas/Registro').then((m) => ({ Component: m.Registro })),
      },
      {
        element: <RequiereSesion />,
        children: [
          {
            element: <Marco />,
            children: [
              {
                path: '/',
                lazy: () => import('./paginas/Plan').then((m) => ({ Component: m.InicioSegunRol })),
              },
              {
                path: '/cambiar-password',
                lazy: () => import('./paginas/CambiarPassword').then((m) => ({ Component: m.CambiarPassword })),
              },
              {
                path: '/sin-permiso',
                lazy: () => import('./paginas/SinPermiso').then((m) => ({ Component: m.SinPermiso })),
              },
              {
                element: <RequiereSesion roles={['JUGADOR', 'ENTRENADOR']} />,
                children: [
                  {
                    path: '/avisos',
                    lazy: () => import('./paginas/Avisos').then((m) => ({ Component: m.Avisos })),
                  },
                ],
              },
              {
                element: <RequiereSesion roles={['JUGADOR']} />,
                children: [
                  {
                    path: '/plan',
                    lazy: () => import('./paginas/Plan').then((m) => ({ Component: m.Plan })),
                  },
                  { path: '/rm', lazy: () => import('./paginas/RM').then((m) => ({ Component: m.RM })) },
                  {
                    path: '/videos',
                    lazy: () => import('./paginas/Videos').then((m) => ({ Component: m.Videos })),
                  },
                  {
                    path: '/progreso',
                    lazy: () => import('./paginas/Progreso').then((m) => ({ Component: m.Progreso })),
                  },
                ],
              },
              {
                element: <RequiereSesion roles={['ENTRENADOR']} />,
                children: [
                  {
                    path: '/hoy',
                    lazy: () => import('./paginas/PanelEntrenador').then((m) => ({ Component: m.PanelEntrenador })),
                  },
                  {
                    path: '/jugadores',
                    lazy: () => import('./paginas/Jugadores').then((m) => ({ Component: m.Jugadores })),
                  },
                  {
                    path: '/jugadores/:id/plan',
                    lazy: () => import('./paginas/JugadorEntrenador').then((m) => ({ Component: m.PlanDeJugador })),
                  },
                  {
                    path: '/jugadores/:id/progreso',
                    lazy: () => import('./paginas/JugadorEntrenador').then((m) => ({ Component: m.ProgresoDeJugador })),
                  },
                  {
                    path: '/jugadores/:id/rm',
                    lazy: () => import('./paginas/JugadorEntrenador').then((m) => ({ Component: m.RMDeJugador })),
                  },
                  {
                    path: '/jugadores/:id/videos',
                    lazy: () => import('./paginas/JugadorEntrenador').then((m) => ({ Component: m.VideosDeJugador })),
                  },
                  {
                    path: '/jugadores/:id/planes/:planId/editar',
                    lazy: () => import('./paginas/EditorPlanAsignado').then((m) => ({ Component: m.EditorPlanAsignado })),
                  },
                  {
                    path: '/codigos',
                    lazy: () => import('./paginas/Codigos').then((m) => ({ Component: m.Codigos })),
                  },
                ],
              },
              {
                // El ADMIN las usa con su propia lista, en solo lectura y con más acciones (decisión 111).
                element: <RequiereSesion roles={['ENTRENADOR', 'ADMIN']} />,
                children: [
                  {
                    path: '/plantillas',
                    lazy: () => import('./paginas/PlantillasAdmin').then((m) => ({ Component: m.PlantillasSegunRol })),
                  },
                  {
                    path: '/plantillas/:id',
                    lazy: () => import('./paginas/EditorPlantilla').then((m) => ({ Component: m.EditorPlantilla })),
                  },
                  {
                    path: '/ejercicios',
                    lazy: () => import('./paginas/Ejercicios').then((m) => ({ Component: m.Ejercicios })),
                  },
                ],
              },
              {
                element: <RequiereSesion roles={['ADMIN']} />,
                children: [
                  {
                    path: '/usuarios',
                    lazy: () => import('./paginas/Usuarios').then((m) => ({ Component: m.Usuarios })),
                  },
                  {
                    path: '/auditoria',
                    lazy: () => import('./paginas/Auditoria').then((m) => ({ Component: m.Auditoria })),
                  },
                ],
              },
            ],
          },
        ],
      },
      { path: '*', element: <NoEncontrada /> },
    ],
  },
]
