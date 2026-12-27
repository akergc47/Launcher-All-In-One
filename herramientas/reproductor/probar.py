#!/usr/bin/env python3
"""Prueba y fotografía la interfaz del reproductor de Cine (composeApp/.../resources/player-ui) en Chrome, sin mpv.

Uso (desde la raíz del repo):
    python3 herramientas/reproductor/probar.py             # las pruebas y las capturas
    python3 herramientas/reproductor/probar.py --pruebas   # solo las pruebas (sale con código 1 si algo falla)
    python3 herramientas/reproductor/probar.py --fotos     # solo las capturas

- Las pruebas mandan los botones del control igual que AIO (window.aioMensaje) y el teclado y el mouse de verdad, y revisan qué
  queda abierto, qué está enfocado y qué se le pide a AIO. Cubren cada panel y las reglas (LB/RB no salen, un toque de B nunca
  saca, solo B mantenida…).
- Las capturas quedan en build/aio-capturas/Reproductor_*.png (1920 × 1080) y con -1610 (1920 × 1200), sobre un cuadro de muestra.
"""
import argparse
import os
import shutil
import sys
import tempfile

from playwright.sync_api import sync_playwright

RAIZ = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
UI = os.path.join(RAIZ, 'composeApp/src/desktopMain/resources/player-ui')
FUENTES = os.path.join(RAIZ, 'aio/src/desktopMain/resources/aio/fuentes')
SALIDA = os.path.join(RAIZ, 'build/aio-capturas')

# un «cuadro» de película hecho aquí: un cielo al atardecer con montañas y franjas de cine
CUADRO = """<svg xmlns='http://www.w3.org/2000/svg' width='1920' height='1080'><defs><linearGradient id='a' x1='0' y1='0' x2='0' y2='1'><stop offset='0' stop-color='#13265c'/><stop offset='.45' stop-color='#a7466f'/><stop offset='.72' stop-color='#f7a24b'/><stop offset='1' stop-color='#ffe0a0'/></linearGradient><radialGradient id='s'><stop offset='0' stop-color='#fff7d8'/><stop offset='1' stop-color='#ffcf6a' stop-opacity='0'/></radialGradient></defs><rect width='1920' height='1080' fill='#000'/><g><rect y='138' width='1920' height='804' fill='url(#a)'/><circle cx='1240' cy='590' r='330' fill='url(#s)'/><path d='M0 760 L260 520 L430 660 L700 420 L980 700 L1210 560 L1500 730 L1700 600 L1920 740 V942 H0Z' fill='#41274f'/><path d='M0 850 L330 690 L640 830 L960 700 L1300 850 L1620 740 L1920 860 V942 H0Z' fill='#1c1330'/></g></svg>"""


def preparar():
    d = tempfile.mkdtemp(prefix='aio-reproductor-')
    for n in os.listdir(UI):
        shutil.copy(os.path.join(UI, n), d)
    os.makedirs(os.path.join(d, 'letras'))
    for p in ('Inter-Regular', 'Inter-Medium', 'Inter-SemiBold', 'Inter-Bold', 'SpaceGrotesk-Bold'):
        shutil.copy(os.path.join(FUENTES, f'{p}.ttf'), os.path.join(d, 'letras'))
    with open(os.path.join(d, 'cuadro.svg'), 'w') as f:
        f.write(CUADRO)
    return d


class Pagina:
    def __init__(self, navegador, carpeta, ancho=1920, alto=1080):
        self.p = navegador.new_page(viewport={'width': ancho, 'height': alto})
        self.errores = []
        self.p.on('pageerror', lambda e: self.errores.append(str(e)))
        self.p.on('console', lambda m: self.errores.append(m.text) if m.type == 'error' and 'ERR_' not in m.text else None)
        cuadro = 'file://' + os.path.join(carpeta, 'cuadro.svg')
        self.p.add_init_script(f"window.__fondo = {cuadro!r};\n" + open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'escena.js')).read() + "\nObject.assign(window, { Muestra, mandar, avanzar, pulsar, tocarB, eventos, cambiarAjuste });")
        self.p.goto('file://' + os.path.join(carpeta, 'reproductor.html'))
        self.p.evaluate(f"document.documentElement.style.background = 'url({cuadro}) center / 100% 100%'")
        self.js("mandar(); avanzar(); eventos()")
        self.espera(80)

    def js(self, t):
        return self.p.evaluate(f"(() => {{ {t if 'return' in t else t} }})()")

    def val(self, t):
        return self.p.evaluate(t)

    def espera(self, ms):
        self.p.wait_for_timeout(ms)

    def boton(self, *b):
        for x in b:
            self.js(f"pulsar({x!r})")
            self.espera(20)

    def fase(self, b, f):
        self.js(f"window.aioMensaje({{ t: 'boton', b: {b!r}, f: {f!r} }})")

    def b(self):
        self.js("tocarB()")
        self.espera(20)

    def encima(self):
        return self.val("Entrada.encima()")

    def eventos(self):
        return self.val("eventos()")

    def foco(self):
        """El nombre de lo enfocado en lo que está encima."""
        return self.val("""(() => { const e = Entrada.encima();
          if (e === 'pelicula') return Hud.visible || Hud.foco === 'saltar' || Hud.foco === 'siguiente' ? Hud.foco : null;
          const c = { ajustes: '#ajustes', menu: '#flotante', lateral: '#lateral', inferior: '#inferior', dialogo: '#dialogo', fallo: '#fallo', ventanita: '#ventanita' }[e];
          const f = document.querySelector(`${c} .foco`); return f ? f.dataset.f || f.dataset.v : null; })()""")


    def foco_en(self, caja):
        return self.val(f"(document.querySelector('{caja} .foco') || {{ dataset: {{}} }}).dataset.f || null")


PRUEBAS = []


def prueba(f):
    PRUEBAS.append(f)
    return f


def igual(a, b, que=''):
    assert a == b, f'{que}: se esperaba {b!r} y fue {a!r}'


def cierto(x, que=''):
    assert x, que


# ───────────── Sobre la película ─────────────

@prueba
def ningun_boton_saca_de_la_pelicula(p):
    p.js("Hud.esconder()"); p.eventos()
    for b in ('LB', 'RB', 'LT', 'RT', 'X', 'Y', 'Vista', 'Arriba', 'Abajo', 'Izquierda', 'Derecha', 'A'):
        p.boton(b)
        for _ in range(4):
            p.b()
        e = [x for x in p.eventos() if x.startswith(('back', 'aioExit'))]
        igual(e, [], f'{b} no saca de la película')
        igual(p.encima(), 'pelicula', f'después de {b} y B se sigue en la película')


@prueba
def lb_y_rb_no_hacen_nada_sobre_la_pelicula(p):
    p.js("Hud.esconder()"); p.eventos()
    p.boton('LB', 'RB')
    igual(p.eventos(), [], 'LB y RB sobre la película')
    igual(p.encima(), 'pelicula')


