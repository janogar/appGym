# Registro de sesiones

Una entrada breve por sesión de trabajo, escrita con `/cierre`. La más nueva va primero.

## 2026-11-25 — T1. Dependencias y Swagger

- **Objetivo:** agregar springdoc y Bean Validation, el esquema `basic` de OpenAPI y las rutas de documentación públicas.
- **Resultado:** `pom.xml` con `springdoc-openapi-starter-webmvc-ui` 3.2.1 y `spring-boot-starter-validation`; `config/OpenApiConfig.java`; `/v3/api-docs/**`, `/swagger-ui/**` y `/swagger-ui.html` públicas en `SecurityConfig`; propiedades para apagar Swagger documentadas en `application.properties`; `config/OpenApiTest`.
- **Verificaciones:** `./mvnw test` con 35 tests en verde (se esperaban 32: el 31 anterior no coincidía con el conteo real). `GET /v3/api-docs` sin credenciales responde 200 y declara el esquema `basic`.
- **Pendientes:** ninguno de T1. Siguiente: T2.

## 2026-11-25 — Reorganización de la documentación

- **Objetivo:** ordenar `docs/` en archivos con un rol claro cada uno.
- **Resultado:** `ARQUITECTURA.md` pasó a `DECISIONS.md` (con los puntos 38–43 nuevos), y se crearon `PROJECT_MAP.md`, `CURRENT_STATE.md` y `NEXT_ACTION.md`. Se borraron `PENDIENTES.md` y `PLAN-PASO-3.md` (commit `2eb3502`). Se agregó la skill `/cierre` y este registro.
- **Verificaciones:** sin referencias rotas a los nombres viejos. Solo cambiaron documentos, así que no se corrieron tests.
- **Pendientes:** T1 (dependencias y Swagger).
