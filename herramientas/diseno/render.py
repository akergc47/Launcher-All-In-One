#!/usr/bin/env python3
"""Previsualiza artboards .dc.html con un mini runtime local y toma capturas.
Uso: render.py OUT_DIR archivo.dc.html [archivo2 ...]  (opcional: --state '{"k":1}' --accent '#7C5CFF' --clicks 'sel1|sel2')
"""
import sys, re, json, os, html, argparse
from playwright.sync_api import sync_playwright

TOOLS = os.path.dirname(os.path.abspath(__file__))
FONTS = os.path.join(TOOLS, 'node_modules/@fontsource')
FONT_CSS = ''.join(
    f"@font-face{{font-family:'Inter';font-weight:{w};font-style:normal;src:url('file://{FONTS}/inter/files/inter-latin-{w}-normal.woff2') format('woff2')}}"
    f"@font-face{{font-family:'Inter';font-weight:{w};font-style:normal;unicode-range:U+0100-024F;src:url('file://{FONTS}/inter/files/inter-latin-ext-{w}-normal.woff2') format('woff2')}}"
    for w in (300, 400, 500, 600, 700, 800)) + ''.join(
    f"@font-face{{font-family:'Space Grotesk';font-weight:{w};font-style:normal;src:url('file://{FONTS}/space-grotesk/files/space-grotesk-latin-{w}-normal.woff2') format('woff2')}}"
    for w in (400, 500, 600, 700))


def build(src_path, accent=None, state=None):
    src = open(src_path, encoding='utf-8').read()
    m = re.search(r'<x-dc>(.*)</x-dc>', src, re.S)
    body = m.group(1)
    hm = re.search(r'<helmet>(.*?)</helmet>', body, re.S)
    helmet = hm.group(1) if hm else ''
    helmet = re.sub(r'<link[^>]*fonts\.(googleapis|gstatic)[^>]*>', '', helmet)
    body = re.sub(r'<helmet>.*?</helmet>', '', body, flags=re.S)
    sm = re.search(r"<script type=\"text/x-dc\"[^>]*data-props='([^']*)'[^>]*>(.*?)</script>", src, re.S)
    props_raw = html.unescape(sm.group(1)) if sm else '{}'
    js = sm.group(2) if sm else 'class Component extends DCLogic { renderVals(){ return {}; } }'
    props_decl = json.loads(props_raw)
    props = {k: v.get('default') for k, v in props_decl.items() if isinstance(v, dict) and 'default' in v}
    if accent:
        props['accent'] = accent
    prev = props_decl.get('$preview', {'width': 1440, 'height': 810})
    state_js = f"window.__dcInst.state = Object.assign({{}}, window.__dcInst.state, {json.dumps(state)}); window.__dcRender();" if state else ''
    page = f"""<!doctype html><html lang="es"><head><meta charset="utf-8">
<style>{FONT_CSS}</style>{helmet}
<script src="file://{TOOLS}/dcmini.js"></script></head><body>
<template id="dc-template">{body}</template><div id="dc-root"></div>
<script>
try {{
{js}
window.__dcBoot(Component, {json.dumps(props)});
{state_js}
}} catch (e) {{ window.__dcErrors.push('boot: ' + e.message); }}
</script></body></html>"""
    return page, prev


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('out')
    ap.add_argument('files', nargs='+')
    ap.add_argument('--accent')
    ap.add_argument('--state')
    ap.add_argument('--clicks')
    ap.add_argument('--suffix', default='')
    ap.add_argument('--full', action='store_true')
    ap.add_argument('--dump')
    a = ap.parse_args()
    os.makedirs(a.out, exist_ok=True)
    state = json.loads(a.state) if a.state else None
    with sync_playwright() as pw:
        b = pw.chromium.launch(executable_path='/usr/bin/google-chrome', args=['--allow-file-access-from-files', '--disable-web-security'])
        for f in a.files:
            page_html, prev = build(f, a.accent, state)
            tmp = os.path.join(a.out, '_tmp_' + os.path.basename(f) + '.html')
            open(tmp, 'w', encoding='utf-8').write(page_html)
            w, h = int(prev.get('width', 1440)), int(prev.get('height', 810))
            p = b.new_page(viewport={'width': w, 'height': h}, device_scale_factor=1)
            errs = []
            p.on('pageerror', lambda e: errs.append(str(e)))
            p.on('console', lambda m: m.type == 'error' and errs.append(m.text))
            p.goto('file://' + tmp)
            p.wait_for_timeout(700)
            if a.clicks:
                for sel in a.clicks.split('|'):
                    p.locator(sel).first.click()
                    p.wait_for_timeout(500)
            name = os.path.basename(f).replace('.dc.html', '') + a.suffix
            p.screenshot(path=os.path.join(a.out, name + '.png'), full_page=a.full)
            if a.dump:
                d = p.evaluate(open(os.path.join(TOOLS,'dump.js')).read())
                os.makedirs(a.dump, exist_ok=True)
                json.dump(d, open(os.path.join(a.dump, name + '.json'), 'w'), ensure_ascii=False, separators=(',',':'))
            info = p.evaluate('() => ({errors: window.__dcErrors, missing: Array.from(window.__dcMissing), h: document.documentElement.scrollHeight, w: document.documentElement.scrollWidth})')
            print(json.dumps({'file': name, 'pageErrors': errs[:5], **info}, ensure_ascii=False))
            p.close()
            os.remove(tmp)
        b.close()


if __name__ == '__main__':
    main()
