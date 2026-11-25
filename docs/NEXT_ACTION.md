# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T1. Dependencias y Swagger (paso 3, riesgo bajo)

### Qué hacer

1. Agregar a `pom.xml`:
   - `springdoc-openapi-starter-webmvc-ui`, línea 3.x (la compatible con Spring Boot 4; el proyecto usa 4.1.1). Confirmar la versión exacta al agregarla.
   - `spring-boot-starter-validation`.
2. Crear `config/OpenApiConfig.java` con un esquema de seguridad `basic` (decisión 38).
3. Dejar públicas `/v3/api-docs/**` y `/swagger-ui/**` en `SecurityConfig`, solo lo necesario para el test (el resto de la seguridad de la API es T2).
4. En `application.properties`, dejar Swagger encendido por defecto y documentar las propiedades para apagarlo en producción (`springdoc.api-docs.enabled=false`, `springdoc.swagger-ui.enabled=false`).

### Archivos

`pom.xml`, `config/OpenApiConfig.java`, `config/SecurityConfig.java`, `application.properties`, un test nuevo en `src/test/...`.

### Terminado cuando

- Un test verifica que `GET /v3/api-docs` responde 200 sin credenciales.
- `./mvnw test` en verde (los 31 tests actuales más el nuevo).
- Un solo commit (decisión 43).
- `CURRENT_STATE.md`: T1 marcada y tarea actual = T2. `PROJECT_MAP.md`: stack y `config` actualizados. Este archivo reescrito con T2.

### Fuera de alcance

HTTP Basic, errores JSON, `GET /api/yo` y ArchUnit van en T2.
