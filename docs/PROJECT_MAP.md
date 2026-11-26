# Mapa del proyecto

Dónde está cada cosa y cómo se conecta. Describe el código; las reglas que lo gobiernan están en `DECISIONS.md`. Se actualiza en el mismo commit que mueve, crea o borra paquetes, endpoints o migraciones.

## Stack

- Java 21, Spring Boot 4, Maven (wrapper `./mvnw`).
- PostgreSQL 18 (Docker Compose, puerto 5433 del host) + Flyway. Hibernate solo valida (`ddl-auto=validate`).
- Tests: JUnit 5, Mockito, Testcontainers (PostgreSQL), JaCoCo.
- Hoy todavía: Thymeleaf + `formLogin` (se eliminan en T13, decisión 38).
- Ya agregados en el paso 3: springdoc-openapi 3.2.1 (Swagger UI), Bean Validation y ArchUnit 1.4.1 (tests).

## Estructura del repo

| Ruta | Qué es |
|---|---|
| `docs/` | `DECISIONS.md`, `PROJECT_MAP.md`, `CURRENT_STATE.md`, `NEXT_ACTION.md` |
| `src/main/java/com/entrenamiento/app_entrenamiento/` | Código de la aplicación (paquetes abajo) |
| `src/main/resources/application.properties` | Conexión a la base por variables `DB_URL`, `DB_USER`, `DB_PASSWORD` |
| `src/main/resources/db/migration/` | Migraciones Flyway (`V1__esquema_inicial.sql`, `V2__fk_resultado_serie_ejercicio_entrenamiento.sql`) |
| `src/main/resources/ejercicios.csv`, `entrenamientos.csv` | Datos que carga `DatosIniciales` |
| `src/main/resources/templates/` | Plantillas Thymeleaf (solo referencia, se borran en T13) |
| `src/test/java/.../` | Tests (ver abajo) |
| `docker-compose.yml` | PostgreSQL local |
| `.github/workflows/deploy.yml` | Deploy automático al hacer push a `main` |
| `importador_dias.txt` | Notas viejas de importación (sin uso en el código) |

No versionados (ignorados por `.gitignore`): los `.db` de SQLite de la raíz y la carpeta `_viejos/`. No se usan desde la migración a PostgreSQL (decisión 2).

## Paquetes

Base: `com.entrenamiento.app_entrenamiento`.

| Paquete | Contenido | Estado |
|---|---|---|
| `config` | `SecurityConfig`, `WebModelAdvice` (se borra en T13), `OpenApiConfig` | Existe |
| `controller` | Controllers web Thymeleaf: `EntrenamientoController`, `JugadorController`, `RegistroController` | Solo referencia hasta T13 |
| `model` | Entidades JPA (ver abajo) | Existe |
| `repository` | Repositorios Spring Data | Existe |
| `service` | `EntrenamientoService`, `ResultadoSerieService`, `SemanaEntrenamientoService`, `UsuarioDetailsService` (devuelve `UsuarioPrincipal`), `UsuarioService` (registro, jugadores), `EjercicioService` (catálogo), `AccesoJugadorService` (propiedad, decisión 41), `PlanService` (lectura del plan), `EdicionPlanService` (edición del plan, configuración de ejercicios y semanas), `ResultadoService` (registro de resultados), `RegistroRMService` (lectura y carga de RM), `ProgresoService` (resumen del día, historial y estadísticas) | Existe; crece en el paso 3 |
| `util` | `CalculadoraEntrenamiento` (kilos, redondeo) | Existe |
| `init` | `DatosIniciales` (ejercicios del CSV), `DatosUsuariosIniciales` (usuarios con contraseña fija, a reemplazar en el paso 4) | Existe |
| `api` | `@RestController` nuevos (`YoController`, `UsuarioController`, `EjercicioController`, `DiaController`, `SemanaController`, `ResultadoController`, `RMController`, `ProgresoController`) y `ApiExceptionHandler` (solo para este paquete) | Existe (T2) |
| `dto` | Records de request y response (`UsuarioResponse`, `RegistroRequest`, `CrearJugadorRequest`, `EjercicioResponse`, `CrearEjercicioRequest`, `DiaResumenResponse`, `DiaDetalleResponse`, `EjercicioDelDiaResponse`, `BloqueResponse`, `SerieResponse`, `RenombrarDiaRequest`, `AgregarEjercicioRequest`, `MoverEjercicioRequest`, `SemanaResponse`, `ConfiguracionEjercicioRequest`, `ResultadoSerieRequest`, `ResultadoSerieResponse`, `CargarRMRequest`, `RegistroRMResponse`, `RMEjercicioResponse`, `ResumenDiaResponse`, `EstadisticasJugadorResponse`, `ResultadoHistorialResponse`, `HistorialEjercicioResponse`) | Existe (T2, T4, T5, T6, T7, T8, T9, T11) |
| `service.mapper` | Mappers manuales entidad → DTO (decisión 39): `UsuarioMapper`, `EjercicioMapper`, `DiaMapper` (kilos con RM vigente), `SemanaMapper`, `ResultadoMapper`, `RegistroRMMapper` (RM vigente e historial por ejercicio), `ProgresoMapper` (resultados del historial, con el ejercicio del día en NULL) | Existe (T2, T5, T6, T7, T9, T11) |
| `service.excepcion` | Excepciones de dominio (decisión 40): `DatosInvalidos`, `AccesoDenegado`, `RecursoNoEncontrado`, `Conflicto` | Existe (T2) |
| `security` | `UsuarioAutenticado`, `UsuarioPrincipal` (principal con id), `RespuestaProblemaJson` (401/403 de `/api/**` en `ProblemDetail`) | Existe (T2) |

