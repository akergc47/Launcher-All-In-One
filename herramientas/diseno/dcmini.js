// Mini runtime para previsualizar artboards .dc.html localmente (solo para revisar; no es el visor real).
(function () {
  class DCLogic {
    constructor(props) { this.props = props || {}; this.state = {}; }
    setState(p) {
      const patch = typeof p === 'function' ? p(this.state, this.props) : p;
      this.state = Object.assign({}, this.state, patch);
      window.__dcRender();
    }
    forceUpdate() { window.__dcRender(); }
  }
  window.DCLogic = DCLogic;

  const WHOLE = /^\s*\{\{\s*([^{}]+?)\s*\}\}\s*$/;
  const HOLE = /\{\{\s*([^{}]+?)\s*\}\}/g;

  function resolve(expr, scope) {
    expr = expr.trim();
    if (expr === 'true') return true;
    if (expr === 'false') return false;
    if (expr === 'null') return null;
    if (/^-?\d+(\.\d+)?$/.test(expr)) return Number(expr);
    if (/^'.*'$/.test(expr) || /^".*"$/.test(expr)) return expr.slice(1, -1);
    if (!/^[\w$]+(\.[\w$]+)*$/.test(expr)) { window.__dcErrors.push('hueco no válido: ' + expr); return undefined; }
    const parts = expr.split('.');
    let v = scope[parts[0]];
    if (!(parts[0] in scope)) window.__dcMissing.add(parts[0]);
    for (let i = 1; i < parts.length; i++) { if (v == null) return undefined; v = v[parts[i]]; }
    return v;
  }
  function interp(str, scope) {
    return str.replace(HOLE, (_, e) => { const v = resolve(e, scope); return v == null ? '' : String(v); });
  }

  function renderNode(node, scope, parent) {
    if (node.nodeType === 3) { parent.appendChild(document.createTextNode(interp(node.nodeValue, scope))); return; }
    if (node.nodeType !== 1) return;
    const tag = node.localName;
    if (tag === 'helmet') return;
    if (tag === 'sc-for') {
      const m = WHOLE.exec(node.getAttribute('list') || '');
      const list = m ? resolve(m[1], scope) : [];
      const as = node.getAttribute('as') || 'item';
      (Array.isArray(list) ? list : []).forEach((item, i) => {
        const s = Object.assign({}, scope, { [as]: item, $index: i });
        node.childNodes.forEach((c) => renderNode(c, s, parent));
      });
      return;
    }
    if (tag === 'sc-if') {
      const m = WHOLE.exec(node.getAttribute('value') || '');
      const v = m ? resolve(m[1], scope) : false;
      if (v) node.childNodes.forEach((c) => renderNode(c, scope, parent));
      return;
    }
    const el = node.cloneNode(false);
    for (const a of Array.from(node.attributes)) {
      const name = a.name, val = a.value;
      if (/^on[a-z]+$/i.test(name)) {
        el.removeAttribute(name);
        const m = WHOLE.exec(val);
        const fn = m ? resolve(m[1], scope) : null;
        let ev = name.slice(2).toLowerCase();
        if (ev === 'doubleclick') ev = 'dblclick';
        if (typeof fn === 'function') el.addEventListener(ev, (e) => fn(e));
        continue;
      }
      if (val.indexOf('{{') >= 0) {
        const m = WHOLE.exec(val);
        if (m) {
          const v = resolve(m[1], scope);
          if (v === false || v == null) el.removeAttribute(name); else el.setAttribute(name, v === true ? '' : String(v));
        } else el.setAttribute(name, interp(val, scope));
      }
    }
    node.childNodes.forEach((c) => renderNode(c, scope, node.localName === 'template' ? el.content : el));
    parent.appendChild(el);
  }

  window.__dcErrors = [];
  window.__dcMissing = new Set();
  window.__dcBoot = function (Component, props) {
    const tpl = document.getElementById('dc-template');
    const root = document.getElementById('dc-root');
    const inst = new Component(props);
    window.__dcInst = inst;
    window.__dcRender = function () {
      let vals = {};
      try { vals = inst.renderVals ? inst.renderVals() : {}; } catch (e) { window.__dcErrors.push('renderVals: ' + e.message); }
      const frag = document.createDocumentFragment();
      tpl.content.childNodes.forEach((c) => renderNode(c, vals, frag));
      root.replaceChildren(frag);
    };
    window.__dcRender();
    if (inst.componentDidMount) { try { inst.componentDidMount(); } catch (e) { window.__dcErrors.push('didMount: ' + e.message); } }
  };
})();