@prueba
def a_pausa_y_sigue(p):
    p.js("Hud.esconder()"); p.eventos()
    p.boton('A')
    igual([x for x in p.eventos() if x.startswith('setPlayback')], ['setPlaybackStateQuiet:0'], 'A pausa')
    cierto(p.val("Hud.visible"), 'al pausar se ven los controles')
    p.boton('A')
    igual([x for x in p.eventos() if x.startswith('setPlayback')], ['setPlaybackStateQuiet:1'], 'A sigue')
    p.boton('Vista')
    igual([x for x in p.eventos() if x.startswith('setPlayback')], ['setPlaybackStateQuiet:0'], 'Vista también pausa')


@prueba
def a_mantenida_acelera_y_al_soltar_regresa(p):
    p.js("Hud.esconder()"); p.eventos()
    p.fase('A', 'pulsar'); p.espera(500)
    igual([x for x in p.eventos() if x.startswith('setPlay')], ['setPlaybackSpeed:2'], 'mantener A acelera')
    p.fase('A', 'soltar')
    igual([x for x in p.eventos() if x.startswith('setPlay')], ['setPlaybackSpeed:1'], 'al soltar, la de antes y sin pausar')


@prueba
def arriba_enfoca_los_botones_y_abajo_abre_capitulos(p):
    p.js("Hud.esconder()")
    p.boton('Arriba')
    igual(p.foco(), 'pip', '↑ enfoca la fila de botones')
    p.boton('Derecha', 'Derecha')
    igual(p.foco(), 'subtitulos')
    p.boton('Abajo')
    igual(p.foco(), 'barra', '↓ baja a la barra')
    p.boton('Arriba')
    igual(p.foco(), 'subtitulos', '↑ regresa al botón de antes')
    p.boton('Abajo', 'Abajo')
    igual(p.encima(), 'inferior', '↓ en la barra abre el panel de abajo')
    p.b(); p.js("Hud.esconder()")
    p.boton('Abajo')
    igual(p.encima(), 'inferior', '↓ sin controles también')


@prueba
def los_controles_se_esconden_solos(p):
    p.js("Hud.mostrar('barra')")
    p.espera(4600); cierto(p.val("Hud.visible"), 'a los 4.6 s siguen')
    p.espera(700); cierto(not p.val("Hud.visible"), 'a los 5 s se van')
    p.js("Hud.mostrar('barra')"); p.boton('Y'); p.espera(5600)
    igual(p.encima(), 'menu', 'con un menú abierto no se esconden')


@prueba
def flechas_saltan_el_paso_y_se_juntan(p):
    p.js("Hud.esconder(); avanzar({ position: 100 })"); p.eventos()
    p.boton('Derecha', 'Derecha', 'Derecha'); p.espera(600)
    igual([x for x in p.eventos() if x.startswith('scrubFinish')], ['scrubFinish:130000'], 'tres toques: un solo salto de 30 s')
    p.js("avanzar({ position: 130 }); cambiarAjuste('paso', 30)")
    p.boton('Izquierda'); p.espera(600)
    igual([x for x in p.eventos() if x.startswith('scrubFinish')], ['scrubFinish:100000'], 'con el paso de 30 s')
    p.boton('RT'); p.espera(600)
    igual([x for x in p.eventos() if x.startswith('scrubFinish')], ['scrubFinish:220000'], 'RT: cuatro pasos')


@prueba
def mantener_una_flecha_recorre_cada_vez_mas_rapido(p):
    p.js("Hud.esconder(); avanzar({ position: 1000 })"); p.eventos()
    p.fase('Derecha', 'pulsar')
    for _ in range(4):
        p.espera(250); p.fase('Derecha', 'repetir')
    uno = p.val("Hud.salto.hasta")
    cierto(p.val("document.querySelector('.previa').classList.contains('visible')"), 'se ve la miniatura')
    for _ in range(8):
        p.espera(250); p.fase('Derecha', 'repetir')
    dos = p.val("Hud.salto.hasta"); igual(p.val("Hud.salto.veces"), 3, 'va en la tercera velocidad')
    cierto(dos - uno > 40000, f'acelera ({uno} → {dos})')
    e = p.eventos(); cierto(any(x.startswith('aioVista:') for x in e), 'pide miniaturas'); cierto(not any(x.startswith('scrubFinish') for x in e), 'no salta hasta soltar')
    p.fase('Derecha', 'soltar')
    igual(len([x for x in p.eventos() if x.startswith('scrubFinish')]), 1, 'al soltar va una vez')


@prueba
def b_cancela_un_recorrido_y_esconde_los_controles(p):
    p.js("Hud.esconder(); avanzar({ position: 1000 })"); p.eventos()
    p.fase('Derecha', 'pulsar'); p.espera(900); p.b()
    igual([x for x in p.eventos() if x.startswith('scrubFinish')], [], 'B cancela el recorrido')
    p.fase('Derecha', 'soltar')
    igual([x for x in p.eventos() if x.startswith('scrubFinish')], [], 'y soltar ya no salta')
    p.b(); cierto(not p.val("Hud.visible"), 'otro toque esconde los controles')


# ───────────── Los menús flotantes ─────────────

@prueba
def y_abre_subtitulos_y_x_audio(p):
    p.js("Hud.esconder()")
    p.boton('Y'); igual(p.encima(), 'menu'); igual(p.foco(), 'ninguno', 'Subtítulos empieza en Ninguno, como en la app de Apple TV')
    p.boton('X'); igual(p.val("document.querySelector('#flotante h2').textContent"), 'Audio', 'X cambia a Audio'); igual(p.foco(), 'p:8', 'en la pista que suena')
    p.boton('X'); igual(p.encima(), 'pelicula', 'X otra vez lo cierra'); igual(p.foco(), 'audio', 'y deja el enfoque en su botón')


@prueba
def subtitulos_entra_a_un_idioma_y_elige(p):
    p.boton('Y'); p.eventos()
    for _ in range(40):
        if p.foco() == 'i:es': break
        p.boton('Abajo')
    igual(p.foco(), 'i:es')
    p.boton('A')
    igual(p.val("[...document.querySelectorAll('#flotante h3')].map(e => e.textContent).join()"), 'Integrados,Subtítulos externos')
    igual(p.foco(), 'o:b0', 'en la elegida')
    p.b(); igual(p.foco(), 'i:es', 'B regresa al idioma'); igual(p.encima(), 'menu')
    p.boton('A', 'Abajo', 'Abajo', 'Abajo', 'A')
    igual([x for x in p.eventos() if x.startswith('select')], ['selectAddonSubtitle:0']); igual(p.encima(), 'pelicula', 'elegir cierra el menú')


@prueba
def mostrar_todos_los_idiomas(p):
    p.boton('Y'); p.eventos()
    p.js("document.querySelector('#flotante [data-f=todos]').click()"); p.espera(60)
    cierto(any(x.startswith('aioTodosIdiomas') and '1' in x for x in p.eventos()), 'pide todos los idiomas')
    igual(p.encima(), 'menu', 'y el menú sigue abierto')
    igual(p.val("Paneles.tituloIdiomas()"), 'Mostrar solo mis idiomas')
    p.boton('B'); p.js("PanelAjustes.abrir('subtitulos')"); p.eventos()
    p.js("document.querySelector('[data-grupo=idiomas] [data-f=todos]').click()"); p.espera(60)
    cierto(any(x.startswith('aioTodosIdiomas') for x in p.eventos()), 'también desde Ajustes')
    igual(p.val("Paneles.tituloIdiomas()"), 'Mostrar todos los idiomas')