Dependencias permitidas: `api → service → repository`. `api` no depende de `repository` ni de clases `@Entity` (lo verifica ArchUnit desde T2).

## Modelo actual

`Usuario` (con `Rol`: `JUGADOR`, `ENTRENADOR`), `Jugador` (solo lo usa `dia.html`, se borra en T13), `Ejercicio`, `Entrenamiento` (día), `EjercicioEntrenamiento` (ejercicio del día), `BloqueCarga`, `SemanaEntrenamiento`, `ResultadoSerie`, `RegistroRM`.

El modelo objetivo de la v1 (`Plantilla > Semana > Día > EjercicioDelDía > Serie`, `PlanAsignado`, `CodigoInvitacion`, auditoría) se construye en el paso 5 (sección 5 de `DECISIONS.md`).

## Migraciones

| Versión | Contenido | Estado |
|---|---|---|
| V1 | Esquema inicial | Hecha |
| V2 | FK `resultado_serie.ejercicio_entrenamiento_id` con `ON DELETE SET NULL`, índice sobre la columna | Hecha (T10) |
| V3 | Rol `ADMIN` en el `CHECK` de `usuario.rol` | Paso 4 |

## Endpoints de la API (paso 3)

Roles de acceso según la decisión 41: "Lectura" = el jugador o su entrenador; "Escritura del plan" = su entrenador; "Escritura propia" = el propio jugador.

| Método y ruta | Acceso | Reemplaza a | Tarea |
|---|---|---|---|
| `GET /api/yo` | Autenticado | Datos de `WebModelAdvice` | T2 ✅ |
| `POST /api/registro` | Público | `POST /registro` | T4 ✅ |
| `GET /api/jugadores` | ENTRENADOR | `GET /jugadores` | T4 ✅ |
| `POST /api/jugadores` | ENTRENADOR | `POST /jugadores/nuevo` | T4 ✅ |
| `GET /api/jugadores/{id}` | Lectura | `GET /jugadores/{id}` | T4 ✅ |
| `GET /api/ejercicios`, `GET /api/ejercicios/{id}` | Autenticado | `GET /ejercicios` | T5 ✅ |
| `POST /api/ejercicios` | ENTRENADOR | `POST /ejercicios/nuevo` | T5 ✅ |
| `GET /api/jugadores/{id}/dias` | Lectura | `GET /` | T6 ✅ |
| `GET /api/jugadores/{id}/dias/{dia}` | Lectura | `GET /dia/{n}` (y los cálculos de `dia.html`) | T6 ✅ |
| `PATCH /api/jugadores/{id}/dias/{dia}` | Escritura del plan | `POST /dia/{dia}/editar` | T7 ✅ |
| `POST /api/jugadores/{id}/dias/{dia}/ejercicios` | Escritura del plan | `POST /dia/{dia}/ejercicios/agregar` | T7 ✅ |
| `DELETE /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}` | Escritura del plan | `POST …/eliminar` | T7 ✅ |
| `POST /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}/mover` | Escritura del plan | `POST …/subir` y `…/bajar` | T7 ✅ |
| `PUT /api/jugadores/{id}/dias/{dia}/ejercicios/{ejercicioDelDiaId}/configuracion` | Escritura del plan | `GET` y `POST …/configurar` | T8 ✅ |
| `POST /api/jugadores/{id}/semanas` | Escritura del plan | `POST /semana/nueva` | T7 ✅ |
| `POST /api/jugadores/{id}/dias/{dia}/resultados` | Escritura propia | `POST …/resultado` | T9 ✅ |
| `GET /api/jugadores/{id}/rm` | Lectura | `GET /jugadores/{id}/rm`, `GET /perfil`, `GET /ejercicios/{id}/rm` | T9 ✅ |
| `POST /api/jugadores/{id}/rm` | Escritura propia | `POST /perfil/rm`, `POST /ejercicios/{id}/rm` | T9 ✅ |
| `GET /api/jugadores/{id}/dias/{dia}/resumen` | Lectura | `GET /dia/{dia}/resumen` | T11 ✅ |
| `GET /api/jugadores/{id}/resultados` | Lectura | `GET /historial` | T11 ✅ |
| `GET /api/jugadores/{id}/estadisticas` | Lectura | `GET /jugadores/{id}/estadisticas` | T11 ✅ |
| `GET /api/jugadores/{id}/ejercicios/{ejercicioId}/historial` | Lectura | `GET /ejercicios/{id}/historial` | T11 ✅ |

