import { Alert, Loader, Stack, Text, Title } from '@mantine/core'
import { useQuery } from '@tanstack/react-query'

import { cliente, pedir } from '../api/cliente'
import { ErrorApi } from '../api/errores'
import { useSesion } from '../sesion/contexto'
import { NOMBRE_DEL_ROL } from '../sesion/token'

// Inicio provisorio: las tareas de cada rol lo reemplazan.
export function Inicio() {
  const { sesion } = useSesion()
  const yo = useQuery({
    queryKey: ['yo'],
    queryFn: () => pedir(cliente.GET('/api/yo')),
  })

  if (sesion.estado !== 'con-sesion') {
    return null
  }
  return (
    <Stack>
      {yo.isPending && <Loader aria-label="Cargando" />}
      {yo.isError && (
        // Un error (también un 403) se muestra en la pantalla, sin redirigir.
        <Alert color="red" role="alert">
          {yo.error instanceof ErrorApi ? yo.error.detalle : 'Ocurrió un error inesperado.'}
        </Alert>
      )}
      {yo.isSuccess && <Title order={1}>Hola, {yo.data.nombre}</Title>}
      <Text>Rol: {NOMBRE_DEL_ROL[sesion.usuario.rol]}</Text>
    </Stack>
  )
}
