#!/usr/bin/env python3
"""
Corre las tareas de docs/NEXT_ACTION.md una por una, cada una en una sesión
nueva de Claude Code (modo headless, `claude -p`), con las skills tarea y
cierre y las reglas de scripts/auto/MODO_AUTONOMO.md.

Frena y avisa cuando:
  - la sesión escribe scripts/auto/PENDIENTE.md (necesita una decisión tuya);
  - la sesión termina sin commit, deja cambios sin commitear o la tarea no avanza;
  - los tests dan rojo en la verificación independiente;
  - aparece el archivo scripts/auto/PARAR (para cortar entre una tarea y otra).

Uso típico:
  python3 scripts/auto/auto_tareas.py                    # una tarea
  python3 scripts/auto/auto_tareas.py --max-tareas 3     # hasta tres seguidas
  python3 scripts/auto/auto_tareas.py --responder "todo lo recomendado" --max-tareas 3
"""

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import threading
import urllib.request
from datetime import datetime
from pathlib import Path
from typing import List, Optional, Tuple

RAIZ = Path(__file__).resolve().parents[2]
DIR_AUTO = RAIZ / "scripts" / "auto"
PENDIENTE = DIR_AUTO / "PENDIENTE.md"
PARAR = DIR_AUTO / "PARAR"
LOGS = DIR_AUTO / "logs"
NEXT_ACTION = RAIZ / "docs" / "NEXT_ACTION.md"
RAMA = "desarrollo"

# Lo que la sesión puede hacer sin pedir permiso. Todo lo demás se rechaza
# solo (en modo -p no hay nadie para aprobarlo, así que no se queda colgado).
HERRAMIENTAS_PERMITIDAS = [
    "Read", "Edit", "Write", "Glob", "Grep", "TodoWrite",
    "Bash(./mvnw:*)",
    "Bash(git status:*)", "Bash(git diff:*)", "Bash(git log:*)",
    "Bash(git show:*)", "Bash(git add:*)", "Bash(git rm:*)",
    "Bash(git commit:*)", "Bash(git mv:*)",
    "Bash(grep:*)", "Bash(ls:*)", "Bash(find:*)", "Bash(wc:*)",
    "Bash(cat:*)", "Bash(head:*)", "Bash(tail:*)",
]
HERRAMIENTAS_PROHIBIDAS = [
    "Bash(git push:*)", "Bash(git merge:*)", "Bash(git checkout:*)",
    "Bash(git switch:*)", "Bash(git reset:*)", "Bash(git rebase:*)",
    "Bash(git branch:*)", "Bash(git stash:*)", "Bash(rm:*)",
    "WebFetch", "WebSearch",
]

PATH_EXTRA = [
    "/Applications/Docker.app/Contents/Resources/bin",
    "/opt/homebrew/bin",
    "/usr/local/bin",
]


# ---------------------------------------------------------------- utilidades

def log(mensaje: str) -> None:
    linea = f"[{datetime.now():%Y-%m-%d %H:%M:%S}] {mensaje}"
    print(linea, flush=True)
    LOGS.mkdir(parents=True, exist_ok=True)
    with open(LOGS / "auto.log", "a", encoding="utf-8") as f:
        f.write(linea + "\n")


def entorno() -> dict:
    env = os.environ.copy()
    env["PATH"] = os.pathsep.join([env.get("PATH", "")] + PATH_EXTRA)
    return env


def git(*args: str) -> str:
    r = subprocess.run(["git", *args], cwd=RAIZ, capture_output=True, text=True)
    if r.returncode != 0:
        raise RuntimeError(f"git {' '.join(args)} falló: {r.stderr.strip()}")
    return r.stdout.strip()


def rama_actual() -> str:
    return git("rev-parse", "--abbrev-ref", "HEAD")


def head() -> str:
    return git("rev-parse", "--short", "HEAD")


