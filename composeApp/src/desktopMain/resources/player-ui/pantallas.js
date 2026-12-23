/*
 * «Enviar a pantalla»: el panel de la derecha para ver la película en el Apple TV (con VLC) o en otra pantalla de la casa, y las
 * indicaciones de botones, abajo a la derecha como en toda AIO. Lo que se comparte y con quién lo lleva AIO (EnviarAPantalla.kt).
 */
const PanelPantallas = (() => {
  const { $, enviar, enviarTexto, al, texto, reloj, icono, rueda, sonido, vidrio, Enfoque, pintar, avisar } = AIO;
  const caja = $("pantallas");
  let abierto = false, foco = null, hacer = {};
  /** Lo último que dijo AIO: { fase, buscando, pantallas: [{id, nombre, modelo}], destino, quien, enlace, desde, qr, lado, anuncia, aqui, alla, pausa, error } */
  let v = { fase: "apagado", pantallas: [] };

  const accion = (clave, f) => { hacer[clave] = f; return `data-f="${texto(clave)}"`; };
  const tarjeta = (clave, nombre, detalle, f) => `<button type="button" tabindex="-1" class="fuente destino" ${accion(clave, f)}>${icono("cast")}<span class="textos"><b class="nombre">${texto(nombre)}</b><span>${texto(detalle)}</span></span></button>`;
  const boton = (clave, nombre, f) => `<button type="button" tabindex="-1" class="boton" ${accion(clave, f)}>${texto(nombre)}</button>`;
  const botones = l => `<div class="acciones" data-grupo="acciones">${l.join("")}</div>`;
  const nota = t => `<p class="nota">${t}</p>`;
  const seguirAqui = () => boton("seguir", "Seguir aquí", () => { enviar("aioCastFin", 1); cerrar(); });
  const dejar = t => boton("dejar", t, () => enviar("aioCastFin", 0));

  const Fases = {
    apagado: () => `${nota("Se ve en la otra pantalla y aquí se pausa. Solo funciona dentro de tu red de casa, y nada se comparte hasta que elijas.")}
      <div class="lista tarjetas" data-grupo="destinos">${tarjeta("vlc", "VLC en el Apple TV", "O en cualquier aparato con VLC en la misma red", () => enviar("aioCastVlc"))}
      ${(v.pantallas || []).map(p => tarjeta(`p:${p.id}`, p.nombre, p.modelo ? `${p.modelo} · DLNA` : "DLNA", () => enviarTexto("aioCastA", p.id))).join("")}
      <p class="mas">${v.buscando ? `${rueda()}Buscando otras pantallas…` : v.pantallas.length ? "" : "No contestó ninguna otra pantalla"}</p></div>
      ${botones([boton("buscar", "Buscar otra vez", () => enviar("aioCastBuscar"))])}`,
    compartiendo: () => `<ol class="receta">
        ${v.anuncia ? "<li>En el Apple TV abre <b>VLC</b>, entra a <b>Red local</b> y elige <b>AIO</b>.</li>" : ""}
        <li>${v.anuncia ? "Si no aparece, en" : "En el Apple TV, en"} VLC entra a <b>Flujo de red</b> y escribe esta dirección:</li></ol>
      <div class="direccion"><b>${texto(v.enlace)}</b><svg viewBox="-2 -2 ${v.lado + 4} ${v.lado + 4}" role="img" aria-label="Código QR"><path fill="#fff" d="M-2 -2h${v.lado + 4}v${v.lado + 4}h-${v.lado + 4}z"/><path d="${v.qr || ""}"/></svg></div>
      ${nota("El código QR abre la misma dirección en un teléfono o una tableta.")}
      ${v.desde ? nota(`Vas en ${reloj(v.aqui)}. Para empezar ahí elige «… desde ${reloj(v.aqui)}», o agrega <b>.m3u</b> al final de la dirección. Si empieza desde el principio, adelántala allá.`) : ""}
      ${nota("Si Windows pregunta por AIO y la red, permite las <b>redes privadas</b>.")}
      <p class="mas">${rueda()}Esperando a que la abras allá…</p>
      ${botones([boton("copiar", "Copiar dirección", () => { enviar("aioCastCopiar"); avisar("Dirección copiada"); }), dejar("Dejar de compartir")])}`,
    enviando: () => `<p class="mas grande">${rueda()}Abriendo la película en ${texto(v.destino)}…</p>${botones([dejar("Cancelar")])}`,
    viendo: () => v.destino
      ? `<div class="alla">${icono("cast")}<b>${texto(v.destino)}</b><span>${v.pausa ? "En pausa" : "Reproduciendo"}${v.alla != null ? ` · ${reloj(v.alla)}` : ""}</span></div>
        ${botones([boton("atras", "−30 s", () => enviar("aioCastSaltar", -30000)), boton("pausa", v.pausa ? "Seguir allá" : "Pausar allá", () => enviar("aioCastPausa")), boton("adelante", "+30 s", () => enviar("aioCastSaltar", 30000))])}
        ${botones([seguirAqui(), dejar("Dejar de enviar")])}`
      : `<div class="alla">${icono("cast")}<b>Se está viendo en otra pantalla</b><span>${texto(v.quien || "")} · aquí se quedó en ${reloj(v.aqui)}</span></div>
        ${nota("VLC no dice por dónde va: al seguir aquí, continúa donde se quedó en esta PC.")}${nota(`La dirección, por si la vuelves a abrir allá: <b>${texto(v.enlace)}</b>`)}
        ${botones([seguirAqui(), dejar("Dejar de compartir")])}`,
  };

  const repintar = () => {
    if (!abierto) return;
    hacer = {};
    const antes = caja.dataset.fase;
    pintar(caja.querySelector(".cuerpo"), `<h2>Enviar a pantalla</h2>${v.error ? `<p class="error">${texto(v.error)}</p>` : ""}${(Fases[v.fase] || Fases.apagado)()}`);
    caja.dataset.fase = v.fase;
    // al cambiar de fase el enfoque va a lo primero de la nueva
    if (antes !== v.fase) foco.poner(foco.todos()[0], { callado: true, sinDeslizar: true }); else foco.repintar();
  };
  const abrir = () => {
    Paneles.cerrarMenu(false);
    abierto = true; caja.dataset.fase = "";
    Hud.mostrar("cast"); Hud.retener(true); AIO.raiz.classList.add("con-lateral");
    caja.innerHTML = '<div class="cuerpo"></div>';
    foco = new Enfoque(caja);
    vidrio.abrir(caja); repintar();
    void caja.offsetWidth; caja.classList.add("abierto");
    enviar("aioCastAbrir"); decirLeyendas();
  };
  const cerrar = (conFoco = true) => {
    if (!abierto) return;
    abierto = false; caja.classList.remove("abierto"); vidrio.cerrar(caja); AIO.raiz.classList.remove("con-lateral");
    Hud.retener(false);
    if (conFoco) Hud.mostrar("cast");
    decirLeyendas();
  };
  const decirLeyendas = () => AIO.decir("leyendas");
  const elegir = clave => { const f = hacer[clave]; if (!f) return; sonido.elegir(); f(); };
  caja.addEventListener("click", e => { const b = e.target.closest("[data-f]"); if (b && abierto) { foco.poner(b, { callado: true, raton: true }); elegir(b.dataset.f); } });
  caja.addEventListener("pointermove", e => { const b = e.target.closest("[data-f]"); if (b && abierto) foco.poner(b, { raton: true }); });
  al("cast", m => { const { t, ...r } = m; v = { pantallas: [], ...r }; repintar(); });
  window.addEventListener("resize", () => { if (abierto) vidrio.alinear(caja); });

  return {
    abrir, cerrar, get abierto() { return abierto; }, get fase() { return v.fase; },
    boton(b) { if (["Arriba", "Abajo", "Izquierda", "Derecha"].includes(b)) foco.mover(b.toLowerCase()); else if (b === "A" && foco.actual) elegir(foco.actual.dataset.f); },
    atras() { sonido.atras(); cerrar(); },
  };
})();

