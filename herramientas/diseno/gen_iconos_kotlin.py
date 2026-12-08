#!/usr/bin/env python3
"""Convierte diseno/iconos/*.svg en aio/src/desktopMain/kotlin/com/aio/ui/AioIconos.kt.

Cada elemento del SVG (path, circle, rect, line, polyline, polygon, ellipse) se vuelve un trazo
de 24×24 con las mismas reglas de las ilustraciones: trazo de 2, puntas y uniones redondeadas,
relleno solo cuando el elemento lo pide (fill o style="fill:currentColor").
Se corre desde la raíz del repo.
"""
import glob, os, re

NOMBRES = {
    'icono-000': 'Inicio', 'icono-001': 'Juegos', 'icono-002': 'Musica', 'icono-003': 'Cine',
    'icono-004': 'Tv', 'icono-005': 'Navegador', 'icono-006': 'Buscar', 'icono-007': 'Campana',
    'icono-008': 'Engrane', 'icono-009': 'Wifi', 'icono-010': 'Bluetooth', 'icono-011': 'Volumen',
    'icono-012': 'BateriaPc', 'icono-013': 'Usuario', 'icono-014': 'Deslizadores', 'icono-015': 'Apagar',
    'icono-016': 'Video', 'icono-017': 'Carpeta', 'icono-018': 'Teclado', 'icono-019': 'Raton',
    'icono-020': 'Procesador', 'icono-021': 'Sincronizar', 'icono-022': 'Llave', 'icono-023': 'Cerrar',
    'icono-024': 'Anterior', 'icono-025': 'Pausa', 'icono-026': 'Siguiente', 'icono-027': 'Brillo',
    'icono-028': 'Rayo', 'icono-030': 'Reproducir', 'icono-031': 'Complemento', 'icono-032': 'Enlace',
    'icono-033': 'Ojo', 'icono-034': 'Biblioteca', 'icono-036': 'Info', 'icono-037': 'Ubicacion',
    'icono-038': 'Imagen', 'icono-039': 'Palomita', 'icono-041': 'Portapapeles', 'icono-042': 'Amigos',
    'icono-043': 'FlechaDerecha', 'icono-044': 'Libro', 'icono-045': 'Estrella', 'icono-046': 'Estadisticas',
    'icono-047': 'Nube', 'icono-048': 'Cuadricula', 'icono-049': 'Descargar', 'icono-050': 'Velocimetro',
    'icono-051': 'Grafica', 'icono-052': 'Destello', 'icono-053': 'Mas', 'icono-054': 'MasOpciones',
    'icono-055': 'Jugar', 'icono-056': 'Capas', 'icono-057': 'Personas', 'icono-058': 'Etiqueta',
    'icono-060': 'Lista', 'icono-061': 'Reloj', 'icono-062': 'Candado', 'icono-063': 'Basura',
    'icono-064': 'Onda', 'icono-065': 'VolumenBajo', 'icono-066': 'Subir', 'icono-067': 'Corazon',
    'icono-068': 'Archivo', 'icono-071': 'Arrastrar', 'icono-072': 'Recargar', 'icono-075': 'Subtitulos',
    'icono-076': 'Reiniciar', 'icono-077': 'SaltarAlFinal', 'icono-078': 'Camara', 'icono-080': 'Paleta',
    'icono-084': 'Deshacer', 'icono-085': 'Rehacer', 'icono-088': 'Expandir', 'icono-089': 'Menos',
    'icono-090': 'Filtro', 'icono-091': 'Editar', 'icono-092': 'FlechaIzquierda', 'icono-093': 'AgregarALista',
    'icono-094': 'Tienda', 'icono-096': 'Disco', 'icono-099': 'Monitor', 'icono-100': 'Luna',
    'icono-102': 'Audifonos', 'icono-103': 'Transmitir', 'icono-104': 'PantallaCompleta', 'icono-105': 'Microfono',
    'icono-106': 'ImagenEnImagen', 'icono-107': 'Ordenar', 'icono-108': 'Aleatorio', 'icono-109': 'Repetir',
}

ATTR = re.compile(r'([\w:-]+)="([^"]*)"')
ELEM = re.compile(r'<(path|circle|rect|line|polyline|polygon|ellipse)\b([^>]*?)/?>')


def f(v):
    return float(v)


def num(x):
    s = ('%.3f' % x).rstrip('0').rstrip('.')
    return '0' if s in ('-0', '') else s


