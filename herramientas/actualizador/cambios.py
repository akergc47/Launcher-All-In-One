#!/usr/bin/env python3
"""Arma el paquete chico de una actualización de AIO: lo que cambió entre una versión publicada y la nueva.

    python cambios.py --nueva CARPETA_O_ZIP --vieja ZIP --desde 47 --numero 48 --salida AIO-cambios-47-a-48.zip

Lo lee com.aio.actualizar.Cambios. Dentro van:
  plan.json   todos los archivos de la versión nueva con su SHA-256, los que se borran y cómo armar los que cambian:
              pedazos [k, desde, largo] copiados de fuentes[k] (un archivo que ya está en la PC) o [-1, largo] de datos.bin
  datos.bin   lo que no está en la versión vieja, en orden

Un .jar de 80 MB cambia en unos cuantos .class: se compara por dentro, entrada por entrada, y el resto se copia del que ya
está instalado. Al terminar se vuelve a armar todo como lo haría AIO y se compara byte por byte.
"""
import argparse, hashlib, io, json, os, struct, sys, zipfile

# Los pone el empaquetador y cambian entre el .msi y el .zip; AIO no los usa.
IGNORAR = {"app/.jpackage.xml", "app/.package"}
BLOQUE = 4096


def leer(origen):
    """{ruta: función que da sus bytes} de una carpeta o un .zip (Compress-Archive puede separar con \\)."""
    d = {}
    if os.path.isdir(origen):
        for raiz, _, archivos in os.walk(origen):
            for a in archivos:
                p = os.path.join(raiz, a)
                d[os.path.relpath(p, origen).replace(os.sep, "/")] = lambda p=p: open(p, "rb").read()
    else:
        z = zipfile.ZipFile(origen)
        for i in z.infolist():
            n = i.filename.replace("\\", "/")
            if not n.endswith("/"):
                d[n] = lambda i=i: z.read(i)
    return {n: f for n, f in d.items() if n not in IGNORAR and n.split("/")[0].lower() != "aiodata"}


def entradas(b):
    """[(inicio, inicio de los datos, fin)] de cada entrada de un .zip/.jar, o None si no lo es."""
    if b[:4] != b"PK\x03\x04":
        return None
    try:
        r = []
        for i in zipfile.ZipFile(io.BytesIO(b)).infolist():
            n, e = struct.unpack("<HH", b[i.header_offset + 26:i.header_offset + 30])
            d = i.header_offset + 30 + n + e
            r.append((i.header_offset, d, d + i.compress_size))
        return sorted(r)
    except (zipfile.BadZipFile, struct.error):
        return None


class Pedazos:
    """Los pedazos de un archivo nuevo; junta los que siguen uno del otro."""

    def __init__(self, datos):
        self.lista, self.datos = [], datos

    def copiar(self, k, desde, largo):
        if largo <= 0:
            return
        u = self.lista[-1] if self.lista else None
        if u and u[0] == k and u[1] + u[2] == desde:
            u[2] += largo
        else:
            self.lista.append([k, desde, largo])

    def nuevo(self, b):
        if not b:
            return
        self.datos += b
        u = self.lista[-1] if self.lista else None
        if u and u[0] == -1:
            u[1] += len(b)
        else:
            self.lista.append([-1, len(b)])


def crear(nueva, vieja, desde, numero, salida):
    N, V = leer(nueva), leer(vieja)
    huella = lambda b: hashlib.sha256(b).hexdigest()
    archivos, cambian, viejos = [], {}, {}
    for r in sorted(N):
        b = N[r]()
        archivos.append({"ruta": r, "bytes": len(b), "sha256": huella(b)})
        if r not in V or V[r]() != b:
            cambian[r] = b
    # de dónde copiar: los que se van y los que cambian
    fuentes = [r for r in sorted(V) if r not in N or r in cambian]
    por_datos, enteros = {}, {}
    for k, r in enumerate(fuentes):
        b = viejos[k] = V[r]()
        enteros.setdefault(huella(b), k)
        for ini, d, fin in entradas(b) or []:
            por_datos.setdefault(hashlib.sha256(b[d:fin]).digest(), (k, ini, d, fin))
    datos, hacer = bytearray(), []
    for r, b in cambian.items():
        p = Pedazos(datos)
        es = entradas(b)
        if huella(b) in enteros:
            p.copiar(enteros[huella(b)], 0, len(b))
        elif es:
            aqui = 0
            for ini, d, fin in es:
                p.nuevo(b[aqui:ini])
                x = por_datos.get(hashlib.sha256(b[d:fin]).digest()) if fin - d > 24 else None
                if x is None:
                    p.nuevo(b[ini:fin])
                else:
                    k, vini, vd, vfin = x
                    if viejos[k][vini:vd] == b[ini:d]:
                        p.copiar(k, vini, vfin - vini)
                    else:
                        p.nuevo(b[ini:d])
                        p.copiar(k, vd, vfin - vd)
                aqui = fin
            p.nuevo(b[aqui:])
        else:
            k = fuentes.index(r) if r in fuentes else None
            v = viejos[k] if k is not None else b""
            for o in range(0, len(b), BLOQUE):
                t = b[o:o + BLOQUE]
                p.copiar(k, o, len(t)) if v[o:o + BLOQUE] == t else p.nuevo(t)
        hacer.append({"ruta": r, "pedazos": p.lista})
    plan = {"formato": 1, "desde": desde, "numero": numero, "archivos": archivos, "borrar": [r for r in sorted(V) if r not in N], "fuentes": fuentes, "hacer": hacer}

    # como lo arma AIO
    lee = io.BytesIO(bytes(datos))
    for h in hacer:
        b = b"".join(lee.read(t[1]) if t[0] < 0 else viejos[t[0]][t[1]:t[1] + t[2]] for t in h["pedazos"])
        if b != cambian[h["ruta"]]:
            sys.exit(f"No se pudo armar {h['ruta']} igual al publicado")
    with zipfile.ZipFile(salida, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        z.writestr("plan.json", json.dumps(plan, ensure_ascii=False, separators=(",", ":")))
        z.writestr("datos.bin", bytes(datos))
    print(f"{desde} a {numero}: {os.path.getsize(salida) / 1e6:.2f} MB · {len(cambian)} archivos cambian, {sum(len(h['pedazos']) for h in hacer)} pedazos")


if __name__ == "__main__":
    a = argparse.ArgumentParser()
    a.add_argument("--nueva", required=True); a.add_argument("--vieja", required=True)
    a.add_argument("--desde", type=int, required=True); a.add_argument("--numero", type=int, required=True); a.add_argument("--salida", required=True)
    x = a.parse_args()
    crear(x.nueva, x.vieja, x.desde, x.numero, x.salida)
