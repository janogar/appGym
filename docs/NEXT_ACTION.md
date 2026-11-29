# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T63. PWA y cierre del paso 8 (M)

Vigesimotercera y última tarea del paso 8 (decisiones 86, 87, 91, 101, 102, 113 y 114; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). La web instalable como PWA y el cierre del paso: prueba en un celular real con los tres roles en el servidor, README de despliegue al día, HTTPS confirmado y merge a `main`.

### Acordado con el usuario (2026-11-29, con /acordar)

Solo la parte de la PWA. El cierre del paso (prueba en un celular real con los tres roles en el servidor, README de despliegue, HTTPS y merge a `main`, 91) no se acordó acá.

- **Cómo se arma:** archivos estáticos a mano en `web/public/` (`manifest.webmanifest` y los íconos), que Vite copia a `dist` y Spring sirve como cualquier estático (el fallback de 87 no los toca). Sin `vite-plugin-pwa` ni dependencias nuevas.
- **Service worker:** ninguno (86: sin modo offline). Si en la prueba real Chrome de Android no ofrece instalarla, se suma un `sw.js` mínimo sin caché que deja pasar todos los pedidos a la red.
- **Manifest:** `name` y `short_name` "Erreme" (102), `description` "Entrenamiento para jugadores y entrenadores", `lang` "es", `start_url` y `scope` "/", `display` "standalone", sin `orientation` fija, `background_color` `#ffffff`, `theme_color` `#228be6`, e `icons` de 192 y 512 (`any`) y 512 (`maskable`).
- **Íconos:** una "E" blanca en negrita sobre un cuadrado azul `#228be6`, desde un SVG versionado (`web/iconos/erreme.svg`); los PNG se generan desde ese SVG con un script de una sola vez, sin sumarlo al `package.json`: `icono-192.png`, `icono-512.png`, `icono-maskable-512.png` (con margen de seguridad), `apple-touch-icon.png` (180 px) y `favicon.svg`. Se reemplaza fácil si después hay un logo.
- **`index.html`:** `<link rel="manifest">`, `<link rel="icon" type="image/svg+xml">`, `<link rel="apple-touch-icon">`, dos `<meta name="theme-color">` con `media` para el tema claro (azul) y el oscuro (el fondo oscuro de Mantine), y `<meta name="apple-mobile-web-app-title" content="Erreme">`.
- **Sin botón "Instalar" en la app:** se instala desde el menú del navegador, y el README lo explica en una línea por plataforma.
- **Cómo se comprueba la PWA:** un test de Vitest lee `public/manifest.webmanifest` (`name` y `short_name` "Erreme", `display` standalone y que cada ícono exista con su tamaño); un test de Spring con un estático de prueba (como `SpaFallbackTest`) comprueba que `/manifest.webmanifest` vuelve con 200 y `application/manifest+json`, no con `index.html` (si Spring no conoce el tipo, se agrega el mapeo); `./mvnw test` y `./mvnw verify` en verde; en el panel del navegador, "Application → Manifest" o Lighthouse sin errores de instalabilidad. La instalación real queda para el cierre.

La decisión 113 ya está en `DECISIONS.md` (entró con el commit de la PWA).

### Acordado con el usuario (2026-11-29, en la sesión de T63)

El cierre del paso, con las opciones recomendadas de la propuesta:

1. **Orden:** commit de la PWA en `desarrollo` (hecho) → merge a `main` → deploy → prueba en un celular real → un commit solo de documentos, `docs: cierre del paso 8`, que marca T63 y el paso 8 como terminados. Ese commit se queda en `desarrollo` y llega a `main` con el próximo merge.
2. **Merge (42 y 91):** `git push origin desarrollo:main`, un fast-forward sin cambiar de rama (`main` es ancestro de `desarrollo`). **Solo con el permiso explícito del usuario dado en ese momento**; la aprobación del plan no lo reemplaza. Después se sigue la corrida de `deploy.yml` hasta que termine: es el primer build de la imagen con la web (`frontend-maven-plugin` baja Node dentro del contenedor).
3. **HTTPS (101):** lo confirma Claude desde la Mac con `curl --resolve` contra el DNS público y `ssh servidor 'tailscale funnel status'`. Antes del merge ya se confirmó (ver "Avance"); después del merge se repite con `/` (200 con `index.html`), `/manifest.webmanifest` (200 y `application/manifest+json`) y un ícono.
4. **Prueba en el celular (la hace el usuario)** con una cuenta ENTRENADOR y otra JUGADOR de prueba, que al final se desactivan:
   - Instalar la app en Android (Chrome) y/o iPhone (Safari) según el README; que abra sin barra del navegador y con el ícono de la "E".
   - ADMIN: login, `/usuarios`, alta del entrenador de prueba con contraseña temporal, `/auditoria`.
   - ENTRENADOR de prueba: cambio obligatorio de contraseña, generar un código de invitación y "Compartir" con `navigator.share` (pendiente de T53), crear una plantilla y agregar un ejercicio desde el cajón (`Select` con búsqueda, pendiente de T51/T55), asignarla al jugador.
   - JUGADOR de prueba: registro con el link del código, ver el plan, cargar el resultado de una serie, cargar un RM desde `/rm` (el `Select` en el cajón), ver el progreso.
   - Cerrar y volver a abrir la app instalada: la sesión se recupera (cookie `Secure` sobre HTTPS).
