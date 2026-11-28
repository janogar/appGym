# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## T45. Login, sesión, contraseña, menú por rol, tema, 401 y 403 — acordado el 2026-11-28

Se apoya en lo que deja T44 según su acuerdo: `api/cliente.ts`, `api/sesion.ts` (con `alTerminarSesion`) y `ErrorApi`. Con `debeCambiarPassword`, la API da 403 en todo (también en `GET /api/yo`), salvo `POST /api/yo/password` y el logout (64).

- **Rol y `debeCambiarPassword`:** se leen del payload del access token (`sub`, `rol`, `debeCambiarPassword`) con `atob`, sin verificar la firma. Sirven solo para decidir qué se muestra; la API sigue autorizando. Con sesión y sin el claim, se pide `GET /api/yo` para el nombre. La API no cambia.
- **Rutas y páginas** (en `web/src/paginas/` y `web/src/sesion/`):
  - `/login`: email y contraseña. Un 401 muestra "Email o contraseña incorrectos" (el mismo para un bloqueado, 65). Después vuelve a la ruta pedida o va a `/`.
  - `/cambiar-password`: actual, nueva (≥ 10) y la nueva repetida. Largo y coincidencia se controlan en el cliente. Un 400 muestra el `detalle`. Si sale bien, guarda el token nuevo y va a `/`.
  - `/`: inicio con "Hola, <nombre>" y el rol; las tareas de cada rol lo reemplazan.
  - `/sin-permiso` (403): "No tenés permiso para ver esto", con un botón al inicio.
  - Una ruta que no existe muestra una página 404 dentro de la SPA.
  - Se borran `Inicio`/`Prueba` de T42 y su test pasa a las rutas nuevas. `SpaFallbackTest` usa su propio `index.html` y no se toca.
- **Recuperar la sesión al recargar:**
  - Sin token en memoria, se llama una vez a `refresh`, con un loader de pantalla completa mientras tanto. Con 200 sigue en la ruta pedida; con 401 va a `/login`.
  - Usa la promesa compartida de T44, porque `StrictMode` monta dos veces y dos refresh con la misma cookie contarían como reutilización (61).
  - No hay renovación por adelantado antes de `expiraEn`.
- **Guardia `RequiereSesion`:**
  - Sin sesión → `/login`, recordando la ruta pedida.
  - Con el claim `debeCambiarPassword`, todas las rutas llevan a `/cambiar-password` y el menú solo ofrece "Salir".
  - Con un rol que no corresponde → `/sin-permiso`.
  - Cuando `alTerminarSesion` avisa → `/login` con "Tu sesión terminó, volvé a entrar".
  - Un `ErrorApi` 403 dentro de una pantalla se muestra en esa pantalla, sin redirigir.
- **Menú y logout:**
  - `AppShell` de Mantine: burger en el celular y barra lateral fija en pantallas grandes (86).
  - El menú sale de una lista por rol. En T45 tiene "Inicio", "Cambiar contraseña" y "Salir"; cada tarea siguiente suma sus entradas.
  - Salir: `POST /api/auth/logout`, borrar el token, `queryClient.clear()` e ir a `/login`. Si el logout falla, sale igual.
- **Tema:** un botón en el encabezado alterna claro y oscuro con `useMantineColorScheme`. Por defecto sigue al del sistema y Mantine guarda la elección en `localStorage`.
- **Tests de Vitest con MSW:**
  - Login correcto lleva al inicio con el nombre; un login con 401 muestra el mensaje.
  - Al recargar, un refresh con 200 entra sin login y uno con 401 lleva al login.
  - Con el claim, el cambio obligatorio redirige y después de cambiar se llega al inicio.
  - Una nueva corta o distinta de la repetida da error sin llamar a la API.
  - Una ruta de otro rol lleva a 403.
  - El logout lleva al login.
- **Prueba a mano:** en 375 px de ancho, con la API y `npm run dev` levantados: login, recargar, cambio obligatorio (con un reset del ADMIN), logout y tema. Antes hay que instalar Node en la Mac.
- **Terminado cuando:** pasan esos tests, `./mvnw test` y `./mvnw verify` están en verde y se probó a mano en el ancho de un celular.
- **Decisión nueva 94** (entra a `DECISIONS.md` al cerrar T45):
  > **94. Sesión en la web.** La web saca el rol y `debeCambiarPassword` del payload del access token, sin verificar la firma, solo para decidir qué muestra; la API sigue siendo la que autoriza. Al cargar la página recupera la sesión con un único refresh compartido. Con `debeCambiarPassword` todas las rutas llevan a `/cambiar-password`. Una ruta de otro rol lleva a `/sin-permiso`, y una sesión terminada, a `/login` con un aviso. El logout borra el token y la caché de pedidos aunque la API falle. El menú sale de una lista por rol que cada tarea amplía. Amplía la decisión 88.

## T46. Registro con código — acordado el 2026-11-28

Se apoya en lo que dejan T44 (el cliente) y T45 (las rutas, la sesión y el login). La API ya existe: `POST /api/registro` es público, recibe `{nombre, apellido, email, password, codigo}` y responde 201 con `UsuarioResponse`, sin abrir sesión. Los errores son 400 (campos, email, contraseña corta o código inválido, con un solo mensaje, 62) y 409 (email repetido).

- **Ruta:** `/registro`, pública. Toma `?codigo=…` del link y lo pone en un campo que se puede editar. El código se guarda sin espacios y en mayúsculas mientras se escribe (el alfabeto es todo mayúsculas). Con una sesión activa, va a `/`.
- **Formulario:** nombre, apellido, email, contraseña, repetir contraseña y código.
  - En el cliente: todo obligatorio, contraseña ≥ 10 e igual a la repetida. Si algo falla, no se llama a la API.
  - Un 400 muestra el `detalle` arriba del formulario.
  - Un 409 muestra junto al email "Ya hay una cuenta con ese email", con un link a `/login`.
- **Después del 201:** hace `login` con el mismo email y la misma contraseña y va a `/`. Si ese login falla, va a `/login` con "Tu cuenta se creó, ya podés entrar".
- **Link desde el login:** "¿Tenés un código de invitación? Registrate", a `/registro`.
- **Tests de Vitest con MSW:**
  - Se precarga el código desde `?codigo=`.
  - Un registro correcto entra solo y llega al inicio.
  - Un código inválido (400) muestra el mensaje.
  - Un email repetido (409) muestra el aviso en el email.
  - Contraseñas distintas o cortas no llaman a la API.
- **Terminado cuando:** pasan esos tests, `./mvnw test` y `./mvnw verify` están en verde y se probó a mano en el ancho de un celular con un código real generado desde Swagger.
- **Decisión nueva:** no hace falta (alcanzan las decisiones 62, 89 y 94).