def cambios_sin_commit() -> List[str]:
    """Cambios del árbol de trabajo, sin contar scripts/auto/."""
    salida = git("status", "--porcelain")
    cambios = []
    for linea in salida.splitlines():
        ruta = linea[3:].split(" -> ")[-1].strip('"')
        if not ruta.startswith("scripts/auto/") and ruta != "scripts/":
            cambios.append(linea)
    return cambios


def tarea_actual() -> Optional[str]:
    if not NEXT_ACTION.exists():
        return None
    m = re.search(r"^##\s+(T\d+)\b", NEXT_ACTION.read_text(encoding="utf-8"), re.M)
    return m.group(1) if m else None


def titulo_tarea() -> str:
    m = re.search(r"^##\s+(T\d+\..*)$", NEXT_ACTION.read_text(encoding="utf-8"), re.M)
    return m.group(1).strip() if m else "?"


# ---------------------------------------------------------------- pendientes

def respuesta_del_pendiente() -> Optional[str]:
    if not PENDIENTE.exists():
        return None
    texto = PENDIENTE.read_text(encoding="utf-8")
    partes = re.split(r"^##\s+Respuesta\s*$", texto, maxsplit=1, flags=re.M)
    if len(partes) < 2:
        return None
    respuesta = re.sub(r"<!--.*?-->", "", partes[1], flags=re.S).strip()
    return respuesta or None


def escribir_respuesta(respuesta: str) -> None:
    texto = PENDIENTE.read_text(encoding="utf-8")
    if re.search(r"^##\s+Respuesta\s*$", texto, re.M):
        texto = re.split(r"^##\s+Respuesta\s*$", texto, maxsplit=1, flags=re.M)[0]
    texto = texto.rstrip() + "\n\n## Respuesta\n\n" + respuesta.strip() + "\n"
    PENDIENTE.write_text(texto, encoding="utf-8")


def archivar_pendiente(tarea: str) -> Path:
    LOGS.mkdir(parents=True, exist_ok=True)
    destino = LOGS / f"pendiente-{tarea}-{datetime.now():%Y%m%d-%H%M%S}.md"
    shutil.move(str(PENDIENTE), destino)
    return destino


def resumen_pendiente() -> str:
    texto = PENDIENTE.read_text(encoding="utf-8")
    tipo = re.search(r"\*\*Tipo:\*\*\s*(.+)", texto)
    preguntas = re.findall(r"^\d+\.\s+(.+)$", texto, re.M)
    partes = []
    if tipo:
        partes.append(tipo.group(1).strip())
    if preguntas:
        partes.append(f"{len(preguntas)} pregunta(s): " + " / ".join(preguntas[:3]))
    return ". ".join(partes) or "Revisá scripts/auto/PENDIENTE.md"


# ---------------------------------------------------------------- avisos

def notificar(titulo: str, mensaje: str, args: argparse.Namespace, urgente: bool = False) -> None:
    log(f"AVISO: {titulo} - {mensaje}")
    if args.ntfy_topic:
        try:
            datos = json.dumps({
                "topic": args.ntfy_topic,
                "title": titulo,
                "message": mensaje[:3500],
                "priority": 4 if urgente else 3,
                "tags": ["warning"] if urgente else ["white_check_mark"],
            }).encode("utf-8")
            req = urllib.request.Request(
                "https://ntfy.sh/", data=datos,
                headers={"Content-Type": "application/json"})
            urllib.request.urlopen(req, timeout=10)
        except Exception as e:  # el aviso nunca corta el script
            log(f"No se pudo mandar el aviso a ntfy: {e}")
    if sys.platform == "darwin":
        def esc(s: str) -> str:
            return s.replace("\\", "\\\\").replace('"', '\\"')
        subprocess.run(["osascript", "-e",
                        f'display notification "{esc(mensaje[:200])}" with title "{esc(titulo)}"'],
                       capture_output=True)