Rutas públicas además de `/api/registro`: `/v3/api-docs/**` y `/swagger-ui/**`. En producción Swagger se apaga por propiedad (`springdoc.api-docs.enabled=false`, `springdoc.swagger-ui.enabled=false`).

En Swagger cada endpoint tiene resumen, sus códigos de respuesta y los errores como `ProblemDetail` (`OpenApiConfig.erroresComoProblemDetail`). Los requests de configuración, resultado y mover llevan un ejemplo (T12).

### Rutas web sin equivalente en la API

El resto de las rutas de `controller/` tiene su endpoint en la tabla de arriba (revisado en T12).

| Ruta web | Motivo |
|---|---|
| `GET /login` | La API usa HTTP Basic (decisión 38): no hay pantalla de login. |
| `GET /registro` | Solo muestra el formulario; el alta es `POST /api/registro`. |
| `GET /jugadores/nuevo` | Solo muestra el formulario; el alta es `POST /api/jugadores`. |
| `GET /ejercicios/nuevo` | Solo muestra el formulario; el alta es `POST /api/ejercicios`. |
| `GET /dia/{dia}/editar` | Solo muestra el formulario; el cambio es `PATCH /api/jugadores/{id}/dias/{dia}`. |
| `GET /dia/{dia}/ejercicios` | Pantalla para elegir qué agregar; los datos salen de `GET /api/ejercicios`. |
| `GET /jugadores/{id}/entrenamientos` | Guardaba el "jugador seleccionado" en sesión, que desaparece (decisión 41). Los 5 días se crean en `GET /api/jugadores/{id}/dias`. |

## Tests

