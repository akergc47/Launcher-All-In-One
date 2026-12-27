/*
 * La base del reproductor de Cine: el puente con AIO, el estado, los íconos, el vidrio, el enfoque y los avisos.
 * Scripts clásicos que comparten el objeto `AIO` (desde file:// el navegador no deja usar módulos).
 *
 * - `AIO.enviar(tipo, valor)`: un evento para AIO. Los de Nuvio (NativePlayerController, PlayerScreenRuntimeUi) y los
 *   «aio…» (ReproductorAio.kt); los que llevan texto van como «aioX|texto».
 * - `window.playerControls(estado)`: los controles completos (cuando algo cambia). `window.playerUpdate(u)`: el avance,
 *   dos veces por segundo. `window.aioMensaje(m)`: avisos al momento (un botón del control, una miniatura…).
 */
const AIO = (() => {
  const $ = id => document.getElementById(id);
  const raiz = $("playerRoot");

  // ───── El puente ─────
  const enviar = (type, value = 0) => {
    const mac = window.webkit && window.webkit.messageHandlers && window.webkit.messageHandlers.player;
    if (mac) { mac.postMessage({ type, value }); return; }
    const web = window.chrome && window.chrome.webview;
    if (web) web.postMessage({ type, value });
  };
  const enviarTexto = (tipo, texto, valor = 0) => enviar(`${tipo}|${texto}`, valor);

  // el navegador repite el movimiento del ratón cuando algo cambia debajo de él: un puntero quieto no le quita el enfoque al control
  let raton = null, deBoton = null;
  window.addEventListener("pointermove", e => {
    if (e.pointerType !== "mouse" || e.buttons) return;
    const p = { x: e.screenX, y: e.screenY }, lejos = (a, d) => !a || Math.hypot(p.x - a.x, p.y - a.y) > d;
    // después de un botón del control hay que moverlo de verdad, no un temblor
    if (deBoton ? !lejos(deBoton, 6) : raton && !lejos(raton, 0)) { e.stopImmediatePropagation(); return; }
    raton = p; deBoton = null;
  }, true);
  const conBoton = () => { if (raton) deBoton = raton; };

  // ───── El estado ─────
  const estado = {
    title: "", episodeText: "", durationMs: 0, positionMs: 0, bufferedPositionMs: 0, isPlaying: false, isLoading: true, volumeLevel: null,
    playbackSpeedLabel: "1x", audioTracks: [], chapters: [], sourceItems: [], sourceFilters: [], episodeItems: [], episodeSeasons: [],
    episodeStreamItems: [], episodeStreamFilters: [], subtitleLanguageItems: [], subtitleOptionItems: [], subtitleAutoSyncCues: [],
    subtitleColorSwatches: [], subtitleFonts: [], subtitleStyle: {}, parentalWarnings: [], isInPip: false,
  };
  const Ajustes = { paso: 10, horaFin: true, horaActual: true, vistaPrevia: true, segmentos: true, datosEncima: false, mantenerAcelera: true, gestosMouse: true, estadoCarga: true, recordarAudio: false, porDispositivo: false, botones: ["fuentes", "subtitulos", "audio", "velocidad"] };
  let aio = { ajustes: Ajustes, ls: {}, estilos: [], salidas: [], segmentos: [] };

  /** Avisar a cada parte: «controles» (cambió algo de los controles), «avance» (posición) y los mensajes por su nombre. */
  const oyentes = {};
  const al = (que, f) => { (oyentes[que] = oyentes[que] || []).push(f); };
  const decir = (que, dato) => { for (const f of oyentes[que] || []) { try { f(dato); } catch (e) { console.error(que, e); } } };

  // ───── Pequeñas ayudas ─────
  const texto = t => String(t ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const entre = (v, a, b) => Math.max(a, Math.min(b, v));
  const reloj = ms => {
    const s = Math.max(0, Math.floor((Number(ms) || 0) / 1000)), h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = s % 60;
    const dd = n => String(n).padStart(2, "0");
    return h > 0 ? `${h}:${dd(m)}:${dd(x)}` : `${dd(m)}:${dd(x)}`;
  };
  const hora = d => `${d.getHours() % 12 || 12}:${String(d.getMinutes()).padStart(2, "0")} ${d.getHours() < 12 ? "am" : "pm"}`;
  const idiomas = (() => { try { return new Intl.DisplayNames(["es-MX"], { type: "language", fallback: "none" }); } catch (_) { return null; } })();
  // los códigos de tres letras que trae el video, a los de dos que conoce Intl
  const Dos = { spa: "es", esl: "es", eng: "en", fre: "fr", fra: "fr", ger: "de", deu: "de", ita: "it", por: "pt", rus: "ru", jpn: "ja", kor: "ko", chi: "zh", zho: "zh", hin: "hi", ara: "ar", tur: "tr", pol: "pl", ukr: "uk", dut: "nl", nld: "nl", swe: "sv", nor: "no", nob: "no", dan: "da", fin: "fi", cze: "cs", ces: "cs", hun: "hu", gre: "el", ell: "el", heb: "he", tha: "th", vie: "vi", ind: "id", rum: "ro", ron: "ro", tam: "ta", tel: "te", cat: "ca", may: "ms", msa: "ms", bul: "bg", hrv: "hr", srp: "sr", slo: "sk", slk: "sk", slv: "sl", est: "et", lav: "lv", lit: "lt", per: "fa", fas: "fa", ben: "bn", ice: "is", isl: "is", alb: "sq", sqi: "sq", bur: "my", mya: "my" };
  const idioma = c => {
    const codigo = String(c || "").trim().toLowerCase();
    if (!codigo || codigo === "und" || codigo === "unk") return "";
    if (codigo === "es-419" || codigo === "es-mx") return "Español latino";
    let n = "";
    try { n = idiomas ? idiomas.of(Dos[codigo] || codigo) || "" : ""; } catch (_) {}
    return n ? n[0].toUpperCase() + n.slice(1) : "";
  };

  // ───── Los íconos (trazos propios) ─────
  const Trazos = {
    pip: '<rect x="2.5" y="4.5" width="19" height="15" rx="2.6"/><rect x="11.5" y="11" width="7" height="5.5" rx="1.2" fill="currentColor" stroke="none"/><path d="M6 8l3.4 3.2M9.6 8.4v3h-3"/>',
    fuentes: '<path d="M12 3.2l8.6 4.3L12 11.8 3.4 7.5z"/><path d="M3.8 12l8.2 4.1 8.2-4.1M3.8 16.4l8.2 4.1 8.2-4.1"/>',
    episodios: '<path d="M8.5 6h12M8.5 12h12M8.5 18h12M3.8 6h.01M3.8 12h.01M3.8 18h.01"/>',
    subtitulos: '<path d="M5.5 4h13A2.5 2.5 0 0 1 21 6.500v8a2.500 2.500 0 0 1-2.500 2.500H12l-4.200 3.600V17H5.500A2.500 2.500 0 0 1 3 14.500v-8A2.500 2.500 0 0 1 5.500 4z"/><path d="M7 9.200h4.200M13.700 9.200H17M7 12.700h2.600M12 12.700h5"/>',
    audio: '<path d="M4 10v4M8 6.500v11M12 3.500v17M16 7.500v9M20 10v4"/>',
    velocidad: '<path d="M5.300 18.700a9.500 9.500 0 1 1 13.400 0"/><path d="M12 13.500l3.800-4.600"/><circle cx="12" cy="13.800" r="1.300" fill="currentColor" stroke="none"/>',
    mas: '<g fill="currentColor" stroke="none"><circle cx="5" cy="12" r="1.900"/><circle cx="12" cy="12" r="1.900"/><circle cx="19" cy="12" r="1.900"/></g>',
    palomita: '<path d="M4.500 12.800l5 5L19.700 6.500" stroke-width="2.800"/>',
    derecha: '<path d="M9 4.500l7.500 7.500L9 19.500" stroke-width="2.600"/>',
    menos: '<path d="M5 12h14" stroke-width="2.800"/>', mas2: '<path d="M12 5v14M5 12h14" stroke-width="2.800"/>',
    letra: '<path d="M2.500 18.500L7.500 6l5 12.500M4.200 14.500h6.600"/><circle cx="17.500" cy="15" r="3.500"/><path d="M21 11.500v7"/>',
    ajustar: '<path d="M4 9V7a3 3 0 0 1 3-3h10l-2.500-2.500M20 15v2a3 3 0 0 1-3 3H7l2.500 2.500"/>',
    onda: '<path d="M3 12h2l2-5 3 11 3-14 3 11 2-3h3"/>', ondaMas: '<path d="M3 10v4M7 6.500v11M11 4v12M15 8v5"/><path d="M19 14v7M15.500 17.500h7"/>',
    equis: '<path d="M6 6l12 12M18 6L6 18" stroke-width="2.600"/>', reloj: '<circle cx="12" cy="13" r="8"/><path d="M12 9v4.200l2.600 1.800M9.500 2.500h5"/>',
    reproducir: '<path d="M7 4.200v15.600a1 1 0 0 0 1.500.9l12.700-7.800a1 1 0 0 0 0-1.700L8.500 3.300A1 1 0 0 0 7 4.200z" fill="currentColor" stroke="none"/>',
    pausa: '<g fill="currentColor" stroke="none"><rect x="5.500" y="4" width="4.600" height="16" rx="1.400"/><rect x="13.900" y="4" width="4.600" height="16" rx="1.400"/></g>',
    adelante: '<path d="M3 5.600v12.800a.9.900 0 0 0 1.400.750L12 13.700v4.700a.9.900 0 0 0 1.400.750l9-6.400a.9.900 0 0 0 0-1.500l-9-6.400a.9.900 0 0 0-1.400.750v4.700L4.400 4.850A.9.900 0 0 0 3 5.600z" fill="currentColor" stroke="none"/>',
    alFinal: '<path d="M4 5.200v13.600a.9.900 0 0 0 1.400.750L15 13v5.500M15 11L5.400 4.450A.9.900 0 0 0 4 5.200z" fill="currentColor" stroke="none"/><path d="M18.500 5v14" stroke-width="3"/>',
    calendario: '<rect x="3.500" y="5" width="17" height="15.500" rx="2.500"/><path d="M3.500 10h17M8 2.800V6.500M16 2.800V6.500"/>',
    bocina: '<path d="M4 9.500v5h3.600L12.500 19V5L7.600 9.500z" fill="currentColor"/><path d="M16 9a4.500 4.500 0 0 1 0 6M18.700 6.500a8 8 0 0 1 0 11"/>',
    mudo: '<path d="M4 9.500v5h3.600L12.500 19V5L7.600 9.500z" fill="currentColor"/><path d="M16.500 9.500l5 5M21.500 9.500l-5 5"/>',
    completa: '<path d="M4 9V5.500A1.500 1.500 0 0 1 5.500 4H9M15 4h3.500A1.500 1.500 0 0 1 20 5.500V9M20 15v3.500a1.500 1.500 0 0 1-1.500 1.500H15M9 20H5.500A1.500 1.500 0 0 1 4 18.500V15"/>',
    mover: '<path d="M12 3v18M3 12h18M12 3L9.300 5.700M12 3l2.700 2.700M12 21l-2.700-2.700M12 21l2.700-2.700M3 12l2.700-2.700M3 12l2.700 2.700M21 12l-2.700-2.700M21 12l-2.700 2.700"/>',
    altavoz: '<rect x="6" y="2.500" width="12" height="19" rx="2.600"/><circle cx="12" cy="14.500" r="3.400"/><circle cx="12" cy="6.800" r="1.200" fill="currentColor" stroke="none"/>',
    // la imagen que crece hacia las dos esquinas y el destello de que se ve mejor (dibujo de AIO)
    cast: '<path d="M3 8V6.500A2.500 2.500 0 0 1 5.500 4h13A2.500 2.500 0 0 1 21 6.500v11a2.500 2.500 0 0 1-2.500 2.500H15"/><path d="M3 12a8 8 0 0 1 8 8M3 16a4 4 0 0 1 4 4"/><circle cx="3.600" cy="19.600" r="1" fill="currentColor" stroke="none"/>',
    recargar: '<path d="M20 11.500A8 8 0 1 0 17.600 17.700M20 5v6.500h-6.500"/>', borrar: '<path d="M8.500 5H21v14H8.500L2.500 12zM11.500 9.200l5.600 5.600M17.100 9.200l-5.600 5.600"/>',
  };
  const icono = (n, clase = "") => `<svg class="ic ${clase}" viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2.100" stroke-linecap="round" stroke-linejoin="round">${Trazos[n] || ""}</svg>`;
  /** El mismo ícono cruzado por una línea: apagado. La línea lleva un hueco a los lados para que se distinga. */
  const tachado = trazos => `<svg class="ic" viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2.100" stroke-linecap="round" stroke-linejoin="round"><mask id="corte" maskUnits="userSpaceOnUse" x="0" y="0" width="24" height="24"><rect width="24" height="24" fill="#fff" stroke="none"/><path d="M3.600 3.600l16.800 16.800" stroke="#000" stroke-width="6"/></mask><g mask="url(#corte)">${trazos}</g><path class="linea" d="M3.600 3.600l16.800 16.800"/></svg>`;
  /** Lossless Scaling: el monograma «LS» que eligió el usuario. Verde con brillo: activado; gris y tachado: desactivado. */
  const Letras = c => `<text x="50" y="64" text-anchor="middle" font-family="Space Grotesk,Inter AIO,sans-serif" font-weight="700" font-size="44" fill="${c}">LS</text>`;
  const monogramaLs = si => si
    ? `<svg class="ls" viewBox="0 0 100 100" aria-hidden="true"><rect x="6" y="6" width="88" height="88" rx="24" fill="#3FCF8E"/>${Letras("#06130d")}</svg>`
    : `<svg class="ls" viewBox="0 0 100 100" aria-hidden="true"><rect x="8" y="8" width="84" height="84" rx="22" fill="#1B2030" stroke="#6B7490" stroke-width="4"/>${Letras("#6B7490")}<line class="linea" x1="14" y1="86" x2="86" y2="14" stroke="#FF6B6B" stroke-width="7" stroke-linecap="round"/></svg>`;
  const rueda = () => `<svg class="rueda" viewBox="0 0 40 40" aria-hidden="true">${Array.from({ length: 8 }, (_, i) => `<rect x="18" y="3" width="4" height="10" rx="2" transform="rotate(${i * 45} 20 20)" style="animation-delay:${(i / 8 - 1).toFixed(3)}s"/>`).join("")}</svg>`;

  // ───── El movimiento: los resortes de la app de Apple TV como curvas de CSS ─────
  const resorte = (rigidez, freno, duracion) => {
    const w = Math.sqrt(rigidez), z = freno / (2 * w), wd = w * Math.sqrt(Math.max(1e-6, 1 - z * z)), puntos = [];
    for (let i = 0; i <= 40; i++) { const t = duracion * i / 40; puntos.push((1 - Math.exp(-z * w * t) * (Math.cos(wd * t) + (z * w / wd) * Math.sin(wd * t))).toFixed(4)); }
    puntos[40] = "1";
    return `linear(${puntos.join(",")})`;
  };
  const css = document.documentElement.style;
  if (window.CSS && CSS.supports && CSS.supports("transition-timing-function", "linear(0,1)")) {
    css.setProperty("--resorte-menu", resorte(200, 23, 0.677)); // los menús flotantes: rigidez 200, freno 23
    css.setProperty("--resorte-controles", resorte(Math.pow(2 * Math.PI / 0.42, 2), 0.86 * 2 * (2 * Math.PI / 0.42), 0.55)); // respuesta 0.42 s, amortiguación 0.86
  }

  // ───── Los sonidos (los hace AIO, los mismos de toda la app) ─────
  const sonido = { mover: () => enviar("aioSonido", 0), elegir: () => enviar("aioSonido", 1), atras: () => enviar("aioSonido", 2) };

  /*
   * ───── El vidrio ─────
   * La página no puede desenfocar el video que está detrás de su ventana: los paneles llevan un cuadro del video (lo saca
   * mpv, «aioFondo») desenfocado y puesto justo donde está el panel. Se renueva mientras el panel siga abierto y el video
   * avance; si sacarlo tarda mucho en esta PC, solo se saca al abrir.
   */
  const vidrio = (() => {
    let src = "", abiertos = new Set(), reloj = 0, pedidoEn = 0, tardo = 0;
    const alinear = panel => {
      const f = panel.querySelector(":scope > .vidrio-fondo");
      if (!f) return;
      let x = 0, y = 0;
      for (let e = panel; e && e !== raiz; e = e.offsetParent) { x += e.offsetLeft - (e === panel ? 0 : e.scrollLeft); y += e.offsetTop - (e === panel ? 0 : e.scrollTop); }
      f.style.setProperty("--x", `${-x}px`); f.style.setProperty("--y", `${-y}px`);
    };
    const poner = (panel, conTransicion) => {
      const f = panel.querySelector(":scope > .vidrio-fondo");
      if (!f || !src) return;
      const n = document.createElement("i");
      n.style.backgroundImage = `url("${src}")`;
      if (!conTransicion || !f.children.length) n.className = "listo";
      f.append(n);
      requestAnimationFrame(() => requestAnimationFrame(() => n.classList.add("listo")));
      while (f.children.length > 2) f.firstChild.remove();
    };
    const pedir = () => { if (!pedidoEn) { pedidoEn = performance.now(); enviar("aioFondo"); window.setTimeout(() => { pedidoEn = 0; }, 3000); } };
    const latir = () => { window.clearInterval(reloj); reloj = 0; if (abiertos.size) reloj = window.setInterval(() => { if (estado.isPlaying && tardo < 260 && !document.hidden) pedir(); }, 1800); };
    al("fondo", m => {
      tardo = pedidoEn ? performance.now() - pedidoEn : 0; pedidoEn = 0;
      if (!m.src) return;
      const i = new Image();
      i.onload = () => { src = m.src; abiertos.forEach(p => poner(p, true)); };
      i.src = m.src;
    });
    return {
      abrir(panel) { abiertos.add(panel); if (!panel.querySelector(":scope > .vidrio-fondo")) panel.insertAdjacentHTML("afterbegin", '<div class="vidrio-fondo"></div>'); alinear(panel); poner(panel, false); pedir(); latir(); },
      cerrar(panel) { abiertos.delete(panel); latir(); },
      alinear, olvidar() { src = ""; },
    };
  })();

  /*
   * ───── El enfoque ─────
   * Cada panel tiene uno. Se enfoca lo que lleva `data-f` (su nombre: al volver a pintar, el enfoque sigue ahí). Se mueve por
   * posición, primero dentro de su grupo (`data-grupo`); al entrar a un grupo de lado, regresa a donde estaba en él.
   */
  class Enfoque {
    constructor(caja, { alEnfocar = () => {} } = {}) { this.caja = caja; this.clave = null; this.recuerdo = {}; this.alEnfocar = alEnfocar; }
    todos() { return [...this.caja.querySelectorAll("[data-f]")].filter(e => !e.disabled && e.offsetParent !== null); }
    get actual() { return this.clave == null ? null : [...this.caja.querySelectorAll("[data-f]")].find(e => e.dataset.f === this.clave) || null; }
    /** Vuelve a marcar lo enfocado (después de pintar); si ya no existe, [respaldo] o lo primero. */
    repintar(respaldo) {
      let e = this.actual;
      if (!e || e.disabled) { const t = this.todos(); e = t.find(x => x.dataset.f === respaldo) || t[0] || null; }
      this.poner(e, { callado: true, sinDeslizar: true });
    }
    poner(e, { callado = false, sinDeslizar = false, raton = false } = {}) {
      const antes = this.actual;
      this.caja.querySelectorAll(".foco").forEach(x => { if (x !== e) x.classList.remove("foco"); });
      if (!e) { this.clave = null; return false; }
      const cambio = this.clave !== e.dataset.f;
      this.clave = e.dataset.f;
      e.classList.add("foco");
      const g = e.closest("[data-grupo]");
      if (g) this.recuerdo[g.dataset.grupo] = this.clave;
      if (!raton) Enfoque.asomar(e, sinDeslizar);
      if (cambio) { this.alEnfocar(e, antes); if (!callado) sonido.mover(); }
      return cambio;
    }
    ir(clave, o) { const e = this.todos().find(x => x.dataset.f === clave); return e ? this.poner(e, o) : false; }
    mover(dir) {
      const a = this.actual, t = this.todos();
      if (!a) return this.poner(t[0]);
      const r = a.getBoundingClientRect(), g = a.closest("[data-grupo]"), vertical = dir === "arriba" || dir === "abajo";
      const signo = dir === "abajo" || dir === "derecha" ? 1 : -1;
      const cx = (r.left + r.right) / 2, cy = (r.top + r.bottom) / 2;
      const candidatos = t.filter(e => e !== a).map(e => {
        const q = e.getBoundingClientRect(), ex = (q.left + q.right) / 2, ey = (q.top + q.bottom) / 2;
        const avance = vertical ? (signo > 0 ? q.top - r.bottom : r.top - q.bottom) : (signo > 0 ? q.left - r.right : r.left - q.right);
        const centro = vertical ? (ey - cy) * signo : (ex - cx) * signo;
        const cruce = vertical ? Math.max(0, Math.max(q.left - r.right, r.left - q.right)) : Math.max(0, Math.max(q.top - r.bottom, r.top - q.bottom));
        const desvio = vertical ? Math.abs(ex - cx) : Math.abs(ey - cy);
        return { e, q, avance, centro, cruce, desvio, mismo: e.closest("[data-grupo]") === g };
      }).filter(c => c.centro > 2 && c.avance > -(vertical ? r.height : r.width) * 0.6);
      const costo = c => Math.max(0, c.avance) + c.cruce * 2.4 + c.desvio * (vertical ? 0.18 : 0.12);
      const mejor = l => l.reduce((m, c) => (!m || costo(c) < costo(m) ? c : m), null);
      // dentro del grupo: solo lo que está en su misma línea (lo de otra columna del grupo no)
      let c = mejor(candidatos.filter(x => x.mismo && x.cruce < 4));
      if (!c) {
        // fuera del grupo, lo que se sale de su lista (recortado) no cuenta como cercano
        c = mejor(candidatos.filter(x => !x.mismo && Enfoque.aLaVista(x.e)));
        if (!c && vertical) c = mejor(candidatos.filter(x => x.mismo));
        if (c && !vertical) {
          const otro = c.e.closest("[data-grupo]"), nombre = otro && otro.dataset.grupo;
          const vuelve = nombre && (this.recuerdo[nombre] || (otro.querySelector("[data-f].elegida") || {}).dataset?.f);
          const v = vuelve && t.find(x => x.dataset.f === vuelve && x.closest("[data-grupo]") === otro);
          if (v) c = { e: v };
        }
      }
      return c ? this.poner(c.e) : false;
    }
    /** ¿Se ve dentro de su lista? */
    static aLaVista(e) {
      const l = e.closest(".lista");
      if (!l) return true;
      const a = e.getBoundingClientRect(), b = l.getBoundingClientRect();
      return a.bottom > b.top + 4 && a.top < b.bottom - 4 && a.right > b.left + 4 && a.left < b.right - 4;
    }
    /**
     * Desliza su lista para que se vea entero, con aire alrededor. Con las medidas del diseño (offset), no con las de la
     * pantalla: un panel que apenas está creciendo mide la décima parte.
     */
    static asomar(e, sinDeslizar) {
      const l = e.closest(".lista");
      if (!l) return;
      let x = 0, y = 0;
      for (let n = e; n && n !== l; n = n.offsetParent) { x += n.offsetLeft; y += n.offsetTop; }
      const w = e.offsetWidth, h = e.offsetHeight, W = l.clientWidth, H = l.clientHeight, behavior = sinDeslizar ? "auto" : "smooth";
      if (l.dataset.centrar === "x") { l.scrollTo({ left: x - (W - w) / 2, behavior }); return; }
      const aire = Math.min(H * 0.22, h * 1.1);
      if (y < l.scrollTop + aire) l.scrollTo({ top: y - aire, behavior }); else if (y + h > l.scrollTop + H - aire) l.scrollTo({ top: y + h - H + aire, behavior });
    }
  }

  /** Pinta [html] en [caja] solo si cambió; true si se pintó. */
  const pintar = (caja, html) => { if (caja.__html === html) return false; caja.__html = html; caja.innerHTML = html; return true; };

  // ───── Los avisos y el volumen ─────
  let relojAviso = 0;
  const avisar = t => {
    if (!t) return;
    const a = $("aviso");
    a.textContent = t; a.classList.add("visible");
    window.clearTimeout(relojAviso);
    relojAviso = window.setTimeout(() => a.classList.remove("visible"), 2600);
  };
  let relojVolumen = 0, antesDeSilenciar = 1;
  const volumen = {
    get nivel() { return typeof estado.volumeLevel === "number" ? estado.volumeLevel : 1; },
    poner(v) {
      const n = Math.round(entre(v, 0, 2) * 100) / 100;
      estado.volumeLevel = n; estado.volumenPropio = performance.now();
      enviar("volumeChange", n);
      volumen.mostrar(); decir("volumen");
    },
    /** De 5 en 5; pasar de 100 % pide volver a presionar (se detiene ahí un momento). */
    cambiar(d) {
      const a = volumen.nivel, n = a + d;
      if (a <= 1 && n > 1 && a < 1) return volumen.poner(1);
      volumen.poner(n);
    },
    silenciar() { if (volumen.nivel > 0) { antesDeSilenciar = volumen.nivel; volumen.poner(0); } else volumen.poner(antesDeSilenciar || 1); },
    mostrar() {
      const v = $("volumen"), p = Math.round(volumen.nivel * 100);
      v.innerHTML = `${icono(p === 0 ? "mudo" : "bocina")}<span class="riel"><i style="width:${Math.min(100, p)}%"></i>${p > 100 ? `<b style="width:${p - 100}%"></b>` : ""}</span><span class="n">${p}</span>`;
      v.classList.add("visible"); raiz.classList.add("con-volumen");
      window.clearTimeout(relojVolumen);
      relojVolumen = window.setTimeout(() => { v.classList.remove("visible"); raiz.classList.remove("con-volumen"); }, 1800);
    },
  };

  // ───── Reproducir y pausar (la página cambia al momento; mpv confirma después) ─────
  let pedida = null, pedidaEn = 0;
  const reproducir = si => { estado.isPlaying = si; pedida = si; pedidaEn = performance.now(); enviar("setPlaybackStateQuiet", si ? 1 : 0); decir("avance"); };
  const alternar = () => reproducir(!estado.isPlaying);

  // ───── Lo que manda AIO ─────
  let ultimoAviso = 0;
  window.playerControls = e => {
    if (!e) return;
    const { aio: a, isPlaying, isLoading, durationMs, positionMs, bufferedPositionMs, volumeLevel, ...resto } = e;
    const eraPip = estado.isInPip;
    Object.assign(estado, resto);
    // el avance lo dice mpv (playerUpdate); esto solo sirve antes del primero
    if (!estado.conAvance) Object.assign(estado, { isPlaying, isLoading, durationMs, positionMs, bufferedPositionMs });
    if (typeof volumeLevel === "number" && !(estado.volumenPropio && performance.now() - estado.volumenPropio < 700)) estado.volumeLevel = volumeLevel;
    if (a) { aio = { ...a, ajustes: { ...Ajustes, ...(a.ajustes || {}) } }; }
    raiz.classList.toggle("en-ventanita", !!estado.isInPip);
    if (estado.notificationToken && estado.notificationToken !== ultimoAviso) { ultimoAviso = estado.notificationToken; avisar(estado.notificationMessage); }
    if (eraPip !== estado.isInPip) decir("ventanita", estado.isInPip);
    decir("controles");
  };
  window.playerUpdate = u => {
    const ms = v => Math.round((Number(v) || 0) * 1000);
    estado.conAvance = true;
    estado.durationMs = ms(u.duration); estado.positionMs = ms(u.position); estado.bufferedPositionMs = ms(u.bufferedPosition);
    estado.recibidoEn = performance.now();
    estado.isLoading = !!u.loading;
    const suena = !u.paused;
    if (pedida === suena || performance.now() - pedidaEn > 1500) pedida = null;
    estado.isPlaying = pedida === null ? suena : pedida;
    if (typeof u.volumeLevel === "number" && !(estado.volumenPropio && performance.now() - estado.volumenPropio < 700)) estado.volumeLevel = u.volumeLevel;
    const pistas = Array.isArray(u.audioTracks) ? u.audioTracks : [];
    if (JSON.stringify(pistas) !== JSON.stringify(estado.audioTracks)) { estado.audioTracks = pistas; decir("controles"); }
    decir("avance");
  };
  window.aioMensaje = m => { if (m && m.t === "boton") conBoton(); if (m && m.t === "aviso") avisar(m.texto); else if (m && m.t) decir(m.t, m); };
  window.nuvioNativeViewportChanged = () => raiz.classList.add("cambiando");
  window.nuvioNativeResizeEnded = () => raiz.classList.remove("cambiando");

  return { $, raiz, enviar, enviarTexto, estado, get aio() { return aio; }, al, decir, texto, entre, reloj, hora, idioma, icono, tachado, monogramaLs, rueda, sonido, vidrio, Enfoque, pintar, avisar, volumen, reproducir, alternar };
})();
