# Plan del paso 3: API REST y eliminación de Thymeleaf

Estado: **propuesta, pendiente de aprobación**.

## Objetivo

Exponer la funcionalidad actual como API REST (`/api/**`) con DTOs y llevar la lógica de los controllers web a services con tests. Cuando la API cubra todo, eliminar Thymeleaf.

- Ningún endpoint recibe ni devuelve entidades: entrada y salida son records en `dto`. Ninguna entidad sale de la capa de services.
- Los controllers web (`controller`) quedan solo como referencia hasta la tarea T13. No se mantienen ni se adaptan.
- Cada tarea es un commit que compila y pasa `./mvnw test`.
- **No se mergea `desarrollo` a `main` hasta el paso 4.** El push a `main` despliega (`.github/workflows/deploy.yml`) y el registro libre como ENTRENADOR sigue abierto (ver `PENDIENTES.md`).

## Decisiones del plan

### Seguridad durante el paso 3: HTTP Basic (recomendado)

Una sola `SecurityFilterChain`, con HTTP Basic sobre el `UsuarioDetailsService` actual y los mismos roles. Se descarta adelantar JWT por estos motivos:

- JWT implica refresh tokens en la base, rotación, revocación y logout (decisión 8 de `ARQUITECTURA.md`). Mezclarlo con el traslado de la lógica junta dos cambios grandes en el mismo paso.
- Lo que el paso 3 deja hecho no depende del mecanismo de autenticación: roles por ruta y verificación de propiedad en los services. En el paso 4 solo cambia el filtro.
- Swagger UI y los tests (`httpBasic(...)` de `spring-security-test`) funcionan con Basic sin trabajo extra.

Costo: las credenciales viajan en cada request. Es aceptable porque nada se publica hasta el paso 4.

Transición: hasta T13, la misma cadena conserva `formLogin` para que los controllers web sigan como referencia y sus tests sigan pasando. Basic no guarda el contexto en la sesión, así que `/api/**` ya funciona sin estado. CSRF se ignora en `/api/**`. En T13 se quitan `formLogin` y CSRF, y la cadena pasa a `STATELESS`.

### Mapeo entidad-DTO: mappers manuales (recomendado)

- Son unos 15 DTOs. Varios incluyen valores calculados (kilos con el RM vigente, serie completada) que necesitan datos de otros services. En MapStruct eso se resuelve con `@Context` o expresiones en texto y se pierde la ventaja.
- No suma un procesador de anotaciones al build.
- Un mapper manual es una clase sin dependencias que se prueba con un unitario directo.
- El modelo de planes se reemplaza más adelante (`Plantilla > Semana > Día > …`), así que estos mappers tienen vida corta.

Forma: un mapper por agregado (`UsuarioMapper`, `EjercicioMapper`, `DiaMapper`, …) en `service.mapper`, con métodos estáticos. Los usan solo los services.

### Errores

Se usa `ProblemDetail` (RFC 9457), que Spring trae integrado, desde un `@RestControllerAdvice`. Los services dejan de "no hacer nada" ante datos inválidos y lanzan excepciones de dominio:

| Excepción | HTTP |
|---|---|
| Validación de Bean Validation o `DatosInvalidosException` | 400 |
| Sin credenciales o credenciales inválidas | 401 |
| Rol incorrecto o `AccesoDenegadoException` (propiedad) | 403 |
| `RecursoNoEncontradoException` | 404 |
| `ConflictoException` (email duplicado, serie ya registrada) | 409 |

Es un cambio de comportamiento deliberado. Hoy esos casos terminan en un redirect silencioso; en la API, un error silencioso no se distingue de un éxito.

### Propiedad sin sesión

El "jugador seleccionado" en sesión desaparece. Los recursos del jugador cuelgan de `/api/jugadores/{jugadorId}/…` y `AccesoJugadorService` decide en cada caso:

| Operación | Quién puede |
|---|---|
| Lectura (plan, resultados, RM, progreso) | El propio jugador, o su entrenador |
| Escritura del plan (días, ejercicios, configuración, semanas) | Su entrenador |
| Escritura de resultados y RM | El propio jugador |

Un id ajeno en la URL da 403 (sección 3 de `ARQUITECTURA.md`). En el paso 4 se suma acá la excepción del ADMIN (decisión 13).

