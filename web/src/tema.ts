import { createTheme, Select } from '@mantine/core'

// La lista de los Select arranca en el borde izquierdo del campo (T81). Con 'bottom' (centrada),
// Mantine la ubica antes de darle el ancho del campo y queda corrida a la derecha: en Android
// ensancha la página y, con el teclado abierto, queda fuera de la pantalla.
export const tema = createTheme({
  components: {
    Select: Select.extend({
      defaultProps: {
        comboboxProps: { position: 'bottom-start' },
      },
    }),
  },
})