# ---------------------------------------------------------------- Claude y tests

def armar_prompt(tarea: str, respuesta: Optional[str], pendiente_archivado: Optional[Path]) -> str:
    prompt = (
        f"Sesión autónoma para la tarea {tarea}.\n\n"
        "1. Leé `scripts/auto/MODO_AUTONOMO.md`: sus reglas reemplazan a las de las skills donde choquen. "
        "Para el orden de lectura, tratá esta sesión como si hubiera empezado con `/tarea`.\n"
        f"2. Seguí `.claude/skills/tarea/SKILL.md` con el argumento \"{tarea} cerrar\" "
        "y, al terminar, `.claude/skills/cierre/SKILL.md`, como indica la tarea.\n"
        "3. Terminá con la línea ESTADO.\n"
    )
    if respuesta and pendiente_archivado:
        ruta = pendiente_archivado.relative_to(RAIZ)
        prompt += (
            f"\nEl usuario contestó el pendiente que está en `{ruta}` (leelo completo). "
            f"Su respuesta:\n\n{respuesta}\n"
        )
    return prompt


def describir_herramienta(nombre: str, entrada: dict) -> str:
    """Una línea legible por cada herramienta que usa la sesión."""
    raiz = str(RAIZ) + "/"
    ruta = str(entrada.get("file_path") or entrada.get("path") or "").replace(raiz, "")
    if nombre == "Bash":
        comando = str(entrada.get("command", "")).replace('"' + str(RAIZ) + '"', ".").replace(raiz, "")
        return "$ " + comando.replace("\n", " ")[:160]
    if nombre in ("Read", "Edit", "Write", "MultiEdit"):
        return f"{nombre} {ruta}"
    if nombre in ("Grep", "Glob"):
        return f"{nombre} {entrada.get('pattern', '')} {ruta}".strip()
    return nombre


def correr_claude(prompt: str, tarea: str, args: argparse.Namespace) -> dict:
    cmd = [
        args.claude_bin, "-p",
        "--model", args.modelo,
        "--permission-mode", "acceptEdits",
        "--max-turns", str(args.max_turnos),
        "--output-format", "stream-json", "--verbose",
        "--allowedTools", ",".join(HERRAMIENTAS_PERMITIDAS),
        "--disallowedTools", ",".join(HERRAMIENTAS_PROHIBIDAS),
    ]
    if args.max_usd:
        cmd += ["--max-budget-usd", str(args.max_usd)]
    LOGS.mkdir(parents=True, exist_ok=True)
    sello = f"{tarea}-{datetime.now():%Y%m%d-%H%M%S}"
    archivo_log = LOGS / f"{sello}.jsonl"
    en_vivo = LOGS / "en-vivo.log"

    try:
        proc = subprocess.Popen(cmd, cwd=RAIZ, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                stderr=subprocess.PIPE, text=True, env=entorno())
    except FileNotFoundError:
        return {"is_error": True, "result": f"No encontré '{args.claude_bin}' en el PATH", "_log": archivo_log}
    # El prompt va por stdin: así no choca con las listas de herramientas.
    proc.stdin.write(prompt)
    proc.stdin.close()

    vencido = threading.Event()
    def cortar() -> None:
        vencido.set()
        proc.kill()
    reloj = threading.Timer(args.timeout_min * 60, cortar)
    reloj.start()

    resultado: dict = {}
    with open(archivo_log, "w", encoding="utf-8") as crudo, open(en_vivo, "w", encoding="utf-8") as vivo:
        def mostrar(texto: str) -> None:
            linea = f"[{datetime.now():%H:%M:%S}] {texto}"
            print("    " + linea, flush=True)
            vivo.write(linea + "\n")
            vivo.flush()

        mostrar(f"Sesión {tarea} ({args.modelo}). Log completo: {archivo_log.name}")
        for linea in proc.stdout:
            crudo.write(linea)
            crudo.flush()
            try:
                evento = json.loads(linea)
            except json.JSONDecodeError:
                continue
            if evento.get("type") == "assistant":
                for bloque in evento.get("message", {}).get("content", []):
                    if bloque.get("type") == "tool_use":
                        mostrar(describir_herramienta(bloque.get("name", "?"), bloque.get("input") or {}))
                    elif bloque.get("type") == "text" and bloque.get("text", "").strip():
                        mostrar("Claude: " + " ".join(bloque["text"].split())[:300])
            elif evento.get("type") == "result":
                resultado = evento
        proc.wait()
        reloj.cancel()
        error = proc.stderr.read()
        if error:
            crudo.write("\n--- stderr ---\n" + error)
        mostrar("Sesión terminada.")

    if vencido.is_set():
        return {"is_error": True, "result": f"Se pasó de {args.timeout_min} minutos", "_log": archivo_log}
    if not resultado:
        resultado = {"is_error": True, "result": (error or "la sesión no devolvió resultado")[-2000:]}
    resultado["_log"] = archivo_log
    return resultado