El usuario autenticado se expone como `UsuarioAutenticado(id, rol)`, tomado del principal. Los controllers no cargan entidades.

### Paquetes

| Paquete | Contenido |
|---|---|
| `api` | `@RestController` nuevos y `@RestControllerAdvice` |
| `dto` | Records de request y response |
| `service`, `service.mapper` | Lógica y mapeo |
| `security` | `UsuarioAutenticado`, principal, puntos de entrada 401/403 |
| `controller` | Controllers web viejos, solo hasta T13 |

## Endpoints

| Método y ruta | Rol | Reemplaza a |
|---|---|---|
| `GET /api/yo` | Autenticado | Datos de `WebModelAdvice` |
| `POST /api/registro` | Público | `POST /registro` |
| `GET /api/jugadores` | ENTRENADOR | `GET /jugadores` |
| `POST /api/jugadores` | ENTRENADOR | `POST /jugadores/nuevo` |
| `GET /api/jugadores/{id}` | Lectura | `GET /jugadores/{id}` |
| `GET /api/ejercicios`, `GET /api/ejercicios/{id}` | Autenticado | `GET /ejercicios` |
| `POST /api/ejercicios` | ENTRENADOR | `POST /ejercicios/nuevo` |
| `GET /api/jugadores/{id}/dias` | Lectura | `GET /` |
| `GET /api/jugadores/{id}/dias/{dia}` | Lectura | `GET /dia/{n}` (y los cálculos de `dia.html`) |
| `PATCH /api/jugadores/{id}/dias/{dia}` | Escritura del plan | `POST /dia/{dia}/editar` |
| `POST /api/jugadores/{id}/dias/{dia}/ejercicios` | Escritura del plan | `POST /dia/{dia}/ejercicios/agregar` |
| `DELETE /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}` | Escritura del plan | `POST …/eliminar` |
| `POST /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}/mover` | Escritura del plan | `POST …/subir` y `…/bajar` |
| `PUT /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}/configuracion` | Escritura del plan | `GET` y `POST …/configurar` |
| `POST /api/jugadores/{id}/semanas` | Escritura del plan | `POST /semana/nueva` |
| `POST /api/jugadores/{id}/dias/{dia}/resultados` | Escritura propia | `POST …/resultado` |
| `GET /api/jugadores/{id}/dias/{dia}/resumen` | Lectura | `GET /dia/{dia}/resumen` |
| `GET /api/jugadores/{id}/resultados` | Lectura | `GET /historial` |
| `GET /api/jugadores/{id}/estadisticas` | Lectura | `GET /jugadores/{id}/estadisticas` |
| `GET /api/jugadores/{id}/ejercicios/{ejercicioId}/historial` | Lectura | `GET /ejercicios/{id}/historial` |
| `GET /api/jugadores/{id}/rm` | Lectura | `GET /jugadores/{id}/rm`, `GET /perfil`, `GET /ejercicios/{id}/rm` |
| `POST /api/jugadores/{id}/rm` | Escritura propia | `POST /perfil/rm`, `POST /ejercicios/{id}/rm` |

Rutas públicas además de `/api/registro`: `/v3/api-docs/**` y `/swagger-ui/**`. En producción Swagger se apaga por propiedad (`springdoc.api-docs.enabled=false`, `springdoc.swagger-ui.enabled=false`).

### Cambios de comportamiento que trae la API

- **Kilos con el RM vigente.** `dia.html` usaba `Jugador.obtenerRM`, que toma el último registro de una lista sin orden y busca por nombre. La API usa el RM de fecha más reciente, con desempate por id (decisión 28), y el redondeo de la decisión 30. Si falta el RM de una serie en %, `kilos` viene `null` y el cliente muestra el aviso.
- **Serie completada por jugador.** `completada` se calcula para el jugador de la URL, también cuando consulta el entrenador. Desaparece el caso de `serieCompletadaHoy` sin sesión.
- **Configuración en JSON estructurado.** `{observacion, bloques: [{modo, porcentaje, series: [...]}]}` con `modo` en `REPETICIONES`, `COMBINADAS` o `SEGUNDOS`. Desaparece el parseo de `b1s1parte1`. Un valor inválido da 400 en vez de convertirse en 0. Se mantienen las reglas: máximo 5 bloques y 5 series, el % solo aplica a ejercicios de tipo `P`, un bloque sin datos se omite, y una serie combinada necesita las dos partes mayores a 0.
- **El peso > 0 vale para todo RM cargado.** Antes solo se exigía desde el perfil.
- **El GET de días no escribe.** Los 5 días se crean al dar de alta al jugador (como hoy) y al registrarse como JUGADOR (hoy no se crean). La lectura de días mantiene una creación idempotente solo para usuarios previos.
- **Se mantiene a propósito.** El resumen del día sigue mezclando semana activa (series completadas) y fecha de hoy (volumen y peso). Queda en `PENDIENTES.md`.

