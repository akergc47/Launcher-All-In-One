/*
 * El panel de abajo (↓ sobre la película): Capítulos con sus miniaturas, Sincronizar (elegir la línea del subtítulo que se
 * está oyendo) e Info con los datos técnicos. Sube desde abajo y el video se oscurece un poco; los subtítulos suben con él.
 * InSight de NuvioTVOS (los actores de la escena) no está: necesita un servicio de reconocimiento que AIO no tiene.
 */
const PanelInferior = (() => {
  const { $, enviar, estado, al, texto, reloj, icono, rueda, sonido, vidrio, Enfoque, pintar, avisar } = AIO;
  const caja = $("inferior");
  let abierto = false, pestana = "capitulos", foco = null, fotos = {}, fotosDe = "";

  const pestanas = () => [...(estado.chapters.length ? [["capitulos", "Capítulos"]] : []), ...(estado.hasSelectedAddonSubtitle ? [["sincronizar", "Sincronizar"]] : []), ["info", "Info"]];

  // ───── Capítulos ─────
  al("capitulo", m => { fotos[m.id] = m.src || ""; const s = caja.querySelector(`[data-f="c:${m.id}"] .foto`); if (s && m.src && !s.querySelector("img")) { s.insertAdjacentHTML("afterbegin", `<img alt="" src="${texto(m.src)}">`); s.classList.add("con-foto"); } });
  const capitulos = () => {
    const p = Hud.posicion(), actual = Hud.capituloEn(p), seg = AIO.aio.segmentos || [];
    return `<div class="lista capitulos" data-grupo="contenido" data-centrar="x">${estado.chapters.map((c, i) => {
      const fin = (estado.chapters[i + 1] || { startMs: estado.durationMs }).startMs, medio = (c.startMs + fin) / 2, s = seg.find(x => medio >= x.desde && medio < x.hasta && x.tipo !== "recap"), es = i === actual;
      const marca = s ? (/^(intro|op|mixed-op)$/.test(s.tipo) ? ["Intro", "de-inicio"] : ["Créditos", "de-final"]) : null;
      return `<button type="button" tabindex="-1" class="capitulo${es ? " actual elegida" : ""}" data-f="c:${i}"><span class="foto${fotos[i] ? " con-foto" : ""}">${fotos[i] ? `<img alt="" src="${texto(fotos[i])}">` : ""}<b class="numero">${i + 1}</b><i class="chapa">${es ? icono("reproducir") : i + 1}</i>${es ? `<u style="--v:${fin > c.startMs ? (p - c.startMs) / (fin - c.startMs) : 0}"></u>` : ""}</span><b class="nombre">${texto(Hud.nombreCapitulo(i))}</b><em>${es ? `Faltan ${reloj(Math.max(0, fin - p))}` : reloj(c.startMs)}${marca ? `<span class="${marca[1]}">${marca[0]}</span>` : ""}</em></button>`;
    }).join("")}</div>`;
  };

  // ───── Sincronizar ─────
  const sincronizar = () => {
    const l = estado.subtitleAutoSyncCues;
    if (estado.subtitleAutoSyncIsLoading) return `<div class="nada">${rueda()}<b>Leyendo las líneas del subtítulo…</b></div>`;
    if (estado.subtitleAutoSyncErrorMessage || !l.length) return `<div class="nada"><b>${texto(estado.subtitleAutoSyncErrorMessage || "No se encontraron líneas cerca de este momento")}</b><button type="button" tabindex="-1" class="boton" data-f="otra-vez">Volver a intentar</button></div>`;
    return `<p class="guia">Elige la línea que se oyó en ${reloj(estado.subtitleAutoSyncCapturedPositionMs)} y los subtítulos se mueven a su tiempo.</p><div class="lista lineas" data-grupo="contenido" data-centrar="x">${l.map(c => `<button type="button" tabindex="-1" class="linea" data-f="n:${c.index}"><em>${texto(c.timeLabel)}</em><b>${texto(c.text)}</b></button>`).join("")}<button type="button" tabindex="-1" class="linea corta" data-f="otra-vez"><em>${icono("recargar")}</em><b>Usar este momento</b></button></div>`;
  };

  // ───── Info ─────
  const grafica = d => {
    const max = Math.max(...d, 0.1), n = Math.max(d.length - 1, 1), pts = d.map((v, i) => `${(i / n * 100).toFixed(2)},${(40 - v / max * 36).toFixed(2)}`);
    return `<svg class="grafica" viewBox="0 0 100 40" preserveAspectRatio="none" aria-hidden="true"><path d="M0,40 L${pts.join(" L")} L100,40Z"/></svg><small>máximo ${max.toFixed(1)} Mbps</small>`;
  };
  const info = () => {
    const m = Hud.info;
    if (!m) return `<div class="nada">${rueda()}</div>`;
    const t = (titulo, l, clase, mas = "") => `<div class="telemetria ${clase}"><h3>${titulo}</h3>${l.map(([a, b]) => `<p><span>${texto(a)}</span><b>${texto(b)}</b></p>`).join("")}${mas}</div>`;
    return `<div class="tarjetas-info">${t("MOTOR", m.motor, "uno", m.descarga.length > 1 ? grafica(m.descarga) : "")}${t("VIDEO", m.video, "dos")}${t("AUDIO", m.audio, "tres")}</div>`;
  };

  const Contenido = { capitulos, sincronizar, info };
  let vestida = "";
  const repintar = entra => {
    if (!abierto) return;
    const l = pestanas();
    if (!l.some(p => p[0] === pestana)) pestana = l[0][0];
    const lista = caja.querySelector(".lista"), x = lista ? lista.scrollLeft : 0, misma = vestida === pestana;
    const html = `<nav class="pestanas" data-grupo="pestanas">${l.map(([k, n]) => `<button type="button" tabindex="-1" class="pestana${k === pestana ? " elegida" : ""}" data-f="p-${k}">${n}</button>`).join("")}</nav><div class="contenido${entra ? " entra" : ""}">${Contenido[pestana]()}</div>`;
    if (!pintar(caja, html)) return;
    vestida = pestana;
    const n = caja.querySelector(".lista");
    if (n && misma) n.scrollLeft = x;
    caja.querySelectorAll(".telemetria").forEach(t => { if (!misma) vidrio.abrir(t); else { t.insertAdjacentHTML("afterbegin", '<div class="vidrio-fondo"></div>'); vidrio.abrir(t); } });
    foco.repintar(`p-${pestana}`);
  };
  const cambiar = (k, conSonido) => {
    if (k === pestana) return;
    pestana = k; if (conSonido) sonido.mover();
    Hud.pedirInfo("info", k === "info");
    if (k === "sincronizar") enviar("subtitleAutoSyncCapture");
    foco.recuerdo = {}; repintar(true); foco.ir(`p-${k}`, { callado: true });
  };
  const abrir = k => {
    if (!Hud.listo()) return;
    const l = pestanas(), clave = JSON.stringify([estado.title, estado.episodeText, estado.chapters.length, estado.durationMs]);
    if (clave !== fotosDe) { fotosDe = clave; fotos = {}; }
    pestana = l.some(p => p[0] === k) ? k : l[0][0]; vestida = ""; caja.__html = null; abierto = true;
    foco = new Enfoque(caja);
    Hud.esconder(); Hud.retener(true); AIO.raiz.classList.add("con-inferior");
    if (estado.chapters.length) enviar("aioCapitulos", Math.max(0, Hud.capituloEn(Hud.posicion())));
    Hud.pedirInfo("info", pestana === "info");
    if (pestana === "sincronizar") enviar("subtitleAutoSyncCapture");
    repintar();
    // se entra en el capítulo que se está viendo; en los demás, en su pestaña
    if (pestana === "capitulos") foco.poner(caja.querySelector(".capitulo.actual") || caja.querySelector(".capitulo"), { callado: true, sinDeslizar: true }); else foco.ir(`p-${pestana}`, { callado: true });
    void caja.offsetWidth; caja.classList.add("abierto"); sonido.elegir(); AIO.decir("nivel");
  };
  const cerrar = conControles => { if (!abierto) return; abierto = false; caja.classList.remove("abierto"); caja.querySelectorAll(".telemetria").forEach(t => vidrio.cerrar(t)); AIO.raiz.classList.remove("con-inferior"); Hud.pedirInfo("info", false); Hud.retener(false); AIO.decir("nivel"); if (conControles) Hud.mostrar("barra"); };
  const elegir = clave => {
    sonido.elegir();
    const [t, n] = [clave.slice(0, 2), clave.slice(2)];
    if (t === "p-") cambiar(n);
    else if (t === "c:") { Hud.irA(estado.chapters[Number(n)].startMs); enviar("selectChapter", Number(n)); cerrar(true); }
    else if (t === "n:") { enviar("subtitleAutoSyncCue", Number(n)); avisar("Subtítulos movidos a su tiempo"); cerrar(false); }
    else enviar("subtitleAutoSyncCapture");
  };
  caja.addEventListener("click", e => { const b = e.target.closest("[data-f]"); if (b && abierto) { foco.poner(b, { callado: true, raton: true }); elegir(b.dataset.f); } });
  caja.addEventListener("pointermove", e => { const b = e.target.closest("[data-f]"); if (b && abierto) foco.poner(b, { raton: true }); });
  al("controles", () => repintar()); al("infoNueva", () => { if (abierto && pestana === "info") repintar(); });
  // cada segundo: lo que falta del capítulo
  window.setInterval(() => { if (abierto && pestana === "capitulos" && estado.isPlaying) { const a = caja.querySelector(".capitulo.actual"), i = Hud.capituloEn(Hud.posicion()); if (!a || a.dataset.f !== `c:${i}`) repintar(); else { const c = estado.chapters[i], fin = (estado.chapters[i + 1] || { startMs: estado.durationMs }).startMs, p = Hud.posicion(); a.querySelector("em").firstChild.data = `Faltan ${reloj(Math.max(0, fin - p))}`; a.querySelector("u").style.setProperty("--v", (p - c.startMs) / Math.max(1, fin - c.startMs)); } } }, 1000);

  return {
    abrir, cerrar, get abierto() { return abierto; }, get pestana() { return pestana; }, get foco() { return foco; },
    boton(b) {
      if (["Arriba", "Abajo", "Izquierda", "Derecha"].includes(b)) {
        const enPestanas = /^p-/.test(foco.clave || "");
        // ↑ desde las pestañas regresa a la película
        if (b === "Arriba" && enPestanas) { sonido.atras(); cerrar(true); return; }
        if (b === "Abajo" && enPestanas) { const c = caja.querySelector(".capitulo.actual, .contenido [data-f]"); if (c) foco.poner(c); return; }
        if (b === "Arriba") { foco.ir(`p-${pestana}`); return; }
        foco.mover(b.toLowerCase());
        const m = /^p-(.*)$/.exec(foco.clave || "");
        if (m) cambiar(m[1]);
      } else if (b === "A") { if (foco.actual) elegir(foco.actual.dataset.f); }
      else if (b === "LB" || b === "RB") { const l = pestanas(), i = l.findIndex(p => p[0] === pestana), j = AIO.entre(i + (b === "RB" ? 1 : -1), 0, l.length - 1); if (i !== j) cambiar(l[j][0], true); }
    },
    atras() { sonido.atras(); cerrar(true); },
  };
})();
