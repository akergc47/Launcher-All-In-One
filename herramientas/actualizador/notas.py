#!/usr/bin/env python3
"""Qué trae una publicación de AIO.

Si novedades.json trae una versión que la publicación anterior no tenía, sus textos («NUEVO: …»); si no, los mensajes de los cambios
de este push (o el último). Escribe {"version", "notas", "commits"}: «commits» son siempre los mensajes, que la app guarda como respaldo.
"""
import argparse
import json
from pathlib import Path


def leer(ruta, si_falla):
    try:
        return json.loads(Path(ruta).read_text(encoding="utf-8-sig"))
    except (OSError, ValueError):
        return si_falla


def clave(version):
    return [int(p) if p.isdigit() else 0 for p in str(version).split(".")]


def reunir(novedades, anterior, mensajes, ultimo):
    commits = [m.strip().splitlines()[0].strip() for m in reversed(mensajes or []) if m and m.strip()] or [ultimo.strip()]
    commits = list(dict.fromkeys(c for c in commits if c))[:12]
    versiones = sorted(novedades["versiones"], key=lambda v: clave(v["version"]), reverse=True)
    nueva = versiones[0]
    tenia = (anterior or {}).get("version")
    if tenia and clave(tenia) >= clave(nueva["version"]):
        notas = commits
    else:
        notas = [f'{e["tipo"].capitalize()}: {e["texto"]}' for e in nueva["entradas"]]
    return {"version": nueva["version"], "notas": notas, "commits": commits}


def main():
    p = argparse.ArgumentParser()
    for a in ("novedades", "anterior", "mensajes", "ultimo", "salida"):
        p.add_argument("--" + a, required=True)
    a = p.parse_args()
    ultimo = Path(a.ultimo).read_text(encoding="utf-8-sig")
    # el archivo de novedades sí tiene que estar bien escrito: mejor que falle aquí y no que la app salga sin ellas
    novedades = json.loads(Path(a.novedades).read_text(encoding="utf-8"))
    datos = reunir(novedades, leer(a.anterior, None), leer(a.mensajes, None), ultimo)
    Path(a.salida).write_text(json.dumps(datos, ensure_ascii=False, indent=1), encoding="utf-8")


if __name__ == "__main__":
    main()