| Ruta | Qué es |
|---|---|
| `support/PostgresTestcontainersConfig` | PostgreSQL temporal para los tests de integración |
| `support/ApiTest` | Base para tests de API: MockMvc, Testcontainers, `@Transactional`; helpers `como(usuario)` (web) y `conCredenciales(usuario)` (HTTP Basic real) |
| `support/DatosDePrueba` | Crea entrenador, jugador, ejercicio y día con ejercicio |
| `config/OpenApiTest` | `GET /v3/api-docs` público y con el esquema `basic`; cada operación de `/api/**` con resumen, código de éxito, 401 (salvo el registro) y errores como `ProblemDetail`; los GET sin 400 ni 409 |
| `ArquitecturaTest` | ArchUnit: `api` no depende de `repository` ni de clases `@Entity` |
| `api/UsuarioControllerTest` | Registro (201, 400, 409, ENTRENADOR aceptado hasta el paso 4), listado por nombre, alta de jugador con sus 5 días y lectura con 403 y 404 |
| `service/UsuarioServiceTest` | Unitarios Mockito de cada rama de validación de `registrar` y `crearJugador`, y del 403 de `listarJugadores` |
| `api/EjercicioControllerTest` | Catálogo: listado y detalle sin `foto` ni `video`, 401, 404; alta con 201, 400, 409 sin distinguir mayúsculas y 403 de un jugador |
| `service/EjercicioServiceTest` | Unitarios Mockito de listar, obtener (404) y cada rama de `crear` (trim, 400, 409, 403) |
| `api/YoControllerTest` | `GET /api/yo`: 401 sin credenciales, con contraseña incorrecta o usuario inactivo; 200 autenticado |
| `api/DiaControllerTest` | Lectura del plan: jugador propio y su entrenador 200 con kilos y `completada`, 403 de entrenador ajeno y de otro jugador, 404 de día inexistente, lista ordenada y creación idempotente de los 5 días |
| `api/EdicionPlanControllerTest` | Edición del plan: renombrar con trim y 400, agregar 201 y 404, quitar 204 y 404 de un ejercicio de otro jugador, mover con bordes y 400, nueva semana 201 numerada, 403 del JUGADOR y de un entrenador ajeno |
| `api/ConfiguracionEjercicioControllerTest` | Configuración de ejercicio: 200 con el día actualizado y persistido, 400 (más de 5 bloques o series, modo desconocido, % fuera de 0–115, negativos, serie en 0, campo de otro modo), 403 del JUGADOR y de un entrenador ajeno, 404 de día inexistente y de un ejercicio de otro jugador |
| `service/EdicionPlanServiceTest` | Unitarios Mockito de renombrar, agregar, quitar, mover (bordes), configurar (parametrizado por modo, % en tipo distinto de `P`, bloque sin datos, 400 sin cambios) y nueva semana, y de que sin acceso no se toca nada |
| `service/mapper/DiaMapperTest` | Unitarios de kilos (RM faltante, tipo distinto de `P`, serie por tiempo, bloque sin %, redondeo), desempate del RM vigente y conteo de series |
| `api/ResultadoControllerTest` | Resultados: 201 con la serie `completada` en el día, el RM sube si el peso lo supera, 400 (negativos, sin peso o repeticiones, bloque o serie inexistentes), 403 de su entrenador y de otro jugador, 404 (día, ejercicio del día de otro jugador, jugador) y 409 de la misma serie en la semana |
| `api/RMControllerTest` | RM: POST 201 (fecha pasada o de hoy), 400 (peso ≤ 0, sin peso, fecha futura), 403 de un entrenador y de otro jugador, 404 de ejercicio inexistente; GET 200 del jugador y su entrenador con vigente e historial ordenado, desempate por id, 403 y 404 |
| `service/ResultadoServiceTest` | Unitarios Mockito: 409 sin guardar, 400 de bloque o serie inexistentes (también por tiempo), validación de negativos del request, 404, el RM sube solo si el peso supera al vigente (y con repeticiones y peso > 0), RM anterior en el resultado y desempate por id |
| `service/RegistroRMServiceTest` | Unitarios Mockito: peso ≤ 0 y fecha futura dan 400 sin guardar, fecha null = hoy, 404 de ejercicio, listado por ejercicio y por nombre, vigente con desempate por id, y sin acceso no se toca nada |
| `api/ProgresoControllerTest` | Progreso: los 4 endpoints con 200 del jugador y su entrenador, 403 de un entrenador ajeno y de otro jugador, 404 (jugador, ejercicio, día) y 401; escenarios de `HistorialEjercicioSeguridadTest` (sin mezclar jugadores); resumen con una serie registrada; un resultado de un ejercicio quitado del día sigue en el historial |
| `service/ProgresoServiceTest` | Unitarios Mockito con un `ResultadoSerieService` real: 0 series da 0 %, pendientes con mínimo 0, el volumen incluye la parte 2, estadísticas, historial con el ejercicio del día en NULL, 404 y que sin acceso no se consulta nada |
| `service/AccesoJugadorServiceTest` | Unitarios Mockito de la matriz de propiedad: lectura, escritura del plan, escritura propia, 403 y 404 |
| `util/CalculadoraEntrenamientoTest` | Unitarios de kilos y redondeo |
| `controller/HistorialEjercicioSeguridadTest` | Seguridad web; se borra en T13 (cubierto por `api/ProgresoControllerTest`) |
| `EliminarEjercicioConHistorialTest` | Integración: quitar un ejercicio del día deja en NULL la referencia de sus resultados y el historial se lee; la FK rechaza un ejercicio del día inexistente |
| `MigracionFkResultadoSerieTest` | Flyway en un esquema aparte: V2 limpia resultados huérfanos y crea la FK |
| `DatosInicialesTest` | Integración |

Comando: `./mvnw test` (necesita Docker en ejecución).

## Módulos previstos

Proyecto multi-módulo Maven a partir del paso 7 (decisión 4): `api` (este código) y `consola` (cliente con menús numerados que consume la API por HTTP).