def correr_tests() -> Tuple[bool, str]:
    log("Verificación independiente: ./mvnw test ...")
    try:
        r = subprocess.run(["./mvnw", "-B", "test"], cwd=RAIZ, capture_output=True, text=True,
                           timeout=45 * 60, env=entorno())
    except subprocess.TimeoutExpired:
        return False, "los tests se pasaron de 45 minutos"
    salida = r.stdout + r.stderr
    (LOGS / "ultimo-mvnw-test.log").write_text(salida, encoding="utf-8")
    totales = re.findall(r"Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)\s*$",
                         salida, re.M)
    resumen = (f"{totales[-1][0]} tests, {totales[-1][1]} fallos, {totales[-1][2]} errores"
               if totales else "sin resumen (ver logs/ultimo-mvnw-test.log)")
    return r.returncode == 0, resumen


# ---------------------------------------------------------------- loop

def main() -> int:
    p = argparse.ArgumentParser(description="Corre tareas de NEXT_ACTION.md con Claude Code, una por sesión.")
    p.add_argument("--max-tareas", type=int, default=1, help="cuántas tareas seguidas como máximo (default 1)")
    p.add_argument("--responder", metavar="TEXTO", help="escribe tu respuesta en PENDIENTE.md y sigue")
    p.add_argument("--modelo", default="sonnet", help="modelo de Claude Code (default sonnet)")
    p.add_argument("--max-turnos", type=int, default=200, help="turnos máximos por sesión (default 200)")
    p.add_argument("--max-usd", type=float, help="tope de gasto por sesión en dólares (sin tope por defecto)")
    p.add_argument("--timeout-min", type=int, default=90, help="minutos máximos por sesión (default 90)")
    p.add_argument("--sin-verificar", action="store_true", help="no correr ./mvnw test después de cada commit")
    p.add_argument("--ntfy-topic", default=os.environ.get("NTFY_TOPIC"), help="tema de ntfy.sh (o variable NTFY_TOPIC)")
    p.add_argument("--claude-bin", default="claude", help="ejecutable de Claude Code")
    p.add_argument("--simular", action="store_true", help="muestra qué haría, sin lanzar Claude")
    args = p.parse_args()

    if args.responder:
        if not PENDIENTE.exists():
            print("No hay scripts/auto/PENDIENTE.md para responder.")
            return 1
        escribir_respuesta(args.responder)
        log("Respuesta guardada en PENDIENTE.md")

    hechas: List[str] = []
    costo_total = 0.0

    for _ in range(args.max_tareas):
        if PARAR.exists():
            notificar("Automatización parada", "Encontré scripts/auto/PARAR. Borralo para seguir.", args)
            break

        rama = rama_actual()
        if rama != RAMA:
            notificar("No arranqué", f"Estás en la rama '{rama}', no en '{RAMA}'.", args, urgente=True)
            return 1

        tarea = tarea_actual()
        if not tarea:
            notificar("No hay tarea", "No encontré '## T<n>.' en docs/NEXT_ACTION.md.", args, urgente=True)
            return 1

        respuesta = respuesta_del_pendiente()
        if PENDIENTE.exists() and respuesta is None:
            notificar(f"{tarea}: esperando tu respuesta", resumen_pendiente(), args, urgente=True)
            break

        sucio = cambios_sin_commit()
        if sucio and respuesta is None:
            notificar("No arranqué", "Hay cambios sin commitear:\n" + "\n".join(sucio[:10]), args, urgente=True)
            return 1

        pendiente_archivado = archivar_pendiente(tarea) if respuesta else None
        prompt = armar_prompt(tarea, respuesta, pendiente_archivado)
        head_antes = head()

        if args.simular:
            print(f"\nTarea: {titulo_tarea()}\nHEAD: {head_antes}\n\n--- prompt ---\n{prompt}")
            if pendiente_archivado:  # en simulación no se consume el pendiente
                shutil.move(str(pendiente_archivado), PENDIENTE)
            break

        log(f"Empiezo {titulo_tarea()} (HEAD {head_antes}, modelo {args.modelo})")
        resultado = correr_claude(prompt, tarea, args)
        costo = resultado.get("total_cost_usd") or resultado.get("cost_usd") or 0.0
        costo_total += float(costo)
        log(f"Sesión terminada: {resultado.get('subtype', '?')}, {resultado.get('num_turns', '?')} turnos, "
            f"US$ {float(costo):.2f}, log {resultado['_log'].name}")

        if PENDIENTE.exists():
            notificar(f"{tarea}: necesita tu decisión", resumen_pendiente(), args, urgente=True)
            break

        if pendiente_archivado and head() == head_antes:
            # No avanzó: devuelvo el pendiente con tu respuesta para poder reintentar tal cual.
            shutil.copy(str(pendiente_archivado), PENDIENTE)
            log("La sesión no commiteó: dejé de nuevo PENDIENTE.md con tu respuesta para reintentar.")

        if resultado.get("is_error"):
            notificar(f"{tarea}: la sesión falló", str(resultado.get("result", ""))[-500:], args, urgente=True)
            break

        head_despues = head()
        tarea_nueva = tarea_actual()
        sucio = cambios_sin_commit()

        if head_despues == head_antes:
            notificar(f"{tarea}: terminó sin commit",
                      "Ni commit ni PENDIENTE.md. Mirá el log: " + resultado["_log"].name, args, urgente=True)
            break
        if sucio:
            notificar(f"{tarea}: quedaron cambios sin commitear",
                      f"Commit {head_despues}, pero quedan {len(sucio)} cambios.", args, urgente=True)
            break
        if tarea_nueva == tarea:
            notificar(f"{tarea}: quedó a medias",
                      f"Commit {head_despues}, pero NEXT_ACTION sigue en {tarea}.", args, urgente=True)
            break

        if not args.sin_verificar:
            ok, resumen = correr_tests()
            if not ok:
                notificar(f"{tarea}: tests en rojo después del commit",
                          f"{resumen}. Commit {head_despues}. Para deshacerlo: git revert {head_despues}",
                          args, urgente=True)
                break
            log(f"Tests en verde: {resumen}")

        hechas.append(tarea)
        log(f"{tarea} lista (commit {head_despues}). Sigue {tarea_nueva}.")

    if hechas:
        notificar("Tareas terminadas",
                  f"Hechas: {', '.join(hechas)}. Sigue: {tarea_actual()}. Costo: US$ {costo_total:.2f}. "
                  "Nada se pusheó: revisá con git log y git push cuando quieras.", args)
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except KeyboardInterrupt:
        log("Cortado a mano (Ctrl-C).")
        sys.exit(130)
