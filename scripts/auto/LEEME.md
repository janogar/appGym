# Tareas automáticas

`auto_tareas.py` corre las tareas de `docs/NEXT_ACTION.md` una por una. Cada tarea va en una sesión nueva de Claude Code (Sonnet), con las skills `tarea` y `cierre` y las reglas de `MODO_AUTONOMO.md`. Las skills no se tocan: `/tarea` y `/cierre` a mano siguen igual que antes.

## Uso

```bash
python3 scripts/auto/auto_tareas.py --simular            # muestra qué haría
python3 scripts/auto/auto_tareas.py                      # una tarea
python3 scripts/auto/auto_tareas.py --max-tareas 3       # hasta tres seguidas
```

Cuando Claude necesita una decisión tuya, escribe `scripts/auto/PENDIENTE.md`, te avisa y frena. Lo leés y respondés:

```bash
python3 scripts/auto/auto_tareas.py --responder "todo lo recomendado" --max-tareas 3
```

(o escribís la respuesta en la sección "Respuesta" del archivo y corrés el script de nuevo).

## Qué controla el script

- Arranca solo en la rama `desarrollo` y con el árbol limpio.
- Después de cada sesión: que haya un commit nuevo, que no queden cambios sueltos y que NEXT_ACTION haya pasado a la tarea siguiente.
- Corre `./mvnw test` por su cuenta (no se fía del reporte de Claude). `--sin-verificar` lo saltea.
- Nunca hace push, merge, reset ni cambia de rama: esas órdenes están bloqueadas.
- Para cortar entre tareas sin matar nada: `touch scripts/auto/PARAR` (y borralo para seguir).

## Avisos al celular (opcional)

1. Instalá la app ntfy y suscribite a un tema con nombre difícil de adivinar, por ejemplo `jano-entrenamiento-8f3k2`.
2. `export NTFY_TOPIC=jano-entrenamiento-8f3k2` (o `--ntfy-topic ...`).

En la Mac también aparece una notificación del sistema.

## Ver qué está haciendo

Mientras corre, la terminal muestra una línea por paso: cada archivo que lee o edita, cada comando y lo que va diciendo Claude. Desde otra terminal:

```bash
tail -f scripts/auto/logs/en-vivo.log     # los mismos pasos
git status --short                        # qué archivos cambió hasta ahora
git diff --stat                           # cuánto cambió cada uno
```

## Logs

`scripts/auto/logs/`: `auto.log` (resumen), `en-vivo.log` (los pasos de la última sesión), un `.jsonl` por sesión con todo lo que hizo Claude y su costo, y los pendientes ya respondidos. No se commitean.

## Otras opciones

`--modelo opus`, `--max-turnos 200`, `--timeout-min 90`, `--claude-bin /ruta/a/claude`.
