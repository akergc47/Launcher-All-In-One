#!/usr/bin/env python3
"""Compara, con números, dónde quedó cada texto, ícono y componente de la app contra su ilustración.

Uso (desde la raíz del repo, después de «./gradlew :aio:desktopTest»):
    python3 herramientas/diseno/medir.py Main [Otra …] [--umbral 0.6] [--todo]

- Ilustración: abre diseno/ilustraciones/<Pantalla>.dc.html en Chrome (con las mismas fuentes que la app) y toma
  las cajas exactas con cajas.js (se guardan en build/aio-medidas/<Pantalla>.ref.json).
- App: lee build/aio-capturas/<Pantalla>.medidas.json, que escribe la prueba de capturas.
- Empareja por texto, por ícono y por clase (kbd, btn, ib, cov, bdg, glass…). El navegador pinta cada caja de
  redondear(x) a redondear(x + ancho); se compara contra eso: dónde empieza cada texto e ícono y los cuatro bordes
  de cada componente. Muestra lo que se mueve más que el umbral (en px; 0.5 = cualquier píxel de diferencia).
  Tolerancias: ±1 px en el borde derecho y de abajo de los componentes (su tamaño entero depende del decimal en que
  empiezan) y hasta 1 px en lo que está escalado (la portada enfocada).
  Sale con código 1 si algo pasa del umbral, falta o sobra.
"""
import argparse
import glob
import json
import math
import os
import re
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.abspath(os.path.join(AQUI, '..', '..'))
sys.path.insert(0, AQUI)
import render  # noqa: E402

FUENTES = os.path.join(RAIZ, 'aio/src/desktopMain/resources/aio/fuentes')
CSS_FUENTES = ''.join(
    f"@font-face{{font-family:'Inter';font-weight:{w};src:url('file://{FUENTES}/Inter-{n}.ttf')}}"
    for n, w in (('Light', 300), ('Regular', 400), ('Medium', 500), ('SemiBold', 600), ('Bold', 700), ('ExtraBold', 800))
) + ''.join(
    f"@font-face{{font-family:'Space Grotesk';font-weight:{w};src:url('file://{FUENTES}/SpaceGrotesk-{n}.ttf')}}"
    for n, w in (('Regular', 400), ('Medium', 500), ('Bold', 700))
)


def iconos_globales():
    m = {}
    for f in glob.glob(os.path.join(RAIZ, 'diseno/iconos/icono-*.svg')):
        s = open(f, encoding='utf-8').read()
        k = re.search(r'stroke-linejoin="round">(.*)</svg>', s, re.S)
        if k:
            m[re.sub(r'\s+', ' ', k.group(1)).strip()] = os.path.basename(f)[:-4]
    return m


# Estados de las ilustraciones interactivas: «Pantalla__estado» → (ilustración, estado que se le pone).
ESTADOS = {
    **{f'EditorTema__pestana{i}': ('EditorTema', {'tab': i}) for i in range(1, 7)},
    'EditorTema__editando': ('EditorTema', {'editing': True}),
    'EditorTema__vista_inicio': ('EditorTema', {'pv': 1}),
    # la app completa (AppAio) contra la ilustración de su pantalla
    'App_Main': ('Main', None),
    'JuegosFicha__edit': ('JuegosFicha', {'panel': 'edit'}),
    'JuegosFicha__covers': ('JuegosFicha', {'panel': 'covers'}),
    'JuegosFicha__saves': ('JuegosFicha', {'panel': 'saves'}),
    'JuegosFicha__similar': ('JuegosFicha', {'panel': 'similar'}),
    'JuegosFicha__banda_sonora': ('JuegosFicha', {'music': True}),
    'JuegosFicha__carpeta': ('JuegosFicha', {'toast': True}),
    'JuegosFicha__iniciando': ('JuegosFicha', {'launching': True}),
    'AjustesApariencia__efecto1': ('AjustesApariencia', {'fx': 1}),
    'AjustesApariencia__efecto2': ('AjustesApariencia', {'fx': 2}),
    'AjustesApariencia__efecto3': ('AjustesApariencia', {'fx': 3}),
    'AjustesApariencia__tinte1': ('AjustesApariencia', {'tint': 1}),
    'AjustesApariencia__tinte2': ('AjustesApariencia', {'tint': 2}),
    'MusicaBuscar__importar': ('MusicaBuscar', {'imp': True}),
    **{f'MusicaLetras__estilo{i}': ('MusicaLetras', {'st': i}) for i in range(1, 4)},
}