## Checklist de tareas

Leyenda de riesgo: B = bajo, M = medio, A = alto.

### Base

- [x] **T0. Línea base e infraestructura de tests** (B)
  - Levantar Docker y confirmar `./mvnw test` en verde. Si `EliminarEjercicioConHistorialTest` falla en Postgres, T10 pasa a ir justo después de T2. (Resultado: 31 tests en verde, incluido ese; T10 queda en su lugar.)
  - `support/DatosDePrueba` (crea entrenador, jugador, ejercicio y día con ejercicio) y `support/ApiTest` (base con MockMvc, Testcontainers y `@Transactional`). El helper con `httpBasic` se agrega en T2, cuando Basic exista y se pueda probar.
  - Archivos: `src/test/.../support/*`.

- [ ] **T1. Dependencias y Swagger** (B)
  - `springdoc-openapi-starter-webmvc-ui` (línea 3.x, la compatible con Spring Boot 4; confirmar la versión al agregarla) y `spring-boot-starter-validation`.
  - `OpenApiConfig` con esquema de seguridad `basic`.
  - Test: `/v3/api-docs` responde 200 sin credenciales.
  - Archivos: `pom.xml`, `config/OpenApiConfig.java`, `application.properties`.

- [ ] **T2. Seguridad, errores, ArchUnit y `GET /api/yo`** (M)
  - `SecurityConfig`: `httpBasic`, CSRF ignorado en `/api/**`, rutas públicas, `/api/**` autenticado, 401 y 403 en JSON. `formLogin` sigue por ahora.
  - `UsuarioAutenticado` y un principal con `id` (ajuste de `UsuarioDetailsService`).
  - Excepciones de dominio y `ApiExceptionHandler` con `ProblemDetail`.
  - `GET /api/yo`, `UsuarioResponse` y `UsuarioMapper`.
  - ArchUnit (`archunit-junit5`): `api` no depende de `repository` ni de clases `@Entity`. Así ninguna entidad cruza de los services a la API, aunque los services sigan pasándose entidades entre ellos. Se adelanta desde el antiguo T9 para que vigile cada endpoint desde el primero.
  - Tests de API: sin credenciales 401, contraseña incorrecta 401, usuario inactivo 401, `/api/yo` 200. Los tests web existentes siguen pasando.
  - Archivos: `config/SecurityConfig.java`, `security/*`, `api/ApiExceptionHandler.java`, `api/YoController.java`, `service/excepcion/*`, `dto/UsuarioResponse.java`, `src/test/.../ArquitecturaTest.java`.

- [ ] **T3. `AccesoJugadorService` (propiedad)** (M)
  - `verificarLectura`, `verificarEscrituraPlan` y `verificarEscrituraPropia`, que reciben `UsuarioAutenticado` y `jugadorId`.
  - Unitarios con Mockito para la matriz completa: jugador propio y ajeno, entrenador propio y ajeno, id inexistente.
  - Archivos: `service/AccesoJugadorService.java`.

### Usuarios y catálogo

- [ ] **T4. Usuarios** (M)
  - `UsuarioService.registrar` y `UsuarioService.crearJugador`, con la lógica de `RegistroController` y `JugadorController`: trim y minúsculas, regex de email, contraseña ≥ 8, email único sin distinguir mayúsculas. El alta y la creación de días van en una transacción.
  - Endpoints: `POST /api/registro`, `GET` y `POST /api/jugadores`, `GET /api/jugadores/{id}`.
  - El registro sigue aceptando el rol ENTRENADOR (bloqueante del paso 4, documentado con un test).
  - Unitarios por rama de validación; tests de API para 201, 400, 409, 403 de un jugador ajeno y el orden por nombre.

