import {
  ActionIcon,
  AppShell,
  Burger,
  Group,
  NavLink,
  Title,
  useComputedColorScheme,
  useMantineColorScheme,
} from '@mantine/core'
import { useDisclosure } from '@mantine/hooks'
import { Link, Outlet, useLocation } from 'react-router'

import { useSesion } from './contexto'
import { menuDe, rutaActiva } from './menu'

function BotonTema() {
  const { setColorScheme } = useMantineColorScheme()
  // Mantine guarda la elección en localStorage; por defecto sigue al sistema (86).
  const actual = useComputedColorScheme('light')
  const siguiente = actual === 'dark' ? 'light' : 'dark'
  return (
    <ActionIcon
      variant="default"
      size="lg"
      aria-label={siguiente === 'dark' ? 'Cambiar al tema oscuro' : 'Cambiar al tema claro'}
      onClick={() => setColorScheme(siguiente)}
    >
      <span aria-hidden>{siguiente === 'dark' ? '☾' : '☀'}</span>
    </ActionIcon>
  )
}

/** AppShell de las páginas con sesión: burger en el celular, barra lateral fija en pantallas grandes. */
export function Marco() {
  const { sesion, salir } = useSesion()
  const [abierto, { toggle, close }] = useDisclosure()
  const { pathname } = useLocation()

  if (sesion.estado !== 'con-sesion') {
    return null
  }
  // Con debeCambiarPassword el menú solo ofrece "Salir".
  const entradas = sesion.usuario.debeCambiarPassword ? [] : menuDe(sesion.usuario.rol)
  const marcada = rutaActiva(entradas, pathname)

  return (
    <AppShell
      header={{ height: 56 }}
      navbar={{ width: 240, breakpoint: 'sm', collapsed: { mobile: !abierto } }}
      padding="md"
    >
      <AppShell.Header>
        <Group h="100%" px="md" justify="space-between" wrap="nowrap">
          <Group gap="sm" wrap="nowrap">
            <Burger opened={abierto} onClick={toggle} hiddenFrom="sm" size="sm" aria-label="Menú" />
            <Title order={4}>Erreme</Title>
          </Group>
          <BotonTema />
        </Group>
      </AppShell.Header>
      <AppShell.Navbar p="sm" aria-label="Menú principal">
        {entradas.map((entrada) => (
          <NavLink
            key={entrada.ruta}
            component={Link}
            to={entrada.ruta}
            label={entrada.etiqueta}
            active={entrada.ruta === marcada}
            onClick={close}
          />
        ))}
        <NavLink component="button" label="Salir" onClick={() => void salir()} />
      </AppShell.Navbar>
      <AppShell.Main>
        <Outlet />
      </AppShell.Main>
    </AppShell>
  )
}