@prueba
def subtitulo_secundario_y_estilos(p):
    p.boton('Y')
    for _ in range(6):
        if p.foco() == 'secundario': break
        p.boton('Arriba')
    igual(p.foco(), 'secundario')
    p.boton('A'); p.eventos()
    for _ in range(40):
        if p.foco() == 's:ar': break
        p.boton('Abajo')
    p.boton('A', 'A')
    igual([x for x in p.eventos() if x.startswith('aioSec')], ['aioSecundario|externo:10'])
    p.boton('Y')
    for _ in range(6):
        if p.foco() == 'estilo': break
        p.boton('Arriba')
    p.boton('A', 'Abajo', 'A')
    igual([x for x in p.eventos() if x.startswith('aioEstilo')], ['aioEstilo|contorno:0'])


@prueba
def audio_suave_dialogo_y_otra_fuente(p):
    p.boton('X'); p.eventos()
    for _ in range(12):
        if p.foco() == 'dialogo': break
        p.boton('Arriba')
    p.boton('A', 'Abajo', 'A'); igual(p.eventos(), ['aioDialogo:1']); p.b()
    p.boton('Abajo', 'A'); igual(p.eventos(), ['aioSuave:1'])
    p.boton('X')
    for _ in range(12):
        if p.foco() == 'otra': break
        p.boton('Arriba')
    p.boton('A'); igual(p.encima(), 'lateral', 'abre la lista de fuentes'); igual(p.val("document.querySelector('#lateral h2').textContent"), 'Audio de otra fuente')
    p.eventos(); p.boton('A'); igual([x for x in p.eventos() if x.startswith('aioAudio')], ['aioAudioFuente:0'])


@prueba
def velocidad(p):
    p.boton('Arriba')
    p.js("Hud.enfocar('velocidad')"); p.boton('A'); igual(p.foco(), 'v:1'); p.eventos()
    p.boton('Abajo', 'Abajo', 'A')
    igual([x for x in p.eventos() if x.startswith('setPlay')], ['setPlaybackSpeed:1.5'])


# ───────────── Fuentes y episodios ─────────────

@prueba
def fuentes_filtra_con_lb_rb_y_cambia_sin_salir(p):
    p.boton('Arriba'); p.js("Hud.enfocar('fuentes')"); p.boton('A')
    igual(p.encima(), 'lateral'); igual(p.foco(), 'f:1', 'en la que se está viendo'); cierto('sources:0' in p.eventos(), 'pide las fuentes')
    p.boton('RB'); igual(p.val("document.querySelector('#lateral .chip.elegida').textContent"), 'Latinobrid | TB (2)', 'RB filtra')
    p.boton('RB'); p.boton('LB', 'LB'); igual(p.val("document.querySelector('#lateral .chip.elegida').textContent"), 'Todos (62)')
    igual(p.encima(), 'lateral', 'LB y RB no cierran el panel')
    igual(p.foco(), 'f:1'); p.eventos(); p.boton('Abajo', 'A')
    igual([x for x in p.eventos() if x.startswith('select')], ['selectSource:2'], 'A cambia de fuente')
    igual(p.encima(), 'lateral', 'sin salir de la película: AIO cierra el panel al cambiarla')
    p.b(); igual(p.foco(), 'fuentes', 'B regresa a su botón')


@prueba
def fuentes_nuevas_arriba_no_mueven_la_lista(p):
    p.js("Hud.mostrar(); Paneles.abrirFuentes()"); p.boton('Abajo', 'Abajo')
    antes = p.foco()
    p.js("const n = Muestra.controles.sourceItems, k = n.map(s => ({ ...s, index: s.index + 5 })); Muestra.controles.sourceItems = [...Array.from({ length: 5 }, (_, i) => ({ ...n[5], index: i, filterId: 'MediaFusion', label: `Nueva ${i}`, isCurrent: false })), ...k]; mandar();")
    p.espera(60)
    igual(p.val("document.querySelector('.nuevas').textContent"), '5 fuentes nuevas arriba · Presiona ↑ para verlas')
    p.boton('Arriba'); cierto(not p.val("!!document.querySelector('.nuevas')"), '↑ las muestra')


@prueba
def episodios_por_temporada(p):
    p.js("""mandar({ showEpisodes: true, episodeText: 'T1 E2 · El viaje', episodeSeasons: [1, 2].map(s => ({ season: s, label: `S${s}`, isSelected: s === 1 })), episodeItems: Array.from({ length: 12 }, (_, i) => ({ index: i, id: `e${i}`, title: `Episodio ${i % 6 + 1}`, code: '', overview: '', thumbnail: '', released: '', season: i < 6 ? 1 : 2, episode: i % 6 + 1, isCurrent: i === 1, isWatched: i === 0 })) })""")
    p.boton('Arriba'); p.js("Hud.enfocar('episodios')"); p.boton('A')
    igual(p.foco(), 'e:1', 'en el que se está viendo'); p.eventos()
    p.boton('RB'); p.boton('A'); igual([x for x in p.eventos() if x.startswith('select')], ['selectEpisode:6'], 'RB pasa a la temporada 2')
    p.js("mandar({ episodeStreamsVisible: true, selectedEpisodeLabel: 'T2 E1', episodeStreamItems: Muestra.controles.sourceItems.slice(0, 5) })"); p.espera(30); p.eventos()
    igual(p.foco(), 'f:1'); p.boton('A'); igual([x for x in p.eventos() if x.startswith('select')], ['selectEpisodeStream:1'])
    p.b(); cierto(any(x.startswith('backToEpisodes') for x in p.eventos()), 'B regresa a los episodios'); igual(p.encima(), 'lateral')


# ───────────── Ajustes ─────────────

@prueba
def ajustes_lb_rb_cambian_de_pestana_y_no_salen(p):
    p.boton('Arriba'); p.js("Hud.enfocar('mas')"); p.boton('A')
    igual(p.encima(), 'ajustes'); igual(p.foco(), 'p-subtitulos')
    visto = [p.val("PanelAjustes.pestana")]
    for _ in range(6):
        p.boton('RB'); visto.append(p.val("PanelAjustes.pestana"))
    igual(visto, ['subtitulos', 'audio', 'velocidad', 'imagen', 'gestos', 'gestos', 'gestos'], 'RB se detiene en la última')
    for _ in range(6):
        p.boton('LB')
    igual(p.val("PanelAjustes.pestana"), 'subtitulos'); igual(p.encima(), 'ajustes', 'LB no saca de Ajustes')
    p.boton('Derecha'); igual(p.val("PanelAjustes.pestana"), 'audio', '→ en la fila de pestañas también cambia')
    p.b(); igual(p.encima(), 'pelicula'); igual(p.foco(), 'mas', 'B regresa al botón ···')