# Ilustraciones que se vuelven a pintar solas al poco de abrir (ver medir_ilustracion).
REPINTAR = {'JuegosFicha'}

# Pantallas en las que solo se revisa una parte (selector CSS de la ilustración): lo de atrás lo revisa otra pantalla
# (JuegosDescubrirFiltros dibuja su página con otra versión de los datos de ejemplo que JuegosDescubrir). Se compara
# solo lo que está dentro de esa parte, y lo de la app que cae dentro de su rectángulo; no se buscan elementos de más.
SOLO = {'JuegosDescubrirFiltros': 'aside'}

# Ilustraciones dibujadas con la barra de arriba de antes (menos íconos y [1] px menos alta que la de la app, que es la
# misma en todas las pantallas). No se compara la barra: lo de la ilustración que empieza debajo de ella (en y >= [0])
# se compara bajado [1] px. La captura de la app se toma [1] px más alta, así lo de abajo tiene el mismo espacio.
BARRA_VIEJA = {'JuegosAgregarEditar': (64, 6)}
# Las páginas de Juegos: la ilustración tiene la barra de aplicación de antes (hasta y 110, con las pestañas en y 77); la
# app ya no (el menú lateral la quitó) y sus pestañas van arriba, en y 27, con la barra hasta y 60: lo de abajo sube 50.
for _n in ('JuegosBiblioteca', 'JuegosDescubrir', 'JuegosDescubrirFiltros', 'JuegosDescargas', 'JuegosEstadisticas', 'JuegosFicha', 'JuegosDescargaDescubrir'):
    BARRA_VIEJA[_n] = (110, -50)


def medir_ilustracion(nombre, salida):
    from playwright.sync_api import sync_playwright
    render.FONT_CSS = CSS_FUENTES
    base, estado = ESTADOS.get(nombre, (nombre, None))
    fuente = os.path.join(RAIZ, 'diseno/ilustraciones', base + '.dc.html')
    pagina, prev = render.build(fuente, state=estado)
    tmp = os.path.join(os.path.dirname(salida), '_tmp_' + nombre + '.html')
    open(tmp, 'w', encoding='utf-8').write(pagina)
    with sync_playwright() as pw:
        b = pw.chromium.launch(executable_path='/usr/bin/google-chrome', args=['--allow-file-access-from-files', '--disable-web-security'])
        p = b.new_page(viewport={'width': int(prev.get('width', 1440)), 'height': int(prev.get('height', 810))}, device_scale_factor=1)
        p.goto('file://' + tmp)
        if base in REPINTAR:
            # la ilustración se vuelve a pintar sola (un temporizador de componentDidMount) y eso reinicia sus
            # animaciones: se espera a que pase, se pinta otra vez y se mide 741 ms después, como la app
            p.wait_for_timeout(1200)
            p.evaluate('window.__dcRender()')
            p.wait_for_timeout(int(os.environ.get('MEDIR_ESPERA', '741')))
        else:
            p.wait_for_timeout(700)
        if nombre in SOLO:
            p.evaluate(f'window.__medirSolo = {json.dumps(SOLO[nombre])}')
        d = p.evaluate(open(os.path.join(AQUI, 'cajas.js'), encoding='utf-8').read())
        b.close()
    os.remove(tmp)
    g = iconos_globales()
    for i in d['iconos']:
        i['id'] = g.get(i.pop('key'), '?')
    json.dump(d, open(salida, 'w'), ensure_ascii=False, indent=0)
    return d


def px(v):
    """Redondeo del navegador al pintar (la mitad sube)."""
    return math.floor(v + 0.5)


