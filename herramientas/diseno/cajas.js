() => {
  // Cajas exactas (con decimales) de lo que la app debe igualar: cada texto (su trozo de texto, no el elemento),
  // cada ícono y cada elemento con clase de componente. Lo usa medir.py.
  const root = document.getElementById('dc-root');
  const out = { textos: [], iconos: [], cajas: [] };
  const caja = r => ({ x: +r.x.toFixed(2), y: +r.y.toFixed(2), w: +r.width.toFixed(2), h: +r.height.toFixed(2) });
  const clases = ['kbd', 'btn', 'ib', 'cov', 'bdg', 'glass', 'chip', 'card'];
  const filtro = {
    acceptNode(n) {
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
      out.textos.push({ txt: t, lineas: rg.getClientRects().length, fs: parseFloat(cs.fontSize), ff: cs.fontFamily.split(',')[0].replace(/["']/g, '').trim(), ...caja(r) });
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
  return out;
}