- [ ] **T5. Catálogo de ejercicios** (B)
  - `EjercicioService` (listar, obtener, crear), sacado de `EntrenamientoService`.
  - Endpoints: `GET /api/ejercicios`, `GET /api/ejercicios/{id}`, `POST /api/ejercicios`.
  - Tests: unitarios y de API (un JUGADOR que crea recibe 403; 404).

### Plan

- [ ] **T6. Lectura del plan** (A)
  - `GET /api/jugadores/{id}/dias` y `GET /api/jugadores/{id}/dias/{dia}`.
  - `DiaDetalleResponse`: ejercicios, bloques y series con `kilos` (RM vigente y redondeo) y `completada`, más `seriesCompletadas` y `seriesTotales`.
  - `DiaMapper` y un cálculo de kilos con `CalculadoraEntrenamiento`.
  - Riesgo alto porque concentra los cálculos que hoy hace `dia.html`.
  - Tests: unitarios de kilos (RM faltante da `null`, desempate de RM por id, tipo distinto de `P` sin kilos, redondeo de .25 hacia arriba) y de API (jugador propio, entrenador propio, ajeno 403, día inexistente 404).

- [ ] **T7. Edición del plan** (M)
  - Endpoints: renombrar día, agregar, eliminar y mover ejercicio, nueva semana.
  - Los services lanzan 404 o 400 en vez de ignorar.
  - Tests: los bordes de mover (el primero no sube, el último no baja, sin error), nombre vacío 400, nombre con trim, el ejercicio del día de otro jugador da 404, un JUGADOR que edita recibe 403.

- [ ] **T8. Configuración de ejercicio** (M)
  - `ConfiguracionEjercicioRequest` con Bean Validation y `PUT …/configuracion`.
  - `configurarEjercicio` recibe un command en lugar de 6 arrays.
  - Tests: unitarios parametrizados por modo con las reglas de la sección anterior, y de API para 200 y 400.

### Resultados, RM y progreso

- [ ] **T9. Resultados y RM** (M)
  - `POST …/resultados`: 201; serie repetida en la misma semana da 409; negativos 400; el RM sube si el peso lo supera.
  - `RegistroRMService`: `GET` y `POST /api/jugadores/{id}/rm` (RM vigente más historial por ejercicio; peso ≤ 0 da 400).
  - Un entrenador que carga resultados o RM recibe 403.
  - Tests: unitarios y de API.

- [ ] **T10. FK de `resultado_serie` (opción A)** (M)
  - `V2__fk_resultado_serie_ejercicio_entrenamiento.sql`: pone en NULL las referencias huérfanas, crea la FK con `ON DELETE SET NULL` y un índice sobre la columna.
  - Ampliar `EliminarEjercicioConHistorialTest`: la referencia queda en NULL y el historial se lee bien. Agregar un test que verifica que un id inexistente se rechaza.
  - El rol ADMIN pasa a V3.
  - Actualizar `PENDIENTES.md`.

- [ ] **T11. Progreso** (B)
  - `ProgresoService`: resumen del día, estadísticas, historial general e historial por ejercicio, cada uno como record.
  - Pasar a tests de API los escenarios de `HistorialEjercicioSeguridadTest`.
  - Tests: unitarios (0 series da 0 %, pendientes con mínimo 0, el volumen incluye la parte 2) y de API.

### Cierre

- [ ] **T12. Revisión de cobertura** (B)
  - Recorrer la tabla de endpoints contra los controllers web y confirmar que todo está cubierto.
  - Revisar Swagger: descripciones, ejemplos y códigos de respuesta.

- [ ] **T13. Eliminar Thymeleaf** (M)
  - Borrar `controller/*`, `templates/`, `config/WebModelAdvice.java`, `model/Jugador.java` (solo lo usaba `dia.html`), `spring-boot-starter-thymeleaf`, `formLogin` y los métodos de service que solo usaban los controllers web. No hay `static/` en el repo.
  - Cadena `STATELESS`, sin CSRF, solo `/api/**` y Swagger; cualquier otra ruta da 404 o 401.
  - Borrar `HistorialEjercicioSeguridadTest` (cubierto en T11).
  - Actualizar `README.md` (stack, arranque con la URL de Swagger) y `PENDIENTES.md`.
