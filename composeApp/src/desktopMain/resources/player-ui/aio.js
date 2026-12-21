/*
 * AIO: el reproductor de Cine con el diseño de CineReproductor.dc.html, encima de controls.js de Nuvio.
 *
 * - Agrega Retroceder/Adelantar 10 s, los tiempos a los lados de la barra, las pistas del control, la insignia de
 *   60 FPS (Lossless Scaling) y el menú rápido (Alt + Q, o la combinación que se eligió en el control).
 * - Salir de la película solo se hace mantenido (B, Esc o Retroceso, con el círculo de progreso encima del video); un
 *   toque solo cierra el menú o el panel abierto. P mantenida (o R3) pasa a imagen en imagen.
 * - Lee lo de AIO de los controles que manda Kotlin (`state.aio`: color, Lossless Scaling, batería, brillo y la
 *   última orden del control con su número `seq`, lo que se mantiene `hold` y si hay imagen en imagen `pip`).
 * - Manda a AIO los eventos «aio…» (ReproductorAio.kt): aioMenu (1 abierto, 0 cerrado), aioLossless, aioExit,
 *   aioCineSettings, aioCapture, aioBrightness (±), aioPower (1 suspender, 2 reiniciar, 3 apagar), aioSkipIntro.
 *
 * Usa `send`, `state` y `syncVolumeControl` de controls.js (scripts clásicos: comparten el ámbito global).
 */
