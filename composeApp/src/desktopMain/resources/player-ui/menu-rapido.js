/*
 * El menú rápido de AIO encima de la película (Vista + Menú en el control, Alt + Q en el teclado): qué estás viendo, 60 FPS con
 * Lossless Scaling, lo de Cine y lo general de la PC. La película sigue detrás.
 */
const MenuRapido = (() => {
  const { $, enviar, estado, al, texto, icono, sonido, vidrio, pintar, volumen } = AIO;
  const caja = $("menuRapido"), aio = () => AIO.aio;
  let abierto = false, fila = 1, col = 0, editando = null, conEnergia = false;
  caja.innerHTML = '<div class="cuerpo"></div>';

  const Opciones = {
    ls: ["60 FPS (LS)", "rayo"], subs: ["Subtítulos", "subtitulos"], audio: ["Audio", "audio"], fuentes: ["Fuentes", "fuentes"],
    episodios: ["Episodios", "episodios"], velocidad: ["Velocidad", "velocidad"], saltar: ["Saltar intro", "saltarIntro"], ajustes: ["Ajustes de Cine", "engrane"],
    volumen: ["Volumen", "bocina"], brillo: ["Brillo", "brillo"], captura: ["Captura", "camara"], energia: ["Energía", "energia"],
  };
  const Energia = { suspender: "Suspender", reiniciar: "Reiniciar", apagar: "Apagar", cancelar: "Cancelar" };
  const filas = () => {
    const ls = aio().ls || {}, cine = [...(ls.enMenu !== false && ls.disponible ? ["ls"] : []), "subs", "audio", ...(estado.showSources ? ["fuentes"] : []), ...(estado.showEpisodes ? ["episodios"] : []), "velocidad", "saltar", "ajustes"];
    const f = [["volver", "salir"], cine.slice(0, 4), cine.slice(4), ["volumen", ...(aio().brillo != null ? ["brillo"] : []), "captura", "energia"]].filter(x => x.length);
    if (conEnergia) f.push(Object.keys(Energia));
    return f;
  };
  const enfocado = () => (filas()[fila] || [])[col];

  const repintar = () => {
    if (!abierto) return;
    const f = filas();
    fila = AIO.entre(fila, 0, f.length - 1); col = AIO.entre(col, 0, f[fila].length - 1);
    const a = aio(), ls = a.ls || {}, fps = Number(ls.fps) || 0, veces = Number(ls.factor) || 2, ahora = new Date(), ya = enfocado();
    const min = ms => { const m = Math.round((ms || 0) / 60000); return m >= 60 ? `${Math.floor(m / 60)} h${m % 60 ? ` ${m % 60} min` : ""}` : `${m} min`; };
    const nombre = id => id === "volumen" ? `Volumen ${Math.round(volumen.nivel * 100)} %${editando === id ? " ←→" : ""}` : id === "brillo" ? `Brillo ${a.brillo} %${editando === id ? " ←→" : ""}` : Opciones[id][0];
    const prendida = id => (id === "ls" && ls.activo) || (id === "saltar" && a.saltarIntro) || editando === id;
    const op = id => `<span class="op"><button type="button" tabindex="-1" data-i="${id}" class="${ya === id ? "foco " : ""}${prendida(id) ? "on" : ""}" aria-label="${nombre(id)}">${icono(Opciones[id][1])}</button><b>${nombre(id)}</b>${id === "ls" ? `<em>${ls.activo ? (fps ? `Activo · ${Math.round(fps * veces)} fps` : "Activo") : "Apagado"}</em>` : ""}</span>`;
    const b = (id, t, c) => `<button type="button" tabindex="-1" class="boton ${c}${ya === id ? " foco" : ""}" data-i="${id}">${t}</button>`;
    const ep = (estado.episodeText || "").split("·")[0].trim(), cine = f.slice(1, f.findIndex(x => x.includes("volumen")));
    pintar(caja.querySelector(".cuerpo"), `<header><b>${AIO.hora(ahora)}</b><span>${ahora.toLocaleDateString("es-MX", { weekday: "long", day: "numeric", month: "long" }).replace(",", "")}</span>${a.bateria != null ? `<em>Batería ${a.bateria} %</em>` : ""}</header>
      <div class="viendo"><div class="poster"${a.poster ? ` style="background-image:url('${texto(a.poster)}')"` : ""}></div><div><em>Viendo ahora · Cine</em><b>${texto([estado.title, ep].filter(Boolean).join(" · "))}</b><span>${estado.durationMs > 0 ? `${min(estado.positionMs)} de ${min(estado.durationMs)}` : ""}</span></div></div>
      <div class="dos">${b("volver", "Volver a la película", "")}${b("salir", "Salir de la película", "")}</div>
      <h3>Cine</h3>${cine.map(x => `<div class="rejilla">${x.map(op).join("")}</div>`).join("")}<h3>General</h3><div class="rejilla">${f.find(x => x.includes("volumen")).map(op).join("")}</div>
      ${conEnergia ? `<div class="dos energia">${Object.entries(Energia).map(([k, t]) => b(k, t, "chico")).join("")}</div>` : ""}
      ${ls.disponible && ls.enMenu !== false ? '<p class="nota">60 FPS: AIO solo envía tu atajo de Lossless Scaling; el perfil y el factor se ponen allá. Mientras ves este menú el efecto se pausa.</p>' : ""}`);
  };

  const abrir = () => {
    if (abierto || estado.isInPip) return;
    PanelAjustes.cerrar(false); PanelInferior.cerrar(false); Paneles.cerrarMenu(false); Paneles.cerrarLateral(false); Hud.esconder(); Hud.retener(true);
    abierto = true; editando = null; conEnergia = false; fila = 1; col = 0;
    vidrio.abrir(caja); repintar(); void caja.offsetWidth; caja.classList.add("abierto");
    enviar("aioMenu", 1); sonido.elegir();
  };
  const cerrar = () => { if (!abierto) return; abierto = false; caja.classList.remove("abierto"); vidrio.cerrar(caja); Hud.retener(false); enviar("aioMenu", 0); };
  const despues = f => { cerrar(); window.setTimeout(f, 60); };
  const elegir = id => {
    sonido.elegir();
    switch (id) {
      case "volver": cerrar(); break;
      case "salir": cerrar(); enviar("aioExit"); break;
      case "ls": enviar("aioLossless"); break;
      case "subs": despues(() => Paneles.abrirMenu("subtitulos")); break;
      case "audio": despues(() => Paneles.abrirMenu("audio")); break;
      case "velocidad": despues(() => Paneles.abrirMenu("velocidad")); break;
      case "fuentes": despues(() => Paneles.abrirFuentes()); break;
      case "episodios": despues(() => Paneles.abrirEpisodios()); break;
      case "saltar": enviar("aioSkipIntro"); break;
      case "ajustes": cerrar(); enviar("aioCineSettings"); break;
      case "volumen": case "brillo": editando = editando === id ? null : id; break;
      // la captura, sin el menú encima
      case "captura": cerrar(); window.setTimeout(() => enviar("aioCapture"), 450); break;
      case "energia": conEnergia = !conEnergia; if (conEnergia) { fila = 99; col = 3; } break;
      case "suspender": cerrar(); enviar("aioPower", 1); break;
      case "reiniciar": cerrar(); enviar("aioPower", 2); break;
      case "apagar": cerrar(); enviar("aioPower", 3); break;
      case "cancelar": conEnergia = false; col = 9; break;
    }
    repintar();
  };
  const boton = b => {
    const df = b === "Arriba" ? -1 : b === "Abajo" ? 1 : 0, dc = b === "Izquierda" ? -1 : b === "Derecha" ? 1 : 0;
    if (b === "A") { elegir(enfocado()); return; }
    if (!df && !dc) return;
    if (editando && dc) { if (editando === "volumen") volumen.cambiar(dc * 0.05); else enviar("aioBrightness", dc * 5); repintar(); return; }
    editando = null;
    const f = filas(), antes = enfocado();
    if (df) { const n = AIO.entre(fila + df, 0, f.length - 1); if (n !== fila) { col = Math.round(col * (f[n].length - 1) / Math.max(1, f[fila].length - 1)); fila = n; } } else col = AIO.entre(col + dc, 0, f[fila].length - 1);
    if (antes !== enfocado()) sonido.mover();
    repintar();
  };
  const enfocarRaton = e => { const b = e.target.closest("[data-i]"); if (!b) return null; filas().forEach((f, i) => { const j = f.indexOf(b.dataset.i); if (j >= 0) { fila = i; col = j; } }); return b.dataset.i; };
  caja.addEventListener("click", e => { const id = enfocarRaton(e); if (id) elegir(id); });
  caja.addEventListener("pointermove", e => { if (enfocarRaton(e)) repintar(); });
  al("controles", repintar); al("volumen", repintar);
  window.setInterval(repintar, 15000);

  return { abrir, cerrar, boton, get abierto() { return abierto; }, alternar() { abierto ? cerrar() : abrir(); }, atras() { sonido.atras(); if (editando) { editando = null; repintar(); } else if (conEnergia) { conEnergia = false; col = 9; repintar(); } else cerrar(); }, get enfocado() { return enfocado(); } };
})();
