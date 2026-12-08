() => {
  const out = [];
  const iconId = new Map();
  const keepCss = ['color','backgroundColor','backgroundImage','borderRadius','borderTopWidth','borderTopColor','borderTopStyle','boxShadow','fontFamily','fontSize','fontWeight','lineHeight','letterSpacing','textTransform','opacity','transform','backdropFilter','outline','textAlign','whiteSpace','filter','overflow'];
  const defaults = {backgroundColor:'rgba(0, 0, 0, 0)',backgroundImage:'none',borderRadius:'0px',borderTopWidth:'0px',boxShadow:'none',opacity:'1',transform:'none',backdropFilter:'none',letterSpacing:'normal',textTransform:'none',outline:'rgb(242, 244, 248) none 0px',textAlign:'start',whiteSpace:'normal',filter:'none',overflow:'visible'};
  const root = document.getElementById('dc-root');
  const walk = (el, depth, path) => {
    if (!(el instanceof Element)) return;
    const cs = getComputedStyle(el);
    if (cs.display === 'none' || cs.visibility === 'hidden') return;
    const r = el.getBoundingClientRect();
    const tag = el.localName;
    const own = Array.from(el.childNodes).filter(n => n.nodeType === 3).map(n => n.nodeValue.trim()).filter(Boolean).join(' ');
    if (r.width > 0 && r.height > 0) {
      const e = { t: tag, d: depth, x: Math.round(r.x), y: Math.round(r.y), w: Math.round(r.width), h: Math.round(r.height) };
      if (el.className && typeof el.className === 'string') e.c = el.className;
      if (own) e.txt = own;
      const al = el.getAttribute('aria-label'); if (al) e.aria = al;
      const s = {};
      for (const k of keepCss) { const v = cs[k]; if (v !== undefined && v !== defaults[k]) s[k] = v; }
      if (s.outline && / none /.test(s.outline)) delete s.outline;
      if (!own) { delete s.color; delete s.fontFamily; delete s.fontSize; delete s.fontWeight; delete s.lineHeight; delete s.letterSpacing; delete s.textAlign; delete s.whiteSpace; delete s.textTransform; }
      if (s.borderTopWidth === undefined) { delete s.borderTopColor; delete s.borderTopStyle; }
      if (cs.animationName && cs.animationName !== 'none') s.animation = cs.animationName + ' ' + cs.animationDuration + ' ' + cs.animationTimingFunction + ' ' + cs.animationIterationCount;
      if (cs.transitionDuration && cs.transitionDuration !== '0s') s.transition = cs.transitionProperty + ' ' + cs.transitionDuration + ' ' + cs.transitionTimingFunction;
      if (Object.keys(s).length) e.s = s;
      if (tag === 'svg') {
        const key = el.innerHTML.replace(/\s+/g, ' ').trim();
        if (!iconId.has(key)) iconId.set(key, 'i' + iconId.size);
        e.icon = iconId.get(key); e.s = Object.assign(e.s || {}, { color: cs.color, fill: cs.fill, stroke: cs.stroke });
        out.push(e); return;
      }
      out.push(e);
    }
    for (const c of el.children) walk(c, depth + 1);
  };
  for (const c of root.children) walk(c, 0);
  const icons = {}; iconId.forEach((v, k) => { icons[v] = k; });
  return { elements: out, icons };
}