(() => {
  const root = document.getElementById("playerRoot");
  if (!root) return;
  const enviar = (tipo, valor = 0) => { try { send(tipo, valor); } catch (_) {} };
  const svg = d => `<svg class="aio-trazo" viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${d}</svg>`;
  const Iconos = {
    atras: '<path d="M3 12a9 9 0 1 0 3-6.7L3 8"/><path d="M3 3v5h5"/>',
    adelante: '<path d="M21 12a9 9 0 1 1-3-6.7L21 8"/><path d="M21 3v5h-5"/>',
    rayo: '<path d="M13 2L4 14h7l-1 8 9-12h-7z"/>',
    subs: '<rect x="2" y="5" width="20" height="14" rx="2"/><path d="M6 13h4M12 13h6M6 16h8"/>',
    audio: '<path d="M11 5L6 9H2v6h4l5 4V5z"/><path d="M15.5 8.5a5 5 0 0 1 0 7"/>',
    enlace: '<path d="M10 14a5 5 0 0 0 7 0l3-3a5 5 0 0 0-7-7l-1 1"/><path d="M14 10a5 5 0 0 0-7 0l-3 3a5 5 0 0 0 7 7l1-1"/>',
    lista: '<path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/>',
    velocidad: '<path d="M12 14l4-4"/><path d="M3.3 19a10 10 0 1 1 17.4 0"/>',
    saltar: '<path d="M5 4l10 8-10 8z"/><path d="M19 5v14"/>',
    engrane: '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"/>',
    brillo: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
    camara: '<path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"/><circle cx="12" cy="13" r="4"/>',
    energia: '<path d="M18.4 6.6a9 9 0 1 1-12.8 0M12 2v10"/>',
  };

  // ───── Retroceder y Adelantar 10 s, y el hueco entre los dos grupos de botones ─────
  const pill = root.querySelector(".action-pill");
  const botonPill = (comando, nombre, icono) => {
    const b = document.createElement("button");
    b.className = "action";
    b.type = "button";
    b.dataset.command = comando;
    b.setAttribute("aria-label", nombre);
    b.innerHTML = svg(icono);
    b.addEventListener("click", e => { e.stopPropagation(); enviar(comando); });
    return b;
  };
  if (pill) {
    pill.prepend(botonPill("seekBack", "Retroceder 10 s", Iconos.atras));
    pill.append(botonPill("seekForward", "Adelantar 10 s", Iconos.adelante));
    // los íconos de la ilustración en los botones de Nuvio (pausa/reproducir se quedan: cambian solos)
    const cambiar = (selector, icono) => { const b = pill.querySelector(selector); const v = b && b.querySelector("svg"); if (v) v.outerHTML = svg(icono); };
    cambiar('[data-command="subtitles"]', Iconos.subs);
    cambiar('[data-command="audio"]', Iconos.audio);
    cambiar("#episodesButton", Iconos.lista);
    cambiar("#sourcesButton", Iconos.enlace);
    cambiar('[data-command="speed"]', Iconos.velocidad);
    const hueco = document.createElement("span");
    hueco.className = "aio-hueco";
    pill.append(hueco);
  }

  // ───── Tiempos a los lados de la barra ─────
  const seek = document.getElementById("seek");
  const pos = document.createElement("span");
  const dur = document.createElement("span");
  pos.className = dur.className = "aio-t";
  if (seek && seek.parentNode) {
    const fila = document.createElement("div");
    fila.className = "aio-tiempos";
    seek.parentNode.insertBefore(fila, seek);
    fila.append(pos, seek, dur);
  }
  const reloj = ms => {
    const s = Math.max(0, Math.floor((ms || 0) / 1000));
    const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = s % 60;
    return h > 0 ? `${h}:${String(m).padStart(2, "0")}:${String(x).padStart(2, "0")}` : `${m}:${String(x).padStart(2, "0")}`;
  };

  // ───── Pistas del control ─────
  const progress = root.querySelector(".progress");
  const kbd = t => `<span class="aio-kbd">${t}</span>`;
  const pistas = document.createElement("div");
  pistas.className = "aio-pistas";
  // B solo sale mantenido (un toque cierra paneles); R3 solo se anuncia si la imagen en imagen existe en este equipo
  const pintarPistas = (conPip) => {
    const lista = [["A", "Pausa"], ["←→", "10 s"], ["↑↓", "Volumen"], ["X", "Audio"], ["Y", "Subtítulos"], ["RB", "Episodios"], ["View", "Fuentes"]];
    if (conPip) lista.push(["R3 (mantener)", "Imagen en imagen"]);
    lista.push(["B (mantener)", "Salir"]);
    const html = lista.map(([b, t]) => `<span>${kbd(b)}${t}</span>`).join("");
    if (pistas.dataset.pip !== String(!!conPip)) { pistas.dataset.pip = String(!!conPip); pistas.innerHTML = html; }
  };
  pintarPistas(false);
  if (progress) progress.append(pistas);

  // ───── El círculo de «mantener para activar» (encima del video; el de Compose queda debajo de la ventana del video) ─────
  const circulo = document.createElement("div");
  circulo.className = "aio-mantener";
  circulo.innerHTML = '<div class="disco"><svg viewBox="0 0 68 68" aria-hidden="true"><circle class="riel" cx="34" cy="34" r="30.5"/><circle class="arco" cx="34" cy="34" r="30.5"/></svg></div><span class="etiqueta"></span>';
  root.append(circulo);
  const arco = circulo.querySelector(".arco");
  const etiquetaCirculo = circulo.querySelector(".etiqueta");
  let local = null;       // lo que se mantiene con el teclado de esta página: { id, label, ms, desde }
  let dibujado = null;    // id del que ya está dibujado
  const pintarCirculo = () => {
    const h = local ? { id: "k" + local.id, label: local.label, ms: local.ms, elapsed: 0 } : (aio.hold ? { id: "a" + aio.hold.id, label: aio.hold.label, ms: aio.hold.ms, elapsed: aio.hold.elapsed || 0 } : null);
    if (!h || state.isInPip) { circulo.classList.remove("visible"); dibujado = null; return; }
    if (dibujado === h.id) return;
    dibujado = h.id;
    etiquetaCirculo.textContent = h.label;
    // se reinicia la animación (un id nuevo es un mantener nuevo); lo que ya llevaba se descuenta con un retraso negativo
    circulo.classList.remove("visible");
    arco.style.animationDuration = `${h.ms}ms`;
    arco.style.animationDelay = `-${h.elapsed}ms`;
    void circulo.offsetWidth;
    circulo.classList.add("visible");
  };

  // ───── El teclado de esta página: Esc o Retroceso mantenidos salen; P mantenida pasa a imagen en imagen ─────
  const Tiempos = { salir: 800, pip: 600 };
  let temporizador = 0;
  const soltarLocal = () => { window.clearTimeout(temporizador); temporizador = 0; local = null; pintarCirculo(); };
  const empezarLocal = (tecla, label, ms, alActivar, alToque) => {
    if (local) return;
    local = { id: Date.now(), tecla, label, ms, alToque, activada: false };
    pintarCirculo();
    temporizador = window.setTimeout(() => {
      temporizador = 0;
      const l = local;
      if (!l) return;
      l.activada = true;
      circulo.classList.remove("visible"); dibujado = null;
      alActivar();
    }, ms);
  };
  // un toque de Esc o Retroceso nunca saca de la película: solo cierra el menú rápido o el panel abierto
  const cerrarPanel = () => {
    if (abierto) { if (editando) { editando = null; pintar(); } else cerrar(); return; }
    if (activeModal) { try { closePlayerModal(true); } catch (_) {} }
  };
  const textoEscrito = t => !!(t && t.closest && t.closest("input, textarea, select, [contenteditable='true']"));
  window.addEventListener("keydown", e => {
    const esc = e.code === "Escape", atras = e.code === "Backspace", pip = e.code === "KeyP";
    if (!esc && !atras && !pip) return;
    if (e.ctrlKey || e.metaKey || e.altKey) return;
    if (textoEscrito(e.target) && !esc) return;
    e.preventDefault();
    e.stopImmediatePropagation();
    if (e.repeat) return;
    if (state.isInPip) {
      // en la ventanita: Esc o P la devuelven a la ventana principal; Retroceso no hace nada
      if (esc || pip) enviar("pictureInPicture", 0);
      return;
    }
    if (pip) { if (aio.pip) empezarLocal(e.code, "Imagen en imagen", Tiempos.pip, () => enviar("pictureInPicture", 0)); return; }
    empezarLocal(e.code, "Salir de la película", Tiempos.salir, () => enviar("back"), cerrarPanel);
  }, true);
  window.addEventListener("keyup", e => {
    if (!local || local.tecla !== e.code) return;
    const l = local;
    e.preventDefault();
    e.stopImmediatePropagation();
    soltarLocal();
    if (!l.activada && l.alToque) l.alToque();
  }, true);
  window.addEventListener("blur", () => { if (local && !local.activada) soltarLocal(); });

  // ───── Insignia de 60 FPS ─────
  const insignia = document.createElement("div");
  insignia.className = "aio-ls";
  root.append(insignia);

  // ───── Menú rápido ─────
  const menu = document.createElement("div");
  menu.className = "aio-menu";
  menu.innerHTML = `
    <div class="fila entre"><div class="col"><span class="hora" data-r="hora">0:00</span><span class="sm" style="color:#E6E9F0" data-r="fecha"></span></div><span class="sm" style="color:#C9D0DD" data-r="bateria"></span></div>
    <div class="col viendo">
      <div class="fila" style="gap:10px"><div class="poster" data-r="poster"></div><div class="col"><span class="sm verde">Viendo ahora · Cine</span><span style="font-weight:700" data-r="titulo"></span><span class="sm mut" data-r="avance"></span></div></div>
      <div class="fila" style="gap:8px"><button class="btn principal" data-i="volver">Volver a la película</button><button class="btn salir" data-i="salir">Salir del reproductor</button></div>
    </div>
    <span class="seccion">Cine</span>
    <div class="rejilla" data-f="1"></div>
    <div class="rejilla" data-f="2"></div>
    <span class="seccion">General</span>
    <div class="rejilla" data-f="3"></div>
    <div class="fila energia" data-r="energia"><button class="btn" data-i="suspender">Suspender</button><button class="btn" data-i="reiniciar">Reiniciar</button><button class="btn" data-i="apagar">Apagar</button><button class="btn" data-i="cancelar">Cancelar</button></div>
    <div class="col info"><span class="sm" style="font-weight:700">60 FPS con Lossless Scaling</span><span class="sm" style="color:#C9D0DD" data-r="info">AIO solo envía tu atajo de Lossless Scaling; el perfil y el factor se ponen allá. Mientras ves este menú el efecto se pausa y vuelve al cerrarlo.</span></div>
    <div class="pie"><span>${kbd("A")}Activar / desactivar</span><span>${kbd("B")}Cerrar</span></div>`;
  root.append(menu);
  const r = n => menu.querySelector(`[data-r="${n}"]`);
  const opcion = (fila, id, nombre, icono) => {
    const caja = document.createElement("div");
    caja.className = "op";
    caja.innerHTML = `<button type="button" data-i="${id}" aria-label="${nombre}">${svg(icono)}</button><span class="nombre">${nombre}</span>`;
    menu.querySelector(`[data-f="${fila}"]`).append(caja);
    return caja;
  };
  opcion(1, "ls", "60 FPS (LS)", Iconos.rayo).insertAdjacentHTML("beforeend", '<span class="estado" data-r="lsEstado"></span>');
  opcion(1, "subs", "Subtítulos", Iconos.subs);
  opcion(1, "audio", "Audio", Iconos.audio);
  opcion(1, "fuentes", "Fuentes", Iconos.enlace);
  opcion(2, "episodios", "Episodios", Iconos.lista);
  opcion(2, "velocidad", "Velocidad", Iconos.velocidad);
  opcion(2, "saltar", "Saltar intro auto", Iconos.saltar);
  opcion(2, "ajustes", "Ajustes de Cine", Iconos.engrane);
  opcion(3, "volumen", "Volumen", Iconos.audio);
  opcion(3, "brillo", "Brillo", Iconos.brillo);
  opcion(3, "captura", "Captura", Iconos.camara);
  opcion(3, "energia", "Energía", Iconos.energia);

  // la rejilla del enfoque: [fila][columna]
  let Filas = [["volver", "salir"], ["ls", "subs", "audio", "fuentes"], ["episodios", "velocidad", "saltar", "ajustes"], ["volumen", "brillo", "captura", "energia"]];
  const FilaEnergia = ["suspender", "reiniciar", "apagar", "cancelar"];
  let fila = 1, col = 0, abierto = false, editando = null, conEnergia = false;
  const filas = () => conEnergia ? [...Filas, FilaEnergia] : Filas;
  const el = id => menu.querySelector(`[data-i="${id}"]`);

  let aio = {};
  const nombreOp = (id, t) => { const n = el(id)?.parentElement?.querySelector(".nombre"); if (n) n.textContent = t; };

  const pintar = () => {
    menu.querySelectorAll(".foco").forEach(x => x.classList.remove("foco"));
    const f = filas();
    fila = Math.max(0, Math.min(f.length - 1, fila));
    col = Math.max(0, Math.min(f[fila].length - 1, col));
    el(f[fila][col])?.classList.add("foco");
    const ls = aio.ls || {};
    // Configuración › Cine › 60 FPS: la opción se puede quitar del menú
    const conLs = ls.show !== false;
    if (el("ls")) el("ls").parentElement.style.display = conLs ? "" : "none";
    Filas[1] = conLs ? ["ls", "subs", "audio", "fuentes"] : ["subs", "audio", "fuentes"];
    const veces = Number(ls.factor) || 2;
    el("ls")?.classList.toggle("on", !!ls.active);
    el("saltar")?.classList.toggle("on", !!aio.skipIntro);
    const fps = Number(ls.fps) || 0;
    const estado = r("lsEstado");
    if (estado) {
      estado.textContent = !ls.available ? "No disponible" : ls.active ? (fps ? `Activo · ${Math.round(fps * veces)} fps` : "Activo") : "Apagado";
      estado.style.color = ls.active ? "" : "#9AA3B5";
    }
    nombreOp("volumen", `Volumen ${Math.round((Number(state.volumeLevel) || 0) * 100)} %` + (editando === "volumen" ? " ←→" : ""));
    nombreOp("brillo", (aio.brightness != null ? `Brillo ${aio.brightness} %` : "Brillo") + (editando === "brillo" ? " ←→" : ""));
    r("energia").classList.toggle("visible", conEnergia);
    // insignia de arriba
    insignia.classList.toggle("visible", !!ls.active);
    insignia.classList.toggle("pausa", !!ls.paused);
    const fpsTexto = fps ? `${Math.round(fps)} → ${Math.round(fps * veces)} fps` : `×${veces}`;
    insignia.innerHTML = `<i></i><b>60 FPS · Lossless Scaling</b><em>${fpsTexto}${ls.paused ? " · en pausa mientras el menú está abierto" : ""}</em>`;
    // encabezado y «Viendo ahora»
    const ahora = new Date();
    r("hora").textContent = `${ahora.getHours()}:${String(ahora.getMinutes()).padStart(2, "0")}`;
    r("fecha").textContent = ahora.toLocaleDateString("es-MX", { weekday: "long", day: "numeric", month: "long" }).replace(",", "");
    r("bateria").textContent = aio.battery != null ? `Batería ${aio.battery} %` : "";
    const ep = (state.episodeText || "").split("·")[0].trim();
    r("titulo").textContent = [state.title, ep].filter(Boolean).join(" · ");
    const min = ms => { const m = Math.round((ms || 0) / 60000); return m >= 60 ? `${Math.floor(m / 60)} h${m % 60 ? ` ${m % 60} min` : ""}` : `${m} min`; };
    r("avance").textContent = state.durationMs > 0 ? `${min(state.positionMs)} de ${min(state.durationMs)}` : "";
    if (aio.poster) r("poster").style.backgroundImage = `url("${aio.poster}")`;
  };

  const abrir = () => {
    if (abierto) return;
    abierto = true;
    editando = null; conEnergia = false; fila = 1; col = 0;
    menu.classList.add("abierto");
    root.classList.add("aio-menu-abierto");
    enviar("aioMenu", 1);
    pintar();
  };
  const cerrar = () => {
    if (!abierto) return;
    abierto = false;
    editando = null; conEnergia = false;
    menu.classList.remove("abierto");
    root.classList.remove("aio-menu-abierto");
    enviar("aioMenu", 0);
  };
  // abre el modal de Nuvio de ese botón (subtítulos, audio…) tras cerrar el menú
  const botonNuvio = selector => { cerrar(); window.setTimeout(() => root.querySelector(selector)?.click(), 0); };
  const cambiarVolumen = d => {
    const v = Math.max(0, Math.min(1, (Number(state.volumeLevel) || 0) + d));
    state.volumeLevel = v;
    try { syncVolumeControl(); } catch (_) {}
    enviar("volumeChange", v);
  };

  const elegir = id => {
    switch (id) {
      case "volver": cerrar(); break;
      case "salir": cerrar(); enviar("aioExit"); break;
      case "ls": enviar("aioLossless"); break;
      case "subs": botonNuvio('.action[data-command="subtitles"]'); break;
      case "audio": botonNuvio('.action[data-command="audio"]'); break;
      case "fuentes": botonNuvio("#sourcesButton"); break;
      case "episodios": botonNuvio("#episodesButton"); break;
      case "velocidad": botonNuvio('.action[data-command="speed"]'); break;
      case "saltar": enviar("aioSkipIntro"); break;
      case "ajustes": cerrar(); enviar("aioCineSettings"); break;
      case "volumen": case "brillo": editando = editando === id ? null : id; break;
      // la captura sin el menú encima
      case "captura": cerrar(); window.setTimeout(() => enviar("aioCapture"), 350); break;
      case "energia": conEnergia = !conEnergia; if (conEnergia) { fila = 4; col = 3; } break;
      case "suspender": enviar("aioPower", 1); cerrar(); break;
      case "reiniciar": enviar("aioPower", 2); cerrar(); break;
      case "apagar": enviar("aioPower", 3); cerrar(); break;
      case "cancelar": conEnergia = false; fila = 3; col = 3; break;
    }
    if (abierto) pintar();
  };

  const mover = (df, dc) => {
    if (editando && dc !== 0) {
      if (editando === "volumen") cambiarVolumen(dc * 0.05);
      else enviar("aioBrightness", dc * 10);
      pintar();
      return;
    }
    editando = null;
    const f = filas();
    if (df !== 0) {
      const antes = f[fila].length, nueva = Math.max(0, Math.min(f.length - 1, fila + df));
      // de la fila de 2 botones a las de 4 (y al revés) se conserva el lado
      col = Math.round(col * (f[nueva].length - 1) / Math.max(1, antes - 1));
      fila = nueva;
    } else {
      col = Math.max(0, Math.min(f[fila].length - 1, col + dc));
    }
    pintar();
  };

  const ordenar = cmd => {
    switch (cmd) {
      case "abrir": abrir(); break;
      case "cerrar": if (editando) { editando = null; pintar(); } else cerrar(); break;
      // un toque de B: el menú rápido o el panel abierto; nunca sale de la película
      case "panel": cerrarPanel(); break;
      case "arriba": if (abierto) mover(-1, 0); break;
      case "abajo": if (abierto) mover(1, 0); break;
      case "izquierda": if (abierto) mover(0, -1); break;
      case "derecha": if (abierto) mover(0, 1); break;
      case "elegir": if (abierto) elegir(filas()[fila][col]); break;
    }
  };

  // con el ratón
  menu.addEventListener("click", e => {
    e.stopPropagation();
    const b = e.target.closest("[data-i]");
    if (!b) return;
    const id = b.dataset.i;
    filas().forEach((f, i) => { const j = f.indexOf(id); if (j >= 0) { fila = i; col = j; } });
    elegir(id);
  });
  menu.addEventListener("pointerdown", e => e.stopPropagation());

  // con el teclado (cuando la página tiene el foco): Alt + Q abre o cierra; con el menú abierto, flechas y Enter (Esc cierra con un toque)
  window.addEventListener("keydown", e => {
    const altQ = e.altKey && e.code === "KeyQ";
    if (altQ) { e.preventDefault(); e.stopImmediatePropagation(); abierto ? cerrar() : abrir(); return; }
    if (abierto) {
      const mapa = { ArrowUp: "arriba", ArrowDown: "abajo", ArrowLeft: "izquierda", ArrowRight: "derecha", Enter: "elegir", Space: "elegir" };
      const cmd = mapa[e.code];
      e.preventDefault();
      e.stopImmediatePropagation();
      if (cmd) ordenar(cmd);
      return;
    }
    // las pistas de abajo también con el teclado de AIO: X audio, F10 episodios (Esc y Retroceso mantenidos salen: arriba)
    if (e.ctrlKey || e.metaKey || e.altKey) return;
    const t = e.target;
    if (t && t.closest && t.closest("input, textarea, [contenteditable='true']")) return;
    if (e.code === "KeyX") { e.preventDefault(); e.stopImmediatePropagation(); root.querySelector('.action[data-command="audio"]')?.click(); }
    else if (e.code === "F10") { e.preventDefault(); e.stopImmediatePropagation(); root.querySelector("#episodesButton")?.click(); }
  }, true);

  // ───── Lo que manda Kotlin ─────
  let ultimaOrden = -1;
  const original = window.playerControls;
  window.playerControls = siguiente => {
    if (typeof original === "function") original(siguiente);
    const a = siguiente && siguiente.aio;
    if (!a) return;
    aio = a;
    if (a.accent) document.documentElement.style.setProperty("--aio-accent", a.accent);
    const seq = Number(a.seq) || 0;
    if (ultimaOrden < 0) ultimaOrden = a.cmd ? seq - 1 : seq;
    if (seq > ultimaOrden) { ultimaOrden = seq; ordenar(a.cmd); }
    pintarPistas(!!a.pip);
    pintarCirculo();
    pintar();
  };
  const actualizar = window.playerUpdate;
  window.playerUpdate = u => {
    if (typeof actualizar === "function") actualizar(u);
    pos.textContent = reloj(state.positionMs);
    dur.textContent = reloj(state.durationMs);
    if (abierto) pintar();
  };
  window.setInterval(() => { if (abierto) pintar(); }, 15000);
  pintar();
})();
