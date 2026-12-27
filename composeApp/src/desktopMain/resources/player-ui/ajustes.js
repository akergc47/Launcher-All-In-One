/*
 * Ajustes del reproductor (···), a pantalla completa sobre la película: Subtítulos, Audio, Velocidad, Imagen y Gestos; y las
 * ventanas de diálogo (ponerle nombre a un estilo con el teclado en pantalla, permitir P2P). Todo cambia al momento.
 */
const PanelAjustes = (() => {
  const { $, enviar, enviarTexto, estado, al, texto, idioma, icono, sonido, Enfoque, pintar, avisar, volumen, entre } = AIO;
  const caja = $("ajustes"), aio = () => AIO.aio;
  const Pestanas = [["subtitulos", "Subtítulos"], ["audio", "Audio"], ["velocidad", "Velocidad"], ["imagen", "Imagen"], ["gestos", "Gestos"]];
  let abierta = false, pestana = "subtitulos", foco = null, acciones = {};
  let hueco = "principal", idiomaElegido = null, eligiendoLetra = false;

  // ───── Las piezas ─────
  const accion = (clave, f) => { acciones[clave] = f; return `data-f="${texto(clave)}"`; };
  const boton = (clave, clase, dentro, f, apagado) => `<button type="button" tabindex="-1" class="${clase}" ${accion(clave, f)}${apagado ? " disabled" : ""}>${dentro}</button>`;
  const encabezado = t => `<h2>${texto(t)}</h2>`;
  const renglon = (clave, titulo, elegida, f) => boton(clave, `renglon${elegida ? " elegida" : ""}`, `<b>${texto(titulo)}</b>${elegida ? icono("palomita") : ""}`, f);
  const ciclo = (clave, titulo, valor, f) => `<div class="ajuste"><h3>${texto(titulo)}</h3>${boton(clave, "capsula", `<b>${texto(valor)}</b>${icono("derecha")}`, f)}</div>`;
  const interruptor = (clave, titulo, si, f, apagado) => `<div class="ajuste${apagado ? " apagado" : ""}"><h3>${texto(titulo)}</h3>${boton(clave, "capsula corta", `<b>${si ? "Activado" : "Desactivado"}</b>`, f, apagado)}</div>`;
  const pasos = (clave, titulo, valor, menos, mas, apagado) => `<div class="ajuste${apagado ? " apagado" : ""}"><h3>${texto(titulo)}</h3><div class="pasos">${boton(`${clave}-`, "paso", icono("menos"), menos, apagado)}<span>${texto(valor)}</span>${boton(`${clave}+`, "paso", icono("mas2"), mas, apagado)}</div></div>`;
  const pasosGrandes = (clave, titulo, valor, nota, menos, mas, sinMenos, sinMas) => `<div class="ajuste"><h3>${texto(titulo)}</h3><p class="valor">${texto(valor)}</p><div class="pasos anchos">${boton(`${clave}-`, "paso", icono("menos"), menos, sinMenos)}${boton(`${clave}+`, "paso", icono("mas2"), mas, sinMas)}</div><p class="nota">${texto(nota)}</p></div>`;
  const lineaSi = (clave, titulo, si, f, nota) => boton(clave, "renglon conmuta", `<span><b>${texto(titulo)}</b>${nota ? `<em>${texto(nota)}</em>` : ""}</span><u>${si ? "Activado" : "Desactivado"}</u>`, f);

  // ───── Subtítulos ─────
  const color = h => { const x = String(h || "").replace("#", "").padStart(8, "F"); return { a: Math.round(parseInt(x.slice(0, 2), 16) / 255 * 100), css: `#${x.slice(2)}` }; };
  const muestras = (clave, titulo, actual, evento, apagado) => `<div class="ajuste${apagado ? " apagado" : ""}"><h3>${texto(titulo)}</h3><div class="muestras">${estado.subtitleColorSwatches.map((c, i) => boton(`${clave}${i}`, `muestra${color(c).css.toLowerCase() === color(actual).css.toLowerCase() ? " elegida" : ""}`, `<i style="background:${color(c).css}"></i>`, () => enviar(evento, i), apagado)).join("")}</div></div>`;
  const paginaSubtitulos = () => {
    const segundo = hueco === "secundario", langs = estado.subtitleLanguageItems.filter(i => i.key !== "__off__"), esta = segundo ? Paneles.esSecundario : o => o.isSelected;
    const con = langs.find(i => Paneles.deIdioma(i.key).some(esta));
    if (!langs.some(i => i.key === idiomaElegido)) idiomaElegido = (con || langs[0] || {}).key ?? null;
    const elegir = segundo ? Paneles.elegirSecundario : Paneles.elegirSubtitulo;
    const columnaIdiomas = `<div class="columna" style="--ancho:36"><div data-grupo="huecos">${encabezado("Idiomas")}<div class="huecos">${[["principal", "Principal"], ["secundario", "Secundario"]].map(([k, n]) => boton(`h:${k}`, `hueco${hueco === k ? " activo" : ""}`, `<b>${n}</b>${k === "secundario" && aio().secundario ? "<i></i>" : ""}`, () => { hueco = k; idiomaElegido = null; repintar(); })).join("")}</div></div>
      <div class="lista" data-grupo="idiomas">${boton("no", `idioma${con ? "" : " elegida"}`, `<b>Ninguno</b>${con ? "" : icono("palomita")}`, () => elegir(null))}${langs.map(i => boton(`l:${i.key}`, `idioma${i.key === idiomaElegido ? " elegida" : ""}`, `<b>${texto(Paneles.nombreIdioma(i))}</b><span class="cuenta">${i.count || Paneles.deIdioma(i.key).length}</span>`, () => { idiomaElegido = i.key; repintar(); foco.mover("derecha"); })).join("")}${boton("todos", "idioma", `<b>${Paneles.tituloIdiomas()}</b>`, () => { Paneles.alternarIdiomas(); repintar(); })}</div></div>`;
    const ops = idiomaElegido == null ? [] : Paneles.deIdioma(idiomaElegido);
    const columnaPistas = `<div class="columna" style="--ancho:58">${encabezado("Subtítulos")}${estado.isLoadingAddonSubtitles ? '<p class="nota">Buscando subtítulos en tus complementos…</p>' : ""}<div class="lista tarjetas" data-grupo="pistas">${ops.map(o => boton(`o:${o.id}`, `tarjeta${esta(o) ? " elegida" : ""}`, `<span><i class="sello">${texto(o.kind === "builtIn" ? "Integrado" : o.sourceLabel || "Externo")}</i>${o.isAutoSynced ? '<i class="sello">Sincronizado</i>' : ""}<b>${texto(o.title)}</b>${Paneles.detalle(o) ? `<em>${texto(Paneles.detalle(o))}</em>` : ""}</span>${esta(o) ? icono("palomita") : ""}`, () => { elegir(o); if (!segundo) avisar(`Subtítulo: ${o.title}`); })).join("") || '<p class="nada">No hay subtítulos de este idioma</p>'}</div></div>`;
    return `<div class="columnas">${columnaIdiomas}${columnaPistas}${eligiendoLetra ? columnaLetras() : columnaEstilo()}</div>`;
  };
  const nombreLetra = id => ({ default: "De la app", sans: "Sin remates", serif: "Con remates", mono: "De máquina" }[id] || (estado.subtitleFonts.find(f => f.id === id) || {}).label || "De la app");
  const columnaLetras = () => `<div class="columna"><div data-grupo="volver">${boton("letra-atras", "capsula", `${icono("derecha", "atras")}<b>Tipografía</b>`, cerrarLetras)}</div><div class="lista" data-grupo="letras">${estado.subtitleFonts.map((f, i) => renglon(`t:${f.id}`, nombreLetra(f.id), estado.subtitleStyle.fontId === f.id, () => enviar("subtitleFont", i))).join("")}</div><p class="nota">Para agregar la tuya: Configuración › Cine › Audio y subtítulos.</p></div>`;
  const cerrarLetras = () => { eligiendoLetra = false; repintar(); foco.ir("letra", { callado: true }); };
  const columnaEstilo = () => {
    const s = estado.subtitleStyle || {}, a = aio(), e = a.estilos.find(x => x.id === a.estilo), fondo = color(s.backgroundColor), sinc = Paneles.estadoSincronia(), conFondo = fondo.a > 0;
    return `<div class="columna">${encabezado("Estilo de subtítulos")}<div class="lista ajustes-estilo" data-grupo="estilo">${[
      ciclo("preset", "Estilo preestablecido", e ? e.nombre : "Personalizado", () => enviar("aioEstiloSiguiente")),
      e ? ciclo("renombrar", "Cambiar nombre de estilo", e.nombre, () => Dialogo.nombre("Cambiar nombre de estilo", e.nombre, n => enviarTexto("aioEstiloNombre", `${e.id}|${n}`))) : "",
      e && a.estilos.length > 1 ? ciclo("borrar", "Eliminar estilo", "Eliminar", () => enviarTexto("aioEstiloBorrar", e.id)) : "",
      ciclo("guardar", "Guardar estilo actual como nuevo ajuste preestablecido", "Guardar como nuevo", () => Dialogo.nombre("Guardar estilo", a.nombreSugerido || "Mi estilo", n => enviarTexto("aioEstiloGuardar", n))),
      pasos("retraso", "Retraso", `${estado.subtitleDelayMs || 0}ms`, () => enviar("subtitleDelayDelta", -50), () => enviar("subtitleDelayDelta", 50)),
      sinc && estado.hasSelectedAddonSubtitle ? `<p class="nota">Sincronía automática: ${texto(sinc[0].toLowerCase())}</p>` : "",
      pasos("tamano", "Tamaño de fuente", `${Math.round((s.fontSizeSp || 18) / 18 * 100)}%`, () => enviar("subtitleFontSizeDelta", -1), () => enviar("subtitleFontSizeDelta", 1)),
      pasos("altura", "Posición vertical", `${s.bottomOffset ?? 20}`, () => enviar("subtitleBottomOffsetDelta", -5), () => enviar("subtitleBottomOffsetDelta", 5)),
      ciclo("letra", "Tipografía", nombreLetra(s.fontId), () => { eligiendoLetra = true; repintar(); foco.ir(`t:${s.fontId}`, { callado: true }) || foco.ir("letra-atras", { callado: true }); }),
      interruptor("negrita", "Negritas", s.bold, () => enviar("subtitleBoldToggle")),
      ciclo("lugar2", "Posición del secundario", Paneles.Lugares[a.lugarSecundario || 0], () => enviar("aioSecundarioLugar", a.lugarSecundario ? 0 : 1)),
      muestras("ct", "Color del texto", s.textColor, "subtitleTextColor"),
      pasos("opacidad", "Opacidad del texto", `${color(s.textColor).a}%`, () => enviar("subtitleTextOpacity", Math.max(20, color(s.textColor).a - 5)), () => enviar("subtitleTextOpacity", Math.min(100, color(s.textColor).a + 5))),
      interruptor("contorno", "Contorno", s.outlineEnabled, () => enviar("subtitleOutlineToggle")),
      pasos("grosor", "Grosor del contorno", `${a.grosor || 2}`, () => enviar("aioGrosor", -1), () => enviar("aioGrosor", 1), !s.outlineEnabled),
      interruptor("sombra", "Sombra", s.shadowEnabled, () => enviar("subtitleShadowToggle")),
      interruptor("fondo", "Fondo", conFondo, () => enviar("subtitleBackgroundOpacity", conFondo ? 0 : 75)),
      muestras("cf", "Color del fondo", s.backgroundColor, "subtitleBackgroundColor", !conFondo),
      pasos("opacidadF", "Opacidad del fondo", `${fondo.a}%`, () => enviar("subtitleBackgroundOpacity", Math.max(10, fondo.a - 5)), () => enviar("subtitleBackgroundOpacity", Math.min(100, fondo.a + 5)), !conFondo),
      estado.showCustomSubtitleStyleToggle ? interruptor("ass", "Usar mi estilo en subtítulos con diseño (ASS)", estado.customSubtitleStylingEnabled, () => enviar("subtitleCustomStyleToggle")) : "",
      ciclo("fabrica", "Volver al estilo de fábrica", "Restablecer", () => enviar("subtitleStyleReset")),
    ].join("")}</div></div>`;
  };

  // ───── Audio ─────
  const paginaAudio = () => {
    const a = aio(), otra = a.audioFuente, c = a.ajustes, retardo = Number(a.retardo) || 0, db = Number(a.ganancia) || 0;
    const izq = [
      estado.showSources ? boton("otra", "tarjeta ancha", `${icono("ondaMas")}<span><b>${otra ? "Cambiar el audio de otra fuente…" : "Audio de otra fuente…"}</b><em>${texto(otra ? Paneles.textoAudioFuente() : "Suma un doblaje u otro idioma de otra fuente de esta película")}</em></span>${icono("derecha")}`, () => { cerrar(false); Paneles.abrirFuentes("audio"); }, !!otra && otra.estado === "buscando") : "",
      otra && otra.estado === "activo" ? boton("quitar", "tarjeta ancha", `${icono("equis")}<span><b>Quitar el audio de otra fuente</b></span>`, () => enviar("aioAudioFuenteQuitar")) : "",
      ...Paneles.pistas().map(p => { const d = Paneles.datosPista(p); return boton(`p:${p.id}`, `tarjeta pista-audio${p.selected ? " elegida" : ""}`, `<span><b>${texto(d.propio || d.corto)}</b>${d.lengua ? `<em>${texto(d.lengua)}</em>` : ""}${d.detalle ? `<small>${texto(d.detalle)}</small>` : ""}</span>${p.selected ? icono("palomita") : ""}`, () => Paneles.elegirPista(p)); }),
    ].join("");
    const v = Math.round(volumen.nivel * 100), sal = a.salidas || [];
    return `<div class="columnas de-audio"><div class="columna" style="--ancho:84">${encabezado("Pistas de audio")}<div class="lista tarjetas" data-grupo="pistas">${izq || '<p class="nada">Este video no tiene pistas de audio</p>'}</div></div>
      <div class="columna">${encabezado("Ajustes de audio")}<div class="lista ajustes-estilo" data-grupo="audio">${[
        pasosGrandes("retardo", "Retardo de audio", `${(retardo / 1000).toFixed(3)}s`, "Rango: −3.00 s a 3.00 s", () => enviar("aioRetardo", retardo - 50), () => enviar("aioRetardo", retardo + 50), retardo <= -3000, retardo >= 3000),
        pasosGrandes("ganancia", "Amplificación", `${db} dB`, "Rango: 0 dB a 10 dB", () => enviar("aioGanancia", db - 1), () => enviar("aioGanancia", db + 1), db <= 0, db >= 10),
        lineaSi("recordar", "Recordar el retardo entre películas", c.recordarAudio, () => enviar("aioRecordarAudio", c.recordarAudio ? 0 : 1)),
        lineaSi("dispositivo", "Uno distinto para cada salida de audio", c.porDispositivo, () => enviar("aioPorDispositivo", c.porDispositivo ? 0 : 1)),
        lineaSi("suave", "Reducir los sonidos fuertes", a.suave, () => enviar("aioSuave", a.suave ? 0 : 1)),
        ciclo("dialogo", "Realzar el diálogo", Paneles.Dialogos[a.dialogo || 0], () => enviar("aioDialogo", ((a.dialogo || 0) + 1) % 3)),
        sal.length ? ciclo("salida", "Salida de audio", sal[a.salida] || "Predeterminada del sistema", () => enviar("aioSalida", ((a.salida < 0 ? 0 : a.salida) + 1) % sal.length)) : "",
        pasos("volumen", "Volumen", `${v}%`, () => { volumen.cambiar(-0.05); repintar(); }, () => { volumen.cambiar(0.05); repintar(); }),
      ].join("")}</div></div></div>`;
  };

  // ───── Velocidad ─────
  const paginaVelocidad = () => {
    const a = aio().ajustes, v = Hud.velocidad(), op = (k, titulo, nota) => lineaSi(`op:${k}`, titulo, a[k], () => enviarTexto("aioOpcion", k, a[k] ? 0 : 1), nota);
    return `<div class="columnas"><div class="columna" style="--ancho:56">${encabezado("Velocidad de reproducción")}<div class="lista" data-grupo="velocidad">${Paneles.Velocidades.map(x => renglon(`v:${x}`, `${x}x`, Math.abs(v - x) < 0.01, () => Paneles.ponerVelocidad(x))).join("")}</div></div>
      <div class="columna" style="--ancho:32">${encabezado("Cuánto salta")}<div class="lista" data-grupo="paso">${[5, 10, 15, 30, 60].map(p => renglon(`s:${p}`, `${p}s`, a.paso === p, () => enviar("aioPaso", p))).join("")}</div></div>
      <div class="columna">${encabezado("Opciones")}<div class="lista" data-grupo="opciones">${op("estadoCarga", "Mostrar estado de la carga")}${op("vistaPrevia", "Vista previa al recorrer")}${op("segmentos", "Intro y créditos de color en la barra")}${op("horaFin", "A qué hora termina")}${op("horaActual", "La hora, al pausar")}${op("datosEncima", "Datos técnicos encima del video")}</div></div></div>`;
  };

  // ───── Imagen ─────
  // en el orden de AspectoVideo.kt
  const Aspectos = [["Automática (original)", "El cuadro completo, con la forma del video"], ["Rellenar", "Llena la pantalla sin deformar: corta las orillas y quita las franjas negras"], ["Zoom", "Acerca la imagen un 15 %"], ["Estirar", "Llena la pantalla; puede deformar la imagen"], ["16:9", "Pantalla ancha"], ["4:3", "Televisión de antes"], ["21:9", "Cine, muy ancha"], ["Quitar franjas negras", "Las que vienen dibujadas en el video; se nota más en pantallas 21:9"]];
  const paginaImagen = () => `<div class="columnas"><div class="columna" style="--ancho:72">${encabezado("Relación de aspecto")}<p class="nota">Cómo llena el video la pantalla</p><div class="lista tarjetas" data-grupo="aspecto">${Aspectos.map(([t, d], i) => boton(`a:${i}`, `tarjeta${aio().aspecto === i ? " elegida" : ""}`, `<span><b>${t}</b><em>${d}</em></span>${aio().aspecto === i ? icono("palomita") : ""}`, () => enviar("aioAspecto", i))).join("")}</div></div></div>`;

  // ───── Gestos ─────
  const paginaGestos = () => {
    const a = aio().ajustes, paso = a.paso, op = (k, si, titulo, nota) => lineaSi(`g:${k}`, titulo, si, () => { enviarTexto("aioOpcion", k, si ? 0 : 1); if (k === "acelerar") { estado.holdToSpeedEnabled = !si; repintar(); } }, nota);
    const g = [["A", "Pausar y seguir"], ...(estado.holdToSpeedEnabled ? [["A mantenido", `Más rápido (×${estado.holdToSpeedValue || 2}) mientras lo presionas`]] : []), ["← →", `Saltar ${paso} s · mantenidos, recorrer${a.mantenerAcelera ? " cada vez más rápido" : ""}`], ["LT RT", `Saltar ${Math.max(paso * 4, 60)} s`], ["↑", "Los controles, en la fila de botones"], ["↓", "Capítulos e información"], ["Y · X", "Subtítulos · Audio"], ["Vista", "Pausar y seguir"], ["Vista + ↑ ↓", "Volumen"], ["B", "Regresar o esconder los controles"], ["B mantenido", "Salir de la película"], ...(aio().pip ? [["R3 mantenido", "Imagen en imagen, y de vuelta"]] : [])];
    return `<div class="columnas"><div class="columna" style="--ancho:64">${encabezado("Mantener y mover")}<div class="lista" data-grupo="gestos">${op("mantenerAcelera", a.mantenerAcelera, "Recorrer cada vez más rápido", "Al mantener ← o → sobre la película")}${op("acelerar", !!estado.holdToSpeedEnabled, "Mantener para acelerar", "A en el control, Espacio en el teclado o el botón del mouse")}${op("gestosMouse", a.gestosMouse, "Gestos del mouse", "Clic pausa, la rueda cambia el volumen")}</div></div>
      <div class="columna">${encabezado("Los botones")}<div class="lista gestos">${g.map(([b, t]) => `<p><kbd>${b}</kbd><span>${texto(t)}</span></p>`).join("")}</div></div></div>`;
  };

  const Contenido = { subtitulos: paginaSubtitulos, audio: paginaAudio, velocidad: paginaVelocidad, imagen: paginaImagen, gestos: paginaGestos };
  const repintar = () => {
    if (!abierta) return;
    acciones = {};
    const listas = [...caja.querySelectorAll(".lista")].map(l => l.scrollTop);
    const html = `<div class="velo"></div><nav class="pestanas" data-grupo="pestanas">${Pestanas.map(([k, n]) => boton(`p-${k}`, `pestana${k === pestana ? " elegida" : ""}`, n, () => cambiar(k))).join("")}</nav><div class="pagina">${Contenido[pestana]()}</div>`;
    const misma = caja.dataset.pagina === pestana + eligiendoLetra;
    if (!pintar(caja, html)) return;
    caja.dataset.pagina = pestana + eligiendoLetra;
    if (misma) caja.querySelectorAll(".lista").forEach((l, i) => { l.scrollTop = listas[i] || 0; });
    else { const p = caja.querySelector(".pagina"); p.classList.add("entra"); caja.querySelectorAll(".lista:not(.ajustes-estilo) .elegida").forEach(e => Enfoque.asomar(e, true)); }
    foco.repintar(`p-${pestana}`);
  };
  const cambiar = (k, conSonido) => { if (k === pestana) return; pestana = k; eligiendoLetra = false; if (conSonido) sonido.mover(); foco.recuerdo = {}; repintar(); foco.ir(`p-${k}`, { callado: true }); };

  const abrir = (k = pestana) => {
    if (!Hud.listo()) return;
    Paneles.cerrarMenu(false); Paneles.cerrarLateral(false); PanelPantallas.cerrar(false);
    abierta = true; pestana = k; idiomaElegido = null; hueco = "principal"; eligiendoLetra = false; caja.__html = null; caja.dataset.pagina = "";
    foco = new Enfoque(caja, { alEnfocar: e => {
      // al pasar por un idioma, la columna de en medio cambia con él
      const m = /^l:(.*)$/.exec(e.dataset.f);
      if (m && m[1] !== idiomaElegido) { idiomaElegido = m[1]; repintar(); }
    } });
    Hud.esconder(); Hud.retener(true); AIO.raiz.classList.add("en-ajustes");
    repintar(); foco.ir(`p-${pestana}`, { callado: true });
    caja.classList.add("abierto"); sonido.elegir();
  };
  const cerrar = (conControles = true) => { if (!abierta) return; abierta = false; caja.classList.remove("abierto"); AIO.raiz.classList.remove("en-ajustes"); Hud.retener(false); if (conControles) Hud.mostrar("mas"); };
  const elegir = clave => { const f = acciones[clave]; if (!f) return; sonido.elegir(); f(); };
  caja.addEventListener("click", e => { const b = e.target.closest("[data-f]"); if (b && abierta) { foco.poner(b, { callado: true, raton: true }); elegir(b.dataset.f); } });
  caja.addEventListener("pointermove", e => { const b = e.target.closest("[data-f]"); if (b && abierta && !b.disabled && !/^l:/.test(b.dataset.f)) foco.poner(b, { raton: true }); });
  al("controles", repintar);

  // ═════════════ Las ventanas de diálogo ═════════════
  const Dialogo = (() => {
    const d = $("dialogo");
    let f = null, hacer = {}, alCerrar = null, campo = null;
    const Teclas = ["1234567890", "qwertyuiop", "asdfghjklñ", "zxcvbnmáéí"];
    const mostrar = (html, h, al) => { hacer = h; alCerrar = al; d.innerHTML = `<div class="caja">${html}</div>`; f = new Enfoque(d); d.classList.add("abierto"); campo = d.querySelector("input"); f.repintar(); Hud.retener(true); };
    const cerrar = () => { if (!f) return; f = null; d.classList.remove("abierto"); if (!abierta) Hud.retener(false); AIO.raiz.focus({ preventScroll: true }); };
    const tecla = k => { if (k === "borrar") campo.value = campo.value.slice(0, -1); else if (campo.value.length < 40) campo.value += k === "espacio" ? " " : campo.value && !/\s$/.test(campo.value) ? k : k.toUpperCase(); };
    d.addEventListener("click", e => { const b = e.target.closest("[data-f]"); if (b && f) { f.poner(b, { callado: true, raton: true }); boton("A"); } });
    d.addEventListener("pointermove", e => { const b = e.target.closest("[data-f]"); if (b && f) f.poner(b, { raton: true }); });
    const boton = b => {
      if (["Arriba", "Abajo", "Izquierda", "Derecha"].includes(b)) { f.mover(b.toLowerCase()); return; }
      if (b === "X" && campo) { sonido.mover(); tecla("borrar"); return; }
      if (b !== "A" || !f.actual) return;
      const k = f.actual.dataset.f;
      if (k.startsWith("k:")) { sonido.mover(); tecla(k.slice(2)); return; }
      sonido.elegir(); const h = hacer[k], v = campo ? campo.value : undefined; cerrar(); if (h) h(v);
    };
    return {
      get abierto() { return !!f; }, get escribiendo() { return !!f && !!campo && document.activeElement === campo; }, boton,
      atras() { sonido.atras(); const a = alCerrar; cerrar(); if (a) a(); },
      aceptar() { const h = hacer.si, v = campo ? campo.value : undefined; sonido.elegir(); cerrar(); if (h) h(v); },
      /** Pide un nombre: se escribe con el teclado o, con el control, en las letras de abajo. */
      nombre(titulo, valor, alGuardar) {
        const k = (n, t, c = "") => `<button type="button" tabindex="-1" class="tecla ${c}" data-f="k:${n}">${t}</button>`;
        mostrar(`<h1>${texto(titulo)}</h1><input type="text" maxlength="40" spellcheck="false" value="${texto(valor)}"><div class="teclado" data-grupo="teclado">${Teclas.map(r => `<div>${[...r].map(c => k(c, c)).join("")}</div>`).join("")}<div>${k("espacio", "Espacio", "larga")}${k("borrar", icono("borrar"), "media")}</div></div><div class="acciones" data-grupo="acciones"><button type="button" tabindex="-1" class="boton" data-f="si">Guardar</button><button type="button" tabindex="-1" class="boton" data-f="no">Cancelar</button></div>`, { si: v => alGuardar(v.replace(/\|/g, " ").trim()) });
        f.ir("si", { callado: true }); campo.focus(); campo.select();
      },
      preguntar(titulo, cuerpo, si, alSi, alNo) { mostrar(`<h1>${texto(titulo)}</h1><p>${texto(cuerpo)}</p><div class="acciones" data-grupo="acciones"><button type="button" tabindex="-1" class="boton" data-f="si">${texto(si)}</button><button type="button" tabindex="-1" class="boton" data-f="no">Cancelar</button></div>`, { si: alSi, no: alNo }, alNo); f.ir("no", { callado: true }); },
    };
  })();
  let preguntado = false;
  al("controles", () => {
    if (!!estado.showP2pConsent === preguntado) return;
    preguntado = !!estado.showP2pConsent;
    if (preguntado) Dialogo.preguntar("Ver por P2P", estado.p2pConsentBody || "Esta fuente se descarga de otras personas (P2P) mientras la ves.", "Permitir P2P", () => enviar("enableP2pForPlayerControls"), () => enviar("cancelP2pForPlayerControls"));
  });

  return {
    abrir, cerrar, get abierta() { return abierta; }, get pestana() { return pestana; }, get foco() { return foco; }, Dialogo,
    boton(b) {
      if (["Arriba", "Abajo", "Izquierda", "Derecha"].includes(b)) {
        // en la fila de pestañas, ← y → cambian de página al pasar
        foco.mover(b.toLowerCase());
        const m = /^p-(.*)$/.exec(foco.clave || "");
        if (m && (b === "Izquierda" || b === "Derecha")) cambiar(m[1]);
      } else if (b === "A") { if (foco.actual) elegir(foco.actual.dataset.f); }
      else if (b === "LB" || b === "RB") { const i = Pestanas.findIndex(p => p[0] === pestana); cambiar(Pestanas[entre(i + (b === "RB" ? 1 : -1), 0, Pestanas.length - 1)][0], true); }
    },
    atras() { sonido.atras(); if (eligiendoLetra) cerrarLetras(); else cerrar(); },
  };
})();
