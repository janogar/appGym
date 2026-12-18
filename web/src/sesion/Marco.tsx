import {
  ActionIcon,
  AppShell,
  Box,
  Burger,
  Divider,
  Group,
  NavLink,
  Title,
  useComputedColorScheme,
  useMantineColorScheme,
} from '@mantine/core'
import { useDisclosure, useMediaQuery } from '@mantine/hooks'
import { useQuery } from '@tanstack/react-query'
import { Link, Outlet, useLocation } from 'react-router'

import { cliente, pedir } from '../api/cliente'
import { IconoLuna, IconoMas, IconoSalir, IconoSol } from '../componentes/Iconos'
import { iconoDeRuta } from '../componentes/iconoDeRuta'
import { LogoErreme } from '../componentes/LogoErreme'
import { Campana } from './Campana'
import { useSesion } from './contexto'
import { type EntradaMenu, menuDe, menuVisible, rutaActiva } from './menu'
import type { Rol } from './token'

const RUTAS_BARRA_INFERIOR: Record<Rol, readonly string[]> = {
  JUGADOR: ['/plan', '/rm', '/progreso'],
  ENTRENADOR: ['/hoy', '/jugadores', '/plantillas', '/ejercicios'],
  ADMIN: ['/usuarios', '/plantillas', '/ejercicios', '/auditoria'],
}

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
      {siguiente === 'dark' ? <IconoLuna size={17} /> : <IconoSol size={17} />}
    </ActionIcon>
  )
}

function entradasBarraInferior(entradas: readonly EntradaMenu[], rol: Rol): EntradaMenu[] {
  const rutas = RUTAS_BARRA_INFERIOR[rol]
  return entradas.filter((entrada) => rutas.includes(entrada.ruta))
}

/** AppShell de las páginas con sesión: barra lateral en escritorio y barra inferior ergonómica en el celular. */
export function Marco() {
  const { sesion, salir } = useSesion()
  const [abierto, { toggle, close }] = useDisclosure()
  const { pathname } = useLocation()
  const esCelular = useMediaQuery('(max-width: 47.99em)') ?? false
  const usuario = sesion.estado === 'con-sesion' ? sesion.usuario : null
  // "Mis videos" depende de la función de clips o de tener algún clip: solo el JUGADOR lo consulta.
  const consultaVideos = usuario?.rol === 'JUGADOR' && !usuario.debeCambiarPassword
  const idJugador = usuario?.id ?? 0
  const jugador = useQuery({
    queryKey: ['jugador', idJugador],
    queryFn: () => pedir(cliente.GET('/api/jugadores/{id}', { params: { path: { id: idJugador } } })),
    enabled: consultaVideos,
  })
  const clips = useQuery({
    queryKey: ['clips-jugador', idJugador],
    queryFn: () =>
      pedir(cliente.GET('/api/jugadores/{jugadorId}/clips', { params: { path: { jugadorId: idJugador } } })),
    enabled: consultaVideos,
  })
  const verVideos = jugador.data?.funciones?.clips === true || (clips.data?.length ?? 0) > 0

  if (sesion.estado !== 'con-sesion') {
    return null
  }
  // Con debeCambiarPassword el menú solo ofrece "Salir".
  const entradas = sesion.usuario.debeCambiarPassword ? [] : menuVisible(menuDe(sesion.usuario.rol), { verVideos })
  const marcada = rutaActiva(entradas, pathname)
  const principales = entradas.filter((entrada) => entrada.ruta !== '/cambiar-password')
  const deCuenta = entradas.filter((entrada) => entrada.ruta === '/cambiar-password')
  const conBarraInferior = esCelular && !sesion.usuario.debeCambiarPassword
  const barraInferior = conBarraInferior ? entradasBarraInferior(entradas, sesion.usuario.rol) : []

  return (
    <AppShell
      header={{ height: 60 }}
      navbar={{ width: 248, breakpoint: 'sm', collapsed: { mobile: !abierto } }}
      padding="md"
    >
      <AppShell.Header>
        <Group h="100%" px="md" justify="space-between" wrap="nowrap">
          <Group gap="sm" wrap="nowrap">
            <Burger opened={abierto} onClick={toggle} hiddenFrom="sm" size="sm" aria-label="Menú" />
            <LogoErreme size={28} />
            <Title order={4} className="vk-brand">
              Erreme
            </Title>
          </Group>
          <Group gap="xs" wrap="nowrap">
            {sesion.usuario.rol !== 'ADMIN' && !sesion.usuario.debeCambiarPassword && (
              <Campana rol={sesion.usuario.rol} />
            )}
            <BotonTema />
            <ActionIcon
              variant="subtle"
              color="red"
              size="lg"
              aria-label="Cerrar sesión"
              title="Cerrar sesión"
              onClick={() => void salir()}
            >
              <IconoSalir size={17} />
            </ActionIcon>
          </Group>
        </Group>
      </AppShell.Header>
      <AppShell.Navbar
        px="sm"
        pt="sm"
        pb={conBarraInferior ? undefined : 'sm'}
        className={conBarraInferior ? 'vk-navbar-con-barra' : undefined}
        aria-label="Menú principal"
        style={{ display: 'flex', flexDirection: 'column', overflowY: 'auto' }}
      >
        <Box style={{ flex: 1 }}>
          {principales.map((entrada) => (
            <NavLink
              key={entrada.ruta}
              component={Link}
              to={entrada.ruta}
              label={entrada.etiqueta}
              leftSection={iconoDeRuta(entrada.ruta)}
              active={entrada.ruta === marcada}
              onClick={close}
            />
          ))}
        </Box>
        <div>
          {deCuenta.length > 0 && <Divider my="xs" />}
          {deCuenta.map((entrada) => (
            <NavLink
              key={entrada.ruta}
              component={Link}
              to={entrada.ruta}
              label={entrada.etiqueta}
              leftSection={iconoDeRuta(entrada.ruta)}
              active={entrada.ruta === marcada}
              onClick={close}
            />
          ))}
          <NavLink
            component="button"
            label="Salir"
            c="red"
            leftSection={<IconoSalir />}
            onClick={() => {
              close()
              void salir()
            }}
          />
        </div>
      </AppShell.Navbar>
      <AppShell.Main className={conBarraInferior ? 'vk-main-con-barra' : undefined}>
        <Outlet />
      </AppShell.Main>
      {conBarraInferior && (
        <nav className="vk-bottom-nav" aria-label="Navegación rápida">
          {barraInferior.map((entrada) => (
            <Link
              key={entrada.ruta}
              to={entrada.ruta}
              className="vk-bottom-item"
              data-active={entrada.ruta === marcada}
              onClick={close}
            >
              {iconoDeRuta(entrada.ruta)}
              <span>{entrada.etiqueta}</span>
            </Link>
          ))}
          <button
            type="button"
            className="vk-bottom-item"
            data-active={abierto}
            aria-expanded={abierto}
            onClick={toggle}
          >
            <IconoMas />
            <span>Más</span>
          </button>
        </nav>
      )}
    </AppShell>
  )
}