@prueba
def ajustes_subtitulos_recorre_las_tres_columnas(p):
    p.js("PanelAjustes.abrir('subtitulos')"); p.eventos()
    p.boton('Abajo'); cierto(p.foco() in ('h:principal', 'h:secundario'), f'primero Principal/Secundario ({p.foco()})')
    p.boton('Abajo'); cierto(p.val("!!document.querySelector('#ajustes .foco').closest('[data-grupo=idiomas]')"), 'después la lista de idiomas')
    for _ in range(20):
        if p.foco() == 'no': break
        p.boton('Arriba')
    p.boton('Abajo'); igual(p.foco(), 'l:sq', 'el primero, después de Ninguno'); igual(p.val("document.querySelectorAll('[data-grupo=pistas] .tarjeta').length"), 0, 'el enfoque filtra las pistas')
    p.boton('Abajo', 'Abajo'); igual(p.foco(), 'l:ar'); igual(p.val("document.querySelectorAll('[data-grupo=pistas] .tarjeta').length"), 6)
    p.boton('Derecha'); cierto(p.foco().startswith('o:r'), 'a la derecha, sus pistas'); p.boton('A')
    cierto(p.eventos()[-1].startswith('selectAddonSubtitle:1'), 'A la pone')
    p.boton('Derecha'); cierto(p.val("!!document.querySelector('#ajustes .foco').closest('[data-grupo=estilo]')"), 'más a la derecha, el estilo')
    p.boton('Izquierda'); cierto(p.foco().startswith('o:r'), 'y de regreso'); p.boton('Izquierda'); igual(p.foco(), 'l:ar', 'al idioma donde estaba')


@prueba
def ajustes_estilo_con_nombre_en_el_teclado_de_pantalla(p):
    p.js("PanelAjustes.abrir('subtitulos')"); p.js("PanelAjustes.foco.ir('guardar')"); p.eventos()
    p.boton('A'); igual(p.encima(), 'dialogo'); igual(p.foco(), 'si')
    for _ in range(20):
        p.boton('X')
    p.js("(() => { const f = document.querySelector('#dialogo [data-f=\"k:c\"]'); f.click(); document.querySelector('#dialogo [data-f=\"k:i\"]').click(); document.querySelector('#dialogo [data-f=\"k:n\"]').click(); document.querySelector('#dialogo [data-f=\"k:e\"]').click(); })()")
    p.boton('Abajo', 'Abajo', 'Abajo', 'Abajo')
    for _ in range(3):
        if p.foco() == 'si': break
        p.boton('Izquierda')
    igual(p.foco(), 'si'); p.boton('A')
    igual([x for x in p.eventos() if x.startswith('aioEstilo')], ['aioEstiloGuardar|Cine:0']); igual(p.encima(), 'ajustes')


@prueba
def ajustes_audio_velocidad_imagen(p):
    p.js("PanelAjustes.abrir('audio')"); p.eventos()
    p.boton('Abajo', 'Derecha'); cierto(p.val("!!document.querySelector('#ajustes .foco').closest('[data-grupo=audio]')"), 'a la derecha, los ajustes de audio'); p.js("PanelAjustes.foco.ir('retardo+')")
    p.boton('A', 'A'); igual([x for x in p.eventos() if x.startswith('aioRet')], ['aioRetardo:50', 'aioRetardo:100'])
    igual(p.val("document.querySelector('.ajuste .valor').textContent"), '0.100s')
    p.boton('LB', 'RB', 'RB'); igual(p.val("PanelAjustes.pestana"), 'velocidad'); p.boton('Abajo', 'Derecha', 'Abajo'); cierto(p.foco().startswith('s:'), p.foco()); p.eventos()
    p.js("PanelAjustes.foco.ir('s:30')"); p.boton('A'); igual([x for x in p.eventos() if x.startswith('aioPaso')], ['aioPaso:30'])
    # cada opción manda la suya y la palomita la sigue
    p.boton('RB'); p.eventos()
    for i, nombre in enumerate(['Automática (original)', 'Rellenar', 'Zoom', 'Estirar', '16:9', '4:3', '21:9', 'Quitar franjas negras']):
        p.boton('Abajo', 'A'); igual([x for x in p.eventos() if x.startswith('aioAsp')], [f'aioAspecto:{i}'], nombre)
        igual(p.val("document.querySelector('.tarjeta.elegida b').textContent"), nombre)


# ───────────── El panel de abajo ─────────────

@prueba
def capitulos_salta_y_lb_rb_cambian_de_pestana(p):
    p.js("Hud.esconder()"); p.boton('Abajo'); igual(p.foco(), 'c:0', 'en el capítulo que se ve'); p.eventos()
    p.boton('Derecha', 'Derecha', 'A')
    e = p.eventos(); cierto('selectChapter:2' in e, e); igual(p.encima(), 'pelicula')
    p.js("Hud.esconder()"); p.boton('Abajo', 'RB'); igual(p.val("PanelInferior.pestana"), 'info'); p.boton('RB'); igual(p.encima(), 'inferior'); p.boton('LB'); igual(p.val("PanelInferior.pestana"), 'capitulos')
    p.boton('Arriba'); igual(p.encima(), 'pelicula', '↑ desde las pestañas lo cierra')


@prueba
def sincronizar_por_linea(p):
    p.js("mandar({ hasSelectedAddonSubtitle: true }); Hud.esconder()"); p.eventos()
    p.js("PanelInferior.abrir('sincronizar')"); cierto('subtitleAutoSyncCapture:0' in p.eventos()); p.espera(40)
    p.boton('Abajo', 'Derecha', 'A'); igual([x for x in p.eventos() if x.startswith('subtitle')], ['subtitleAutoSyncCue:1'])


# ───────────── Tarjetas, fallo, ventanita ─────────────

@prueba
def saltar_la_intro(p):
    p.js("Hud.esconder(); mandar({ skipPromptVisible: true, skipPromptLabel: 'Saltar intro', skipPromptStartMs: 30000, skipPromptEndMs: 120000 })"); p.eventos()
    igual(p.foco(), 'saltar', 'aparece enfocada'); p.boton('A'); cierto('skipInterval:0' in p.eventos())
    p.js("mandar({ skipPromptStartMs: 31000 })"); p.b(); cierto(not p.val("Hud.tarjetas.saltar"), 'B la quita'); p.boton('Arriba', 'Arriba'); igual(p.foco(), 'saltar', 'con los controles sigue ahí, arriba de los botones')


@prueba
def siguiente_episodio(p):
    p.js("Hud.esconder(); mandar({ nextEpisodeVisible: true, nextEpisodeTitle: 'T1 E3 · Otro', nextEpisodePlayable: true })"); p.eventos()
    igual(p.foco(), 'siguiente'); p.b(); igual([x for x in p.eventos() if 'pisode' in x], ['dismissNextEpisode:0'], 'B la quita, no sale')
    p.boton('A'); cierto('playNextEpisode:0' in p.eventos())


@prueba
def en_pausa_se_ve_la_informacion_y_a_sigue(p):
    p.js("Hud.esconder()"); p.boton('A'); p.espera(5300); cierto(p.val("Hud.enPausa"), 'a los 5 s'); p.eventos()
    p.boton('A'); igual([x for x in p.eventos() if x.startswith('setPlay')], ['setPlaybackStateQuiet:1']); cierto(not p.val("Hud.enPausa"))


