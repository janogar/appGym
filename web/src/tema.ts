import { Alert, Badge, Button, Card, createTheme, Modal, Paper, SegmentedControl, Select } from '@mantine/core'

const volt = [
  '#f7fee7',
  '#ecfccb',
  '#d9f99d',
  '#c6f91f',
  '#a3e635',
  '#84cc16',
  '#65a30d',
  '#4d7c0f',
  '#3f6212',
  '#2b430d',
] as const

const dark = [
  '#F4F7FA',
  '#CBD5E1',
  '#94A3B8',
  '#64748B',
  '#273445',
  '#1E2936',
  '#161E29',
  '#0B0F14',
  '#0E141B',
  '#070A0E',
] as const

// La lista de los Select arranca en el borde izquierdo del campo (T81). Con 'bottom' (centrada),
// Mantine la ubica antes de darle el ancho del campo y queda corrida a la derecha: en Android
// ensancha la página y, con el teclado abierto, queda fuera de la pantalla.
export const tema = createTheme({
  colors: {
    volt,
    dark,
  },
  primaryColor: 'volt',
  primaryShade: { light: 8, dark: 3 },
  autoContrast: true,
  defaultRadius: 'md',
  radius: {
    xs: '4px',
    sm: '6px',
    md: '8px',
    lg: '10px',
    xl: '14px',
  },
  fontFamily: "'Inter', ui-sans-serif, -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif",
  headings: {
    fontFamily: "'Space Grotesk', 'Inter', ui-sans-serif, -apple-system, sans-serif",
    fontWeight: '700',
  },
  components: {
    Select: Select.extend({
      defaultProps: {
        comboboxProps: { position: 'bottom-start' },
      },
    }),
    Card: Card.extend({
      defaultProps: {
        radius: 'md',
      },
    }),
    Paper: Paper.extend({
      defaultProps: {
        radius: 'md',
      },
    }),
    Button: Button.extend({
      defaultProps: {
        radius: 'md',
      },
    }),
    Badge: Badge.extend({
      defaultProps: {
        radius: 'sm',
      },
    }),
    Alert: Alert.extend({
      defaultProps: {
        radius: 'md',
      },
    }),
    Modal: Modal.extend({
      defaultProps: {
        radius: 'lg',
      },
    }),
    SegmentedControl: SegmentedControl.extend({
      defaultProps: {
        radius: 'md',
      },
    }),
  },
})