5. **README:** "Despliegue" al día (hecho).
6. **Un bug en la prueba real:** se anota y se pregunta (fuera de alcance). Si impide usar la app, se arregla en `desarrollo` como tarea propia y se publica con otro merge, con permiso (decisión 114, ya en `DECISIONS.md`); si no, va al paso siguiente.

### Avance (2026-11-29)

- **Hecho y commiteado:** la PWA según lo acordado (`web/public/` con el manifest y los íconos generados con `sips` desde `web/iconos/erreme.svg`, `web/index.html`, `web/src/manifest.test.ts`); `server.mime-mappings.webmanifest=application/manifest+json` en `application.properties`, porque Spring y Tomcat servían el manifest como `application/octet-stream`; `ManifestPwaTest` con el servidor real; README con "Instalarla como app" y "Despliegue" al día; decisiones 113 y 114. `./mvnw clean verify`: 704 tests de Java y 214 de Vitest en verde.
- **Revisado en el navegador** (build de producción con `vite preview`): el manifest con 200 y `application/manifest+json`, los tres íconos con su tamaño, los `theme-color` y sin avisos del manifest en la consola. Lighthouse y "Application → Manifest" no se pudieron correr: el panel no tiene DevTools.
- **HTTPS antes del merge:** certificado de Let's Encrypt para `erreme.tail7a67d4.ts.net` válido hasta el 27/02/2027, Funnel activo hacia `127.0.0.1:8081`, `/api/yo` con 401 y Swagger apagado (404; `SPRINGDOC_*=false` en `docker-compose.servidor.yml`). `/` y el manifest dan 401 porque `main` está en T40, sin web.
- **Falta:** pasos 2, 3 (después del merge), 4 y el commit de documentos del paso 1.

### Qué hacer

1. Pedir al usuario el permiso del merge y hacerlo (punto 2 del acuerdo); seguir el deploy.
2. Repetir la verificación de HTTPS con la web (punto 3).
3. Pasarle al usuario la lista de prueba (punto 4) y anotar lo que encuentre.
4. Cerrar: marcar T63 y el paso 8 como terminados (mover su lista de tareas a `HISTORIAL.md`) en el commit `docs: cierre del paso 8`.

### Archivos

- `docs/` (el cierre); ningún archivo de código salvo un `sw.js` mínimo si Chrome de Android no ofrece instalarla (decisión 113)

### Terminado cuando

- La web se instala en un celular, los tres roles se probaron a mano en el servidor y `main` está desplegado.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).

### Fuera de alcance

- Modo offline o un service worker con caché (86).
- Un botón "Instalar" en la app.
- Cambiar la API o las pantallas de T45–T62: un bug que aparezca en la prueba real se anota y se pregunta.
- Cambiar `deploy.yml` o `actualizar.sh` sin acordarlo.

### Verificación pendiente

- **Instalabilidad de la PWA con Lighthouse o "Application → Manifest".** En el panel del navegador no hay DevTools; se revisaron el manifest y los íconos a mano (ver "Avance"). La prueba real en Android (que Chrome ofrezca "Instalar app") lo cubre.
- **"Compartir" de los códigos en un celular de verdad (T53).** En el panel del navegador no hay Web Share API, así que se probó a mano el "Copiar link" (en 375 px); el botón "Compartir" con `navigator.share` lo cubren solo los tests con el navegador simulado.
- **Copia de los backups fuera del servidor.** Desde el 2026-11-29, `backup.sh` (solo en el servidor) hace un `pg_dump` diario a las 03:30 en `backups/` (quedan los 14 más nuevos, junto con los de `actualizar.sh`), pero el servidor tiene un solo disco: falta llevar una copia a otro lado (por ejemplo, que la Mac la baje sola). Quedó para más adelante.
- **Desplegable del `Select` con búsqueda dentro del cajón en un celular (T51, también en el alta de un ejercicio del editor de plantillas, T55).** En la emulación de celular del panel del navegador (ancho menor a 768 px, con UA de Android y táctil), el desplegable del ejercicio en el alta de `/rm` quedaba oculto: floating-ui lo ubicaba 4 veces más lejos y más ancho de lo real. En escritorio y en 800 px emulados se ve bien, y el alta desde el aviso del plan (con el ejercicio ya elegido) anda en 375 px. Falta probarlo en un celular de verdad.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
