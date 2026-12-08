#!/usr/bin/env python3
"""Saca un panel del comparativo (0 ilustración, 1 app, 2 diferencias) a /tmp/<Pantalla>_<n>.png para verlo."""
import sys
from PIL import Image
nombre, n = sys.argv[1], int(sys.argv[2]) if len(sys.argv) > 2 else 2
im = Image.open(f'build/aio-comparaciones/{nombre}.png')
w = (im.width - 40) // 3
im.crop((n * (w + 20), 28, n * (w + 20) + w, im.height)).save(f'/tmp/{nombre}_{n}.png')
print(f'/tmp/{nombre}_{n}.png')