@prueba
def si_falla_se_puede_elegir_otra_fuente(p):
    p.js("mandar({ playbackErrorMessage: 'El servidor no respondió.' })"); igual(p.encima(), 'fallo'); igual(p.foco(), 'otra'); p.boton('A'); igual(p.encima(), 'lateral'); p.b(); igual(p.encima(), 'fallo')
    p.eventos(); p.b(); igual(p.eventos(), [], 'un toque de B no saca'); p.boton('Derecha', 'A'); igual(p.eventos(), ['back:0'], 'Salir sí')


@prueba
def ventanita_dentro_de_aio_se_arrastra_sin_mover_la_ventana(p):
    p.js("mandar({ isInPip: true, aio: { pipDentro: true } })"); p.eventos()
    p.p.mouse.move(600, 500); p.p.mouse.down(); p.p.mouse.move(640, 470, steps=4); p.p.mouse.up()
    e = p.eventos(); cierto(not any(x.startswith(('dragWindow', 'resizeWindow')) for x in e), e); igual(e[-1], 'aioVentanitaSoltar:0', 'el teclado regresa a AIO')
    d = [list(map(int, x.split('|')[1].split(':')[0].split(','))) for x in e if x.startswith('aioVentanitaArrastrar')]
    igual([sum(x) for x in zip(*d)], [40, -30], 'sigue al dedo sin perder nada')
    p.p.mouse.wheel(0, -100); p.espera(50); igual(p.eventos(), ['aioVentanitaTamano:1'])
    # la orilla tampoco redimensiona la ventana de AIO
    p.p.mouse.move(2, 500); p.p.mouse.down(); p.p.mouse.up(); cierto(not any(x.startswith('resizeWindow') for x in p.eventos()), 'orilla')
    # aparte, la mueve Windows como siempre
    p.js("mandar({ aio: { pipDentro: false } })"); p.eventos(); p.p.mouse.move(600, 500); p.p.mouse.down(); p.p.mouse.move(640, 470, steps=4); p.p.mouse.up(); cierto('dragWindow:0' in p.eventos(), 'aparte')


@prueba
def ventanita_opciones_y_esquinas(p):
    p.js("mandar({ isInPip: true })"); p.eventos(); p.boton('A', 'X', 'Abajo'); igual(p.eventos(), [], 'cerrada no usa los botones')
    p.js("window.aioMensaje({ t: 'orden', o: 'opciones' })"); igual(p.eventos(), ['aioOpcionesVentanita:1']); igual(p.foco(), 'completa')
    p.boton('Derecha', 'Derecha', 'Derecha', 'A', 'Arriba', 'Izquierda', 'A'); igual(p.eventos(), ['aioVentanitaEsquina:1', 'aioVentanitaEsquina:0'])
    p.boton('A', 'RB', 'LB', 'A'); igual(p.eventos(), ['aioVentanitaTamano:1', 'aioVentanitaTamano:-1'], 'LB y RB le cambian el tamaño')
    p.b(); igual(p.eventos(), ['aioOpcionesVentanita:0'])
    p.js("window.aioMensaje({ t: 'orden', o: 'opciones' })"); p.eventos(); p.boton('A'); igual(p.eventos(), ['aioOpcionesVentanita:0', 'aioVentanitaVolver:0'])


# ───────────── Teclado y mouse ─────────────

@prueba
def esc_solo_sale_mantenida(p):
    p.js("Hud.mostrar('barra')"); p.eventos(); k = p.p.keyboard
    k.press('Escape'); cierto(not p.val("Hud.visible"), 'un toque esconde'); k.press('Escape'); k.press('Backspace')
    igual([x for x in p.eventos() if x == 'back:0'], [], 'los toques no sacan')
    k.down('Escape'); p.espera(300); cierto(p.val("document.getElementById('mantener').classList.contains('visible')"), 'con su círculo'); p.espera(650); k.up('Escape')
    igual([x for x in p.eventos() if x == 'back:0'], ['back:0'], 'mantenida sí')
    k.down('p'); p.espera(700); k.up('p'); cierto('pictureInPicture:0' in p.eventos(), 'P mantenida: imagen en imagen')


@prueba
def teclado(p):
    p.js("Hud.esconder(); avanzar({ position: 100 })"); p.eventos(); k = p.p.keyboard
    k.press('Space'); igual([x for x in p.eventos() if x.startswith('setPlay')], ['setPlaybackStateQuiet:0']); k.press('Space'); p.eventos()
    k.press('m'); igual([x for x in p.eventos() if x.startswith('vol')], ['volumeChange:0'], 'M silencia'); k.press('m'); p.eventos(); k.press('-'); igual([x for x in p.eventos() if x.startswith('vol')], ['volumeChange:0.95'])
    k.press('ArrowRight'); p.espera(500); igual([x for x in p.eventos() if x.startswith('scrub')], ['scrubFinish:110000'])
    k.press('f'); igual(p.encima(), 'menu'); k.press('ArrowDown'); k.press('Escape'); igual(p.encima(), 'pelicula')


@prueba
def el_volumen_del_control_sale_arriba_a_la_derecha(p):
    p.js("Hud.esconder()"); p.eventos()
    p.js("window.aioMensaje({ t: 'orden', o: 'volumen', d: -1 })"); p.espera(500)
    igual([x for x in p.eventos() if x.startswith('vol')], ['volumeChange:0.95'], 'Vista y ↓ bajan un paso')
    c = p.val("(() => { const r = document.getElementById('volumen').getBoundingClientRect(); return [r.left / innerWidth, r.right / innerWidth, r.bottom / innerHeight]; })()")
    cierto(c[0] > .8 and c[1] < 1 and c[2] < .1, f'arriba a la derecha y chica: {c}')
    igual(p.encima(), 'pelicula', 'no abre ni toma nada')


@prueba
def el_circulo_de_mantener_va_abajo_a_la_derecha(p):
    p.js("window.aioMensaje({ t: 'mantener', id: 9, etiqueta: 'Imagen en imagen', ms: 600, lleva: 0 })"); p.espera(200)
    c = p.val("(() => { const r = document.getElementById('mantener').getBoundingClientRect(); return [(innerWidth - r.right) / innerWidth, (innerHeight - r.bottom) / innerHeight, r.left / innerWidth]; })()")
    cierto(abs(c[0] - 20 / 1440) < .001 and abs(c[1] - 64 / 810) < .002 and c[2] > .85, f'a 20 de la derecha y arriba de las indicaciones de botones: {c}')


DESCARGA = "window.aioMensaje({ t: 'descarga', titulo: 'Hades II', detalle: '62 % · 24 MB/s · 7 min', avance: .62, tono: 'Avanza', cuantas: 1, oculta: false, terminada: false, boton: 'Menu', etiqueta: 'Ocultar descarga' })"
def descarga(**x):
    return DESCARGA.replace(' })', ''.join(f', {k}: {v}' for k, v in x.items()) + ' })')


