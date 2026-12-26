/*
 * El control, el teclado y el mouse. Los botones del control llegan de AIO (`aioMensaje`, t: «boton»); las teclas y el mouse, de la
 * página. Todo pasa por `Entrada.boton(b, fase)`, que se lo da a lo que esté encima. Reglas de AIO:
 * - Ningún botón saca de la película: solo B (Esc o Retroceso) mantenido, con su círculo. Un toque de B regresa un paso.
 * - LB y RB solo cambian de pestaña dentro de un panel; sobre la película no hacen nada.
 */
const Entrada = (() => {
  const { $, raiz, enviar, estado, al, sonido, volumen, alternar, reproducir, entre } = AIO;
  const Flechas = ["Arriba", "Abajo", "Izquierda", "Derecha"];
  const pasoMs = () => AIO.aio.ajustes.paso * 1000;
  const largoMs = () => Math.max(pasoMs() * 4, 60000);

  /** Lo que está encima de todo, de arriba a abajo. */
  const encima = () => estado.isInPip ? "ventanita" : PanelAjustes.Dialogo.abierto ? "dialogo" : estado.playbackErrorMessage && !Paneles.lateralAbierto ? "fallo" : PanelAjustes.abierta ? "ajustes" : Paneles.menuAbierto ? "menu" : Paneles.lateralAbierto ? "lateral" : PanelPantallas.abierto ? "pantallas" : PanelInferior.abierto ? "inferior" : estado.showOpeningOverlay ? "carga" : "pelicula";

  // ───── Mantener A (o Espacio, o el botón del mouse): más rápido mientras se presiona ─────
  const rapido = {
    reloj: 0, antes: null,
    empezar(alToque) { this.toque = alToque; window.clearTimeout(this.reloj); this.reloj = window.setTimeout(() => { this.reloj = 0; if (!estado.isPlaying) return; this.antes = Hud.velocidad(); const v = Number(estado.holdToSpeedValue) || 2; enviar("setPlaybackSpeed", v); $("aviso").innerHTML = ""; AIO.avisar(`${v}x`); }, 380); },
    /** true si fue solo un toque (y ya se hizo). */
    soltar() { if (this.antes != null) { enviar("setPlaybackSpeed", this.antes); this.antes = null; this.toque = null; AIO.avisar(`${Hud.velocidad()}x`); return false; } if (!this.reloj && !this.toque) return false; window.clearTimeout(this.reloj); this.reloj = 0; const t = this.toque; this.toque = null; if (t) t(); return true; },
  };

  // ───── Sobre la película ─────
  const pausar = conControles => { alternar(); sonido.elegir(); if (conControles || !estado.isPlaying) Hud.mostrar(Hud.visible ? null : "barra", { breveRato: estado.isPlaying }); };
  const elegirAqui = () => {
    const f = Hud.foco;
    if (f === "saltar" && Hud.tarjetas.saltar) Hud.elegirSaltar(); else if (f === "siguiente" && Hud.tarjetas.siguiente) Hud.elegirSiguiente();
    else if (Hud.visible && Hud.Botones[f]) { sonido.elegir(); Hud.Botones[f].hacer(); } else pausar();
  };
  let manteniendo = null, relojMantener = 0, latido = 0;
  const soltarMantenido = () => { window.clearTimeout(relojMantener); window.clearInterval(latido); if (manteniendo && manteniendo.recorriendo) Hud.salto.soltar(); manteniendo = null; };
  const enPelicula = (b, fase) => {
    if (fase === "soltar") { if (b === "A") rapido.soltar(); if (manteniendo && manteniendo.b === b) soltarMantenido(); return; }
    if (fase === "repetir") { if (manteniendo && manteniendo.b === b) manteniendo.visto = performance.now(); return; }
    const l = Hud.orden(), i = l.indexOf(Hud.foco), enBotones = Hud.visible && i >= 0, enTarjeta = (Hud.foco === "saltar" && Hud.tarjetas.saltar) || (Hud.foco === "siguiente" && Hud.tarjetas.siguiente);
    switch (b) {
      case "A": if (Hud.salto.activo) { Hud.salto.ir(); return; } if (estado.holdToSpeedEnabled && estado.isPlaying && !enBotones && !enTarjeta) rapido.empezar(() => pausar()); else elegirAqui(); break;
      case "Vista": pausar(true); break;
      case "X": Paneles.abrirMenu("audio"); break;
      case "Y": Paneles.abrirMenu("subtitulos"); break;
      case "LT": case "RT": Hud.salto.toque(b === "RT" ? largoMs() : -largoMs()); break;
      case "Izquierda": case "Derecha": {
        const d = b === "Derecha" ? 1 : -1;
        if (enBotones) { const n = entre(i + d, 0, l.length - 1); if (n !== i) Hud.enfocar(l[n]); else Hud.agendar(); return; }
        soltarMantenido();
        const m = { b, visto: performance.now(), recorriendo: false }; manteniendo = m;
        // un toque salta un paso; pasado un momento sin soltarlo, se recorre
        Hud.salto.toque(d * pasoMs());
        relojMantener = window.setTimeout(() => {
          if (manteniendo !== m) return;
          m.recorriendo = true; Hud.salto.mantener(d);
          // si el control se desconecta a medio mantener, no se queda corriendo: las repeticiones avisan que sigue
          latido = window.setInterval(() => { if (m.delControl && performance.now() - m.visto > 900) soltarMantenido(); }, 300);
        }, 400);
        break;
      }
      case "Arriba":
        if (!Hud.visible) { sonido.mover(); Hud.mostrar(Hud.ultimoBoton); } else if (Hud.foco === "barra") Hud.enfocar(Hud.ultimoBoton);
        else if (enBotones) { if (Hud.tarjetas.siguiente) Hud.enfocar("siguiente"); else if (Hud.tarjetas.saltar) Hud.enfocar("saltar"); else Hud.agendar(); }
        break;
      case "Abajo":
        if (Hud.visible && enTarjeta) Hud.enfocar(Hud.ultimoBoton); else if (enBotones) Hud.enfocar("barra"); else PanelInferior.abrir("capitulos");
        break;
    }
  };

  const boton = (b, fase = "pulsar") => {
    const donde = encima();
    if (donde !== "pelicula") { rapido.soltarCallado?.(); if (manteniendo) soltarMantenido(); if (fase === "soltar") return; if (fase === "repetir" && !Flechas.includes(b)) return; }
    if (donde === "pelicula") { if (Hud.enPausa) { if (fase !== "pulsar") return; if (b === "A" || b === "Vista") { reproducir(true); sonido.elegir(); Hud.quitarPausa(); return; } Hud.quitarPausa(); } enPelicula(b, fase); return; }
    switch (donde) {
      case "ventanita": Ventanita.boton(b); break;
      case "dialogo": PanelAjustes.Dialogo.boton(b); break;
      case "fallo": if (Flechas.includes(b)) Hud.focoFallo.mover(b.toLowerCase()); else if (b === "A" && Hud.focoFallo.actual) Hud.elegirFallo(Hud.focoFallo.actual.dataset.f); break;
      case "ajustes": PanelAjustes.boton(b); break;
      case "menu": Paneles.botonMenu(b); break;
      case "lateral": Paneles.botonLateral(b); break;
      case "pantallas": PanelPantallas.boton(b); break;
      case "inferior": PanelInferior.boton(b); break;
    }
  };
  /** Un toque de B: regresa un paso; sobre la película solo esconde lo que haya. */
  const atras = () => {
    switch (encima()) {
      case "ventanita": Ventanita.atras(); break;
      case "dialogo": PanelAjustes.Dialogo.atras(); break;
      case "ajustes": PanelAjustes.atras(); break;
      case "menu": Paneles.atrasMenu(); break;
      case "lateral": Paneles.atrasLateral(); break;
      case "pantallas": PanelPantallas.atras(); break;
      case "inferior": PanelInferior.atras(); break;
      case "pelicula":
        if (Hud.salto.cancelar()) return;
        if (Hud.tarjetas.siguiente && !Hud.visible) { sonido.atras(); enviar(estado.nextEpisodeExitLabel ? "exitStillWatching" : "dismissNextEpisode"); return; }
        if (Hud.foco === "saltar" && Hud.tarjetas.saltar && !Hud.visible) { sonido.atras(); Hud.quitarSaltar(); return; }
        if (Hud.enPausa) { sonido.atras(); Hud.quitarPausa(); Hud.mostrar("barra"); } else if (Hud.visible) { sonido.atras(); Hud.esconder(); }
        break;
    }
  };
  al("boton", m => { boton(m.b, m.f); if (manteniendo) manteniendo.delControl = true; });
  al("orden", m => { if (m.o === "atras") atras(); else if (m.o === "opciones") Ventanita.alternar(); else if (m.o === "volumen") volumen.cambiar(0.05 * m.d); });

  // los subtítulos suben con los controles (1) y con el panel de abajo (2)
  let nivel = 0;
  al("nivel", () => { const n = PanelInferior.abierto ? 2 : Hud.visible ? 1 : 0; if (n !== nivel) { nivel = n; enviar("aioControles", n); } });

  // ═════════════ El círculo de «mantener para…» ═════════════
  const circulo = $("mantener");
  circulo.innerHTML = '<div class="disco"><svg viewBox="0 0 68 68" aria-hidden="true"><circle class="riel" cx="34" cy="34" r="30.5"/><circle class="arco" cx="34" cy="34" r="30.5"/></svg></div><span></span>';
  let dibujado = null;
  const pintarCirculo = h => {
    if (!h || h.id == null || estado.isInPip) { circulo.classList.remove("visible"); dibujado = null; return; }
    if (dibujado === h.id) return;
    dibujado = h.id;
    circulo.querySelector("span").textContent = h.etiqueta;
    // un id nuevo es otro mantener: la animación empieza de cero, menos lo que ya llevaba
    circulo.classList.remove("visible");
    const arco = circulo.querySelector(".arco");
    arco.style.animationDuration = `${h.ms}ms`; arco.style.animationDelay = `-${h.lleva || 0}ms`;
    void circulo.offsetWidth; circulo.classList.add("visible");
  };
  al("mantener", pintarCirculo);

  // ═════════════ El teclado ═════════════
  const Teclas = { ArrowUp: "Arriba", ArrowDown: "Abajo", ArrowLeft: "Izquierda", ArrowRight: "Derecha", Enter: "A", NumpadEnter: "A", KeyX: "X", KeyF: "Y", KeyQ: "LB", KeyE: "RB", PageUp: "LT", PageDown: "RT", KeyV: "Vista" };
  const TeclasDescarga = { Menu: ["Home", "F10"], Y: ["KeyF"] };
  // Esc y Retroceso mantenidos salen; P mantenida pasa a imagen en imagen y de vuelta
  let sostenida = null;
  const sostener = (tecla, etiqueta, ms, hacer, toque) => {
    if (sostenida) return;
    const s = { tecla, toque, hecha: false }; sostenida = s;
    pintarCirculo({ id: `t${performance.now()}`, etiqueta, ms });
    s.reloj = window.setTimeout(() => { s.hecha = true; pintarCirculo(null); hacer(); }, ms);
  };
  const soltarSostenida = () => { if (!sostenida) return; window.clearTimeout(sostenida.reloj); const s = sostenida; sostenida = null; pintarCirculo(null); if (!s.hecha && s.toque) s.toque(); };
  let espacio = false;
  window.addEventListener("keydown", e => {
    const escribe = e.target && e.target.closest && e.target.closest("input, textarea");
    const usar = () => { e.preventDefault(); e.stopPropagation(); };
    if (e.ctrlKey || e.metaKey || e.altKey) return;
    if (escribe) {
      if (e.code === "Enter") { usar(); PanelAjustes.Dialogo.aceptar(); } else if (e.code === "Escape") { usar(); PanelAjustes.Dialogo.atras(); } else if (e.code === "ArrowDown" || e.code === "ArrowUp") { usar(); boton(Teclas[e.code]); }
      return;
    }
    if (e.code === "Escape" || e.code === "Backspace") { usar(); if (e.repeat) return; if (estado.isInPip) { if (Ventanita.abierta) atras(); else if (e.code === "Escape") enviar("pictureInPicture"); return; } sostener(e.code, "Salir de la película", 800, () => enviar("back"), atras); return; }
    if (e.code === "KeyP") { usar(); if (e.repeat) return; if (estado.isInPip) enviar("pictureInPicture"); else if (AIO.aio.pip) sostener(e.code, "Imagen en imagen", 600, () => enviar("pictureInPicture")); return; }
    if (e.code === "Space" || e.code === "MediaPlayPause") {
      usar(); if (e.repeat) return;
      if (encima() !== "pelicula") { boton("A"); return; }
      if (Hud.enPausa) { boton("A"); return; }
      espacio = true;
      if (estado.holdToSpeedEnabled && estado.isPlaying && e.code === "Space") rapido.empezar(() => pausar(true)); else pausar(true);
      return;
    }
    if (e.code === "KeyM") { usar(); if (!e.repeat) volumen.silenciar(); return; }
    if (e.key === "+" || e.key === "=" || e.code === "NumpadAdd") { usar(); volumen.cambiar(0.05); return; }
    if (e.key === "-" || e.code === "NumpadSubtract") { usar(); volumen.cambiar(-0.05); return; }
    if (/^Digit\d$/.test(e.code) && encima() === "pelicula" && Hud.listo()) { usar(); Hud.mostrar("barra"); Hud.irA(Number(e.code.slice(5)) / 10 * estado.durationMs); return; }
    // con una descarga en curso, su tecla mantenida la oculta y la regresa; un toque hace lo de siempre
    const d = Descarga.actual;
    if (d && d.boton && d.tono !== "Lista" && (TeclasDescarga[d.boton] || []).includes(e.code)) {
      usar(); if (e.repeat) return;
      const t = Teclas[e.code];
      sostener(e.code, d.etiqueta, 600, Descarga.alternar, t ? () => { boton(t, "pulsar"); boton(t, "soltar"); } : null);
      return;
    }
    const b = Teclas[e.code];
    if (!b) return;
    usar(); boton(b, e.repeat ? "repetir" : "pulsar");
  }, true);
  window.addEventListener("keyup", e => {
    if (sostenida && sostenida.tecla === e.code) { e.preventDefault(); soltarSostenida(); return; }
    if (espacio && e.code === "Space") { espacio = false; e.preventDefault(); rapido.soltar(); return; }
    const b = Teclas[e.code];
    if (b && !(e.target && e.target.closest && e.target.closest("input"))) { e.preventDefault(); boton(b, "soltar"); }
  }, true);
  window.addEventListener("blur", () => { if (sostenida) { sostenida.toque = null; soltarSostenida(); } if (manteniendo) soltarMantenido(); if (rapido.antes != null) rapido.soltar(); });

  // ═════════════ El mouse ═════════════
  let ultimo = { x: -1, y: -1 }, actividad = 0, arrastre = null, presion = null;
  const enBarra = e => { const c = Hud.partes.caja.getBoundingClientRect(); return entre((e.clientX - c.left) / c.width, 0, 1) * estado.durationMs; };
  raiz.addEventListener("pointermove", e => {
    if (e.clientX === ultimo.x && e.clientY === ultimo.y) return;
    const primera = ultimo.x < 0; ultimo = { x: e.clientX, y: e.clientY };
    if (estado.isInPip || primera) return;
    if (arrastre != null) { Hud.salto.arrastrar(enBarra(e)); return; }
    if (performance.now() - actividad > 120) { actividad = performance.now(); enviar("cursorActivity"); if (encima() === "pelicula") Hud.mostrar(Hud.visible ? null : "barra"); }
    const b = Hud.visible && e.target.closest(".botones [data-f], .barra");
    if (b && b.dataset.f !== Hud.foco && encima() === "pelicula") Hud.enfocar(b.dataset.f);
  });
  Hud.partes.barra.addEventListener("pointerdown", e => { if (e.button !== 0 || !Hud.listo()) return; e.stopPropagation(); arrastre = e.pointerId; Hud.partes.barra.setPointerCapture(e.pointerId); Hud.enfocar("barra", true); Hud.salto.arrastrar(enBarra(e)); });
  const finArrastre = e => { if (arrastre == null || e.pointerId !== arrastre) return; arrastre = null; Hud.salto.ir(); };
  Hud.partes.barra.addEventListener("pointerup", finArrastre); Hud.partes.barra.addEventListener("pointercancel", finArrastre);
  Hud.partes.botones.addEventListener("click", e => { const b = e.target.closest("[data-f]"); if (!b || PanelAjustes.abierta) return; e.stopPropagation(); Hud.enfocar(b.dataset.f, true); sonido.elegir(); Hud.Botones[b.dataset.f].hacer(); });
  $("saltar").addEventListener("click", e => { e.stopPropagation(); Hud.elegirSaltar(); });
  $("siguiente").addEventListener("click", e => { e.stopPropagation(); Hud.elegirSiguiente(); });
  // un clic fuera de todo cierra el panel abierto o pausa; mantenido, acelera
  const deFuera = e => !e.target.closest("button, .barra, .botones, .flotante, .lateral, .inferior .pestanas, .inferior .contenido, .ajustes, .dialogo, .fallo, input");
  raiz.addEventListener("pointerdown", e => {
    if (estado.isInPip || e.button !== 0 || !deFuera(e)) return;
    if (encima() !== "pelicula") { presion = "panel"; return; }
    if (!AIO.aio.ajustes.gestosMouse) return;
    presion = "pelicula";
    if (estado.holdToSpeedEnabled && estado.isPlaying) rapido.empezar(() => pausar(true));
  });
  raiz.addEventListener("pointerup", e => {
    const p = presion; presion = null;
    if (p === "panel" && deFuera(e) && !["fallo", "carga", "dialogo"].includes(encima())) { atras(); return; }
    if (p !== "pelicula") return;
    if (Hud.enPausa) { rapido.toque = null; rapido.soltar(); reproducir(true); Hud.quitarPausa(); return; }
    if (rapido.toque || rapido.antes != null) rapido.soltar(); else pausar(true);
  });
  raiz.addEventListener("wheel", e => {
    if (estado.isInPip || e.target.closest(".lista, .ajustes, .lateral, .flotante")) return;
    if (!AIO.aio.ajustes.gestosMouse) return;
    volumen.cambiar(e.deltaY < 0 ? 0.05 : -0.05);
  }, { passive: true });
  raiz.addEventListener("contextmenu", e => { e.preventDefault(); if (encima() === "pelicula") Hud.mostrar("mas"); });

  raiz.focus({ preventScroll: true });
  enviar("controlsReady");
  return { boton, atras, encima };
})();