def emparejar(ref, app, clave_ref, clave_app):
    """Empareja cada elemento de la ilustración con el más cercano de la app que tenga la misma clave."""
    libres = list(app)
    pares = []
    for r in ref:
        cands = [a for a in libres if clave_app(a) == clave_ref(r)]
        if not cands:
            pares.append((r, None))
            continue
        a = min(cands, key=lambda a: abs(a['x'] - r['x']) + abs(a['y'] - r['y']))
        libres.remove(a)
        pares.append((r, a))
    return pares


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('pantallas', nargs='+')
    ap.add_argument('--umbral', type=float, default=0.5)
    ap.add_argument('--todo', action='store_true', help='muestra también lo que está dentro del umbral')
    ap.add_argument('--rehacer', action='store_true', help='vuelve a medir la ilustración aunque ya esté guardada')
    ap.add_argument('--sin-barra', action='store_true',
                    help='no compara la barra de arriba (las ilustraciones aún tienen TV en vivo y Navegador, pospuestos)')
    a = ap.parse_args()
    os.makedirs(os.path.join(RAIZ, 'build/aio-medidas'), exist_ok=True)
    fallas = 0
    for nombre in a.pantallas:
        ruta_ref = os.path.join(RAIZ, 'build/aio-medidas', nombre + '.ref.json')
        ref = json.load(open(ruta_ref)) if os.path.exists(ruta_ref) and not a.rehacer else medir_ilustracion(nombre, ruta_ref)
        app = json.load(open(os.path.join(RAIZ, 'build/aio-capturas', nombre + '.medidas.json')))
        nota = None
        if nombre in BARRA_VIEJA:
            fin, baja = BARRA_VIEJA[nombre]
            ref = dict(ref)
            for k in ('textos', 'iconos', 'cajas'):
                ref[k] = [dict(r, y=r['y'] + baja) for r in ref[k] if r['y'] >= fin]
            app = [m for m in app if m['y'] >= fin + baja - 0.5]
            nota = f'   (sin la barra de arriba: la ilustración tiene la de antes; lo demás se compara {baja} px más abajo)'
        if a.sin_barra:
            # la barra de arriba ocupa hasta y 60 en todas las pantallas (relleno 14 + 42 + 14)
            ref = dict(ref)
            for k in ('textos', 'iconos', 'cajas'):
                ref[k] = [r for r in ref[k] if r['y'] >= 60]
            app = [m for m in app if m['y'] >= 60]
            nota = (nota + '\n' if nota else '') + '   (sin la barra de arriba)'
        zona = ref.get('zona')
        if zona:
            app = [m for m in app if zona['x'] - 1 <= m['x'] <= zona['x'] + zona['w'] and zona['y'] - 1 <= m['y'] <= zona['y'] + zona['h']]
        app_txt = [m for m in app if m['tipo'] == 'txt']
        app_ico = [m for m in app if m['tipo'] == 'icon']
        # solo las clases de componente que cajas.js sabe medir en la ilustración (otras anotaciones de la app, como
        # «estrella» o «fav», no tienen con qué compararse)
        clases_ref = set(re.findall(r"'(\w+)'", re.search(r'const clases = \[([^\]]*)\]', open(os.path.join(AQUI, 'cajas.js'), encoding='utf-8').read()).group(1)))
        app_caja = [m for m in app if m['tipo'] == 'caja' and m['valor'] in clases_ref]
        grupos = [
            ('texto', emparejar(ref['textos'], app_txt, lambda r: r['txt'], lambda m: re.sub(r'\s+', ' ', m['valor']).strip()), lambda r: r['txt'], lambda r: r.get('lineas', 1) == 1),
            ('ícono', emparejar(ref['iconos'], app_ico, lambda r: r['id'], lambda m: m['valor'].replace('-relleno', '')), lambda r: r['id'], lambda r: True),
            ('caja', emparejar(ref['cajas'], app_caja, lambda r: r['c'].replace(' foc', ''), lambda m: m['valor']), lambda r: f"{r['c']} «{r['txt'][:24]}»", lambda r: True),
        ]
        print(f'== {nombre}')
        if nota:
            print(nota)
        filas = []
        for tipo, pares, etiqueta, ancho_cuenta in grupos:
            for r, m in pares:
                if m is None:
                    filas.append((999, tipo, etiqueta(r), 'FALTA en la app', r))
                    continue
                # El navegador pinta cada caja de redondear(x) a redondear(x + w): eso es lo que se compara.
                # (Lo que está escalado —la portada enfocada— se compara con decimales.)
                # ¿está escalado (transform: scale)? En un texto de un renglón se nota en su alto; en lo demás, en
                # medidas con decimales.
                k = 1.0
                if tipo == 'texto':
                    asc, desc = (0.984, 0.292) if r.get('ff') == 'Space Grotesk' else (1901 / 2048, 483 / 2048) if r.get('ff') in ('ui-monospace', 'Consolas', 'monospace') else (1984 / 2048, 494 / 2048)
                    A, D = round(r['fs'] * asc), round(r['fs'] * desc)
                    n = r.get('lineas', 1)
                    esperado = (A + D) if n == 1 else (n - 1) * (r.get('lh') or (A + D)) + A + D
                    if esperado > 0 and abs(r['h'] / esperado - 1) > 0.02:
                        k = r['h'] / esperado
                    exacto = k != 1.0
                else:
                    exacto = m['x'] != int(m['x']) or m['y'] != int(m['y']) or r['w'] != int(r['w']) or r['h'] != int(r['h'])
                rd = (lambda v: v) if exacto else px
                dx = m['x'] - rd(r['x'])
                vertical = tipo == 'texto' and r['h'] > 2 * r['w'] and len(r['txt']) > 2
                if vertical:
                    # texto vertical (writing-mode): se compara la caja que ocupa, no la línea base
                    exacto = False
                    dx = m['x'] - px(r['x'])
                    dy = m['y'] - px(r['y'])
                elif tipo == 'texto':
                    # el texto se compara por su línea base: arriba del texto + ascendente redondeado de la fuente
                    dy = m.get('b', m['y']) - rd(r['y'] + A * k)
                else:
                    dy = m['y'] - rd(r['y'])
                if tipo == 'caja':
                    dw = (m['x'] + m['w']) - rd(r['x'] + r['w']) - dx
                    dh = (m['y'] + m['h']) - rd(r['y'] + r['h']) - dy
                else:
                    dw = dh = 0.0  # textos e íconos: cuenta dónde empiezan
                # El ancho/alto entero de un componente puede salir 1 px distinto del que pinta el navegador según
                # en qué decimal le toque empezar (eso no se sabe al medir): ±1 en el borde derecho/de abajo se acepta.
                # Lo escalado (decimales) se acepta hasta 1 px.
                peor = max(abs(dx), abs(dy), max(0.0, abs(dw) - 1.0 + 0.5 * (abs(dw) > 1)), max(0.0, abs(dh) - 1.0 + 0.5 * (abs(dh) > 1)))
                if exacto:
                    peor = max(0.0, peor - 0.5)
                filas.append((peor, tipo, etiqueta(r), f'dx {dx:+.1f}  dy {dy:+.1f}  dw {dw:+.1f}  dh {dh:+.1f}', r))
        usados = {id(m) for _, pares, _, _ in grupos for _, m in pares if m is not None}
        sobran = [m for m in app_txt + app_ico + app_caja if id(m) not in usados] if not zona else []
        for peor, tipo, et, txt, r in sorted(filas, key=lambda f: -f[0]):
            if peor > a.umbral or a.todo:
                print(f'  {"✗" if peor > a.umbral else "·"} {tipo:5} {et[:46]:46} {txt}   (ilustración x {r["x"]:.1f} y {r["y"]:.1f} w {r["w"]:.1f} h {r["h"]:.1f})')
        for m in sobran:
            print(f'  ? sobra en la app: {m["tipo"]} «{m["valor"]}» x {m["x"]:.0f} y {m["y"]:.0f}')
        malos = sum(1 for f in filas if f[0] > a.umbral)
        print(f'  {len(filas)} elementos · {malos} fuera de {a.umbral} px · {len(sobran)} de más')
        fallas += malos + len(sobran)
    sys.exit(1 if fallas else 0)


if __name__ == '__main__':
    main()