@prueba
def la_descarga_no_quita_botones_ni_enfoque(p):
    caja = lambda: p.val("(() => { const c = document.getElementById('descarga'), r = c.getBoundingClientRect(); return [c.className, Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)]; })()")
    p.js("Hud.esconder()"); p.js(descarga()); p.espera(700); p.eventos()
    igual(caja(), ['descarga visible avanza', 60, 36, 448, 59], 'arriba a la izquierda, con las medidas de AIO')
    # los botones siguen siendo de la película
    p.boton('A'); cierto('setPlaybackStateQuiet:0' in p.eventos(), 'A pausa'); p.boton('A'); p.boton('Y'); igual(p.encima(), 'menu', 'Y abre los subtítulos'); p.b(); p.b(); p.eventos()
    # ni el clic ni el toque sobre ella llegan a la película
    p.p.mouse.click(200, 65); p.espera(60); igual([x for x in p.eventos() if not x.startswith('aio')], [], 'un clic en la píldora no pausa')
    p.p.mouse.click(60 + 448 - 29, 65); p.espera(60); cierto('aioDescarga:1' in p.eventos(), 'su botón la oculta')
    cierto(p.val("document.activeElement && document.activeElement.closest('.descarga') === null"), 'no se lleva el foco')
    # oculta: el anillo, y un clic la regresa
    p.js(descarga(oculta='true')); p.espera(300); c = caja(); cierto('oculta' in c[0] and c[3] == c[4] and c[3] < 60, f'{c}')
    p.p.mouse.click(c[1] + 25, c[2] + 25); p.espera(60); cierto('aioDescarga:1' in p.eventos(), 'un clic en el anillo')
    # completa: sin botón, y se va por completo
    p.js(descarga(tono="'Lista'", avance=1)); p.espera(200); p.p.mouse.click(60 + 448 - 29, 65); p.espera(60); cierto('aioDescarga:1' not in p.eventos(), 'completa ya no se oculta')
    p.js("window.aioMensaje({ t: 'descarga' })"); p.espera(500); igual(p.val("getComputedStyle(document.getElementById('descarga')).visibility"), 'hidden', 'se quita')


@prueba
def la_descarga_se_oculta_con_su_tecla_mantenida(p):
    p.js("Hud.esconder()"); k = p.p.keyboard
    # sin descarga, Inicio no hace nada y F abre los subtítulos al presionarla
    k.down('Home'); p.espera(750); k.up('Home'); cierto(not any('aioDescarga' in x for x in p.eventos()), 'sin descarga, nada')
    p.js(descarga()); p.espera(50); p.eventos()
    k.down('Home'); p.espera(300); k.up('Home'); p.espera(30); cierto(not any('aioDescarga' in x for x in p.eventos()), 'un toque no la oculta')
    k.down('Home'); p.espera(750); k.up('Home'); igual([x for x in p.eventos() if 'aioDescarga' in x], ['aioDescarga:1'], 'mantenida, una vez')
    # con F: el toque sigue abriendo los subtítulos
    p.js(descarga(boton="'Y'")); k.press('f'); p.espera(60); igual(p.encima(), 'menu', 'F abre los subtítulos'); p.b(); p.eventos()
    k.down('f'); p.espera(750); k.up('f'); igual([x for x in p.eventos() if 'aioDescarga' in x], ['aioDescarga:1']); igual(p.encima(), 'pelicula', 'y mantenida no los abre')


@prueba
def la_descarga_no_tapa_los_paneles(p):
    p.js(descarga()); p.espera(300)
    p.js("PanelAjustes.abrir('subtitulos')"); p.espera(500)
    r = p.val("(() => { const a = document.getElementById('descarga').getBoundingClientRect(); return [...document.querySelectorAll('.ajustes [data-f]')].filter(b => { const c = b.getBoundingClientRect(); return c.width && c.left < a.right && c.right > a.left && c.top < a.bottom && c.bottom > a.top; }).map(b => b.dataset.f); })()")
    igual(r, [], 'las pestañas de Ajustes quedan libres')
    # la película en la ventanita: la notificación la dibuja AIO, no la página
    p.js("PanelAjustes.cerrar(); mandar({ isInPip: true })"); p.espera(200); igual(p.val("getComputedStyle(document.getElementById('descarga')).display"), 'none')


@prueba
def mouse(p):
    m = p.p.mouse; p.js("Hud.esconder()"); p.eventos()
    m.move(500, 300); m.move(520, 320); p.espera(30); cierto(p.val("Hud.visible"), 'mover muestra los controles')
    m.click(600, 300); p.espera(30); igual([x for x in p.eventos() if x.startswith('setPlay')], ['setPlaybackStateQuiet:0'], 'un clic pausa'); m.click(600, 300); p.eventos()
    m.wheel(0, -100); p.espera(30); igual([x for x in p.eventos() if x.startswith('vol')], ['volumeChange:1.05'], 'la rueda cambia el volumen')
    c = p.val("(() => { const r = document.querySelector('.pista-caja').getBoundingClientRect(); return [r.left, r.top + r.height / 2, r.width]; })()")
    m.move(c[0] + 10, c[1]); m.down(); m.move(c[0] + c[2] * .3, c[1]); m.move(c[0] + c[2] * .5, c[1]); p.espera(60); cierto(p.val("document.querySelector('.previa').classList.contains('visible')"), 'arrastrar la barra: miniatura'); m.up()
    e = [x for x in p.eventos() if x.startswith('scrubFinish')]; cierto(len(e) == 1 and abs(int(e[0].split(':')[1]) - 4350000) < 20000, e)
    p.p.click('.botones [data-f=subtitulos]'); igual(p.encima(), 'menu', 'clic en un botón'); m.click(300, 300); p.espera(30); igual(p.encima(), 'pelicula', 'clic fuera lo cierra'); igual([x for x in p.eventos() if x.startswith('setPlay')], [], 'sin pausar')


# ───────────── Las capturas ─────────────

# ───────────── Lossless Scaling, Enviar a pantalla y las indicaciones de botones ─────────────

CAST = "window.aioMensaje({ t: 'cast', fase: 'apagado', buscando: false, pantallas: [{ id: 'uuid:tele', nombre: 'Tele de la sala', modelo: 'Samsung QN55' }], desde: false, lado: 0, qr: '', anuncia: false, aqui: 0, pausa: false });"
QR = "M0 0h7v1h-7zM0 1h1v1h-1zM6 1h1v1h-1zM0 2h1v1h-1zM2 2h3v1h-3zM6 2h1v1h-1zM0 3h1v1h-1zM2 3h3v1h-3zM6 3h1v1h-1zM9 9h4v2h-4zM15 4h3v6h-3zM3 14h9v2h-9zM14 14h7v7h-7z"
VLC = f"window.aioMensaje({{ t: 'cast', fase: 'compartiendo', pantallas: [], enlace: 'http://192.168.1.20:8765/k7f2m', desde: true, lado: 21, qr: '{QR}', anuncia: true, aqui: 2470000, pausa: false }});"


