#!/usr/bin/env python3
"""Hace el sonido «descarga lista» de AIO desde cero (sin grabaciones ni sonidos de nadie).

    python3 herramientas/sonidos/descarga_lista.py            # escribe el recurso de la app
    python3 herramientas/sonidos/descarga_lista.py --revisar  # sale con 1 si el del repo no es el que hace este script

Tres notas que suben (mi5, la5, do#6: un acorde de la mayor abierto) con timbre de marimba: la fundamental y dos parciales que se
apagan antes, un ataque de 4 ms para que no truene y un eco corto que abre un poco a los lados. 44.1 kHz, estéreo, 16 bits.
Solo usa la biblioteca de Python y siempre da los mismos bytes.
"""
import io
import math
import struct
import sys
import wave
from pathlib import Path

DESTINO = Path(__file__).resolve().parents[2] / "aio/src/desktopMain/resources/aio/sonidos/descarga-lista.wav"
FRECUENCIA = 44_100
DURACION = 1.25
# (empieza, tono, fuerza, qué tan rápido se apaga, lugar de izquierda a derecha)
NOTAS = [(0.000, 659.26, 0.70, 7.5, 0.42), (0.110, 880.00, 0.80, 6.5, 0.50), (0.230, 1108.73, 1.00, 4.6, 0.58)]
# (veces la fundamental, fuerza, cuánto más rápido se apaga)
PARCIALES = [(1.0, 1.0, 1.0), (2.0, 0.22, 2.2), (3.93, 0.10, 5.0)]
PICO = 0.72


def muestras():
    n = int(FRECUENCIA * DURACION)
    izq, der = [0.0] * n, [0.0] * n
    for inicio, tono, fuerza, apaga, lugar in NOTAS:
        for eco, (retraso, cuanto) in enumerate([(0.0, 1.0), (0.085, 0.16)]):
            sitio = lugar if eco == 0 else 1.0 - lugar
            gi, gd = math.cos(sitio * math.pi / 2) * cuanto, math.sin(sitio * math.pi / 2) * cuanto
            desde = int((inicio + retraso) * FRECUENCIA)
            for i in range(desde, n):
                t = (i - desde) / FRECUENCIA
                ataque = min(1.0, t / 0.004)
                v = sum(a * math.exp(-apaga * k * t) * math.sin(2 * math.pi * tono * m * t) for m, a, k in PARCIALES) * fuerza * ataque
                izq[i] += v * gi
                der[i] += v * gd
    # los últimos 60 ms bajan a cero
    cola = int(FRECUENCIA * 0.06)
    for i in range(cola):
        izq[n - 1 - i] *= i / cola
        der[n - 1 - i] *= i / cola
    pico = max(max(map(abs, izq)), max(map(abs, der)))
    return [(a / pico * PICO, b / pico * PICO) for a, b in zip(izq, der)]


def wav():
    b = io.BytesIO()
    with wave.open(b, "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(FRECUENCIA)
        w.writeframes(b"".join(struct.pack("<hh", round(a * 32767), round(c * 32767)) for a, c in muestras()))
    return b.getvalue()


if __name__ == "__main__":
    datos = wav()
    if "--revisar" in sys.argv:
        igual = DESTINO.is_file() and DESTINO.read_bytes() == datos
        print("igual" if igual else "distinto")
        sys.exit(0 if igual else 1)
    DESTINO.write_bytes(datos)
    print(DESTINO, len(datos), "bytes")
