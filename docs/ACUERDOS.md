# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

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
