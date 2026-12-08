#!/usr/bin/env python3
"""Compara cada captura de la app (build/aio-capturas) con su ilustración (diseno/referencias).

Por pantalla escribe build/aio-comparaciones/<Pantalla>.png con tres paneles
(ilustración | app | diferencias resaltadas) y build/aio-comparaciones/resumen.json con:
- «dif_media»: diferencia media por canal (0-255),
- «pixeles_distintos»: % de píxeles cuya diferencia supera 24 en algún canal.
Se corre desde la raíz del repo: python3 herramientas/diseno/comparar.py [Pantalla …]
"""
import json
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

CAPT = 'build/aio-capturas'
REF = 'diseno/referencias'
OUT = 'build/aio-comparaciones'
UMBRAL = 24


def comparar(nombre):
    a = Image.open(os.path.join(REF, nombre + '.png')).convert('RGB')
    b = Image.open(os.path.join(CAPT, nombre + '.png')).convert('RGB')
    if b.size != a.size:
        b = b.resize(a.size)
    na, nb = np.asarray(a).astype(int), np.asarray(b).astype(int)
    d = np.abs(na - nb)
    m = d.max(axis=2)
    mapa = np.zeros_like(na)
    gris = (na.mean(axis=2) * 0.35).astype(int)
    for c in range(3):
        mapa[..., c] = gris
    distintos = m > UMBRAL
    mapa[distintos] = [255, 60, 90]
    w, h = a.size
    etiqueta = 28
    lienzo = Image.new('RGB', (w * 3 + 40, h + etiqueta), (11, 13, 18))
    for i, (img, t) in enumerate([(a, 'Ilustración'), (b, 'App'), (Image.fromarray(mapa.astype('uint8')), 'Diferencias')]):
        lienzo.paste(img, (i * (w + 20), etiqueta))
        ImageDraw.Draw(lienzo).text((i * (w + 20) + 8, 6), t, fill=(242, 244, 248), font=ImageFont.load_default())
    os.makedirs(OUT, exist_ok=True)
    lienzo.save(os.path.join(OUT, nombre + '.png'))
    return {'dif_media': round(float(d.mean()), 2), 'pixeles_distintos': round(float(distintos.mean() * 100), 2)}


def main():
    nombres = sys.argv[1:] or sorted(f[:-4] for f in os.listdir(CAPT) if f.endswith('.png'))
    res = {}
    for n in nombres:
        if not os.path.exists(os.path.join(REF, n + '.png')):
            print('sin referencia:', n)
            continue
        res[n] = comparar(n)
        print(f"{n}: diferencia media {res[n]['dif_media']} · píxeles distintos {res[n]['pixeles_distintos']} %")
    os.makedirs(OUT, exist_ok=True)
    json.dump(res, open(os.path.join(OUT, 'resumen.json'), 'w'), ensure_ascii=False, indent=1)


if __name__ == '__main__':
    main()
