import re, base64, json, os
from playwright.sync_api import sync_playwright
src = open('diseno/ilustraciones/AjustesAnimInicio.dc.html', encoding='utf-8').read()
js = re.search(r'<script type="text/x-dc"[^>]*>(.*?)</script>', src, re.S).group(1)
tone = re.search(r'tone\(f, dur, type, t, vol, to\) \{.*?\n\}', js, re.S).group(0)
noise = re.search(r'noise\(dur, t, vol, type, f, to\) \{.*?\n\}', js, re.S).group(0)
snd = re.search(r'snd\(n\) \{.*?\n\}', js, re.S).group(0)
names = ['cd-a-consola','cartucho-agresivo','cartucho-suave','disquete-retro','portal','bandeja-de-disco','pixeles','iris','zoom-cinematografico']
page_js = """
async (n) => {
  const SR = 44100, LEN = Math.ceil(SR * 4.2);
  const ctx = new OfflineAudioContext(1, LEN, SR);
  const o = { ctx, ac() { return this.ctx; }, %s, %s, %s };
  o.snd(n);
  const buf = await ctx.startRendering();
  const d = buf.getChannelData(0);
  let last = d.length - 1; while (last > 0 && Math.abs(d[last]) < 1e-4) last--;
  const N = Math.min(d.length, last + Math.floor(SR * 0.05));
  const out = new DataView(new ArrayBuffer(44 + N * 2));
  const W = (o2, s) => { for (let i = 0; i < s.length; i++) out.setUint8(o2 + i, s.charCodeAt(i)); };
  W(0, 'RIFF'); out.setUint32(4, 36 + N * 2, true); W(8, 'WAVE'); W(12, 'fmt '); out.setUint32(16, 16, true); out.setUint16(20, 1, true); out.setUint16(22, 1, true);
  out.setUint32(24, SR, true); out.setUint32(28, SR * 2, true); out.setUint16(32, 2, true); out.setUint16(34, 16, true); W(36, 'data'); out.setUint32(40, N * 2, true);
  for (let i = 0; i < N; i++) { const v = Math.max(-1, Math.min(1, d[i])); out.setInt16(44 + i * 2, v * 32767, true); }
  const bytes = new Uint8Array(out.buffer); let bin = ''; for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return { b64: btoa(bin), secs: N / SR };
}""" % (tone, noise, snd)
with sync_playwright() as pw:
    b = pw.chromium.launch(executable_path='/usr/bin/google-chrome')
    p = b.new_page(); p.goto('about:blank')
    for i, name in enumerate(names, 1):
        r = p.evaluate(page_js, i)
        path = f'diseno/sonidos/inicio-juego-{i}-{name}.wav'
        open(path, 'wb').write(base64.b64decode(r['b64']))
        print(name, round(r['secs'], 2), 's', os.path.getsize(path))
    b.close()