/** Las indicaciones de botones: abajo a la derecha, siempre en el mismo lugar que en el resto de AIO, con los del control o las teclas. */
const Leyendas = (() => {
  const { $, raiz, estado, al, texto, pintar } = AIO;
  const caja = $("leyendas");
  const Teclas = { A: "Enter", B: "Esc", X: "X", Y: "F", LB: "Q", RB: "E", LT: "RePág", RT: "AvPág" };
  let conTeclado = false;
  const nombre = b => (conTeclado ? Teclas[b] : (AIO.aio.glifos || {})[b]) || b;
  const Pelicula = () => {
    const f = Hud.foco, enBoton = !!Hud.Botones[f];
    return [["A", enBoton ? Hud.Botones[f].nombre : f === "saltar" ? "Saltar" : f === "siguiente" ? "Siguiente episodio" : estado.isPlaying ? "Pausar" : "Seguir"], ["← →", enBoton ? "Moverse" : `${AIO.aio.ajustes.paso} segundos`], ["X", "Audio"], ["Y", "Subtítulos"], ["B", "Ocultar"], ["Mantener B", "Salir"]];
  };
  const Listas = {
    pelicula: () => Hud.visible ? Pelicula() : null,
    menu: () => [["↑ ↓", "Moverse"], ["A", "Elegir"], ["B", "Cerrar"]],
    lateral: () => [["↑ ↓", "Moverse"], ["A", "Elegir"], ["LB RB", "Filtro"], ["B", "Cerrar"]],
    pantallas: () => [["↑ ↓ ← →", "Moverse"], ["A", "Elegir"], ["B", "Cerrar"]],
    inferior: () => [["← →", "Moverse"], ["A", "Elegir"], ["B", "Cerrar"]],
    ajustes: () => [["↑ ↓ ← →", "Moverse"], ["A", "Elegir"], ["LB RB", "Pestaña"], ["B", "Cerrar"]],
    dialogo: () => [["↑ ↓ ← →", "Moverse"], ["A", "Elegir"], ["B", "Cancelar"]],
    fallo: () => [["← →", "Moverse"], ["A", "Elegir"], ["Mantener B", "Salir"]],
    carga: () => [["Mantener B", "Salir"]],
  };
  const repintar = () => {
    if (typeof Entrada === "undefined") return;
    const donde = Entrada.encima(), l = (Listas[donde] || (() => null))();
    caja.classList.toggle("visible", !!l);
    if (l) pintar(caja, l.map(([b, t]) => `<span>${b.split(" ").map(x => x === "Mantener" ? "<i>Mantener</i>" : `<kbd>${texto(nombre(x))}</kbd>`).join("")}<em>${texto(t)}</em></span>`).join(""));
  };
  // se revisan después de cada cosa que puede cambiar lo que hacen los botones
  let pedido = 0;
  const pronto = () => { if (!pedido) pedido = requestAnimationFrame(() => { pedido = 0; repintar(); }); };
  for (const q of ["controles", "nivel", "avance", "leyendas", "ventanita"]) al(q, pronto);
  al("boton", () => { conTeclado = false; pronto(); });
  window.addEventListener("keydown", () => { conTeclado = true; pronto(); }, true);
  raiz.addEventListener("click", pronto);
  new MutationObserver(pronto).observe(raiz, { attributes: true, attributeFilter: ["class"], subtree: true });
  return { repintar };
})();
