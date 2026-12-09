() => {
  // Cajas exactas (con decimales) de lo que la app debe igualar: cada texto (su trozo de texto, no el elemento),
  // cada ícono y cada elemento con clase de componente. Lo usa medir.py.
  const root = document.getElementById('dc-root');
  const out = { textos: [], iconos: [], cajas: [] };
  const caja = r => ({ x: +r.x.toFixed(2), y: +r.y.toFixed(2), w: +r.width.toFixed(2), h: +r.height.toFixed(2) });
  const clases = ['kbd', 'btn', 'ib', 'cov', 'bdg', 'glass', 'chip', 'card', 'sq', 'mc'];
  // window.__medirSolo: selector de la única parte que se mide (p. ej. el panel «aside»); lo demás no se ve en la
  // revisión de esa pantalla (lo revisa otra).
  const solo = window.__medirSolo ? document.querySelector(window.__medirSolo) : null;
  if (solo) out.zona = caja(solo.getBoundingClientRect());
  const filtro = {
    acceptNode(n) {
      if (solo) {
        const el = n.nodeType === 3 ? n.parentElement : n;
        if (!el || !(el === solo || solo.contains(el))) return n.nodeType !== 3 && n.contains(solo) ? NodeFilter.FILTER_SKIP : NodeFilter.FILTER_REJECT;
      }
      if (n.nodeType === 3) return NodeFilter.FILTER_ACCEPT;
      if (n.ownerSVGElement) return NodeFilter.FILTER_REJECT; // dentro de un ícono
      const cs = getComputedStyle(n);
      if (cs.display === 'none' || cs.visibility === 'hidden' || n.localName === 'template' || n.localName === 'input') return NodeFilter.FILTER_REJECT;
      return NodeFilter.FILTER_ACCEPT;
    },
  };
  const walker = document.createTreeWalker(root, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT, filtro);
  let n;
  while ((n = walker.nextNode())) {
    if (n.nodeType === 3) {
      const t = n.nodeValue.replace(/\s+/g, ' ').trim();
      if (!t || !n.parentElement) continue;
      const rg = document.createRange(); rg.selectNodeContents(n);
      const r = rg.getBoundingClientRect();
      if (r.width === 0 && r.height === 0) continue;
      const cs = getComputedStyle(n.parentElement);
      if (parseFloat(cs.opacity) === 0) continue;
      const tt = cs.textTransform;
      const t2 = tt === 'uppercase' ? t.toUpperCase() : tt === 'lowercase' ? t.toLowerCase() : t;
      out.textos.push({ txt: t2, lineas: new Set([...rg.getClientRects()].map(q => Math.round(q.top))).size, fs: parseFloat(cs.fontSize), lh: parseFloat(cs.lineHeight) || 0, ff: cs.fontFamily.split(',')[0].replace(/["']/g, '').trim(), ...caja(r) });
    } else {
      const r = n.getBoundingClientRect();
      if (n.localName === 'svg') {
        if (r.width > 0) out.iconos.push({ key: n.innerHTML.replace(/\s+/g, ' ').trim(), ...caja(r) });
        continue;
      }
      const c = typeof n.className === 'string' ? n.className.split(/\s+/).filter(k => clases.includes(k)) : [];
      if (c.length && r.width > 0) out.cajas.push({ c: c.join(' '), txt: (n.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 40), ...caja(r) });
    }
  }
  // Un texto con partes en <b>, <i>… dentro del mismo bloque se cuenta como uno solo (así lo arma la app).
  const bloque = n => { let e = n.parentElement; while (e && getComputedStyle(e).display === 'inline') e = e.parentElement; return e; };
  const grupos = new Map();
  const walker2 = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, filtro);
  let t2;
  while ((t2 = walker2.nextNode())) {
    if (!t2.nodeValue.trim() || !t2.parentElement) continue;
    const b = bloque(t2);
    if (!grupos.has(b)) grupos.set(b, []);
    grupos.get(b).push(t2);
  }
  for (const [b, nodos] of grupos) {
    if (nodos.length < 2 || !nodos.some(x => x.parentElement !== b)) continue;
    const textos = nodos.map(x => x.nodeValue.replace(/\s+/g, ' ').trim());
    const i0 = out.textos.findIndex(x => x.txt === textos[0]);
    if (i0 < 0) continue;
    // unión de las cajas de cada trozo de texto (un rango que abarca los <span> contaría su relleno y su borde)
    let l = Infinity, t = Infinity, rr = -Infinity, bb = -Infinity;
    const renglones = new Set();
    for (const x of nodos) {
      const q = document.createRange(); q.selectNodeContents(x);
      for (const c of q.getClientRects()) {
        l = Math.min(l, c.left); t = Math.min(t, c.top); rr = Math.max(rr, c.right); bb = Math.max(bb, c.bottom);
        renglones.add(Math.round(c.bottom));
      }
    }
    const r = { x: l, y: t, width: rr - l, height: bb - t };
    const junto = (b.textContent || '').replace(/\s+/g, ' ').trim();
    out.textos.splice(i0, nodos.length, { ...out.textos[i0], txt: junto, lineas: renglones.size, ...caja(r) });
  }
  return out;
}
