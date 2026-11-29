import type { RouteObject } from 'react-router'

import { Auditoria } from './paginas/Auditoria'
import { CambiarPassword } from './paginas/CambiarPassword'
import { Codigos } from './paginas/Codigos'
import { EditorPlanAsignado } from './paginas/EditorPlanAsignado'
import { EditorPlantilla } from './paginas/EditorPlantilla'
import { Ejercicios } from './paginas/Ejercicios'
import { PlanDeJugador, ProgresoDeJugador } from './paginas/JugadorEntrenador'
import { Jugadores } from './paginas/Jugadores'
import { Login } from './paginas/Login'
import { NoEncontrada } from './paginas/NoEncontrada'
import { InicioSegunRol, Plan } from './paginas/Plan'
import { PlantillasSegunRol } from './paginas/PlantillasAdmin'
import { Progreso } from './paginas/Progreso'
import { Registro } from './paginas/Registro'
import { RM } from './paginas/RM'
import { SinPermiso } from './paginas/SinPermiso'
import { Usuarios } from './paginas/Usuarios'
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
              { path: '/', element: <InicioSegunRol /> },
              { path: '/cambiar-password', element: <CambiarPassword /> },
              { path: '/sin-permiso', element: <SinPermiso /> },
              {
                element: <RequiereSesion roles={['JUGADOR']} />,
                children: [
                  { path: '/plan', element: <Plan /> },
                  { path: '/rm', element: <RM /> },
                  { path: '/progreso', element: <Progreso /> },
                ],
              },
              {
                element: <RequiereSesion roles={['ENTRENADOR']} />,
                children: [
                  { path: '/jugadores', element: <Jugadores /> },
                  { path: '/jugadores/:id/plan', element: <PlanDeJugador /> },
                  { path: '/jugadores/:id/progreso', element: <ProgresoDeJugador /> },
                  { path: '/jugadores/:id/planes/:planId/editar', element: <EditorPlanAsignado /> },
                  { path: '/codigos', element: <Codigos /> },
                ],
              },
              {
                // El ADMIN las usa con su propia lista, en solo lectura y con más acciones (decisión 111).
                element: <RequiereSesion roles={['ENTRENADOR', 'ADMIN']} />,
                children: [
                  { path: '/plantillas', element: <PlantillasSegunRol /> },
                  { path: '/plantillas/:id', element: <EditorPlantilla /> },
                  { path: '/ejercicios', element: <Ejercicios /> },
                ],
              },
              {
                element: <RequiereSesion roles={['ADMIN']} />,
                children: [
                  { path: '/usuarios', element: <Usuarios /> },
                  { path: '/auditoria', element: <Auditoria /> },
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
