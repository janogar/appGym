import { useQuery } from '@tanstack/react-query'

import { cliente, pedir } from '../api/cliente'
import type { components } from '../api/esquema'

type Usuario = components['schemas']['UsuarioAdminResponse']

/** "Ana Pérez". */
export function nombreDeUsuario(usuario: Usuario): string {
  return [usuario.nombre, usuario.apellido].filter(Boolean).join(' ')
}

/** Los entrenadores, activos o no, para los nombres de las plantillas del ADMIN. */
export function useEntrenadores() {
  return useQuery({
    queryKey: ['usuarios', 'ENTRENADOR'],
    queryFn: () => pedir(cliente.GET('/api/usuarios', { params: { query: { rol: 'ENTRENADOR' } } })),
  })
}
