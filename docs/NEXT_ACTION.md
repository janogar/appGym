# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T52. Progreso del jugador (M)

Undécima tarea del paso 8 (decisiones 35, 76, 86 a 99; lista en `CURRENT_STATE.md`, "Paso 8: tareas"). El jugador ve el progreso de sus planes (cumplimiento y volumen por semana, con gráficos y tablas) y el historial por ejercicio con su peso máximo, en una pantalla propia.

### Acordado con el usuario (2026-11-29, con /acordar)

Usa `GET /api/jugadores/{id}/planes`, `GET …/planes/{planId}/progreso` y `GET …/progreso/ejercicios/{ejercicioId}` (76). Suma `@mantine/charts` y `recharts` (86).

- **Ruta y plan.** Ruta `/progreso` y la entrada "Progreso" en el menú del JUGADOR. Arriba, un `Select` con sus planes (`GET …/planes`), con el activo por defecto. Sin planes: "Todavía no tenés planes; tu progreso va a aparecer acá".
- **Progreso del plan.**
  - Un número grande con el cumplimiento total ("72 %", y debajo "36 de 50 series hasta hoy"). Con `porcentaje` null: "Todavía no hay series para contar".
  - Un gráfico de barras del cumplimiento por semana y otro del volumen por semana (kg), rotulados con el lunes de cada semana ("1/12").
  - Debajo de cada gráfico, la tabla con los mismos números.
- **Historial por ejercicio.**
  - Un `Select` con búsqueda que agrupa primero los ejercicios del plan elegido ("De este plan") y después el resto de los activos del catálogo ("Otros").
  - Al elegir uno: el peso máximo ("Peso máximo: 105 kg", o "Sin resultados") y un gráfico de línea con el peso más alto de cada fecha.
  - Debajo, los resultados, del más nuevo al más viejo: fecha, "100 kg × 3" o "45 s" y, si es de otro plan o de una serie quitada, una nota en gris.
- **Reuso en T57.** Las secciones son componentes que reciben el `jugadorId`, para que el entrenador las reuse en modo lectura en T57. En T52 solo las usa la página del jugador.
- **Terminado cuando.**
  - Hay tests de Vitest con MSW para:
    - el cumplimiento y el volumen por semana (en las tablas);
    - `porcentaje` null;
    - el cambio de plan en el selector;
    - el historial con peso máximo y resultados;
    - un ejercicio sin resultados;
    - el jugador sin planes.
  - `ResizeObserver` se simula en `setup.ts` para que los gráficos rendericen en jsdom.
  - `./mvnw test` y `./mvnw verify` están en verde, y se probó a mano en 375 px.
- **Decisión nueva 100. Progreso en la web.** El jugador ve su progreso en `/progreso`, con un selector de planes (el activo por defecto). Para el plan muestra el cumplimiento total y, por semana ISO, el cumplimiento y el volumen en gráficos de barras de Mantine Charts, cada uno con su tabla. El historial por ejercicio muestra el peso máximo (35), un gráfico de línea con el peso más alto por fecha y la lista de resultados. Los ejercicios del plan elegido aparecen primero. Las secciones reciben el `jugadorId` para que el entrenador las reuse en T57.

### Qué hacer

1. Sumar `@mantine/charts` y `recharts`, la ruta `/progreso` (solo JUGADOR) y "Progreso" en el menú del JUGADOR, con el selector de planes, según lo acordado.
2. Sumar la sección del progreso del plan (cumplimiento total, y gráficos de barras con su tabla por semana) y la del historial por ejercicio (selector agrupado, peso máximo, gráfico de línea y resultados), como componentes que reciben el `jugadorId`.
3. Pasar la simulación de `ResizeObserver` de `rutas.test.tsx` a `src/test/setup.ts`.
4. Escribir los tests de Vitest con MSW y probar a mano en el ancho de un celular.
5. Al cerrar, sumar la decisión 100 a `DECISIONS.md`.

### Archivos

- Una página nueva en `web/src/paginas/` (y sus secciones en archivos aparte), `web/src/rutas.tsx`, `web/src/sesion/menu.ts`, `web/package.json` y `web/package-lock.json`, `web/src/main.tsx` (los estilos de `@mantine/charts`), `web/src/test/setup.ts` y `web/src/rutas.test.tsx` (o un test propio de la página)
- `docs/PROJECT_MAP.md`

