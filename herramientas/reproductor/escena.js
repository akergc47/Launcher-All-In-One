/* Una película de muestra para ver y probar la interfaz del reproductor sin mpv ni Windows (la usa probar.py). */
window.__eventos = [];
window.chrome = window.chrome || {};
window.chrome.webview = {
  postMessage(m) {
    window.__eventos.push(`${m.type}:${m.value}`);
    const [t, x] = m.type.split("|");
    if (t === "aioFondo") setTimeout(() => window.aioMensaje({ t: "fondo", src: window.__fondo }), 30);
    if (t === "aioVista") setTimeout(() => window.aioMensaje({ t: "vista", id: m.value, src: window.__fondo }), 20);
    if (t === "aioCapitulos") for (let i = 0; i < 4; i++) setTimeout(() => window.aioMensaje({ t: "capitulo", id: i, src: window.__fondo }), 20 * i);
    if (t === "aioInfo" && m.value) window.aioMensaje(Muestra.info);
    if (t === "setPlaybackStateQuiet") { Muestra.avance.paused = !m.value; }
    if (t === "scrubFinish") { Muestra.avance.position = m.value / 1000; }
    if (t === "volumeChange") Muestra.avance.volumeLevel = m.value;
    if (t === "aioPaso") cambiarAjuste("paso", m.value);
    if (t === "aioOpcion") cambiarAjuste(x, !!m.value);
    if (t === "aioAspecto") { Muestra.controles.aio.aspecto = m.value; mandar(); }
    if (t === "aioRetardo") { Muestra.controles.aio.retardo = m.value; mandar(); }
    if (t === "setPlaybackSpeed") { Muestra.controles.playbackSpeedLabel = `${m.value}x`; mandar(); }
    if (t === "selectAudioTrack") { Muestra.avance.audioTracks.forEach(p => { p.selected = Number(p.id) === m.value; }); }
    if (t === "subtitleAutoSyncCapture") { Object.assign(Muestra.controles, { subtitleAutoSyncCapturedPositionMs: Muestra.avance.position * 1000, subtitleAutoSyncCues: ["Hola. Mi nombre es Diana.", "No me recuerdas, pero tengo que decirte algo.", "Y sé que me vas a creer.", "Porque eres muy buena para saber cuándo miento."].map((t, i) => ({ index: i, timeMs: 80000 + i * 4000, timeLabel: `01:2${i}`, text: t })) }); mandar(); }
  },
};
const op = (id, languageKey, kind, index, sourceLabel, title, mas = {}) => ({ id, languageKey, kind, index, sourceLabel, title, metadata: "", formatBadge: "", isSelected: false, url: kind === "addon" ? `https://s/${id}` : "", ...mas });
const Idiomas = [["sq", 7], ["de", 6], ["ar", 6], ["bn", 3], ["my", 1], ["bg", 7], ["cs", 6], ["zh", 2], ["ko", 4], ["hr", 6], ["da", 4], ["sk", 4], ["sl", 4], ["es", 8], ["et", 4], ["fi", 6], ["fr", 9]];
const fuente = (index, filterId, label, subtitle, mas = {}) => ({ index, filterId, label, subtitle, addonName: filterId, addonLogo: "", showAddonLogo: false, isCurrent: false, isEnabled: true, formattedSize: "", badgePlacement: "", badges: [], ...mas });
const sello = name => ({ name, imageURL: "", tagColor: "", tagStyle: "", borderColor: "" });
const Muestra = {
  avance: { duration: 8700, position: 41, bufferedPosition: 130, volumeLevel: 1, paused: false, loading: false, subtitleTracks: [], audioTracks: [["ger", "eac3", "5.1, E-AC-3"], ["eng", "eac3", "5.1, E-AC-3"], ["eng", "eac3", "7.1, Atmos"], ["fre", "eac3", "5.1, E-AC-3"], ["hin", "eac3", "5.1, E-AC-3"], ["ita", "eac3", "5.1, E-AC-3"], ["rus", "eac3", "5.1, E-AC-3"], ["spa", "eac3", "5.1, E-AC-3"]].map(([language, codec, x], index) => ({ index, id: String(index + 1), language, codec, label: `${language} (${x})`, selected: index === 7 })) },
  controles: {
    title: "La gran aventura: Un nuevo día", episodeText: "", isPlaying: true, isLoading: false, durationMs: 8700000, positionMs: 41000, volumeLevel: 1, playbackSpeedLabel: "1x", holdToSpeedEnabled: true, holdToSpeedValue: 2,
    showSources: true, showEpisodes: false, isInPip: false, showOpeningOverlay: false, openingTitle: "La gran aventura: Un nuevo día", openingMessage: "Preparando la película…", isLoadingAddonSubtitles: false, pauseOverlayEnabled: true, pauseOverlayDescription: "Una joven que ha perdido la memoria recorre la ciudad de noche buscando a la única persona que puede decirle quién era. Lo que encuentra cambia para siempre lo que creía saber de sí misma.",
    parentalWarnings: [["Violencia", "Moderado"], ["Lenguaje inapropiado", "Moderado"], ["Escenas aterradoras", "Moderado"], ["Desnudez", "Leve"], ["Alcohol y drogas", "Leve"]].map(([label, severity]) => ({ label, severity })), showParentalGuide: false,
    chapters: [0, 960, 1620, 2220, 2700, 3840, 4380, 5100, 6000, 7200].map((s, i) => ({ startMs: s * 1000, title: i === 3 ? "El puente" : `Chapter ${i + 1}` })),
    subtitleLanguageItems: [{ key: "__off__", label: "None", count: 0, isSelected: false }, ...Idiomas.map(([key, count]) => ({ key, label: key, count, isSelected: key === "es" }))],
    subtitleOptionItems: [...[0, 1, 2].map(i => op(`b${i}`, "es", "builtIn", i, "Built-in", ["Latino", "Español (España)", "Forzados"][i], { formatBadge: "SRT", isSelected: i === 0, metadata: i === 2 ? "Forzados" : "" })), ...[0, 1, 2, 3, 4].map(i => op(`a${i}`, "es", "addon", i, "OpenSubtitles v3", "Español", { metadata: `1394804${i}` })), ...[0, 1, 2, 3, 4, 5].map(i => op(`r${i}`, "ar", "addon", 10 + i, "OpenSubtitles v3", "Árabe", { metadata: `1394${i}558` }))],
    subtitleStyle: { textColor: "#FFFFFFFF", backgroundColor: "#00000000", outlineColor: "#FF000000", outlineEnabled: false, bold: false, fontSizeSp: 18, bottomOffset: 20, fontId: "default", shadowEnabled: true, shadowOpacity: 90, shadowSize: 2 },
    subtitleColorSwatches: ["#FFFFFFFF", "#FFFFD700", "#FF00E5FF", "#FFFF5C5C", "#FF00FF88", "#FF9B59B6", "#FF000000"], subtitleFonts: ["default", "sans", "serif", "mono"].map(id => ({ id, label: id })), subtitleDelayMs: 0, hasSelectedAddonSubtitle: false, subtitleSyncState: "", subtitleAutoSyncCues: [], closeModalsToken: 0, notificationToken: 0,
    sourceIsLoading: false, sourceFilters: [["Latinobrid | TB", 0], ["NoTorrent", 0], ["MediaFusion", 1], ["Peerflix", 0]].map(([label, l]) => ({ id: label, label, isSelected: false, isLoading: !!l, hasError: false })),
    sourceItems: [
      fuente(0, "Latinobrid | TB", "[TB ⚡] Latinobrid\n4K", "📦 REMUX\n✨ DV HDR\n💾 77.4 GB\n🌐 Latino/Alemán/Inglés/Francés/Hindi/Italiano/Portugués/Ruso\n📄 La.Gran.Aventura.2026.2160p.UHD.BluRay.REMUX.DV.HDR.MULTi-Muestra", { badges: ["4K", "Dolby Vision", "HDR10", "REMUX"].map(sello), formattedSize: "77.4 GB" }),
      fuente(1, "Latinobrid | TB", "[TB ⚡] Latinobrid\n4K", "📦 WEB-DL\n✨ HDR\n💾 30.2 GB\n🌐 Latino/Alemán/Inglés/Francés/Hindi/Italiano/Ruso\n📄 La.Gran.Aventura.2026.2160p.iT.WEB-DL.DV.HDR10.MULTi-Muestra", { isCurrent: true, badges: ["4K", "Dolby Atmos", "HDR10", "HEVC"].map(sello), formattedSize: "30.2 GB" }),
      ...Array.from({ length: 60 }, (_, i) => fuente(2 + i, ["NoTorrent", "Peerflix"][i % 2], `[TB⚡] ${["NoTorrent", "Peerflix"][i % 2]} ${i % 3 ? "1080p" : "2160p"}`, "📦 WEB-DL 🎞️ HEVC 📺 iTunes\n🌐 Inglés", { badges: [i % 3 ? "1080p" : "4K", "HEVC"].map(sello), formattedSize: `${(3 + i / 7).toFixed(1)} GB` })),
    ],
    aio: {
      acento: "#7C5CFF", pip: true, miniaturas: true, bateria: 82, brillo: 60, saltarIntro: true, ls: { disponible: true, activo: false, enMenu: true, factor: 2, pausa: false, fps: 23.976 },
      ajustes: { paso: 10, horaFin: true, horaActual: true, vistaPrevia: true, segmentos: true, datosEncima: false, mantenerAcelera: true, gestosMouse: true, estadoCarga: true, recordarAudio: false, porDispositivo: false, botones: ["pip", "episodios", "fuentes", "subtitulos", "audio", "velocidad"] },
      aspecto: 0, retardo: 0, ganancia: 0, suave: false, dialogo: 0, salidas: ["Predeterminada del sistema", "Altavoces (Realtek)", "Audífonos (WH-1000XM5)"], salida: 0, estilos: [["transparente", "Fondo transparente"], ["contorno", "Contorno negro"], ["caja", "Caja negra"]].map(([id, nombre]) => ({ id, nombre })), estilo: "transparente", nombreSugerido: "Mi estilo 1", grosor: 2, lugarSecundario: 0,
      segmentos: [{ desde: 0, hasta: 0, tipo: "intro" }, { desde: 7900000, hasta: 8700000, tipo: "outro" }],
    },
  },
  info: { t: "info", descarga: [220, 480, 610, 590, 640, 655, 700, 690, 720, 716, 705, 730, 728], motor: [["Motor", "mpv"], ["Versión", "0.40.0"], ["Descarga", "728.0 Mbps"], ["En memoria", "91 s"]], video: [["Códec", "HEVC (H.265)"], ["Resolución", "3832 × 1600"], ["Cuadros por segundo", "23.976 fps"], ["Rango dinámico", "Dolby Vision"], ["Perfil Dolby Vision", "8"], ["Bitrate", "24.2 Mbps"], ["Contenedor", "MKV"], ["Decodificador", "Tarjeta de video (d3d11va)"]], audio: [["Códec", "E-AC-3"], ["Canales", "Envolvente 5.1(side)"], ["Salida", "Estéreo"], ["Idioma", "Español"], ["Bitrate", "768 kbps"], ["Muestreo", "48.0 kHz"], ["Diferencia con el video", "0 ms"], ["Procesado", "Directo"]] },
};
const mandar = cambios => { if (cambios) { const { aio, ...r } = cambios; Object.assign(Muestra.controles, r); if (aio) Object.assign(Muestra.controles.aio, aio); } window.playerControls(JSON.parse(JSON.stringify(Muestra.controles))); };
const avanzar = cambios => { if (cambios) Object.assign(Muestra.avance, cambios); window.playerUpdate(JSON.parse(JSON.stringify(Muestra.avance))); };
const cambiarAjuste = (k, v) => { Muestra.controles.aio.ajustes[k] = v; mandar(); };
const pulsar = b => { window.aioMensaje({ t: "boton", b, f: "pulsar" }); window.aioMensaje({ t: "boton", b, f: "soltar" }); };
const tocarB = () => window.aioMensaje({ t: "orden", o: "atras" });
const eventos = () => { const e = window.__eventos; window.__eventos = []; return e.filter(x => !/^aioSonido|^aioFondo|^cursorActivity/.test(x)); };
