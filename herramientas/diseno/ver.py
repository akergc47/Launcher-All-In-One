#!/usr/bin/env python3
"""Muestra el HTML de una ilustración listo para pasarlo a Compose: sin el <helmet>, con cada <svg> cambiado por
[icono-NNN estilo] (el ícono global de diseno/iconos) y con las clases de CSS que usa al principio.
Uso: python3 herramientas/diseno/ver.py InicioEscritorio [--css]"""
import glob, os, re, sys
RAIZ = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
nombre = sys.argv[1]
s = open(os.path.join(RAIZ, 'diseno/ilustraciones', nombre + '.dc.html'), encoding='utf-8').read()
iconos = {}
for f in glob.glob(os.path.join(RAIZ, 'diseno/iconos/icono-*.svg')):
    t = open(f, encoding='utf-8').read()
    k = re.search(r'stroke-linejoin="round">(.*)</svg>', t, re.S)
    if k: iconos[re.sub(r'\s+', ' ', k.group(1)).strip()] = os.path.basename(f)[:-4]
cuerpo = re.search(r'<x-dc>(.*)</x-dc>', s, re.S).group(1)
helmet = re.search(r'<helmet>(.*?)</helmet>', cuerpo, re.S)
cuerpo = re.sub(r'<helmet>.*?</helmet>', '', cuerpo, flags=re.S)
def svg(m):
    attrs, dentro = m.group(1), m.group(2)
    # como lo guarda el navegador: <path …/> pasa a <path …></path>
    k = re.sub(r'<(\w+)([^>]*?)\s*/>', r'<\1\2></\1>', re.sub(r'\s+', ' ', dentro).strip())
    est = re.search(r'style="([^"]*)"', attrs)
    cls = re.search(r'class="([^"]*)"', attrs)
    return f'[{iconos.get(k, "svg?")}{" ."+cls.group(1) if cls and cls.group(1)!="ic" else ""}{" "+est.group(1) if est else ""}]'
cuerpo = re.sub(r'<svg([^>]*)>(.*?)</svg>', svg, cuerpo, flags=re.S)
cuerpo = re.sub(r'<input type="checkbox" id="lnch">\s*<div class="lo">.*?</label></div>', '[pantalla de carga]', cuerpo, flags=re.S)
if '--css' in sys.argv and helmet:
    print(re.sub(r'@keyframes[^{]*\{(?:[^{}]*\{[^}]*\})*[^}]*\}', '', helmet.group(1)))
print(cuerpo)
js = re.search(r'<script type="text/x-dc"[^>]*>(.*?)</script>', s, re.S)
if js and '--js' in sys.argv: print(js.group(1))