### Terminado cuando

- Están los tests de la lista acordada (cumplimiento y volumen por semana en las tablas, `porcentaje` null, cambio de plan, historial con peso máximo y resultados, ejercicio sin resultados y jugador sin planes).
- `ResizeObserver` se simula en `setup.ts`.
- `./mvnw test` y `./mvnw verify` están en verde (43, 89).
- Se probó a mano en el ancho de un celular.

### Fuera de alcance

- La lectura del progreso por el entrenador (T57): solo se dejan las secciones listas para reusar.
- Cambiar las pantallas del plan (T48–T50) y de los RM (T51).
- Cambiar la API: la pantalla usa los endpoints que ya existen.
- Cambiar `deploy.yml` o `actualizar.sh`.

### Verificación pendiente

- **Servidor después del push a `main` de T40 (2026-11-28).** `deploy.yml` corre `actualizar.sh` en `/DATA/AppData/app-entrenamiento`. Hay que confirmar que la app arrancó y que Flyway aplicó V8–V21: V8 falla si la base ya tiene emails repetidos, y V15 borra las tablas del modelo viejo con lo que tengan (decisión 48). Después: login del primer ADMIN y cambio de su contraseña, si no se hizo. Desde T39 corre el borrado programado a las 04:00 de Buenos Aires (`BORRADO_CRON`; `-` lo apaga). `gh` no tiene sesión iniciada en esta máquina, así que el resultado del workflow no se puede ver desde acá.
- **Servidor para el paso 8 (antes de T63).** Hay que confirmar que tiene dominio y HTTPS (decisión 91) y salida a internet al correr `./mvnw package`, porque el plugin baja Node y los paquetes npm (87).
- **Desplegable del `Select` con búsqueda dentro del cajón en un celular (T51).** En la emulación de celular del panel del navegador (ancho menor a 768 px, con UA de Android y táctil), el desplegable del ejercicio en el alta de `/rm` quedaba oculto: floating-ui lo ubicaba 4 veces más lejos y más ancho de lo real. En escritorio y en 800 px emulados se ve bien, y el alta desde el aviso del plan (con el ejercicio ya elegido) anda en 375 px. Falta probarlo en un celular de verdad.
- **Node en la Mac.** Sigue sin instalarse: T45 usó el que baja el plugin en `web/node` (`PATH="$PWD/node:$PATH"` dentro de `web/`). Para desarrollar la web conviene instalar Node 26.13.1 (README, "Web").
- **Prueba a mano sin tocar la base de desarrollo.** En T45 se levantó un PostgreSQL descartable (`docker run --rm -p 5544:5432 postgres:18`) y la API con `DB_URL=jdbc:postgresql://localhost:5544/entrenamiento`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `JWT_SECRET` de prueba; el primer ADMIN nace con cambio obligatorio.
- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- **Clases compiladas viejas.** El editor puede recompilar clases en `target/` con un classpath incompleto (T25), y quedan compilados los tests del paquete `api` anterior a la decisión 85 (T41). En los dos casos `./mvnw test` falla sin motivo real: correr `./mvnw clean test`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador. Los ejemplos que sumó T40 (resultado de una serie y mover un día) tampoco se probaron en Swagger UI.
- Los endpoints de T16–T21 y T25–T39 los cubren los tests de API, pero no se probaron a mano con la app levantada (Swagger o `curl`), incluido el borrado programado de T39 (con `BORRADO_CRON` en un horario cercano, o esperando a las 04:00).
- **Tests de API y zona horaria (T24).** Los tests del alta y la lectura de `RMControllerTest` comparan con `LocalDate.now()` en la zona de la máquina, y la app usa `app.zona-horaria` (Buenos Aires por defecto). En una máquina fuera de Argentina pueden fallar entre las 21:00 y las 24:00 hora argentina; en la Mac de desarrollo en CET, entre las 00:00 y las 04:00. Correr con `-DargLine="-Duser.timezone=America/Argentina/Buenos_Aires"`.
