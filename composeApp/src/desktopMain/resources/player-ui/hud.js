/*
 * Lo que se ve sobre la película: la pantalla de carga, la guía para padres, el título con la barra de avance y los botones
 * redondos, la miniatura al recorrerla, «Termina a las…», saltar la intro, el siguiente episodio, la información al
 * pausar, los avisos de error y los datos técnicos.
 */
const Hud = (() => {
  const { $, raiz, enviar, estado, al, decir, texto, entre, reloj, hora, icono, rueda, sonido, pintar } = AIO;
  const ajustes = () => AIO.aio.ajustes;

  // ───── La estructura (una sola vez; después solo cambian los textos y las posiciones) ─────
  $("controles").innerHTML = `
    <div class="fila-titulo"><div class="titulo"><span class="sub"></span><h1></h1></div><div class="botones" data-grupo="botones"></div></div>
    <div class="barra" data-f="barra"><div class="pista-caja"><div class="pista"><i class="cargado"></i><span class="tramos"></span><i class="visto"></i><span class="tramos vistos"></span><i class="punta"></i></div><i class="origen"></i><i class="aguja"></i></div>
      <div class="tiempos"><span class="va"></span><span class="falta"></span></div>
      <div class="previa"><img alt=""><span class="cargando">${rueda()}</span></div></div>`;
  const q = s => $("controles").querySelector(s);
  const partes = { sub: q(".sub"), titulo: q("h1"), botones: q(".botones"), barra: q(".barra"), caja: q(".pista-caja"), pista: q(".pista"), cargado: q(".cargado"), visto: q(".visto"), punta: q(".punta"), origen: q(".origen"), aguja: q(".aguja"), va: q(".va"), falta: q(".falta"), previa: q(".previa"), foto: q(".previa img") };

  // ───── Mostrar, esconder y enfocar ─────
  const Espera = 5000;
  let visible = false, foco = "barra", relojEsconder = 0, ultimoBoton = null, enPausaVisto = false, relojPausa = 0, breve = false;
  /** Algo encima que no deja que se escondan (lo ponen los paneles). */
  let retenido = false;

  const Botones = {
    pip: { nombre: "Imagen en imagen", icono: "pip", hay: () => !!AIO.aio.pip, hacer: () => enviar("pictureInPicture") },
    episodios: { nombre: "Episodios", icono: "episodios", hay: () => !!estado.showEpisodes, hacer: () => Paneles.abrirEpisodios() },
    fuentes: { nombre: "Fuentes", icono: "fuentes", hay: () => !!estado.showSources, hacer: () => Paneles.abrirFuentes() },
    subtitulos: { nombre: "Subtítulos", icono: "subtitulos", hay: () => true, hacer: () => Paneles.abrirMenu("subtitulos") },
    audio: { nombre: "Audio", icono: "audio", hay: () => true, hacer: () => Paneles.abrirMenu("audio") },
    velocidad: { nombre: "Velocidad", icono: "velocidad", hay: () => true, hacer: () => Paneles.abrirMenu("velocidad") },
    ls: { get nombre() { const l = AIO.aio.lossless || {}; return l.abriendo ? "Abriendo Lossless Scaling…" : l.disponible === "no" ? "Lossless Scaling no está instalado" : l.activo ? "Desactivar Lossless Scaling" : l.disponible === "cerrado" ? "Abrir y activar Lossless Scaling" : "Activar Lossless Scaling"; }, hay: () => !!AIO.aio.lossless, clase: () => { const l = AIO.aio.lossless || {}; return (l.activo ? "prendido" : "apagado") + (l.abriendo ? " abriendo" : l.disponible === "no" ? " no-disponible" : ""); },
      // sin línea: activado; cruzado por la línea: desactivado. Con un dibujo tuyo (Iconos/lossless.png o .svg), ese
      presionado: () => !!(AIO.aio.lossless || {}).activo,
      dibujo: () => {
        const l = AIO.aio.lossless || {}, mio = /^data:image\/(png|svg\+xml);base64,[A-Za-z0-9+/=]+$/.test(l.icono || "") ? `<image href="${l.icono}" x="2" y="2" width="20" height="20"/>` : "";
        if (mio) return l.activo ? `<svg class="ic" viewBox="0 0 24 24" aria-hidden="true">${mio}</svg>` : AIO.tachado(mio);
        return l.activo ? icono("ls") : AIO.iconoTachado("ls");
      }, hacer: () => enviar("aioLossless") },
    cast: { nombre: "Enviar a pantalla", icono: "cast", clase: () => PanelPantallas.fase !== "apagado" ? "activo" : "", hay: () => !!AIO.aio.cast, hacer: () => PanelPantallas.abrir() },
    mas: { nombre: "Ajustes", icono: "mas", hay: () => true, hacer: () => PanelAjustes.abrir() },
  };
  const orden = () => [...ajustes().botones.filter(b => b !== "mas" && Botones[b] && Botones[b].hay()), "mas"];
  const listo = () => estado.durationMs > 0 && !estado.showOpeningOverlay;

  const cursor = () => raiz.classList.toggle("sin-cursor", !visible && !retenido);
  const nivel = () => decir("nivel");
  const pintarFoco = () => {
    partes.barra.classList.toggle("foco", visible && foco === "barra");
    partes.botones.querySelectorAll("button").forEach(b => b.classList.toggle("foco", visible && b.dataset.f === foco));
    $("saltar").classList.toggle("foco", foco === "saltar" && tarjetas.saltar);
    $("siguiente").classList.toggle("foco", foco === "siguiente" && tarjetas.siguiente);
  };
  const enfocar = (f, callado) => { if (f !== foco) { foco = f; if (!callado) sonido.mover(); } if (Botones[f]) ultimoBoton = f; pintarFoco(); agendar(); };

  const mostrar = (f, { breveRato = false } = {}) => {
    if (estado.showOpeningOverlay || estado.isInPip) return;
    quitarPausa();
    if (f) foco = f; else if (!visible) foco = listo() ? "barra" : "mas";
    if (!visible) { visible = true; breve = breveRato; raiz.classList.add("con-controles"); nivel(); avance(); pintarTarjetas(); } else if (!breveRato) breve = false;
    cursor(); pintarFoco(); agendar();
  };
  const esconder = () => {
    window.clearTimeout(relojEsconder);
    if (!visible) return;
    visible = false; breve = false;
    raiz.classList.remove("con-controles");
    cursor(); nivel(); tarjetasAlEsconder(); pintarFoco();
  };
  const agendar = () => {
    window.clearTimeout(relojEsconder);
    window.clearTimeout(relojPausa);
    if (retenido) return;
    if (!estado.isPlaying) { if (visible && listo()) relojPausa = window.setTimeout(verPausa, Espera); return; }
    if (visible) relojEsconder = window.setTimeout(() => { if (!salto.activo && !retenido) esconder(); }, breve ? 1400 : Espera);
  };
  const retener = si => { retenido = si; cursor(); if (si) { window.clearTimeout(relojEsconder); window.clearTimeout(relojPausa); } else agendar(); };

  // ───── Recorrer la película ─────
  // Un toque junta los saltos y va cuando pasa un momento sin tocar; mantenido avanza cada vez más rápido y va al soltar.
  const salto = {
    activo: false, manteniendo: false, arrastrando: false, hasta: null, desde: 0, veces: null, reloj: 0, tic: 0, estaba: false,
    destino() { return this.hasta == null ? posicion() : this.hasta; },
    empezar() { if (this.activo) return; this.activo = true; this.desde = posicion(); this.hasta = this.desde; this.estaba = visible; foto.src = ""; foto.id = -1; },
    sumar(ms) { this.hasta = entre(this.hasta + ms, 0, Math.max(0, estado.durationMs - 1000)); avance(); },
    toque(ms) {
      if (!listo()) return;
      this.empezar();
      this.sumar(ms);
      if (!visible) mostrar("barra", { breveRato: true }); else if (foco !== "barra" && !Botones[foco]) foco = "barra";
      sonido.mover();
      window.clearTimeout(this.reloj);
      this.reloj = window.setTimeout(() => this.ir(), 420);
    },
    mantener(signo) {
      if (!listo()) return;
      this.empezar();
      window.clearTimeout(this.reloj);
      this.manteniendo = true; this.veces = 1;
      if (!visible) mostrar("barra", { breveRato: true });
      enfocar("barra", true);
      const inicio = performance.now(), paso = ajustes().paso * 1000;
      window.clearInterval(this.tic);
      this.tic = window.setInterval(() => {
        const t = (performance.now() - inicio) / 1000;
        const [veces, factor] = !ajustes().mantenerAcelera ? [1, 1] : t < 1.2 ? [1, 1] : t < 2.5 ? [2, 2.5] : t < 4.5 ? [3, 6] : [4, 15];
        this.veces = veces; this.signo = signo;
        this.sumar(signo * paso * factor * 0.1);
        pedirFoto();
      }, 100);
      this.signo = signo;
      pedirFoto(); avance();
    },
    soltar() { if (!this.manteniendo) return; window.clearInterval(this.tic); this.manteniendo = false; this.veces = null; this.ir(); },
    arrastrar(ms) { if (!listo()) return; this.empezar(); this.arrastrando = true; this.hasta = entre(ms, 0, Math.max(0, estado.durationMs - 1000)); pedirFoto(); avance(); },
    ir() {
      if (!this.activo) return;
      const a = Math.round(this.hasta);
      this.activo = false; this.arrastrando = false; this.hasta = null;
      llegar.a = a; llegar.en = performance.now();
      enviar("scrubFinish", a); enviar("aioVistaFin");
      avance(); agendar();
    },
    cancelar() { if (!this.activo) return false; window.clearInterval(this.tic); window.clearTimeout(this.reloj); this.activo = this.manteniendo = this.arrastrando = false; this.veces = null; this.hasta = null; enviar("aioVistaFin"); avance(); agendar(); return true; },
  };
  // mpv tarda en llegar a donde se saltó: mientras, la barra se queda en el destino
  const llegar = { a: null, en: 0 };
  const posicion = () => {
    if (llegar.a != null) { if (Math.abs(estado.positionMs - llegar.a) < 4000 || performance.now() - llegar.en > 4000) llegar.a = null; else return llegar.a; }
    return estado.positionMs;
  };
  const irA = ms => { llegar.a = ms; llegar.en = performance.now(); enviar("scrubFinish", ms); avance(); };

  // la miniatura de la barra
  const foto = { id: -1, src: "", pedidaEn: 0 };
  const pedirFoto = () => {
    if (!ajustes().vistaPrevia || !AIO.aio.miniaturas) return;
    const t = performance.now();
    if (t - foto.pedidaEn < 90) { window.clearTimeout(foto.reloj); foto.reloj = window.setTimeout(pedirFoto, 100); return; }
    if (!salto.activo) return;
    foto.pedidaEn = t;
    enviar("aioVista", Math.round(salto.destino()));
  };
  al("vista", m => { foto.id = Number(m.id); foto.src = m.src; partes.foto.src = m.src; avance(); });
  partes.foto.addEventListener("load", () => { const i = partes.foto; if (i.naturalWidth) partes.previa.style.setProperty("--forma", `${i.naturalWidth}/${i.naturalHeight}`); });

  // ───── La barra ─────
  const Colores = { intro: "#FFD60A", op: "#FFD60A", "mixed-op": "#FFD60A", recap: "#64D2FF", outro: "#0A84FF", ed: "#0A84FF", "mixed-ed": "#0A84FF", credits: "#0A84FF" };
  const capituloEn = ms => { let n = -1; estado.chapters.forEach((c, i) => { if (c.startMs <= ms + 250) n = i; }); return n; };
  const nombreCapitulo = i => { const t = (estado.chapters[i].title || "").trim(); return !t || /^(chapter|cap[ií]tulo)\s*0*\d+$/i.test(t) || /^\d{1,2}[:.]\d{2}/.test(t) ? `Capítulo ${i + 1}` : t; };
  let forma = "";
  const pintarForma = () => {
    const d = estado.durationMs, seg = ajustes().segmentos ? AIO.aio.segmentos || [] : [];
    const clave = JSON.stringify([d, estado.chapters.map(c => c.startMs), seg]);
    if (clave === forma) return;
    forma = clave;
    const cortes = d > 0 && estado.chapters.length > 1 ? estado.chapters.map(c => c.startMs / d).filter(p => p > 0.002 && p < 0.998) : [];
    const m = cortes.length ? `linear-gradient(to right,${cortes.map(p => { const x = (p * 100).toFixed(4); return `#000 calc(${x}% - 1px),transparent calc(${x}% - 1px),transparent calc(${x}% + 1px),#000 calc(${x}% + 1px)`; }).join(",")})` : "none";
    partes.pista.style.webkitMaskImage = m; partes.pista.style.maskImage = m;
    partes.pista.querySelectorAll(".tramos").forEach(t => { t.innerHTML = d > 0 ? seg.filter(s => Colores[s.tipo] && s.hasta > s.desde).map(s => `<i style="left:${s.desde / d * 100}%;width:${(Math.min(s.hasta, d) - s.desde) / d * 100}%;background:${Colores[s.tipo]}"></i>`).join("") : ""; });
  };
  const avance = () => {
    if (!visible && !salto.activo) return;
    const d = estado.durationMs, p = salto.activo ? salto.destino() : posicion(), f = d > 0 ? entre(p / d, 0, 1) : 0;
    const buscando = salto.activo && (salto.manteniendo || !!salto.arrastrando);
    pintarForma();
    partes.caja.style.setProperty("--p", f);
    partes.cargado.style.width = `${d > 0 ? entre(estado.bufferedPositionMs / d, 0, 1) * 100 : 0}%`;
    partes.pista.querySelector(".tramos.vistos").style.clipPath = `inset(0 ${(1 - f) * 100}% 0 0)`;
    partes.barra.classList.toggle("buscando", buscando); partes.barra.classList.toggle("saltando", salto.activo);
    raiz.classList.toggle("buscando", buscando);
    partes.origen.style.left = `${d > 0 ? salto.desde / d * 100 : 0}%`;
    partes.origen.hidden = !buscando || Math.abs(p - salto.desde) / Math.max(d, 1) < 0.002;
    const ic = capituloEn(p), nombre = ic >= 0 && estado.chapterTitleEnabled !== false ? nombreCapitulo(ic) : "";
    let va = reloj(p) + (nombre ? ` · ${nombre.length > 32 ? nombre.slice(0, 31) + "…" : nombre}` : "");
    va = texto(va);
    if (salto.manteniendo) va += `<b class="rapido">${icono("adelante", salto.signo < 0 ? "atras" : "")}</b><b class="veces">${salto.veces}</b>`;
    else if (salto.activo && !salto.arrastrando && salto.hasta !== salto.desde) va += `<b class="suma">${salto.hasta > salto.desde ? "+" : "−"}${reloj(Math.abs(salto.hasta - salto.desde))}</b>`;
    pintar(partes.va, va);
    partes.falta.textContent = d > 0 ? `-${reloj(d - p)}` : "";
    // el tiempo que va camina con la barra
    const ancho = partes.caja.clientWidth, propio = partes.va.offsetWidth, resto = buscando ? 0 : partes.falta.offsetWidth + 12;
    partes.va.style.transform = `translateX(${entre(ancho * f - propio / 2, 0, Math.max(0, ancho - propio - resto))}px)`;
    // la miniatura, encima de la aguja
    const conFoto = buscando && ajustes().vistaPrevia && !!AIO.aio.miniaturas;
    partes.previa.classList.toggle("visible", conFoto);
    if (conFoto) {
      const w = partes.previa.offsetWidth, u = w / 48;
      partes.previa.style.transform = `translateX(${entre(ancho * f - w / 2, 1.6 * u, ancho - w - 1.6 * u)}px)`;
      partes.previa.classList.toggle("vacia", !foto.src);
      partes.previa.classList.toggle("vieja", Math.abs(foto.id - p) > Math.max(8000, d * 0.006));
    }
    verHora();
  };

  // ───── Termina a las… ─────
  const velocidad = () => parseFloat(estado.playbackSpeedLabel) || 1;
  const verHora = () => {
    const h = $("hora"), a = ajustes(), hay = (visible || enPausaVisto) && listo();
    h.classList.toggle("visible", hay);
    if (!hay) return;
    const ahora = new Date(), p = salto.activo ? salto.destino() : posicion(), fin = new Date(ahora.getTime() + Math.max(0, estado.durationMs - p) / velocidad());
    pintar(h, (a.horaActual && !estado.isPlaying ? `<b>${hora(ahora)}</b>` : "") + (a.horaFin ? `<span>Termina a las ${hora(fin)}</span>` : ""));
  };
  window.setInterval(verHora, 1000);

  // ───── El título y los botones ─────
  const pintarTitulo = () => {
    const ep = (estado.episodeText || "").split(" · ").join(" • ");
    partes.titulo.textContent = estado.title || "";
    partes.sub.textContent = ep; partes.sub.hidden = !ep;
    const l = orden();
    if (pintar(partes.botones, l.map(b => `<button type="button" tabindex="-1" data-f="${b}" class="${(Botones[b].clase || (() => ""))()}" title="${Botones[b].nombre}" aria-label="${Botones[b].nombre}"${Botones[b].presionado ? ` aria-pressed="${Botones[b].presionado()}"` : ""}>${Botones[b].dibujo ? Botones[b].dibujo() : icono(Botones[b].icono)}</button>`).join("")) && Botones[foco] && !l.includes(foco)) foco = "barra";
    pintarFoco();
  };

  // ───── La pantalla de carga ─────
  let cargaDesde = 0, relojCarga = 0;
  const pintarCarga = () => {
    const c = $("carga"), hay = !!estado.showOpeningOverlay && !estado.playbackErrorMessage;
    if (hay && !cargaDesde) {
      cargaDesde = performance.now();
      const nombre = `<h1>${texto(estado.openingTitle || estado.title)}</h1>`;
      c.innerHTML = `${estado.openingArtwork ? `<img class="arte" alt="" src="${texto(estado.openingArtwork)}">` : ""}<div class="velo"></div><div class="centro">${estado.openingLogo ? `<img class="logo" alt="" src="${texto(estado.openingLogo)}">` : nombre}<p></p><span class="crono">${icono("reloj")}<b></b></span><span class="linea"><i></i></span></div>`;
      const arte = c.querySelector(".arte"), logo = c.querySelector(".logo");
      if (arte) arte.addEventListener("load", () => arte.classList.add("lista"));
      if (logo) logo.addEventListener("error", () => { logo.outerHTML = nombre; });
      window.clearInterval(relojCarga);
      relojCarga = window.setInterval(() => { const b = c.querySelector(".crono b"); if (b) b.textContent = `${((performance.now() - cargaDesde) / 1000).toFixed(1)}s`; }, 50);
      esconder();
    }
    c.classList.toggle("visible", hay);
    if (!hay) { if (cargaDesde) { cargaDesde = 0; window.clearInterval(relojCarga); window.setTimeout(() => { if (!cargaDesde) c.innerHTML = ""; }, 600); mostrar("barra"); } return; }
    c.classList.toggle("sin-estado", !ajustes().estadoCarga);
    c.querySelector("p").textContent = estado.isLoadingAddonSubtitles ? "Buscando subtítulos…" : estado.openingMessage || "Preparando la película…";
    const avanceCarga = Number(estado.openingProgress), linea = c.querySelector(".linea");
    linea.hidden = !(avanceCarga > 0);
    if (avanceCarga > 0) linea.firstChild.style.width = `${entre(avanceCarga, 0, 1) * 100}%`;
  };

  // ───── La guía para padres: la línea crece, los renglones entran uno por uno y después se van ─────
  let padresVista = "";
  const Graves = { severe: "Severo", moderate: "Moderado", mild: "Leve", severo: "Severo", moderado: "Moderado", leve: "Leve" };
  const verPadres = async () => {
    const l = estado.parentalWarnings || [], clave = JSON.stringify([estado.title, estado.episodeText, l]);
    if (!estado.showParentalGuide || !l.length || estado.showOpeningOverlay || clave === padresVista) return;
    padresVista = clave;
    const p = $("padres"), espera = ms => new Promise(r => window.setTimeout(r, ms));
    p.innerHTML = `<i class="raya"></i><div>${l.map(w => `<p><b>${texto(w.label)}</b><u>·</u><span>${texto(Graves[String(w.severity).toLowerCase()] || w.severity)}</span></p>`).join("")}</div>`;
    const filas = [...p.querySelectorAll("p")], raya = p.querySelector(".raya");
    p.classList.add("visible");
    await espera(300); raya.classList.add("crecida"); await espera(400);
    for (const f of filas) { await espera(80); f.classList.add("visible"); await espera(200); }
    await espera(5000);
    for (const f of filas.reverse()) { await espera(60); f.classList.remove("visible"); await espera(150); }
    raya.classList.remove("crecida"); await espera(500); p.classList.remove("visible"); await espera(250);
    p.innerHTML = "";
    enviar("parentalGuideComplete");
  };

  // ───── Saltar la opening y el siguiente episodio ─────
  const tarjetas = { saltar: false, siguiente: false };
  let saltarQuitada = "", relojSaltar = 0;
  const claveSaltar = () => `${estado.title}|${estado.episodeText}|${estado.skipPromptStartMs}`;
  const pintarTarjetas = () => {
    const haySaltar = !!estado.skipPromptVisible && !estado.isInPip && !estado.showOpeningOverlay && (visible || saltarQuitada !== claveSaltar());
    const s = $("saltar");
    if (haySaltar) pintar(s, `<span class="circulo">${icono("alFinal")}</span><span><b>${texto(estado.skipPromptLabel || "Saltar")}</b><em>Termina en ${reloj(Math.max(0, estado.skipPromptEndMs - estado.positionMs))}</em></span>`);
    if (haySaltar && !tarjetas.saltar && !visible) {
      // aparece ya enfocada: A la salta. A los 8 s se quita sola (con los controles a la vista sigue estando)
      foco = "saltar"; const c = claveSaltar();
      window.clearTimeout(relojSaltar);
      relojSaltar = window.setTimeout(() => { if (!visible && claveSaltar() === c) { saltarQuitada = c; pintarTarjetas(); } }, 8000);
    }
    tarjetas.saltar = haySaltar; s.classList.toggle("visible", haySaltar);
    const haySig = !!estado.nextEpisodeVisible && !estado.isInPip, n = $("siguiente"), sigues = !!estado.nextEpisodeExitLabel;
    if (haySig) {
      pintar(n, `<span class="mini">${estado.nextEpisodeThumbnail ? `<img alt="" src="${texto(estado.nextEpisodeThumbnail)}"${estado.nextEpisodeThumbnailBlurred ? ' class="borrosa"' : ""}>` : icono("reproducir")}</span><span class="textos"><em>${texto(estado.nextEpisodeHeaderLabel || "Siguiente episodio")}</em><b>${texto(estado.nextEpisodeTitle)}</b>${estado.nextEpisodeStatus ? `<u>${texto(estado.nextEpisodeStatus)}</u>` : ""}</span><span class="ver">${icono(estado.nextEpisodePlayable ? "reproducir" : "calendario")}${estado.nextEpisodePlayable ? (sigues ? "Seguir" : "Reproducir") : "Aún no"}</span>${sigues ? `<span class="nota">B · ${texto(estado.nextEpisodeExitLabel)}</span>` : ""}`);
      if (!tarjetas.siguiente && !visible) foco = "siguiente";
    }
    tarjetas.siguiente = haySig; n.classList.toggle("visible", haySig);
    if ((foco === "saltar" && !haySaltar) || (foco === "siguiente" && !haySig)) foco = "barra";
    pintarFoco();
  };
  const tarjetasAlEsconder = () => { if (tarjetas.siguiente) foco = "siguiente"; else if (tarjetas.saltar && saltarQuitada !== claveSaltar()) foco = "saltar"; else { foco = "barra"; pintarTarjetas(); } };
  const elegirSaltar = () => { sonido.elegir(); saltarQuitada = claveSaltar(); enviar("skipInterval"); pintarTarjetas(); };
  const elegirSiguiente = () => { sonido.elegir(); enviar("playNextEpisode"); };

  // ───── En pausa: qué estás viendo ─────
  const verPausa = () => {
    if (estado.isPlaying || !estado.pauseOverlayEnabled || retenido || estado.isInPip) return;
    enPausaVisto = true;
    const logo = estado.pauseOverlayLogo || estado.openingLogo;
    pintar($("enPausa"), `<div class="velo"></div><div class="caja"><em>Estás viendo</em>${logo ? `<img alt="" src="${texto(logo)}">` : `<h1>${texto(estado.title)}</h1>`}<b>${texto([estado.pauseOverlayEpisodeInfo, estado.pauseOverlayEpisodeTitle].filter(x => x && x !== estado.title).join(" • "))}</b><p>${texto(estado.pauseOverlayDescription)}</p></div>`);
    raiz.classList.add("viendo-pausa"); esconder(); verHora();
  };
  const quitarPausa = () => { if (!enPausaVisto) return; enPausaVisto = false; raiz.classList.remove("viendo-pausa"); verHora(); };

  // ───── Si algo falla ─────
  let focoFallo = null;
  const pintarFallo = () => {
    const f = $("fallo"), hay = !!estado.playbackErrorMessage;
    if (hay && pintar(f, `<div class="caja"><h1>No se pudo reproducir</h1><p>${texto(estado.playbackErrorMessage)}</p><div class="acciones" data-grupo="fallo">${estado.showSources ? '<button type="button" tabindex="-1" class="boton" data-f="otra">Elegir otra fuente</button>' : ""}<button type="button" tabindex="-1" class="boton" data-f="salir">Salir</button></div></div>`)) {
      focoFallo = new AIO.Enfoque(f); focoFallo.repintar();
    }
    f.classList.toggle("visible", hay);
  };
  const elegirFallo = clave => { sonido.elegir(); if (clave === "otra") Paneles.abrirFuentes(); else enviar("back"); };
  $("fallo").addEventListener("click", e => { const b = e.target.closest("[data-f]"); if (b) elegirFallo(b.dataset.f); });

  // ───── Los datos técnicos encima del video ─────
  let info = null, pidiendo = false;
  const quienPideInfo = new Set();
  const pedirInfo = (quien, si) => { si ? quienPideInfo.add(quien) : quienPideInfo.delete(quien); if ((quienPideInfo.size > 0) !== pidiendo) { pidiendo = !pidiendo; enviar("aioInfo", pidiendo ? 1 : 0); } };
  al("info", m => { info = m; decir("infoNueva"); if (ajustes().datosEncima) pintar($("datos"), [["Motor", m.motor], ["Video", m.video], ["Audio", m.audio]].map(([t, l]) => `<h2>${t}</h2>${l.map(([a, b]) => `<p><span>${texto(a)}</span><b>${texto(b)}</b></p>`).join("")}`).join("")); });

  // ───── La espera (se quedó sin datos) ─────
  let relojEspera = 0;
  $("espera").innerHTML = rueda();
  const verEspera = () => {
    const hay = estado.isLoading && !estado.showOpeningOverlay && !estado.playbackErrorMessage;
    if (hay && !relojEspera) relojEspera = window.setTimeout(() => $("espera").classList.add("visible"), 450);
    if (!hay) { window.clearTimeout(relojEspera); relojEspera = 0; $("espera").classList.remove("visible"); }
  };

  let sonaba = null;
  al("controles", () => { pintarTitulo(); pintarCarga(); verPadres(); pintarTarjetas(); pintarFallo(); verEspera(); avance(); $("datos").classList.toggle("visible", ajustes().datosEncima && !estado.isInPip); pedirInfo("datos", ajustes().datosEncima); });
  al("avance", () => {
    if (sonaba !== estado.isPlaying) { sonaba = estado.isPlaying; if (sonaba) quitarPausa(); else if (!estado.showOpeningOverlay && listo() && !visible && !retenido) mostrar("barra"); agendar(); verHora(); }
    verEspera(); avance();
    if (tarjetas.saltar) pintarTarjetas();
  });
  cursor();

  return {
    Botones, get visible() { return visible; }, get foco() { return foco; }, get enPausa() { return enPausaVisto; }, get retenido() { return retenido; }, get info() { return info; }, get ultimoBoton() { return ultimoBoton && orden().includes(ultimoBoton) ? ultimoBoton : orden()[0]; },
    get focoFallo() { return focoFallo; }, partes, salto, tarjetas, orden, listo, mostrar, esconder, agendar, retener, enfocar, posicion, irA, avance, velocidad, capituloEn, nombreCapitulo,
    elegirSaltar, elegirSiguiente, elegirFallo, quitarPausa, pedirInfo, quitarSaltar() { saltarQuitada = claveSaltar(); pintarTarjetas(); },
  };
})();
