# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## T62. ADMIN: auditoría en una lista legible — acordado el 2026-11-29

Sobre `GET /api/auditoria`, que ya existe (del más nuevo al más viejo, con `tipo`, `actorId`, `afectadoId`, `fecha` y `detalle`). La API no cambia.

- **Ruta y menú:** `/auditoria`, solo ADMIN, con "Auditoría" en el menú después de "Ejercicios".
- **Cada evento:** un renglón, agrupados por día con encabezados ("Hoy", "Ayer", "lun 23/11", y el año si no es el actual), con la hora en Buenos Aires.
  - El tipo en palabras: "Login fallido", "Bloqueo automático", "Bloqueo", "Desbloqueo", "Reset de contraseña", "RM cargado", "RM editado", "RM borrado", "Ejercicio borrado", "Ejercicio desactivado", "Ejercicio reactivado", "Ejercicios unificados", "Jugador desactivado", "Jugador reactivado", "Entrenador dado de baja", "Entrenador reactivado", "Jugador reasignado" y "Cuenta borrada".
  - Quién y a quién: "Ana Pérez → Juan Gómez", o "Sistema → Juan Gómez" con `actorId` null; si el afectado es el mismo actor (los ejercicios), solo el actor. Los nombres salen de `GET /api/usuarios`; un id que no está, o un null de una cuenta borrada, es "Cuenta borrada".
  - Un badge de color por grupo (accesos, RM, ejercicios y cuentas) y el detalle abajo, en texto chico.
- **Detalle de RM legible:** la web reconoce los tres formatos de RM ("Ejercicio 12, 100.0 kg (carga)", "… del 2026-11-20 → …" y "… kg del 2026-11-20"), cambia "Ejercicio 12" por el nombre (de `GET /api/ejercicios?incluirInactivos=true`) y muestra "100 kg" y "20/11/2026". Si el texto no tiene el formato esperado, va tal cual. Los demás detalles ya traen nombres.
- **Filtros:** un `SegmentedControl` (o un `Select` si no entra en 375 px) "Todos / Accesos / RM / Ejercicios / Cuentas" en `?grupo=`, y un buscador por nombre de persona (actor o afectado) sin mayúsculas ni tildes, filtrados en el cliente sobre un único pedido. 50 por vez, con "Mostrando 50 de N" y "Ver más", como en T54. Sin eventos: "Todavía no hay eventos"; con un filtro que no deja ninguno: "No hay eventos con ese filtro".
- **Errores:** un error de la auditoría va en un `Alert` arriba con "Reintentar". Si fallan solo los nombres (usuarios o ejercicios), la lista se muestra igual, con los ids ("Usuario 7" o el detalle tal cual).
- **Terminado cuando:** hay tests de Vitest con MSW de la lista con eventos de varios tipos (texto del tipo, nombres, "Sistema", "Cuenta borrada" y el agrupado por día), del detalle de RM traducido y de uno con otro formato que queda tal cual, del filtro por grupo y el buscador, y del menú del ADMIN. `./mvnw test` y `./mvnw verify` en verde. Probado a mano en 375 px.

**Decisión nueva 112** (entra a `DECISIONS.md` al cerrar T62):

> **112. Auditoría del ADMIN en la web.** El ADMIN ve la auditoría en `/auditoria`, agrupada por día y del más nuevo al más viejo, con el tipo en palabras, los nombres del actor y del afectado ("Sistema" o "Cuenta borrada" cuando no hay), y filtros por grupo y por persona sobre un único pedido, mostrando 50 por vez. En los eventos de RM, la web cambia el id del ejercicio por su nombre, y muestra el texto tal cual si no lo reconoce. La API no cambia. Aprobada el 2026-11-29 (con /acordar); se aplica en T62.

## T63. PWA y cierre del paso 8 — acordado el 2026-11-29 (solo la PWA)

Solo la parte de la PWA. El cierre del paso (prueba en un celular real con los tres roles en el servidor, README de despliegue, HTTPS y merge a `main`, 91) no se acordó acá.

- **Cómo se arma:** archivos estáticos a mano en `web/public/` (`manifest.webmanifest` y los íconos), que Vite copia a `dist` y Spring sirve como cualquier estático (el fallback de 87 no los toca). Sin `vite-plugin-pwa` ni dependencias nuevas.
- **Service worker:** ninguno (86: sin modo offline). Si en la prueba real Chrome de Android no ofrece instalarla, se suma un `sw.js` mínimo sin caché que deja pasar todos los pedidos a la red.
- **Manifest:** `name` y `short_name` "Erreme" (102), `description` "Entrenamiento para jugadores y entrenadores", `lang` "es", `start_url` y `scope` "/", `display` "standalone", sin `orientation` fija, `background_color` `#ffffff`, `theme_color` `#228be6`, e `icons` de 192 y 512 (`any`) y 512 (`maskable`).
- **Íconos:** una "E" blanca en negrita sobre un cuadrado azul `#228be6`, desde un SVG versionado (`web/iconos/erreme.svg`); los PNG se generan desde ese SVG con un script de una sola vez, sin sumarlo al `package.json`: `icono-192.png`, `icono-512.png`, `icono-maskable-512.png` (con margen de seguridad), `apple-touch-icon.png` (180 px) y `favicon.svg`. Se reemplaza fácil si después hay un logo.
- **`index.html`:** `<link rel="manifest">`, `<link rel="icon" type="image/svg+xml">`, `<link rel="apple-touch-icon">`, dos `<meta name="theme-color">` con `media` para el tema claro (azul) y el oscuro (el fondo oscuro de Mantine), y `<meta name="apple-mobile-web-app-title" content="Erreme">`.
- **Sin botón "Instalar" en la app:** se instala desde el menú del navegador, y el README lo explica en una línea por plataforma.
- **Cómo se comprueba la PWA:** un test de Vitest lee `public/manifest.webmanifest` (`name` y `short_name` "Erreme", `display` standalone y que cada ícono exista con su tamaño); un test de Spring con un estático de prueba (como `SpaFallbackTest`) comprueba que `/manifest.webmanifest` vuelve con 200 y `application/manifest+json`, no con `index.html` (si Spring no conoce el tipo, se agrega el mapeo); `./mvnw test` y `./mvnw verify` en verde; en el panel del navegador, "Application → Manifest" o Lighthouse sin errores de instalabilidad. La instalación real queda para el cierre.

**Decisión nueva 113** (entra a `DECISIONS.md` al cerrar T63):

> **113. PWA sin service worker.** La web es instalable con un `manifest.webmanifest` estático en `web/public/` ("Erreme", `display: standalone`, `theme_color` `#228be6`) y los íconos generados desde un SVG versionado, sin plugins ni service worker. Si Chrome de Android no ofrece instalarla en la prueba real, se suma un `sw.js` mínimo sin caché que deja pasar todo a la red. No hay botón "Instalar" en la app: se instala desde el menú del navegador. Concreta la decisión 86. Aprobada el 2026-11-29 (con /acordar); se aplica en T63.