@prueba
def lossless_se_prende_y_se_apaga_desde_su_boton(p):
    p.js("Hud.mostrar('ls')"); p.eventos()
    p.boton('A')
    igual([x for x in p.eventos() if 'Lossless' in x], ['aioLossless:0'], 'A lo pide')
    letrero = "document.querySelector('.botones [data-f=ls]').title"
    clase = "document.querySelector('.botones [data-f=ls]').className"
    linea = "!!document.querySelector('.botones [data-f=ls] .linea')"
    igual(p.val(letrero), 'Activar Lossless Scaling'); cierto(p.val(linea), 'apagado, lo cruza la línea')
    igual(p.val("document.querySelector('.botones [data-f=ls]').getAttribute('aria-pressed')"), 'false')
    p.js("mandar({ aio: { lossless: { activo: true, abriendo: false, disponible: 'abierto' } } })")
    igual(p.val(letrero), 'Desactivar Lossless Scaling'); cierto(not p.val(linea) and 'prendido' in p.val(clase), 'prendido, sin línea'); igual(p.val("document.querySelector('.botones [data-f=ls]').getAttribute('aria-pressed')"), 'true'); cierto('foco' in p.val(clase), 'y sigue enfocado')
    p.js("mandar({ aio: { lossless: { activo: false, abriendo: false, disponible: 'no' } } })")
    igual(p.val(letrero), 'Lossless Scaling no está instalado'); cierto('no-disponible' in p.val(clase) and p.val(linea), 'apagado')
    # un dibujo tuyo, con la misma línea; lo que no sea una imagen se ignora
    p.js("mandar({ aio: { lossless: { activo: false, disponible: 'abierto', icono: 'data:image/png;base64,iVBORw0KGgo=' } } })"); cierto(p.val("!!document.querySelector('.botones [data-f=ls] image')") and p.val(linea), 'el tuyo')
    p.js("mandar({ aio: { lossless: { activo: false, disponible: 'abierto', icono: 'javascript:alert(1)' } } })"); cierto(not p.val("!!document.querySelector('.botones [data-f=ls] image')"), 'no es una imagen')
    # con el mouse o el dedo, y fuera de Windows no sale
    p.p.click('.botones [data-f=ls]'); cierto('aioLossless:0' in p.eventos(), 'clic')
    p.js("mandar({ aio: { lossless: null } })"); cierto(not p.val("!!document.querySelector('.botones [data-f=ls]')"), 'sin Windows no hay botón')


@prueba
def enviar_a_pantalla_con_el_control(p):
    p.js("Hud.mostrar('cast')"); p.eventos()
    p.boton('A'); igual(p.encima(), 'pantallas'); cierto('aioCastAbrir:0' in p.eventos(), 'busca al abrir'); igual(p.foco_en('#pantallas'), 'vlc', 'VLC primero')
    p.js(CAST); p.boton('Abajo'); igual(p.foco_en('#pantallas'), 'p:uuid:tele'); p.eventos()
    p.boton('A'); cierto('aioCastA|uuid:tele:0' in p.eventos(), 'le manda la película')
    p.boton('Arriba', 'A'); cierto('aioCastVlc:0' in p.eventos(), 'o la comparte para VLC')
    p.js(VLC); p.espera(30)
    t = p.val("document.querySelector('#pantallas').innerText")
    for x in ('Red local', 'http://192.168.1.20:8765/k7f2m', '41:10', '.m3u', 'redes privadas'): cierto(x in t, f'dice {x}')
    igual(p.foco_en('#pantallas'), 'copiar')
    # B cierra el panel pero la sigue compartiendo: el botón queda marcado
    p.eventos(); p.b(); igual(p.encima(), 'pelicula'); cierto(not any('CastFin' in x for x in p.eventos()), 'no deja de compartir'); igual(p.foco(), 'cast')
    p.js("mandar()"); cierto('activo' in p.val("document.querySelector('.botones [data-f=cast]').className"), 'marcado')
    p.boton('A')
    p.js("window.aioMensaje({ t: 'cast', fase: 'viendo', pantallas: [], destino: 'Tele de la sala', alla: 2475000, aqui: 2470000, pausa: false })"); p.espera(30); p.eventos()
    igual(p.foco_en('#pantallas'), 'atras'); p.boton('A', 'Derecha', 'A', 'Derecha', 'A')
    igual([x for x in p.eventos() if 'Cast' in x], ['aioCastSaltar:-30000', 'aioCastPausa:0', 'aioCastSaltar:30000'], 'la maneja desde aquí')
    p.boton('Abajo'); p.js("document.querySelector('#pantallas [data-f=seguir]').click()"); cierto('aioCastFin:1' in p.eventos(), 'sigue aquí'); igual(p.encima(), 'pelicula')


@prueba
def las_indicaciones_van_abajo_a_la_derecha(p):
    def lugar():
        p.espera(60)
        return p.val("(() => { const c = document.querySelector('#leyendas'), r = c.getBoundingClientRect(); return [c.classList.contains('visible'), Math.round(1920 - r.right), Math.round(1080 - (r.top + r.bottom) / 2), c.innerText.replace(/\\s+/g, ' ')]; })()")
    abrir = {
        'controles': "Hud.mostrar('barra')", 'audio': "Hud.mostrar(); Paneles.abrirMenu('audio')", 'fuentes': "Paneles.cerrarMenu(false); Paneles.abrirFuentes()", 'cast': "Paneles.cerrarLateral(); PanelPantallas.abrir()",
        'ajustes': "PanelAjustes.abrir('subtitulos')", 'capitulos': "PanelAjustes.cerrar(); PanelInferior.abrir('capitulos')",
    }
    for n, js in abrir.items():
        p.js(js); v, d, a, t = lugar()
        cierto(v, f'{n}: se ven'); cierto(abs(d - 64) <= 1 and abs(a - 37) <= 1, f'{n}: donde en toda AIO ({d}, {a})'); cierto('B' in t, f'{n}: dice B ({t})')
    # con el control, sus botones; con el teclado, las teclas
    p.js("PanelInferior.cerrar(false); Hud.mostrar('barra')"); p.js("mandar({ aio: { glifos: { A: '✕', B: '○' } } })"); p.fase('X', 'soltar')
    cierto('✕' in lugar()[3] and '○' in lugar()[3], 'los de PlayStation')
    p.p.keyboard.press('ArrowRight'); cierto('Enter' in lugar()[3] and 'Esc' in lugar()[3], 'las teclas')
    p.js("Hud.esconder()"); cierto(not lugar()[0], 'con la película sola no estorban')