def to_path(tag, a):
    if tag == 'path':
        return a['d']
    if tag == 'circle':
        cx, cy, r = f(a.get('cx', 0)), f(a.get('cy', 0)), f(a['r'])
        return f'M{num(cx - r)} {num(cy)}a{num(r)} {num(r)} 0 1 0 {num(2 * r)} 0a{num(r)} {num(r)} 0 1 0 {num(-2 * r)} 0z'
    if tag == 'ellipse':
        cx, cy, rx, ry = f(a.get('cx', 0)), f(a.get('cy', 0)), f(a['rx']), f(a['ry'])
        return f'M{num(cx - rx)} {num(cy)}a{num(rx)} {num(ry)} 0 1 0 {num(2 * rx)} 0a{num(rx)} {num(ry)} 0 1 0 {num(-2 * rx)} 0z'
    if tag == 'rect':
        x, y, w, h = f(a.get('x', 0)), f(a.get('y', 0)), f(a['width']), f(a['height'])
        rx = f(a.get('rx', a.get('ry', 0)))
        ry = f(a.get('ry', a.get('rx', 0)))
        rx, ry = min(rx, w / 2), min(ry, h / 2)
        if rx <= 0:
            return f'M{num(x)} {num(y)}h{num(w)}v{num(h)}h{num(-w)}z'
        return (f'M{num(x + rx)} {num(y)}h{num(w - 2 * rx)}a{num(rx)} {num(ry)} 0 0 1 {num(rx)} {num(ry)}'
                f'v{num(h - 2 * ry)}a{num(rx)} {num(ry)} 0 0 1 {num(-rx)} {num(ry)}h{num(-(w - 2 * rx))}'
                f'a{num(rx)} {num(ry)} 0 0 1 {num(-rx)} {num(-ry)}v{num(-(h - 2 * ry))}a{num(rx)} {num(ry)} 0 0 1 {num(rx)} {num(-ry)}z')
    if tag == 'line':
        return f'M{num(f(a["x1"]))} {num(f(a["y1"]))}L{num(f(a["x2"]))} {num(f(a["y2"]))}'
    if tag in ('polyline', 'polygon'):
        pts = [p for p in re.split(r'[\s,]+', a['points'].strip()) if p]
        pairs = [(pts[i], pts[i + 1]) for i in range(0, len(pts) - 1, 2)]
        d = 'M' + ' L'.join(f'{x} {y}' for x, y in pairs)
        return d + ('z' if tag == 'polygon' else '')
    raise ValueError(tag)


def main():
    out = []
    files = sorted(glob.glob('diseno/iconos/icono-*.svg'))
    for path in files:
        iid = os.path.basename(path)[:-4]
        svg = open(path, encoding='utf-8').read()
        inner = re.search(r'<svg[^>]*>(.*)</svg>', svg, re.S).group(1)
        parts = []
        for m in ELEM.finditer(inner):
            tag, attrs = m.group(1), dict(ATTR.findall(m.group(2)))
            style = attrs.get('style', '')
            fill = ('fill:currentColor' in style.replace(' ', '')) or attrs.get('fill') == 'currentColor'
            no_stroke = 'stroke:none' in style.replace(' ', '') or attrs.get('stroke') == 'none'
            hidden = 'display:none' in style.replace(' ', '')
            if hidden:
                continue
            d = to_path(tag, attrs).replace('"', '')
            parts.append((d, fill, not no_stroke))
        name = NOMBRES.get(iid)
        kid = 'i' + iid.split('-')[1]
        body = '\n'.join(f'        trazo("{d}", relleno = {"true" if fl else "false"}, linea = {"true" if st else "false"})' for d, fl, st in parts)
        out.append(f'    val {kid}: ImageVector by lazy {{\n        icono("{iid}") {{\n{body}\n        }}\n    }}' + (f'\n    val {name}: ImageVector get() = {kid}' if name else ''))
    kt = '''// Generado por herramientas/diseno/gen_iconos_kotlin.py a partir de diseno/iconos/. No editar a mano.
package com.aio.ui

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Íconos de las ilustraciones: 24×24, trazo de 2, puntas y uniones redondeadas. Se tiñen con [AioIcono]. */
object AioIconos {
''' + '\n'.join(out) + '''
}

internal class ConstructorIcono(private val b: ImageVector.Builder) {
    fun trazo(d: String, relleno: Boolean, linea: Boolean) {
        b.addPath(
            pathData = addPathNodes(d),
            fill = if (relleno) SolidColor(Color.Black) else null,
            stroke = if (linea) SolidColor(Color.Black) else null,
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
}

internal fun icono(nombre: String, contenido: ConstructorIcono.() -> Unit): ImageVector {
    val b = ImageVector.Builder(name = nombre, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    ConstructorIcono(b).contenido()
    return b.build()
}
'''
    dest = 'aio/src/desktopMain/kotlin/com/aio/ui/AioIconos.kt'
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    open(dest, 'w', encoding='utf-8').write(kt)
    print('íconos', len(files), '→', dest)


if __name__ == '__main__':
    main()
