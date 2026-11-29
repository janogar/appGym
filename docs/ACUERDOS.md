# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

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
