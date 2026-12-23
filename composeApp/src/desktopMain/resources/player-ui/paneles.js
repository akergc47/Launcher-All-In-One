/*
 * Los paneles que se abren desde los botones: los menús flotantes de vidrio (Subtítulos, Audio y Velocidad), que crecen
 * desde la esquina de su botón, y los de la derecha (Fuentes, Episodios y Audio de otra fuente). La película sigue detrás.
 */
const Paneles = (() => {
  const { $, enviar, enviarTexto, estado, al, texto, idioma, icono, rueda, sonido, vidrio, Enfoque, pintar, avisar } = AIO;
  const aio = () => AIO.aio;

  // ═════════════ Los menús flotantes ═════════════
  const flotante = $("flotante");
  let menu = null; // { boton, pila: [{ pagina, dato, desde }] }
  let foco = null;

  const fila = (id, titulo, o = {}) => ({ id, titulo, ...o });
  const raya = { raya: true }, seccion = (t, junto) => ({ seccion: t, junto });

  // ───── Subtítulos ─────
  const deIdioma = k => estado.subtitleOptionItems.filter(o => o.languageKey === k);
  const nombreIdioma = i => idioma(i.key) || i.label || "Idioma desconocido";
  const elegirSubtitulo = o => { sinSubtitulosAntes = null; if (!o) enviar("selectBuiltInSubtitleTrack", -1); else enviar(o.kind === "builtIn" ? "selectBuiltInSubtitleTrack" : "selectAddonSubtitle", o.index); };
  let sinSubtitulosAntes = null;
  const esSecundario = o => { const s = aio().secundario; return !!s && (o.kind === "builtIn" ? s.interno && s.titulo === o.title && s.idioma !== undefined && deIdioma(o.languageKey).some(x => x === o) && (s.idioma === o.languageKey || idioma(s.idioma) === idioma(o.languageKey)) : s.url && s.url === o.url); };
  const elegirSecundario = o => { if (!o) enviarTexto("aioSecundario", "no"); else enviarTexto("aioSecundario", o.kind === "builtIn" ? "interno" : "externo", o.index); };
  const Sincronia = {
    in_progress: ["Sincronizando…", "recargar"], synced: ["Sincronizado solo", "palomita"], not_needed: ["Ya va a tiempo", "palomita"], no_fit: ["No coincide con el video", "reloj"], no_reference: ["Sin referencia para sincronizar", "reloj"], failed: ["No se pudo sincronizar solo", "reloj"],
  };
  const estadoSincronia = () => { const k = String(estado.subtitleSyncState || ""); return Sincronia[k] || (k ? ["Sincronía automática", "reloj"] : null); };
  const detalle = o => [o.metadata, o.formatBadge].filter(Boolean).join(" · ");
  const opciones = (lista, elegida, elegir) => {
    const dentro = lista.filter(o => o.kind === "builtIn"), fuera = lista.filter(o => o.kind !== "builtIn"), dos = dentro.length && fuera.length, f = [];
    if (dentro.length) { if (dos) f.push(seccion("Integrados", true)); dentro.forEach(o => f.push(fila(`o:${o.id}`, o.title, { sub: detalle(o), elegida: elegida(o), cierra: true, hacer: () => elegir(o) }))); }
    if (fuera.length) { if (dos) f.push(raya, seccion("Subtítulos externos")); fuera.forEach(o => f.push(fila(`o:${o.id}`, o.sourceLabel, { sub: [o.title, detalle(o)].filter(Boolean).join(" · "), elegida: elegida(o), cierra: true, hacer: () => elegir(o) }))); }
    return f;
  };
  const nombreEstilo = () => (aio().estilos.find(e => e.id === aio().estilo) || {}).nombre || "Personalizado";
  const nombreSecundario = () => { const s = aio().secundario; return s ? idioma(s.idioma) || s.titulo || "Encendido" : "Apagado"; };
  const Lugares = ["Arriba de la pantalla", "Encima del principal"];

  // ───── Audio y velocidad ─────
  const pistas = () => estado.audioTracks;
  const datosPista = p => {
    const l = String(p.label || ""), par = l.match(/^(.*?)\s*\(([^()]*)\)\s*$/), codec = String(p.codec || "").toLowerCase();
    const base = (par ? par[1] : l).trim(), lengua = idioma(p.language), extra = (par ? par[2] : "").split(",").map(s => s.trim()).filter(Boolean);
    const propio = base && base.toLowerCase() !== String(p.language || "").toLowerCase() && !/^track \d+$/i.test(base) ? base : "";
    return { lengua, propio, codec, titulo: `${propio || lengua || (p.language || "Pista").toUpperCase()}${codec ? ` (${codec})` : ""}`, corto: `${(p.language || "pista").toUpperCase()}${codec ? ` (${codec})` : ""}`, detalle: [extra.find(e => /[a-z]{2}/i.test(e) && !/^(mono|stereo)$/i.test(e)), extra.find(e => /^\d|mono|stereo/i.test(e))].filter(Boolean).map(e => e.replace(/^stereo$/i, "Estéreo")).join(" | ") };
  };
  const elegirPista = p => { sonido.elegir(); enviar("selectAudioTrack", Number(p.id) || p.index); };
  const Dialogos = ["Apagado", "Realzar", "Realzar más"];
  const Velocidades = [0.25, 0.5, 1, 1.25, 1.5, 2];
  const nombreVelocidad = v => `${v}x${v === 1 ? " (normal)" : ""}`;
  const ponerVelocidad = v => { enviar("setPlaybackSpeed", v); estado.playbackSpeedLabel = `${v}x`; avisar(`Velocidad ${v}x`); };
  const textoAudioFuente = () => { const a = aio().audioFuente; return !a ? "" : a.estado === "buscando" ? `Abriendo ${a.nombre}…` : a.nombre; };

  // solo salen tus idiomas (Configuración › Cine); esto los enseña todos hasta cerrar la película
  const alternarIdiomas = () => { aio().todosLosIdiomas = !aio().todosLosIdiomas; enviar("aioTodosIdiomas", aio().todosLosIdiomas ? 1 : 0); };
  const tituloIdiomas = () => aio().todosLosIdiomas ? "Mostrar solo mis idiomas" : "Mostrar todos los idiomas";
  const filaIdiomas = () => fila("todos", tituloIdiomas(), { icono: aio().todosLosIdiomas ? "menos" : "mas2", hacer: alternarIdiomas });

  const Paginas = {
    subtitulos: () => {
      const f = [], s = estadoSincronia(), hayExterno = !!estado.hasSelectedAddonSubtitle;
      if (s && hayExterno) f.push(fila("sincronia", s[0], { icono: s[1], apagada: true }));
      f.push(fila("sincronizar", "Sincronizar con lo que se oye", { icono: "onda", apagada: !hayExterno, sub: hayExterno ? "Eliges la línea que estás oyendo" : "Solo con un subtítulo externo", hacer: () => { cerrarMenu(false); PanelInferior.abrir("sincronizar"); } }));
      f.push(fila("estilo", "Estilo de subtítulos", { icono: "letra", sub: nombreEstilo(), flecha: true, hacer: () => entrar("estilos", null, "estilo") }));
      f.push(fila("secundario", "Subtítulo secundario", { icono: "subtitulos", sub: nombreSecundario(), flecha: true, hacer: () => entrar("secundario", null, "secundario") }), raya);
      f.push(fila("ninguno", "Ninguno", { elegida: !estado.subtitleOptionItems.some(o => o.isSelected), cierra: true, hacer: () => elegirSubtitulo(null) }));
      for (const i of estado.subtitleLanguageItems) {
        if (i.key === "__off__") continue;
        const o = deIdioma(i.key).find(x => x.isSelected), nombre = nombreIdioma(i);
        f.push(fila(`i:${i.key}`, nombre, { sub: o ? (o.title && o.title.toLowerCase() !== nombre.toLowerCase() ? o.title : o.sourceLabel) : "", elegida: !!o, flecha: true, hacer: () => entrar("idioma", i, `i:${i.key}`) }));
      }
      f.push(raya, filaIdiomas());
      if (estado.isLoadingAddonSubtitles) f.push(fila("buscando", "Buscando más subtítulos…", { icono: "recargar", apagada: true }));
      return { titulo: "Subtítulos", filas: f, foco: "ninguno" };
    },
    idioma: i => ({ titulo: nombreIdioma(i), filas: opciones(deIdioma(i.key), o => o.isSelected, elegirSubtitulo) }),
    estilos: () => ({ titulo: "Estilo de subtítulos", filas: aio().estilos.map(e => fila(`e:${e.id}`, e.nombre, { elegida: e.id === aio().estilo, cierra: true, hacer: () => enviarTexto("aioEstilo", e.id) })) }),
    secundario: () => {
      const s = aio().secundario;
      const f = [fila("lugar", "Posición", { icono: "mover", sub: Lugares[aio().lugarSecundario || 0], hacer: () => enviar("aioSecundarioLugar", aio().lugarSecundario ? 0 : 1) }), raya, fila("sec-no", "Ninguno", { elegida: !s, cierra: true, hacer: () => elegirSecundario(null) })];
      for (const i of estado.subtitleLanguageItems) if (i.key !== "__off__") { const es = deIdioma(i.key).some(esSecundario); f.push(fila(`s:${i.key}`, nombreIdioma(i), { elegida: es, sub: es ? s.titulo : "", flecha: true, hacer: () => entrar("idiomaSecundario", i, `s:${i.key}`) })); }
      f.push(raya, filaIdiomas());
      return { titulo: "Subtítulo secundario", filas: f, foco: "sec-no" };
    },
    idiomaSecundario: i => ({ titulo: nombreIdioma(i), filas: opciones(deIdioma(i.key), esSecundario, elegirSecundario) }),
    audio: () => {
      const a = aio(), otra = a.audioFuente, f = [
        fila("dialogo", "Realzar el diálogo", { icono: "onda", sub: Dialogos[a.dialogo || 0], flecha: true, hacer: () => entrar("dialogo", null, "dialogo") }),
        fila("suave", "Reducir los sonidos fuertes", { elegida: !!a.suave, icono: "bocina", cierra: true, hacer: () => enviar("aioSuave", a.suave ? 0 : 1) }), raya];
      if (estado.showSources) f.push(fila("otra", otra ? "Cambiar el audio de otra fuente…" : "Audio de otra fuente…", { icono: "ondaMas", sub: textoAudioFuente(), apagada: !!otra && otra.estado === "buscando", hacer: () => { cerrarMenu(false); abrirFuentes("audio"); } }));
      if (otra && otra.estado === "activo") f.push(fila("quitar", "Quitar el audio de otra fuente", { icono: "equis", cierra: true, hacer: () => enviar("aioAudioFuenteQuitar") }));
      if (pistas().length) { if (estado.showSources) f.push(raya); f.push(seccion("Pistas de audio")); pistas().forEach(p => f.push(fila(`p:${p.id}`, datosPista(p).titulo, { elegida: p.selected, cierra: true, hacer: () => elegirPista(p) }))); }
      const suena = pistas().find(p => p.selected);
      return { titulo: "Audio", filas: f, foco: suena ? `p:${suena.id}` : "dialogo" };
    },
    dialogo: () => ({ titulo: "Realzar el diálogo", filas: Dialogos.map((d, i) => fila(`d:${i}`, d, { elegida: (aio().dialogo || 0) === i, hacer: () => enviar("aioDialogo", i) })) }),
    velocidad: () => ({ titulo: "Velocidad de reproducción", filas: Velocidades.map(v => fila(`v:${v}`, nombreVelocidad(v), { elegida: Math.abs(Hud.velocidad() - v) < 0.01, cierra: true, hacer: () => ponerVelocidad(v) })) }),
  };

  const pagina = () => { const p = menu.pila[menu.pila.length - 1]; return Paginas[p.pagina](p.dato); };
  let filas = {};
  const pintarMenu = (foc, nueva) => {
    const p = pagina();
    filas = {};
    const html = `<h2>${texto(p.titulo)}</h2><div class="lista" data-grupo="menu">${p.filas.map(f => {
      if (f.raya) return '<hr>';
      if (f.seccion) return `<h3${f.junto ? ' class="junto"' : ""}>${texto(f.seccion)}</h3>`;
      filas[f.id] = f;
      const ic = f.elegida ? "palomita" : f.icono;
      return `<button type="button" tabindex="-1" data-f="${texto(f.id)}" class="${f.sub ? "dos " : ""}${f.elegida ? "elegida" : ""}"${f.apagada ? " disabled" : ""}><i class="pildora"></i><span class="dentro">${ic ? icono(ic) : ""}<span class="t"><b>${texto(f.titulo)}</b>${f.sub ? `<em>${texto(f.sub)}</em>` : ""}</span>${f.flecha ? icono("derecha", "flecha") : ""}</span></button>`;
    }).join("")}</div>`;
    const caja = flotante.querySelector(".cuerpo"), arriba = caja.querySelector(".lista") ? caja.querySelector(".lista").scrollTop : 0;
    const cambio = pintar(caja, html);
    if (nueva) { foco.clave = null; foco.poner(foco.todos().find(e => e.dataset.f === (foc || p.foco)) || caja.querySelector(".elegida:not([disabled])") || foco.todos()[0], { callado: true, sinDeslizar: true }); } else if (cambio) { caja.querySelector(".lista").scrollTop = arriba; foco.repintar(p.foco); }
    orilla();
  };
  // la orilla de la lista se desvanece solo por donde sigue
  const orilla = () => { const l = flotante.querySelector(".lista"); if (l) { l.classList.toggle("arriba", l.scrollTop > 2); l.classList.toggle("abajo", l.scrollTop + l.clientHeight < l.scrollHeight - 2); } };
  const colocar = () => {
    const b = Hud.partes.botones.querySelector(`[data-f="${menu.boton}"]`) || Hud.partes.botones.querySelector('[data-f="mas"]');
    // la caja del botón sin su agrandado
    let x = 0, y = 0; for (let e = b; e && e !== AIO.raiz; e = e.offsetParent) { x += e.offsetLeft; y += e.offsetTop; }
    const u = parseFloat(getComputedStyle(document.documentElement).fontSize) / 10, W = AIO.raiz.clientWidth;
    const alto = Math.min(560 * u, Math.max(140 * u, y - 20.5 * u - 40 * u)), derecha = Math.min(W - 80 * u, Math.max(x + b.offsetWidth, 80 * u + 450 * u));
    flotante.style.right = `${W - derecha}px`; flotante.style.bottom = `${AIO.raiz.clientHeight - (y - 20.5 * u)}px`; flotante.style.maxHeight = `${alto}px`;
  };
  const entrar = (p, dato, desde) => { menu.pila.push({ pagina: p, dato, desde }); pintarMenu(null, true); vidrio.alinear(flotante); };

  const abrirMenu = cual => {
    if (menu && menu.pila[0].pagina === cual) { cerrarMenu(); return; }
    if (!Hud.listo()) return;
    cerrarLateral(false);
    Hud.mostrar(cual);
    const id = Hud.orden().includes(cual) ? cual : "mas";
    Hud.enfocar(id, true); Hud.retener(true);
    const ya = !!menu;
    menu = { boton: id, pila: [{ pagina: cual }] };
    Hud.partes.botones.querySelectorAll("button").forEach(b => b.classList.toggle("abierto", b.dataset.f === id));
    flotante.innerHTML = '<div class="cuerpo"></div>';
    foco = new Enfoque(flotante, { alEnfocar: () => window.requestAnimationFrame(orilla) });
    colocar();
    pintarMenu(null, true);
    flotante.querySelector(".lista").addEventListener("scroll", orilla);
    flotante.classList.remove("cerrando");
    vidrio.abrir(flotante);
    if (!ya) { flotante.classList.remove("abierto"); void flotante.offsetWidth; }
    flotante.classList.add("abierto");
    sonido.elegir();
  };
  const cerrarMenu = (conFoco = true) => {
    if (!menu) return;
    const id = menu.boton;
    menu = null;
    flotante.classList.add("cerrando"); flotante.classList.remove("abierto");
    vidrio.cerrar(flotante);
    Hud.partes.botones.querySelectorAll(".abierto").forEach(b => b.classList.remove("abierto"));
    Hud.retener(false);
    if (conFoco) Hud.mostrar(id);
  };
  const elegirFila = id => { const f = filas[id]; if (!f || f.apagada) return; if (f.hacer) f.hacer(); if (f.cierra) { sonido.elegir(); cerrarMenu(); } else if (menu && !f.flecha) sonido.elegir(); else if (menu) sonido.mover(); };
  const atrasMenu = () => { sonido.atras(); if (menu.pila.length > 1) { const p = menu.pila.pop(); pintarMenu(p.desde, true); } else cerrarMenu(); };
  flotante.addEventListener("click", e => { const b = e.target.closest("[data-f]"); if (b && menu) { foco.poner(b, { callado: true, raton: true }); elegirFila(b.dataset.f); } });
  flotante.addEventListener("pointermove", e => { const b = e.target.closest("[data-f]"); if (b && menu && !b.disabled) foco.poner(b, { raton: true }); });

  // ═════════════ Los paneles de la derecha ═════════════
  const lateral = $("lateral");
  let panel = null; // { que: "fuentes" | "audio" | "episodios", filtro, limite, orden, focoLateral }
  let focoLat = null;
  const DePaso = 24;

  const textoFuente = s => {
    const l = String(s.label || "").split("\n").map(x => x.trim()).filter(Boolean), t = String(s.subtitle || "").split("\n").map(x => x.trim()).filter(Boolean);
    return { nombre: l[0] || s.addonName || "Fuente", calidad: l.slice(1).join(" · "), renglones: t };
  };
  const sello = b => b.imageURL ? `<img alt="${texto(b.name)}" src="${texto(b.imageURL)}">` : `<span class="sello"${b.tagColor ? ` style="background:${texto(b.tagColor)};${b.borderColor ? `border-color:${texto(b.borderColor)}` : ""}"` : ""}>${texto(b.name)}</span>`;
  const tarjeta = (s, marca) => {
    const t = textoFuente(s);
    return `<button type="button" tabindex="-1" class="fuente${s.isCurrent ? " elegida" : ""}" data-f="f:${s.index}"${s.isEnabled === false ? " disabled" : ""}><b class="nombre">${texto(t.nombre)}</b>${t.calidad ? `<b class="calidad">${texto(t.calidad)}</b>` : ""}${t.renglones.map(r => `<span>${texto(r)}</span>`).join("")}${s.isCurrent ? `<strong>${icono("palomita")}${marca}</strong>` : ""}<span class="sellos">${s.showAddonLogo && s.addonLogo ? `<img alt="" src="${texto(s.addonLogo)}">` : ""}${(s.badges || []).map(sello).join("")}${s.formattedSize ? `<span class="sello">${texto(s.formattedSize)}</span>` : ""}${!s.showAddonLogo && s.addonName && s.addonName !== t.nombre ? `<em>${texto(s.addonName)}</em>` : ""}</span></button>`;
  };
  const chips = (lista, activo) => `<div class="chips lista" data-grupo="chips" data-centrar="x">${lista.map(c => `<button type="button" tabindex="-1" class="chip${c.id === activo ? " elegida" : ""}" data-f="c:${texto(c.id)}">${texto(c.nombre)}${c.cargando ? rueda() : ""}</button>`).join("")}</div>`;

  /** Las fuentes de ahora, con su filtro; las que llegan arriba de la enfocada esperan a que se suba (así la lista no brinca). */
  const fuentesDe = () => {
    const deEpisodio = panel.que === "episodios";
    let l = deEpisodio ? estado.episodeStreamItems : estado.sourceItems;
    if (panel.que === "audio") l = l.filter(s => !s.isCurrent);
    if (panel.filtro) l = l.filter(s => s.filterId === panel.filtro);
    const clave = s => `${s.filterId}|${s.label}|${s.subtitle}`;
    const m = focoLat && /^f:/.test(focoLat.clave || "") && panel.vistas ? panel.vistas.findIndex(v => `f:${v.index}` === panel.enfocada) : -1;
    panel.nuevas = 0;
    if (m > 0 && !panel.soltar) {
      const ahi = l.findIndex(s => clave(s) === clave(panel.vistas[m])), antes = new Set(panel.vistas.slice(0, m).map(clave));
      if (ahi > 0) { const arriba = l.slice(0, ahi), quedan = arriba.filter(s => antes.has(clave(s))); panel.nuevas = arriba.length - quedan.length; l = [...quedan, ...l.slice(ahi)]; }
    }
    panel.soltar = false;
    panel.vistas = l;
    return l;
  };
  const filtros = (l, items) => { const total = items.length; return [{ id: "", nombre: `Todos (${total})` }, ...l.filter(f => f.id && f.id !== "__all__").map(f => { const n = items.filter(s => s.filterId === f.id).length; return { id: f.id, nombre: f.isLoading ? f.label : `${f.label} (${n})`, cargando: f.isLoading }; })]; };

  const cuerpoFuentes = (l, items, cargando, vacio, marca) => {
    const v = fuentesDe();
    if (!v.length) return `<div class="vacio">${cargando ? `${rueda()}<b>Buscando fuentes…</b>` : `<b>No se encontraron fuentes</b><span>${vacio}</span>`}</div>`;
    const m = v.slice(0, panel.limite);
    return `${panel.nuevas ? `<div class="nuevas">${icono("recargar")}${panel.nuevas} fuente${panel.nuevas === 1 ? "" : "s"} nueva${panel.nuevas === 1 ? "" : "s"} arriba · Presiona ↑ para ver${panel.nuevas === 1 ? "la" : "las"}</div>` : ""}<div class="lista tarjetas" data-grupo="fuentes">${m.map(s => tarjeta(s, marca)).join("")}${v.length > m.length ? `<p class="mas">${m.length} de ${v.length} fuentes…</p>` : cargando ? `<p class="mas">${rueda()}Buscando más…</p>` : ""}</div>`;
  };
  const pintarLateral = () => {
    if (!panel) return;
    let titulo, chipsHtml = "", cuerpo;
    if (panel.que === "episodios" && !estado.episodeStreamsVisible) {
      const temporadas = estado.episodeSeasons, actual = estado.episodeItems.find(e => e.isCurrent);
      if (panel.temporada == null) panel.temporada = actual ? actual.season : (temporadas.find(t => t.isSelected) || temporadas[0] || {}).season;
      titulo = "Episodios";
      if (temporadas.length > 1) chipsHtml = chips(temporadas.map(t => ({ id: String(t.season), nombre: t.season === 0 ? "Especiales" : `Temporada ${t.season}` })), String(panel.temporada));
      const l = estado.episodeItems.filter(e => e.season === panel.temporada || temporadas.length < 2);
      cuerpo = l.length ? `<div class="lista tarjetas" data-grupo="fuentes">${l.map(e => `<button type="button" tabindex="-1" class="episodio${e.isCurrent ? " elegida" : ""}" data-f="e:${e.index}"><span class="mini${estado.blurUnwatchedEpisodes && !e.isWatched && !e.isCurrent ? " borrosa" : ""}">${e.thumbnail ? `<img alt="" loading="lazy" src="${texto(e.thumbnail)}">` : icono("reproducir")}</span><span class="textos"><em>T${e.season} E${e.episode}${e.isWatched ? " · Visto" : ""}</em><b>${texto(e.title || `Episodio ${e.episode}`)}</b>${e.isCurrent ? "<strong>Reproduciendo ahora</strong>" : ""}</span>${e.isCurrent ? icono("palomita") : ""}</button>`).join("")}</div>` : '<div class="vacio"><b>No hay lista de episodios</b></div>';
    } else if (panel.que === "episodios") {
      titulo = estado.selectedEpisodeLabel || "Fuentes del episodio";
      const l = estado.episodeStreamItems;
      chipsHtml = chips(filtros(estado.episodeStreamFilters, l), panel.filtro);
      cuerpo = cuerpoFuentes(l, l, estado.episodeStreamsIsLoading, "Ninguno de tus complementos tiene este episodio.", "Reproduciendo ahora");
    } else {
      const audio = panel.que === "audio", l = audio ? estado.sourceItems.filter(s => !s.isCurrent) : estado.sourceItems;
      titulo = audio ? "Audio de otra fuente" : "Fuentes";
      chipsHtml = chips(filtros(estado.sourceFilters, l), panel.filtro);
      cuerpo = (audio ? '<p class="nota">Elige otra fuente de esta película para sumar sus pistas de audio (por ejemplo, un doblaje). La imagen no cambia.</p>' : "") + cuerpoFuentes(l, l, estado.sourceIsLoading, "Ninguno de tus complementos respondió con una fuente.", "Reproduciendo ahora");
    }
    const c = lateral.querySelector(".cuerpo"), antes = c.querySelector(".tarjetas"), arriba = antes ? antes.scrollTop : 0;
    if (!pintar(c, `<h2>${texto(titulo)}</h2>${chipsHtml}${cuerpo}`)) return;
    const lista = c.querySelector(".tarjetas");
    if (lista) { lista.scrollTop = panel.arribaCero ? 0 : arriba; lista.addEventListener("scroll", () => { if (lista.scrollTop + lista.clientHeight > lista.scrollHeight - 600) masLateral(); }); }
    panel.arribaCero = false;
    const elegida = c.querySelector(".tarjetas .elegida:not([disabled])") || c.querySelector(".tarjetas [data-f]:not([disabled])");
    // mientras no se haya movido, el enfoque espera la que se está viendo
    if (!panel.movido || !focoLat.actual) focoLat.poner(elegida || focoLat.todos()[0], { callado: true, sinDeslizar: true }); else focoLat.repintar();
  };
  const masLateral = () => { if (panel && panel.vistas && panel.limite < panel.vistas.length) { panel.limite += DePaso; pintarLateral(); } };
  const abrirLateral = que => {
    cerrarMenu(false); PanelPantallas.cerrar(false);
    panel = { que, filtro: "", limite: DePaso, temporada: null, movido: false };
    Hud.mostrar(Hud.orden().includes(que) ? que : null); Hud.retener(true);
    AIO.raiz.classList.add("con-lateral");
    lateral.className = `lateral ${que === "episodios" ? "de-episodios" : ""}`;
    lateral.innerHTML = '<div class="cuerpo"></div>';
    focoLat = new Enfoque(lateral, { alEnfocar: e => { if (panel) panel.enfocada = e.dataset.f; } });
    vidrio.abrir(lateral); pintarLateral();
    void lateral.offsetWidth; lateral.classList.add("abierto");
    sonido.elegir();
  };
  const abrirFuentes = (que = "fuentes") => { enviar("sources"); abrirLateral(que); };
  const abrirEpisodios = () => { enviar("episodes"); abrirLateral("episodios"); };
  const cerrarLateral = (conFoco = true) => {
    if (!panel) return;
    const que = panel.que;
    if (que === "episodios" && estado.episodeStreamsVisible) enviar("backToEpisodes");
    panel = null;
    lateral.classList.remove("abierto"); vidrio.cerrar(lateral); AIO.raiz.classList.remove("con-lateral");
    Hud.retener(false);
    if (conFoco) Hud.mostrar(Hud.orden().includes(que) ? que : que === "audio" ? "audio" : null);
  };
  const atrasLateral = () => {
    sonido.atras();
    if (panel.que === "episodios" && estado.episodeStreamsVisible) { panel.movido = false; panel.filtro = ""; enviar("backToEpisodes"); estado.episodeStreamsVisible = false; pintarLateral(); return; }
    cerrarLateral();
  };
  const filtrar = id => { if (panel.que === "episodios" && !estado.episodeStreamsVisible) panel.temporada = Number(id); else panel.filtro = id; panel.limite = DePaso; panel.vistas = null; panel.arribaCero = true; panel.movido = false; const c = focoLat.clave; pintarLateral(); if (/^c:/.test(c || "")) { panel.movido = true; focoLat.ir(`c:${id}`, { callado: true }); } };
  const elegirLateral = clave => {
    const [t, n] = [clave.slice(0, 2), clave.slice(2)];
    sonido.elegir();
    if (t === "c:") { filtrar(n); return; }
    if (t === "e:") { panel.filtro = ""; panel.limite = DePaso; panel.vistas = null; panel.movido = false; enviar("selectEpisode", Number(n)); return; }
    if (panel.que === "audio") { enviar("aioAudioFuente", Number(n)); cerrarLateral(); return; }
    enviar(panel.que === "episodios" ? "selectEpisodeStream" : "selectSource", Number(n));
  };
  const botonLateral = b => {
    panel.movido = true;
    if (b === "Arriba" || b === "Abajo" || b === "Izquierda" || b === "Derecha") {
      if (b === "Arriba" && panel.nuevas) { panel.soltar = true; pintarLateral(); }
      focoLat.mover(b.toLowerCase());
      const l = lateral.querySelectorAll(".tarjetas [data-f]"), i = [...l].indexOf(focoLat.actual);
      if (i > l.length - 6) masLateral();
    } else if (b === "A") { if (focoLat.actual) elegirLateral(focoLat.actual.dataset.f); } else if (b === "LB" || b === "RB") {
      const c = [...lateral.querySelectorAll(".chip")], i = c.findIndex(x => x.classList.contains("elegida"));
      if (c.length > 1) { sonido.mover(); filtrar(c[(i + (b === "RB" ? 1 : -1) + c.length) % c.length].dataset.f.slice(2)); }
    } else if (b === "Vista") { enviar(panel.que === "episodios" ? "reloadEpisodeStreams" : "reloadSources"); avisar("Buscando fuentes otra vez…"); }
  };
  lateral.addEventListener("click", e => { const b = e.target.closest("[data-f]"); if (b && panel) { panel.movido = true; focoLat.poner(b, { callado: true, raton: true }); elegirLateral(b.dataset.f); } });
  lateral.addEventListener("pointermove", e => { const b = e.target.closest("[data-f]"); if (b && panel && !b.disabled) { panel.movido = true; focoLat.poner(b, { raton: true }); } });

  let cierre = null;
  al("controles", () => {
    if (menu) { colocar(); pintarMenu(); }
    if (cierre !== null && estado.closeModalsToken !== cierre) { cerrarMenu(false); if (panel) { panel.que === "episodios" && (estado.episodeStreamsVisible = false); cerrarLateral(false); Hud.esconder(); } }
    cierre = estado.closeModalsToken;
    if (panel) pintarLateral();
  });
  window.addEventListener("resize", () => { if (menu) { colocar(); vidrio.alinear(flotante); } if (panel) vidrio.alinear(lateral); });

  return {
    abrirMenu, cerrarMenu, abrirFuentes, abrirEpisodios, cerrarLateral, get menuAbierto() { return !!menu; }, get lateralAbierto() { return !!panel; },
    alternarIdiomas, tituloIdiomas, datosPista, pistas, elegirPista, elegirSubtitulo, elegirSecundario, esSecundario, deIdioma, nombreIdioma, detalle, nombreEstilo, Lugares, Dialogos, Velocidades, nombreVelocidad, ponerVelocidad, textoAudioFuente, estadoSincronia,
    botonMenu(b) { if (b === "Arriba" || b === "Abajo") foco.mover(b.toLowerCase()); else if (b === "A" || b === "Derecha") { const f = foco.actual && filas[foco.actual.dataset.f]; if (f && (b === "A" || f.flecha)) elegirFila(foco.actual.dataset.f); } else if (b === "Izquierda") { if (menu.pila.length > 1) atrasMenu(); } else if (b === "X") abrirMenu("audio"); else if (b === "Y") abrirMenu("subtitulos"); },
    atrasMenu, botonLateral, atrasLateral,
  };
})();
