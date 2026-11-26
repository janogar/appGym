# Próxima acción

Una sola tarea: la siguiente a hacer. Al cerrarla, se marca en `CURRENT_STATE.md` y este archivo se reescribe con la tarea siguiente, en el mismo commit.

## T22. Despliegue y merge a `main` (B)

Novena y última tarea del paso 4 (lista en `CURRENT_STATE.md`, "Paso 4: tareas"). Con T21 quedan hechas todas las funciones de seguridad del paso. Falta dejar documentado lo que necesita el servidor para arrancar la versión nueva, confirmar que no queda ningún bloqueante y mergear `desarrollo` a `main`, que despliega (decisión 42).

### Qué hacer

1. **Variables del servidor.** Documentar en el README lo que necesita `actualizar.sh` del servidor (lo corre `.github/workflows/deploy.yml` en `/DATA/AppData/app-entrenamiento`): `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `JWT_SECRET` (obligatoria, al menos 32 bytes) y `DB_*`. Qué pasa si falta cada una (sin `JWT_SECRET` no arranca; sin `ADMIN_*` no se crea el primer ADMIN) y que Swagger se apaga en producción por propiedad.
2. **Bloqueantes.** Revisar "Bloqueantes para publicar" de `CURRENT_STATE.md` y confirmar que no queda ninguno. Revisar que las migraciones V1–V7 aplican sobre la base de producción (Flyway, `ddl-auto=validate`).
3. **Merge.** Con la aprobación explícita del usuario, mergear `desarrollo` a `main` (decisión 42). El push a `main` lo hace el usuario o se pide confirmación antes.

### Archivos

- `README.md`
- `docs/CURRENT_STATE.md` (bloqueantes y cierre del paso 4)
- Solo lectura: `.github/workflows/deploy.yml`, `src/main/resources/application*.properties`

### Terminado cuando

- El README dice qué variables necesita el servidor y qué pasa si falta cada una.
- No queda ningún bloqueante para publicar.
- `./mvnw test` en verde.
- `desarrollo` está mergeada a `main` con la aprobación del usuario.

### Fuera de alcance

- Cambiar `actualizar.sh` del servidor o el workflow de despliegue (no están en el repo, salvo `deploy.yml`).
- Funciones del paso 5 (decisión 56), retención y anonimización de la auditoría (decisión 17).
- Planificar las tareas del paso 5.

### A decidir al empezar

- Si el merge es fast-forward o con commit de merge.
- Quién hace el push a `main` y cuándo (despliega al instante).
- Si las variables del servidor ya están definidas en `actualizar.sh` o hay que pedírselas al usuario antes del merge.

### Verificación pendiente

- `docker` no está en el PATH del shell de Claude Code: usar `PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin"`.
- "Authorize" de Swagger UI con el token de T15: lo cubre `OpenApiTest` (esquema `bearer`), pero no se probó a mano en el navegador.
- Refresh y logout de T16, códigos de invitación y registro de T17, alta de entrenadores y lectura del ADMIN de T18, cambio y reset de contraseña de T19, bloqueos de T20 y auditoría de T21, desde Swagger o `curl` con la app levantada: los cubren los tests de API, pero no se probaron a mano.
