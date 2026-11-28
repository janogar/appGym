# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T46. Registro con código (B)

Quinta tarea del paso 8 (decisiones 62, 89 y 94; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). `/registro?codigo=…` viene con el código ya cargado.

### Acordado con el usuario (2026-11-28, con /acordar)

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

### Qué hacer

1. Escribir la página `/registro` y el link desde el login, según lo acordado.
2. Escribir los tests de Vitest acordados.
3. Probar a mano en 375 px de ancho con un código real.

### Archivos

- `web/src/paginas/Registro.tsx` (nuevo), `web/src/paginas/Login.tsx` (el link), `web/src/rutas.tsx` y `web/src/rutas.test.tsx` (o un test propio de la página)
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Pasan los tests acordados del registro: código precargado, registro correcto, 400, 409 y validación en el cliente.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en el ancho de un celular con un código real.

### Fuera de alcance

- Cambios en la API o en Swagger.
- Las pantallas de cada rol (T48 en adelante) y la pantalla del entrenador que genera los códigos.
- Cambiar `deploy.yml` o `actualizar.sh`.

### Verificación pendiente

- **Servidor después del push a `main` de T40 (2026-11-28).** `deploy.yml` corre `actualizar.sh` en `/DATA/AppData/app-entrenamiento`. Hay que confirmar que la app arrancó y que Flyway aplicó V8–V21: V8 falla si la base ya tiene emails repetidos, y V15 borra las tablas del modelo viejo con lo que tengan (decisión 48). Después: login del primer ADMIN y cambio de su contraseña, si no se hizo. Desde T39 corre el borrado programado a las 04:00 de Buenos Aires (`BORRADO_CRON`; `-` lo apaga). `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se puede ver desde acá.
- **Servidor para el paso 8 (antes de T63).** Hay que confirmar que tiene dominio y HTTPS (decisión 91) y salida a internet al correr `./mvnw package`, porque el plugin baja Node y los paquetes npm (87).
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