FOTOS = {
    'Carga': "mandar({ showOpeningOverlay: true, isLoadingAddonSubtitles: true, openingArtwork: window.__fondo })",
    'Controles': "mandar({ showParentalGuide: true }); Hud.mostrar('mas')",
    'Barra': "avanzar({ position: 1500, paused: true }); Hud.mostrar('barra')",
    'Recorrer': "avanzar({ position: 1500 }); Hud.mostrar('barra'); window.aioMensaje({ t: 'boton', b: 'Derecha', f: 'pulsar' }); setInterval(() => window.aioMensaje({ t: 'boton', b: 'Derecha', f: 'repetir' }), 200)",
    'Fuentes': "Hud.mostrar(); Paneles.abrirFuentes()",
    'Episodios': "mandar({ showEpisodes: true, episodeText: 'T1 E2 · El viaje', episodeSeasons: [1, 2].map(s => ({ season: s, label: '', isSelected: s === 1 })), episodeItems: Array.from({ length: 8 }, (_, i) => ({ index: i, title: ['El comienzo', 'El viaje', 'La torre', 'Medianoche', 'La carta', 'Dos mundos', 'El río', 'Final'][i], thumbnail: window.__fondo, season: 1, episode: i + 1, isCurrent: i === 1, isWatched: i === 0 })) }); Hud.mostrar(); Paneles.abrirEpisodios()",
    'Subtitulos': "Hud.mostrar(); Paneles.abrirMenu('subtitulos')",
    'SubtitulosIdioma': "Hud.mostrar(); Paneles.abrirMenu('subtitulos'); document.querySelector('[data-f=\"i:es\"]').click()",
    'Audio': "Hud.mostrar(); Paneles.abrirMenu('audio')",
    'Lossless': "mandar({ aio: { lossless: { activo: true, abriendo: false, disponible: 'abierto' } } }); Hud.mostrar('cast')",
    'Aspecto': "mandar({ aio: { aspecto: 6 } }); PanelAjustes.abrir('imagen'); PanelAjustes.foco.ir('a:6', { callado: true }); window.aioMensaje({ t: 'aviso', texto: 'Relación de aspecto: 21:9' })",
    'LosslessApagado': "mandar({ aio: { lossless: { activo: false, abriendo: false, disponible: 'abierto' } } }); Hud.mostrar('cast')",
    'EnviarAPantalla': "Hud.mostrar('cast'); PanelPantallas.abrir(); " + CAST,
    'EnviarVlc': "Hud.mostrar('cast'); PanelPantallas.abrir(); " + VLC,
    'EnviarViendo': "Hud.mostrar('cast'); PanelPantallas.abrir(); window.aioMensaje({ t: 'cast', fase: 'viendo', pantallas: [], destino: 'Tele de la sala', alla: 2475000, aqui: 2470000, pausa: false })",
    'Velocidad': "Hud.mostrar(); Paneles.abrirMenu('velocidad')",
    'AjustesSubtitulos': "PanelAjustes.abrir('subtitulos')",
    'AjustesAudio': "PanelAjustes.abrir('audio')",
    'AjustesVelocidad': "PanelAjustes.abrir('velocidad')",
    'AjustesImagen': "PanelAjustes.abrir('imagen'); pulsar('Abajo'); pulsar('Abajo'); pulsar('Abajo'); pulsar('Abajo')",
    'AjustesGestos': "PanelAjustes.abrir('gestos')",
    'Capitulos': "avanzar({ position: 1700 }); PanelInferior.abrir('capitulos')",
    'Sincronizar': "mandar({ hasSelectedAddonSubtitle: true }); PanelInferior.abrir('sincronizar'); pulsar('Abajo')",
    'Info': "PanelInferior.abrir('info')",
    'SaltarIntro': "mandar({ skipPromptVisible: true, skipPromptLabel: 'Saltar intro', skipPromptEndMs: 120000 })",
    'SiguienteEpisodio': "mandar({ nextEpisodeVisible: true, nextEpisodeTitle: 'T1 E3 · La torre', nextEpisodeThumbnail: window.__fondo, nextEpisodePlayable: true, nextEpisodeStatus: 'Empieza en 8 s' })",
    'EnPausa': "avanzar({ paused: true }); Hud.mostrar('barra')",
    'NombreDeEstilo': "PanelAjustes.abrir('subtitulos'); PanelAjustes.Dialogo.nombre('Guardar estilo', 'Mi estilo 1', () => {})",
    'Aviso': "Hud.mostrar(); window.aioMensaje({ t: 'aviso', texto: 'Subtítulo no disponible: español 2' }); AIO.volumen.poner(.6)",
    'Volumen': "Hud.esconder(); AIO.volumen.poner(.45)",
    'Descarga': "Hud.mostrar('barra'); " + descarga(),
    'DescargaOculta': descarga(oculta='true'),
    'DescargaVarias': descarga(titulo="'Hades II y 2 más'", detalle="'38 % · 41 MB/s · 24 min'", avance=.38, cuantas=3),
    'DescargaLista': descarga(tono="'Lista'", detalle="'Descarga completa'", avance=1),
    'DescargaFallo': descarga(tono="'Fallo'", detalle="'No se pudo descargar'", terminada='true'),
    'DescargaAjustes': "PanelAjustes.abrir('subtitulos'); " + descarga(),
    'Mantener': "window.aioMensaje({ t: 'mantener', id: 5, etiqueta: 'Salir de la película', ms: 800, lleva: 0 })",
}
ESPERAS = {'Controles': 2900, 'EnPausa': 5600, 'Recorrer': 2300, 'Mantener': 560, 'Capitulos': 1200, 'DescargaLista': 640}


def fotos(nav, carpeta, solo):
    os.makedirs(SALIDA, exist_ok=True)
    for sufijo, alto in (('', 1080), ('-1610', 1200)):
        for n, js in FOTOS.items():
            if solo and n not in solo: continue
            p = Pagina(nav, carpeta, 1920, alto)
            p.js(js); p.espera(ESPERAS.get(n, 950))
            p.p.screenshot(path=os.path.join(SALIDA, f'Reproductor_{n}{sufijo}.png'))
            if p.errores: print('  errores en', n, p.errores[:3])
            p.p.close()
    p = Pagina(nav, carpeta, 480, 270); p.js("mandar({ isInPip: true })"); p.espera(500); p.p.screenshot(path=os.path.join(SALIDA, 'Reproductor_Ventanita.png'))
    p.js("window.aioMensaje({ t: 'orden', o: 'opciones' })"); p.espera(600); p.p.screenshot(path=os.path.join(SALIDA, 'Reproductor_VentanitaOpciones.png')); p.p.close()


def main():
    a = argparse.ArgumentParser(); a.add_argument('--pruebas', action='store_true'); a.add_argument('--fotos', action='store_true'); a.add_argument('nombres', nargs='*'); a = a.parse_args()
    carpeta = preparar(); mal = 0
    try:
        with sync_playwright() as pw:
            nav = pw.chromium.launch(executable_path=shutil.which('google-chrome') or shutil.which('chromium'), args=['--no-sandbox', '--allow-file-access-from-files'])
            if not a.fotos:
                for f in PRUEBAS:
                    if a.nombres and f.__name__ not in a.nombres: continue
                    p = Pagina(nav, carpeta)
                    try:
                        f(p)
                        if p.errores: raise AssertionError('errores en la página: ' + '; '.join(p.errores[:3]))
                        print('bien ', f.__name__)
                    except Exception as e:  # noqa: BLE001
                        mal += 1; print('MAL  ', f.__name__, '→', str(e).split('\n')[0][:300])
                    p.p.close()
                print(f'{len(PRUEBAS) if not a.nombres else len(a.nombres)} pruebas, {mal} con falla')
            if not a.pruebas: fotos(nav, carpeta, a.nombres)
            nav.close()
    finally:
        shutil.rmtree(carpeta, ignore_errors=True)
    return 1 if mal else 0


if __name__ == '__main__':
    sys.exit(main())
